package com.katoaapps.openminilaunch.features.keyboard

import androidx.compose.ui.text.input.TextFieldValue
import com.katoaapps.openminilaunch.model.LauncherKeyboardLayout
import java.util.Locale
import kotlin.math.ln

internal const val KEYBOARD_WORD_START = -1

/**
 * Compact next-character model used only to settle taps near a shared key boundary.
 *
 * This is intentionally not an autocorrector: it never rewrites entered text and it has no word
 * history. Counts are generated from OpenMink's own translated UI copy and remain read-only.
 */
internal class KeyboardNextCharacterModel(
    private val transitionCounts: Map<Int, Map<Int, Int>>,
) {
    private val alphabet: Set<Int> = transitionCounts.values.flatMapTo(mutableSetOf()) { it.keys }
    private val rowTotals: Map<Int, Int> = transitionCounts.mapValues { (_, row) -> row.values.sum() }

    fun supports(codePoint: Int): Boolean = codePoint in alphabet

    fun logLikelihood(previousCodePoint: Int, candidateCodePoint: Int): Double? {
        val row = transitionCounts[previousCodePoint] ?: return null
        val total = rowTotals.getValue(previousCodePoint)
        if (total < MIN_TRANSITION_EVIDENCE || candidateCodePoint !in alphabet) return null

        // Add-half smoothing prevents an unseen candidate from becoming impossible while retaining
        // the relative signal from well represented transitions.
        val count = row[candidateCodePoint] ?: 0
        return ln((count + SMOOTHING) / (total + SMOOTHING * alphabet.size))
    }

    companion object {
        private const val MIN_TRANSITION_EVIDENCE = 8
        private const val SMOOTHING = 0.5
    }
}

internal fun parseKeyboardNextCharacterModels(
    lines: Sequence<String>,
): Map<String, KeyboardNextCharacterModel> {
    val counts = linkedMapOf<String, MutableMap<Int, MutableMap<Int, Int>>>()
    lines.forEachIndexed { index, sourceLine ->
        val line = sourceLine.substringBefore('#').trim()
        if (line.isEmpty()) return@forEachIndexed
        val parts = line.split('\t')
        require(parts.size == 4) { "Malformed keyboard model row ${index + 1}" }
        val language = parts[0]
        val previous = parts[1].toModelCodePoint()
        val next = parts[2].toModelCodePoint()
        val count = parts[3].toInt()
        require(count > 0) { "Keyboard model counts must be positive" }
        val row = counts
            .getOrPut(language, ::linkedMapOf)
            .getOrPut(previous, ::linkedMapOf)
        row[next] = (row[next] ?: 0) + count
    }
    return counts.mapValues { (_, rows) ->
        KeyboardNextCharacterModel(rows.mapValues { (_, row) -> row.toMap() })
    }
}

private fun String.toModelCodePoint(): Int =
    if (this == "START") KEYBOARD_WORD_START else toInt(radix = 16)

internal fun keyboardLanguageModelKey(
    layout: LauncherKeyboardLayout,
    languageTag: String,
): String? {
    val language = Locale.forLanguageTag(languageTag).language
    return when (layout) {
        LauncherKeyboardLayout.QWERTY,
        LauncherKeyboardLayout.AZERTY,
        LauncherKeyboardLayout.QWERTZ,
        LauncherKeyboardLayout.DVORAK,
        -> when (language) {
            "en" -> if (languageTag.equals("en-GB", ignoreCase = true)) "en-GB" else "en"
            "es", "fr", "id", "pt" -> language
            else -> null
        }

        LauncherKeyboardLayout.HANGUL -> "ko"
        LauncherKeyboardLayout.ABUGIDA -> "hi"
        // Chinese UI copy does not describe Pinyin or Cangjie keystroke sequences. Guessing would
        // make the feature actively harmful, so those layouts retain ordinary geometric targets.
        LauncherKeyboardLayout.PINYIN,
        LauncherKeyboardLayout.CANGJIE,
        -> null
    }
}

internal fun keyboardPreviousCodePoint(
    value: TextFieldValue,
    model: KeyboardNextCharacterModel,
): Int? {
    val cursor = value.selection.min.coerceIn(0, value.text.length)
    if (cursor == 0) return KEYBOARD_WORD_START
    val previous = value.text.codePointBefore(cursor)
    if (!Character.isLetter(previous)) return KEYBOARD_WORD_START
    val normalized = String(Character.toChars(previous)).lowercase(Locale.ROOT).codePointAt(0)
    return normalized.takeIf(model::supports)
}

internal fun keyboardKeyCodePoint(key: LauncherKeyboardKey): Int? {
    if (key.output.codePointCount(0, key.output.length) != 1) return null
    return key.output.lowercase(Locale.ROOT).codePointAt(0)
}

/**
 * Resolves a tap without changing the visible layout or Compose semantics bounds.
 *
 * Only the horizontal edge band can be reassigned, and only to the adjacent letter in the same
 * rendered row. This preserves a large anchor inside every key and prevents language evidence from
 * crossing rows or reaching utility keys.
 */
internal object ContextAwareKeyHitResolver {
    const val EDGE_BAND_FRACTION = 0.12f
    private const val SPATIAL_SIGMA = 0.40
    private const val LANGUAGE_WEIGHT = 0.55
    private const val MIN_LANGUAGE_ADVANTAGE = 0.35

    fun resolve(
        row: List<LauncherKeyboardKey>,
        primaryIndex: Int,
        touchFraction: Float,
        logLikelihood: (LauncherKeyboardKey) -> Double?,
    ): LauncherKeyboardKey {
        val primary = row.getOrNull(primaryIndex) ?: return row.first()
        if (!primary.isSingleLetter()) return primary

        val x = touchFraction.coerceIn(0f, 1f)
        val neighborIndex = when {
            x <= EDGE_BAND_FRACTION -> primaryIndex - 1
            x >= 1f - EDGE_BAND_FRACTION -> primaryIndex + 1
            else -> return primary
        }
        val neighbor = row.getOrNull(neighborIndex)?.takeIf(LauncherKeyboardKey::isSingleLetter)
            ?: return primary
        val primaryLanguage = logLikelihood(primary) ?: return primary
        val neighborLanguage = logLikelihood(neighbor) ?: return primary
        if (neighborLanguage - primaryLanguage < MIN_LANGUAGE_ADVANTAGE) return primary

        // Candidate centres are expressed in primary-key widths: the primary centre is .5, while
        // its immediate left/right neighbor is -.5/1.5. The hard edge band above keeps this model
        // from ever considering a key that the finger was not already touching at the boundary.
        val neighborCenter = if (neighborIndex < primaryIndex) -0.5 else 1.5
        val primarySpatial = spatialLogLikelihood(x.toDouble(), center = 0.5)
        val neighborSpatial = spatialLogLikelihood(x.toDouble(), center = neighborCenter)
        val primaryScore = primarySpatial + LANGUAGE_WEIGHT * primaryLanguage
        val neighborScore = neighborSpatial + LANGUAGE_WEIGHT * neighborLanguage
        return if (neighborScore > primaryScore) neighbor else primary
    }

    private fun spatialLogLikelihood(position: Double, center: Double): Double {
        val distance = (position - center) / SPATIAL_SIGMA
        return -0.5 * distance * distance
    }
}

private fun LauncherKeyboardKey.isSingleLetter(): Boolean {
    if (output.codePointCount(0, output.length) != 1) return false
    return Character.isLetter(output.codePointAt(0))
}
