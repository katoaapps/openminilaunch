package com.katoaapps.openminilaunch.features.contacts

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.katoaapps.openminilaunch.model.FavoriteContactId
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/** Encrypted, device-local colors used by Conversation Center's software attention light. */
internal class FavoriteAttentionColorStore(
    private val persistence: EncryptedFavoriteAttentionColorPersistence,
) {
    private var colors by mutableStateOf(persistence.load())

    constructor(context: Context) : this(createPersistence(context.applicationContext))

    @Synchronized
    fun clear(): Boolean = persistence.save(emptyMap()).also { saved ->
        if (saved) colors = emptyMap()
    }

    fun color(contactId: FavoriteContactId): Int? = colors[contactId.storageKey]

    /** Exact portable snapshot. Android lookup keys are installation-local and excluded. */
    @Synchronized
    fun colorsForBackup(): Map<String, Int> = colors
        .filterKeys(::isExactPortableFavoriteAttentionColorKey)
        .toMap()

    /** Android colors are exported through opaque reconciliation tokens, never lookup keys. */
    @Synchronized
    fun androidColorsForReconciliation(): Map<String, Int> = buildMap {
        colors.forEach { (key, color) ->
            if (key.startsWith(ANDROID_CONTACT_PREFIX)) {
                key.removePrefix(ANDROID_CONTACT_PREFIX)
                    .takeIf(String::isNotBlank)
                    ?.let { put(it, color) }
            }
        }
    }

    @Synchronized
    fun hasColorsForBackup(): Boolean = colors.keys.any { key ->
        isExactPortableFavoriteAttentionColorKey(key) ||
            (key.startsWith(ANDROID_CONTACT_PREFIX) && key.length > ANDROID_CONTACT_PREFIX.length)
    }

    /** Merge only explicitly supplied colors; older or partial backups never clear local choices. */
    @Synchronized
    fun mergeFromBackup(imported: Map<String, Int>): Boolean {
        val portable = imported.asSequence()
            .filter { (key, _) -> isPortableFavoriteAttentionColorKey(key) }
            .take(MAX_FAVORITE_ATTENTION_COLORS)
            .associate { (key, color) -> key to (color or OPAQUE_ALPHA) }
        if (portable.isEmpty()) return true
        val updated = (colors + portable)
            .entries
            .take(MAX_FAVORITE_ATTENTION_COLORS)
            .associate { entry -> entry.toPair() }
        if (updated == colors) return true
        return persistence.save(updated).also { saved ->
            if (saved) colors = updated
        }
    }

    @Synchronized
    fun update(contactId: FavoriteContactId, argb: Int?): Boolean {
        val key = contactId.storageKey
        if (key.isBlank()) return false
        val updated = colors.toMutableMap().apply {
            if (argb == null) remove(key) else put(key, argb or OPAQUE_ALPHA)
        }
        if (updated == colors) return true
        return persistence.save(updated).also { saved ->
            if (saved) colors = updated
        }
    }

    private companion object {
        const val OPAQUE_ALPHA = 0xFF000000.toInt()
        const val ENCRYPTED_FILE_NAME = "favorite_attention_colors_v1.enc"
        const val KEY_ALIAS = "mink.favorite-attention-colors.aes-gcm.v1"

        fun createPersistence(context: Context) = EncryptedFavoriteAttentionColorPersistence(
            storage = AtomicContactDataBlobStorage(
                File(context.noBackupFilesDir, ENCRYPTED_FILE_NAME),
            ),
            cipher = AesGcmContactDataCipher(
                keyProvider = AndroidKeystoreContactDataKeyProvider(KEY_ALIAS),
                envelopeMagic = 0x4D_46_41_43,
                authenticatedContext =
                    "openmink:favorite-attention-colors:v1".toByteArray(Charsets.UTF_8),
            ),
        )
    }
}

internal class EncryptedFavoriteAttentionColorPersistence(
    storage: ContactDataBlobStorage,
    cipher: ContactDataCipher,
) {
    private val persistence = EncryptedContactDataPersistence(
        storage = storage,
        cipher = cipher,
        emptyValue = { emptyMap() },
        encode = FavoriteAttentionColorCodec::encode,
        decode = FavoriteAttentionColorCodec::decode,
    )

    fun load(): Map<String, Int> = persistence.load()

    fun save(colors: Map<String, Int>): Boolean = persistence.save(colors)
}

/** Small deterministic payload kept entirely inside the authenticated encrypted envelope. */
internal object FavoriteAttentionColorCodec {
    fun encode(colors: Map<String, Int>): ByteArray {
        val persisted = colors.filterKeys(String::isNotBlank).toSortedMap()
        require(persisted.size <= MAX_FAVORITE_ATTENTION_COLORS) { "Too many favorite attention colors" }
        return ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeInt(PAYLOAD_MAGIC)
                output.writeInt(PAYLOAD_VERSION)
                output.writeInt(persisted.size)
                persisted.forEach { (key, color) ->
                    val encodedKey = key.toByteArray(Charsets.UTF_8)
                    try {
                        require(encodedKey.size in 1..MAX_KEY_BYTES) {
                            "Favorite identity is outside allowed size"
                        }
                        output.writeInt(encodedKey.size)
                        output.write(encodedKey)
                        output.writeInt(color or OPAQUE_ALPHA)
                    } finally {
                        encodedKey.fill(0)
                    }
                }
            }
            bytes.toByteArray()
        }
    }

    fun decode(bytes: ByteArray): Map<String, Int> =
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            if (input.readInt() != PAYLOAD_MAGIC) throw IOException("Invalid color payload")
            if (input.readInt() != PAYLOAD_VERSION) throw IOException("Unsupported color payload")
            val count = input.readInt()
            if (count !in 0..MAX_FAVORITE_ATTENTION_COLORS) throw IOException("Invalid color count")
            buildMap(count) {
                repeat(count) {
                    val size = input.readInt()
                    if (size !in 1..MAX_KEY_BYTES) throw IOException("Invalid favorite identity")
                    val encodedKey = ByteArray(size)
                    val key = try {
                        input.readFully(encodedKey)
                        encodedKey.toString(Charsets.UTF_8)
                    } finally {
                        encodedKey.fill(0)
                    }
                    if (key.isBlank() || containsKey(key)) {
                        throw IOException("Duplicate favorite identity")
                    }
                    put(key, input.readInt() or OPAQUE_ALPHA)
                }
                if (input.read() != -1) throw IOException("Trailing color payload data")
            }
        }

    private const val OPAQUE_ALPHA = 0xFF000000.toInt()
    private const val PAYLOAD_MAGIC = 0x4D_46_43_50
    private const val PAYLOAD_VERSION = 1
    private const val MAX_KEY_BYTES = 4_096
}

internal const val MAX_FAVORITE_ATTENTION_COLORS = 2_048

internal fun isPortableFavoriteAttentionColorKey(key: String): Boolean =
    key.length in 1..MAX_FAVORITE_ATTENTION_COLOR_KEY_LENGTH &&
        PORTABLE_FAVORITE_ATTENTION_COLOR_PREFIXES.any { prefix ->
            key.startsWith(prefix) && key.length > prefix.length
        }

internal fun isExactPortableFavoriteAttentionColorKey(key: String): Boolean =
    key.length in 1..MAX_FAVORITE_ATTENTION_COLOR_KEY_LENGTH &&
        key.startsWith(INTEGRATED_CONTACT_PREFIX) && key.length > INTEGRATED_CONTACT_PREFIX.length

private const val MAX_FAVORITE_ATTENTION_COLOR_KEY_LENGTH = 4_096
private const val ANDROID_CONTACT_PREFIX = "android-contact:"
private const val INTEGRATED_CONTACT_PREFIX = "integrated-contact:"
private val PORTABLE_FAVORITE_ATTENTION_COLOR_PREFIXES = listOf(
    ANDROID_CONTACT_PREFIX,
    INTEGRATED_CONTACT_PREFIX,
)
