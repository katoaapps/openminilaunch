package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import android.Manifest
import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.provider.ContactsContract
import android.provider.Telephony
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import java.util.Locale

/** Android adapter for the shared live/primer executable-route extractor. */
internal class AndroidIntegratedMessageRouteNotificationExtractor(
    context: Context,
    identityFingerprinter: IntegratedMessageRouteIdentityFingerprinter,
    endpointFingerprinter: IntegratedMessageEndpointFingerprinter,
) {
    private val appContext = context.applicationContext
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val telephonyManager = appContext.getSystemService(TelephonyManager::class.java)
    private val phoneCanonicalizer = PhoneAddressCanonicalizer(
        formatter = AndroidE164PhoneFormatter,
        fingerprinter = endpointFingerprinter,
    )
    private val recipientEvidenceRegistry =
        IntegratedMessageNotificationRecipientEvidenceRegistry.default()
    private val extractor =
        IntegratedMessageRouteNotificationExtractor<Notification.Action, RemoteInput>(
            identityFingerprinter,
        )

    @Suppress("DEPRECATION")
    fun extract(
        sbn: StatusBarNotification,
        source: IntegratedMessageRouteObservationSource,
    ): IntegratedMessageRouteExtractionResult<Notification.Action, RemoteInput>? {
        if (sbn.packageName == appContext.packageName) return null
        val integrationId = integrationId(sbn.packageName) ?: return null
        val notification = sbn.notification ?: return null
        val userSerial = serialFor(sbn.user) ?: return null
        val extras = notification.extras ?: Bundle.EMPTY
        val style = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                Notification.Builder.recoverBuilder(appContext, notification).style as?
                    Notification.MessagingStyle
            }.getOrNull()
        } else {
            null
        }
        val shortcutId = notification.shortcutId?.trim()?.takeIf(String::isNotEmpty)
        val group = (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                style?.isGroupConversation == true
            ) || extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) != null
        val personUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            style?.messages
                ?.asReversed()
                ?.firstOrNull { it.senderPerson != null }
                ?.senderPerson
                ?.uri
        } else {
            null
        }
        val recipientEvidence = recipientEvidenceRegistry.resolve(
            packageName = sbn.packageName,
            isGroupConversation = group,
            standardEvidence = personUri?.canonicalPhoneAddress()?.let(
                IntegratedMessageNotificationRecipientEvidence::PhoneAddress,
            ),
            stringExtra = extras::getString,
        )
        val phone = (recipientEvidence as?
            IntegratedMessageNotificationRecipientEvidence.PhoneAddress)?.rawAddress
        val endpoint = phone?.let {
            phoneCanonicalizer.canonicalize(it, preferredPhoneRegion())
        }
        val contactLookupKey = endpoint?.let { findContactLookupKey(it.e164) }
        val providerConversationIdentity = shortcutId ?: endpoint?.endpointFingerprint
        val minkRecipientIdentity = when {
            group && shortcutId != null -> "group:${sbn.packageName}:$userSerial:$shortcutId"
            contactLookupKey != null -> "contact:$contactLookupKey"
            endpoint != null -> "endpoint:${endpoint.endpointFingerprint}"
            shortcutId != null -> "conversation:${sbn.packageName}:$userSerial:$shortcutId"
            else -> null
        }

        val actionEvidence = notification.actions.orEmpty().map { action ->
            val freeFormInputs = action.remoteInputs.orEmpty()
                .filter(RemoteInput::getAllowFreeFormInput)
            IntegratedMessageReplyActionEvidence(
                action = action,
                freeFormInputs = freeFormInputs,
                semantic = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY ->
                        IntegratedMessageReplySemantic.REPLY
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.P ||
                        action.semanticAction == Notification.Action.SEMANTIC_ACTION_NONE ->
                        IntegratedMessageReplySemantic.NONE
                    else -> IntegratedMessageReplySemantic.OTHER
                },
                creatorPackageName = action.actionIntent.creatorPackage,
                creatorUserSerial = serialFor(action.actionIntent.creatorUserHandle),
            )
        }
        val hasStructuredMessages = style?.messages?.isNotEmpty() == true ||
            !extras.getParcelableArray(Notification.EXTRA_MESSAGES).isNullOrEmpty()

        return extractor.extract(
            IntegratedMessageNotificationEvidence(
                integrationId = integrationId,
                packageName = sbn.packageName,
                userSerial = userSerial,
                notificationKey = sbn.key,
                observedAtEpochMillis = sbn.postTime.coerceAtLeast(0L),
                isEmailCategory = notification.category == Notification.CATEGORY_EMAIL,
                isMessageCategory = notification.category == Notification.CATEGORY_MESSAGE,
                hasStructuredMessages = hasStructuredMessages,
                isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                routeKind = if (group) {
                    IntegratedMessageRouteKind.GROUP
                } else {
                    IntegratedMessageRouteKind.DIRECT
                },
                providerConversationIdentity = providerConversationIdentity,
                minkRecipientIdentity = minkRecipientIdentity,
                endpointFingerprint = endpoint?.endpointFingerprint,
                allowNonSemanticReplyFallback = integrationId in NON_SEMANTIC_FALLBACK_INTEGRATIONS,
                replyActions = actionEvidence,
                observationSource = source,
            ),
        )
    }

    private fun integrationId(packageName: String): String? {
        if (packageName == Telephony.Sms.getDefaultSmsPackage(appContext)) {
            return MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID
        }
        return MessagingProviderCatalog.providerForPackage(packageName)?.id
    }

    private fun String.canonicalPhoneAddress(): String? {
        val uri = runCatching { Uri.parse(this) }.getOrNull() ?: return null
        if (!uri.scheme.equals("tel", ignoreCase = true)) return null
        return uri.schemeSpecificPart
            ?.substringBefore('?')
            ?.substringBefore(';')
            ?.takeIf(String::isNotBlank)
    }

    private fun preferredPhoneRegion(): String? = preferredPhoneRegion(
        networkCountryIso = runCatching { telephonyManager?.networkCountryIso }.getOrNull(),
        simCountryIso = runCatching { telephonyManager?.simCountryIso }.getOrNull(),
        localeCountry = Locale.getDefault().country,
    )

    private fun findContactLookupKey(e164: String): String? {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(e164),
        )
        return runCatching {
            appContext.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.LOOKUP_KEY),
                null,
                null,
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
    }

    private fun serialFor(user: UserHandle?): Long? {
        val serial = user?.let(userManager::getSerialNumberForUser) ?: return null
        return serial.takeIf { it >= 0L }
    }

    private companion object {
        /** Verified legacy fallbacks; every other integration must declare semantic reply. */
        val NON_SEMANTIC_FALLBACK_INTEGRATIONS = setOf(
            MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID,
            "whatsapp",
            "whatsapp_business",
            "telegram",
            "signal",
            "molly",
        )
    }
}
