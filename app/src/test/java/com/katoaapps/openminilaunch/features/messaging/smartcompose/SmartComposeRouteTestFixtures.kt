package com.katoaapps.openminilaunch.features.messaging.smartcompose

import com.katoaapps.openminilaunch.platform.storage.LocalDataBlobStorage
import com.katoaapps.openminilaunch.platform.storage.LocalDataCipher

internal fun testRouteKey(
    recipient: String = "contact-hash",
    integration: String = "whatsapp",
    packageName: String = "com.whatsapp",
    userSerial: Long = 0L,
    account: String? = "account-hash",
    conversation: String = "conversation-hash",
    endpoint: String? = "endpoint-hash",
): SmartComposeRouteKey = requireNotNull(
    SmartComposeRouteKey.create(
        minkRecipientFingerprint = recipient,
        integrationId = integration,
        packageName = packageName,
        userSerial = userSerial,
        providerAccountFingerprint = account,
        providerConversationFingerprint = conversation,
        endpointFingerprint = endpoint,
    ),
)

internal fun testRecord(
    id: String = "route-1",
    key: SmartComposeRouteKey = testRouteKey(),
    observedAt: Long = 1_000L,
    presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
): SmartComposeRouteRecord = SmartComposeRouteRecord(
    routeId = requireNotNull(SmartComposeRouteId.create(id)),
    key = key,
    identityStrength = SmartComposeRouteIdentityStrength.EXACT,
    status = SmartComposeRouteRecordStatus.KNOWN,
    observedReadiness = SmartComposeRouteObservedReadiness.READY_WHEN_OBSERVED,
    lastObservedEpochMillis = observedAt,
    presentation = presentation,
)

internal class MemoryRouteBlobStorage(
    initialBytes: ByteArray? = null,
) : LocalDataBlobStorage {
    var bytes: ByteArray? = initialBytes?.copyOf()
    var failRead = false
    var failWrite = false
    var failClear = false
    var writeCount = 0

    override fun read(): ByteArray? {
        if (failRead) error("read failure")
        return bytes?.copyOf()
    }

    override fun write(bytes: ByteArray) {
        if (failWrite) error("write failure")
        this.bytes = bytes.copyOf()
        writeCount += 1
    }

    override fun clear() {
        if (failClear) error("clear failure")
        bytes = null
    }
}

internal class CopyingRouteCipher : LocalDataCipher {
    var failEncrypt = false
    var failDecrypt = false
    var failReset = false

    override fun encrypt(plaintext: ByteArray): ByteArray {
        if (failEncrypt) error("encrypt failure")
        return plaintext.copyOf()
    }

    override fun decrypt(envelope: ByteArray): ByteArray {
        if (failDecrypt) error("decrypt failure")
        return envelope.copyOf()
    }

    override fun resetKey() {
        if (failReset) error("reset failure")
    }
}

internal fun testLedger(
    storage: MemoryRouteBlobStorage = MemoryRouteBlobStorage(),
    cipher: CopyingRouteCipher = CopyingRouteCipher(),
): SmartComposeRouteLedger = SmartComposeRouteLedger(
    persistence = SmartComposeRouteLedgerPersistence(
        storage = storage,
        cipher = cipher,
        codec = SmartComposeRouteLedgerCodec(),
    ),
    idGenerator = object : SmartComposeRouteIdGenerator {
        private var next = 0

        override fun nextId(): SmartComposeRouteId =
            requireNotNull(SmartComposeRouteId.create("route-${++next}"))
    },
)
