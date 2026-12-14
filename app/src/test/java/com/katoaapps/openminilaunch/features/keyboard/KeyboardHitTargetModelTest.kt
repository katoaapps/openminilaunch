package com.katoaapps.openminilaunch.features.keyboard

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.katoaapps.openminilaunch.model.LauncherKeyboardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardHitTargetModelTest {
    private val row = listOf(
        LauncherKeyboardKey("a"),
        LauncherKeyboardKey("s"),
        LauncherKeyboardKey("d"),
    )

    @Test
    fun `strong language evidence can settle a tap inside the bounded edge band`() {
        val resolved = ContextAwareKeyHitResolver.resolve(
            row = row,
            primaryIndex = 1,
            touchFraction = 0.05f,
        ) { key -> if (key.output == "a") 0.0 else -3.0 }

        assertEquals("a", resolved.output)
    }

    @Test
    fun `a tap beyond the edge band always keeps its visible key`() {
        val resolved = ContextAwareKeyHitResolver.resolve(
            row = row,
            primaryIndex = 1,
            touchFraction = ContextAwareKeyHitResolver.EDGE_BAND_FRACTION + 0.01f,
        ) { key -> if (key.output == "a") 0.0 else -10.0 }

        assertEquals("s", resolved.output)
    }

    @Test
    fun `weak language evidence cannot overrule the touch geometry`() {
        val resolved = ContextAwareKeyHitResolver.resolve(
            row = row,
            primaryIndex = 1,
            touchFraction = 0.05f,
        ) { key -> if (key.output == "a") -1.0 else -1.2 }

        assertEquals("s", resolved.output)
    }

    @Test
    fun `utility and symbol keys never participate`() {
        val symbols = listOf(LauncherKeyboardKey("!"), LauncherKeyboardKey("@"))
        val resolved = ContextAwareKeyHitResolver.resolve(
            row = symbols,
            primaryIndex = 1,
            touchFraction = 0f,
        ) { 0.0 }

        assertEquals("@", resolved.output)
    }

    @Test
    fun `missing model evidence falls back to ordinary geometry`() {
        val resolved = ContextAwareKeyHitResolver.resolve(
            row = row,
            primaryIndex = 1,
            touchFraction = 0f,
        ) { null }

        assertEquals("s", resolved.output)
    }

    @Test
    fun `transition model smooths unseen letters without making them impossible`() {
        val model = KeyboardNextCharacterModel(
            mapOf(
                'q'.code to mapOf('u'.code to 40, 'a'.code to 1),
                KEYBOARD_WORD_START to mapOf('a'.code to 10, 'q'.code to 2),
            ),
        )

        val u = checkNotNull(model.logLikelihood('q'.code, 'u'.code))
        val a = checkNotNull(model.logLikelihood('q'.code, 'a'.code))
        assertTrue(u > a)
        assertTrue(checkNotNull(model.logLikelihood('q'.code, 'q'.code)).isFinite())
    }

    @Test
    fun `parser combines rows and accepts the word-start marker`() {
        val models = parseKeyboardNextCharacterModels(
            sequenceOf(
                "en\tSTART\t0061\t12",
                "en\t0061\t0062\t9",
                "en\t0061\t0062\t3",
            ),
        )
        val model = checkNotNull(models["en"])

        assertNotNull(model.logLikelihood(KEYBOARD_WORD_START, 'a'.code))
        assertNotNull(model.logLikelihood('a'.code, 'b'.code))
    }

    @Test
    fun `model selection is explicit for layouts without trustworthy data`() {
        assertEquals("fr", keyboardLanguageModelKey(LauncherKeyboardLayout.AZERTY, "fr-FR"))
        assertEquals("ko", keyboardLanguageModelKey(LauncherKeyboardLayout.HANGUL, "en-US"))
        assertEquals("hi", keyboardLanguageModelKey(LauncherKeyboardLayout.ABUGIDA, "en-US"))
        assertNull(keyboardLanguageModelKey(LauncherKeyboardLayout.PINYIN, "zh-Hans"))
        assertNull(keyboardLanguageModelKey(LauncherKeyboardLayout.CANGJIE, "yue-Hant-HK"))
    }

    @Test
    fun `cursor context selects word start letter or safe fallback`() {
        val model = KeyboardNextCharacterModel(
            mapOf(
                KEYBOARD_WORD_START to mapOf('h'.code to 10),
                'h'.code to mapOf('i'.code to 10),
            ),
        )

        assertEquals(
            KEYBOARD_WORD_START,
            keyboardPreviousCodePoint(TextFieldValue("", TextRange(0)), model),
        )
        assertEquals(
            KEYBOARD_WORD_START,
            keyboardPreviousCodePoint(TextFieldValue("hi ", TextRange(3)), model),
        )
        assertEquals(
            'h'.code,
            keyboardPreviousCodePoint(TextFieldValue("h", TextRange(1)), model),
        )
        assertNull(keyboardPreviousCodePoint(TextFieldValue("z", TextRange(1)), model))
    }
}
