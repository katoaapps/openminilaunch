package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import com.katoaapps.openminilaunch.platform.storage.LocalDataBlobStorage
import com.katoaapps.openminilaunch.platform.storage.LocalDataCipher

internal fun testRouteKey(
    recipient: String = "contact-hash",
    integration: String = "whatsapp",
    packageName: String = "com.whatsapp",
    userSerial: Long = 0L,
    account: String? = "account-hash",
    conversation: String = "conversation-hash",
    kind: IntegratedMessageRouteKind = IntegratedMessageRouteKind.DIRECT,
    endpoint: String? = "endpoint-hash",
): IntegratedMessageRouteKey = requireNotNull(
    IntegratedMessageRouteKey.create(
        minkRecipientFingerprint = recipient,
        integrationId = integration,
        packageName = packageName,
        userSerial = userSerial,
        providerAccountFingerprint = account,
        providerConversationFingerprint = conversation,
        kind = kind,
        endpointFingerprint = endpoint,
    ),
)

internal fun testRecord(
    id: String = "route-1",
    key: IntegratedMessageRouteKey = testRouteKey(),
    observedAt: Long = 1_000L,
): IntegratedMessageRouteRecord = IntegratedMessageRouteRecord(
    routeId = requireNotNull(IntegratedMessageRouteId.create(id)),
    key = key,
    identityStrength = IntegratedMessageRouteIdentityStrength.EXACT,
    status = IntegratedMessageRouteRecordStatus.KNOWN,
    observedReadiness = IntegratedMessageRouteObservedReadiness.READY_WHEN_OBSERVED,
    lastObservedEpochMillis = observedAt,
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
): IntegratedMessageRouteLedger = IntegratedMessageRouteLedger(
    persistence = IntegratedMessageRouteLedgerPersistence(
        storage = storage,
        cipher = cipher,
        codec = IntegratedMessageRouteLedgerCodec(),
    ),
    idGenerator = object : IntegratedMessageRouteIdGenerator {
        private var next = 0

        override fun nextId(): IntegratedMessageRouteId =
            requireNotNull(IntegratedMessageRouteId.create("route-${++next}"))
    },
)
