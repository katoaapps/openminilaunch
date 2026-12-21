package com.katoaapps.openminilaunch.platform

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

internal enum class DirectSmsResult {
    SUBMITTED,
    NO_DEFAULT_SUBSCRIPTION,
    NOT_AUTHORIZED,
    UNSUPPORTED,
    FAILED,
}

internal enum class DirectSmsSentResult {
    SENT,
    FAILED,
    UNCONFIRMED,
}

internal class DirectSmsPartResultTracker(private val partCount: Int) {
    init {
        require(partCount > 0)
    }

    private val successfulParts = mutableSetOf<Int>()

    @Synchronized
    fun record(partIndex: Int, successful: Boolean): DirectSmsSentResult? {
        if (partIndex !in 0 until partCount || partIndex in successfulParts) return null
        if (!successful) return DirectSmsSentResult.FAILED
        successfulParts += partIndex
        return DirectSmsSentResult.SENT.takeIf { successfulParts.size == partCount }
    }
}

internal class DirectSmsSender(
    context: Context,
    private val assistantRoleHeld: () -> Boolean,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    fun send(
        phone: String,
        body: String,
        onSentResult: (DirectSmsSentResult) -> Unit,
    ): DirectSmsResult {
        if (!appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY_MESSAGING)) {
            return DirectSmsResult.UNSUPPORTED
        }
        if (
            !assistantRoleHeld() ||
            appContext.checkSelfPermission(Manifest.permission.SEND_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return DirectSmsResult.NOT_AUTHORIZED
        }
        val cleanBody = body.trim()
        if (phone.isBlank() || cleanBody.isBlank()) return DirectSmsResult.FAILED
        val subscriptionId = SubscriptionManager.getDefaultSmsSubscriptionId()
        if (subscriptionId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            return DirectSmsResult.NO_DEFAULT_SUBSCRIPTION
        }
        val attemptId = nextAttemptId.getAndIncrement()
        val manager = runCatching {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(SmsManager::class.java)
                    .createForSubscriptionId(subscriptionId)
            } else {
                SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            }
        }.getOrNull() ?: return DirectSmsResult.FAILED
        val parts = runCatching { manager.divideMessage(cleanBody) }
            .getOrNull()
            ?.takeIf(List<String>::isNotEmpty)
            ?: return DirectSmsResult.FAILED
        val tracker = DirectSmsPartResultTracker(parts.size)
        val action = "${appContext.packageName}.DIRECT_SMS_SENT.$attemptId"
        val completed = AtomicBoolean(false)
        var sentIntents = emptyList<PendingIntent>()
        lateinit var receiver: BroadcastReceiver
        lateinit var timeout: Runnable

        fun complete(result: DirectSmsSentResult, resultCode: Int? = null) {
            if (!completed.compareAndSet(false, true)) return
            mainHandler.removeCallbacks(timeout)
            runCatching { appContext.unregisterReceiver(receiver) }
            sentIntents.forEach(PendingIntent::cancel)
            when (result) {
                DirectSmsSentResult.SENT -> Log.d(
                    LOG_TAG,
                    "Direct SMS attempt=$attemptId confirmed-sent parts=${parts.size}",
                )
                DirectSmsSentResult.FAILED -> Log.w(
                    LOG_TAG,
                    "Direct SMS attempt=$attemptId failed resultCode=$resultCode",
                )
                DirectSmsSentResult.UNCONFIRMED -> Log.w(
                    LOG_TAG,
                    "Direct SMS attempt=$attemptId unconfirmed after timeout",
                )
            }
            onSentResult(result)
        }

        receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val partIndex = intent?.getIntExtra(EXTRA_PART_INDEX, -1) ?: -1
                tracker.record(
                    partIndex = partIndex,
                    successful = resultCode == Activity.RESULT_OK,
                )?.let { result -> complete(result, resultCode) }
            }
        }
        timeout = Runnable { complete(DirectSmsSentResult.UNCONFIRMED) }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(action),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.isSuccess
        if (!registered) return DirectSmsResult.FAILED

        sentIntents = runCatching {
            parts.indices.map { partIndex ->
                PendingIntent.getBroadcast(
                    appContext,
                    nextPendingIntentRequestCode.getAndIncrement(),
                    Intent(action)
                        .setPackage(appContext.packageName)
                        .putExtra(EXTRA_PART_INDEX, partIndex),
                    PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        }.getOrElse { error ->
            completed.set(true)
            runCatching { appContext.unregisterReceiver(receiver) }
            Log.w(LOG_TAG, "Direct SMS attempt=$attemptId could not prepare callbacks", error)
            return DirectSmsResult.FAILED
        }
        mainHandler.postDelayed(timeout, SENT_RESULT_TIMEOUT_MILLIS)
        return runCatching {
            if (parts.size == 1) {
                manager.sendTextMessage(phone, null, cleanBody, sentIntents.single(), null)
            } else {
                manager.sendMultipartTextMessage(
                    phone,
                    null,
                    ArrayList(parts),
                    ArrayList(sentIntents),
                    null,
                )
            }
            Log.d(
                LOG_TAG,
                "Direct SMS attempt=$attemptId submitted parts=${parts.size}",
            )
            DirectSmsResult.SUBMITTED
        }.getOrElse { error ->
            if (completed.compareAndSet(false, true)) {
                mainHandler.removeCallbacks(timeout)
                runCatching { appContext.unregisterReceiver(receiver) }
            }
            sentIntents.forEach(PendingIntent::cancel)
            Log.w(LOG_TAG, "Direct SMS attempt=$attemptId rejected before submission", error)
            DirectSmsResult.FAILED
        }
    }

    private companion object {
        const val LOG_TAG = "MinkDirectSms"
        const val EXTRA_PART_INDEX = "direct_sms_part_index"
        const val SENT_RESULT_TIMEOUT_MILLIS = 60_000L

        val nextAttemptId = AtomicInteger(1)
        val nextPendingIntentRequestCode = AtomicInteger(1)
    }
}
