package com.katoaapps.openminilaunch.features.contacts

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/** Encrypted device-local holding area for messaging choices waiting on contacts or apps. */
internal class AndroidFavoriteMessagingPendingStore(
    storage: ContactDataBlobStorage,
    cipher: ContactDataCipher,
) {
    private val persistence = EncryptedContactDataPersistence(
        storage = storage,
        cipher = cipher,
        emptyValue = { emptyList() },
        encode = AndroidFavoriteMessagingPendingCodec::encode,
        decode = AndroidFavoriteMessagingPendingCodec::decode,
    )

    constructor(context: Context) : this(
        storage = AtomicContactDataBlobStorage(
            File(context.applicationContext.noBackupFilesDir, ENCRYPTED_FILE_NAME),
        ),
        cipher = AesGcmContactDataCipher(
            keyProvider = AndroidKeystoreContactDataKeyProvider(KEY_ALIAS),
            envelopeMagic = 0x4D_46_4D_50,
            authenticatedContext =
                "openmink:pending-android-favorite-messaging:v1".toByteArray(Charsets.UTF_8),
        ),
    )

    fun load(): List<AndroidFavoriteMessagingTransfer> = persistence.load()

    fun add(transfer: AndroidFavoriteMessagingTransfer): Boolean {
        if (!AndroidFavoriteMessagingTransfers.valid(transfer)) return false
        return persistence.save(
            (load().filterNot { it.scopeKey == transfer.scopeKey } + transfer)
                .takeLast(MAX_PENDING_MESSAGING_TRANSFERS),
        )
    }

    fun replace(transfers: List<AndroidFavoriteMessagingTransfer>): Boolean =
        persistence.save(
            transfers.filter(AndroidFavoriteMessagingTransfers::valid)
                .takeLast(MAX_PENDING_MESSAGING_TRANSFERS),
        )

    private companion object {
        const val ENCRYPTED_FILE_NAME = "pending_android_favorite_messaging_v1.enc"
        const val KEY_ALIAS = "mink.pending-android-favorite-messaging.aes-gcm.v1"
    }
}

internal object AndroidFavoriteMessagingPendingCodec {
    fun encode(transfers: List<AndroidFavoriteMessagingTransfer>): ByteArray {
        require(transfers.size <= MAX_PENDING_MESSAGING_TRANSFERS)
        require(transfers.all(AndroidFavoriteMessagingTransfers::valid))
        return ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeInt(PAYLOAD_MAGIC)
                output.writeInt(PAYLOAD_VERSION)
                output.writeInt(transfers.size)
                transfers.forEach { transfer -> output.writeTransfer(transfer) }
            }
            bytes.toByteArray()
        }
    }

    fun decode(bytes: ByteArray): List<AndroidFavoriteMessagingTransfer> =
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            if (input.readInt() != PAYLOAD_MAGIC) throw IOException("Invalid messaging payload")
            if (input.readInt() != PAYLOAD_VERSION) throw IOException("Unsupported messaging payload")
            val transferCount = input.readBoundedCount(0, MAX_PENDING_MESSAGING_TRANSFERS)
            buildList(transferCount) {
                repeat(transferCount) {
                    val transfer = input.readTransfer()
                    if (!AndroidFavoriteMessagingTransfers.valid(transfer)) {
                        throw IOException("Invalid pending messaging transfer")
                    }
                    add(transfer)
                }
                if (input.read() != -1) throw IOException("Trailing pending messaging data")
            }
        }

    private fun DataOutputStream.writeTransfer(transfer: AndroidFavoriteMessagingTransfer) {
        writeUTF(transfer.scopeKey)
        writeInt(transfer.entries.size)
        transfer.entries.forEach { entry -> writeEntry(entry) }
    }

    private fun DataOutputStream.writeEntry(entry: AndroidFavoriteMessagingTransferEntry) {
        writeInt(entry.contactTokens.size)
        entry.contactTokens.forEach(::writeUTF)
        writeNullableUtf(entry.preferredPhoneToken)
        writePreference(entry.providerPreference)
        writeInt(entry.endpointMappings.size)
        entry.endpointMappings.forEach { mapping -> writeMapping(mapping) }
    }

    private fun DataOutputStream.writePreference(preference: PortableFavoriteProviderPreference?) {
        when (preference) {
            null -> writeByte(PREFERENCE_NONE)
            PortableFavoriteProviderPreference.SystemMessages -> writeByte(PREFERENCE_SYSTEM)
            is PortableFavoriteProviderPreference.Integration -> {
                writeByte(PREFERENCE_INTEGRATION)
                writeUTF(preference.integrationId)
                writeUTF(preference.packageName)
                writeNullableBoolean(preference.workProfile)
            }
        }
    }

    private fun DataOutputStream.writeMapping(mapping: PortableFavoriteEndpointMapping) {
        writeUTF(mapping.endpointToken)
        writeInt(mapping.clients.size)
        mapping.clients.forEach { client -> writeClient(client) }
        writeInt(mapping.preferredClientIndex ?: NO_INDEX)
    }

    private fun DataOutputStream.writeClient(client: PortableFavoriteMessagingClient) {
        when (client) {
            is PortableFavoriteMessagingClient.App -> writeByte(CLIENT_APP)
            is PortableFavoriteMessagingClient.Shortcut -> writeByte(CLIENT_SHORTCUT)
        }
        writeUTF(client.integrationId)
        writeUTF(client.packageName)
        writeBoolean(client.workProfile)
        if (client is PortableFavoriteMessagingClient.Shortcut) writeUTF(client.shortcutId)
    }

    private fun DataInputStream.readTransfer(): AndroidFavoriteMessagingTransfer =
        AndroidFavoriteMessagingTransfer(
            scopeKey = readUTF(),
            entries = List(
                readBoundedCount(1, AndroidFavoriteMessagingTransfers.MAX_TRANSFER_ENTRIES),
            ) { readEntry() },
        )

    private fun DataInputStream.readEntry(): AndroidFavoriteMessagingTransferEntry =
        AndroidFavoriteMessagingTransferEntry(
            contactTokens = List(
                readBoundedCount(
                    1,
                    AndroidFavoriteMessagingTransfers.MAX_CONTACT_TOKENS_PER_ENTRY,
                ),
            ) { readUTF() },
            preferredPhoneToken = readNullableUtf(),
            providerPreference = readPreference(),
            endpointMappings = List(
                readBoundedCount(
                    0,
                    AndroidFavoriteMessagingTransfers.MAX_ENDPOINT_MAPPINGS_PER_ENTRY,
                ),
            ) { readMapping() },
        )

    private fun DataInputStream.readPreference(): PortableFavoriteProviderPreference? =
        when (readUnsignedByte()) {
            PREFERENCE_NONE -> null
            PREFERENCE_SYSTEM -> PortableFavoriteProviderPreference.SystemMessages
            PREFERENCE_INTEGRATION -> PortableFavoriteProviderPreference.Integration(
                integrationId = readUTF(),
                packageName = readUTF(),
                workProfile = readNullableBoolean(),
            )
            else -> throw IOException("Unknown messaging preference")
        }

    private fun DataInputStream.readMapping(): PortableFavoriteEndpointMapping =
        PortableFavoriteEndpointMapping(
            endpointToken = readUTF(),
            clients = List(
                readBoundedCount(1, AndroidFavoriteMessagingTransfers.MAX_CLIENTS_PER_ENDPOINT),
            ) { readClient() },
            preferredClientIndex = readInt().let { index ->
                if (index == NO_INDEX) null else index
            },
        )

    private fun DataInputStream.readClient(): PortableFavoriteMessagingClient {
        val type = readUnsignedByte()
        val integrationId = readUTF()
        val packageName = readUTF()
        val workProfile = readBoolean()
        return when (type) {
            CLIENT_APP -> PortableFavoriteMessagingClient.App(
                integrationId = integrationId,
                packageName = packageName,
                workProfile = workProfile,
            )
            CLIENT_SHORTCUT -> PortableFavoriteMessagingClient.Shortcut(
                integrationId = integrationId,
                packageName = packageName,
                shortcutId = readUTF(),
                workProfile = workProfile,
            )
            else -> throw IOException("Unknown messaging client")
        }
    }

    private fun DataOutputStream.writeNullableUtf(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeUTF(value)
    }

    private fun DataInputStream.readNullableUtf(): String? =
        if (readBoolean()) readUTF() else null

    private fun DataOutputStream.writeNullableBoolean(value: Boolean?) {
        writeByte(if (value == null) BOOLEAN_NONE else if (value) BOOLEAN_TRUE else BOOLEAN_FALSE)
    }

    private fun DataInputStream.readNullableBoolean(): Boolean? = when (readUnsignedByte()) {
        BOOLEAN_NONE -> null
        BOOLEAN_FALSE -> false
        BOOLEAN_TRUE -> true
        else -> throw IOException("Invalid nullable boolean")
    }

    private fun DataInputStream.readBoundedCount(minimum: Int, maximum: Int): Int =
        readInt().takeIf { it in minimum..maximum }
            ?: throw IOException("Invalid collection size")

    private const val PAYLOAD_MAGIC = 0x4D_46_4D_53
    private const val PAYLOAD_VERSION = 1
    private const val PREFERENCE_NONE = 0
    private const val PREFERENCE_SYSTEM = 1
    private const val PREFERENCE_INTEGRATION = 2
    private const val CLIENT_APP = 1
    private const val CLIENT_SHORTCUT = 2
    private const val BOOLEAN_NONE = 0
    private const val BOOLEAN_FALSE = 1
    private const val BOOLEAN_TRUE = 2
    private const val NO_INDEX = -1
}

private const val MAX_PENDING_MESSAGING_TRANSFERS = 4
