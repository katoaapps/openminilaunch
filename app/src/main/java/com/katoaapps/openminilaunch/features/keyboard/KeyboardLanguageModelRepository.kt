package com.katoaapps.openminilaunch.features.keyboard

import android.content.Context
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.LauncherKeyboardLayout

internal object KeyboardLanguageModelRepository {
    @Volatile
    private var cachedModels: Map<String, KeyboardNextCharacterModel>? = null

    fun model(
        context: Context,
        layout: LauncherKeyboardLayout,
        languageTag: String,
    ): KeyboardNextCharacterModel? {
        val key = keyboardLanguageModelKey(layout, languageTag) ?: return null
        return allModels(context)[key]
    }

    private fun allModels(context: Context): Map<String, KeyboardNextCharacterModel> {
        cachedModels?.let { return it }
        return synchronized(this) {
            cachedModels ?: context.resources
                .openRawResource(R.raw.launcher_keyboard_language_models)
                .bufferedReader()
                .use { reader -> parseKeyboardNextCharacterModels(reader.lineSequence()) }
                .also { cachedModels = it }
        }
    }
}
