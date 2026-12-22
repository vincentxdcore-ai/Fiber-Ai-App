package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fiberDataStore by preferencesDataStore(name = "fiber_settings")

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

data class FiberSettings(
    val userName: String = "Vincent",
    val selectedModelId: String = "gemini-4-hydrogen",
    val autoSpeakReplies: Boolean = false,
    val continuousVoice: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val strictNoEmoji: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT
)

class FiberPreferencesRepository(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val MODEL_ID = stringPreferencesKey("selected_model_id")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val STRICT_NO_EMOJI = booleanPreferencesKey("strict_no_emoji")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settings: Flow<FiberSettings> = context.fiberDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        val themeMode = runCatching { ThemeMode.valueOf(rawTheme) }.getOrDefault(ThemeMode.LIGHT)
        FiberSettings(
            userName = prefs[Keys.USER_NAME] ?: "Vincent",
            selectedModelId = prefs[Keys.MODEL_ID] ?: "gemini-4-hydrogen",
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            continuousVoice = prefs[Keys.CONTINUOUS_VOICE] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.0f,
            strictNoEmoji = prefs[Keys.STRICT_NO_EMOJI] ?: true,
            themeMode = themeMode
        )
    }

    suspend fun updateUserName(name: String) {
        context.fiberDataStore.edit { it[Keys.USER_NAME] = name.trim().take(28) }
    }

    suspend fun updateSelectedModel(modelId: String) {
        context.fiberDataStore.edit { it[Keys.MODEL_ID] = modelId }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.fiberDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateContinuousVoice(enabled: Boolean) {
        context.fiberDataStore.edit { it[Keys.CONTINUOUS_VOICE] = enabled }
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.fiberDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun updateSpeechPitch(pitch: Float) {
        context.fiberDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.3f) }
    }

    suspend fun updateStrictNoEmoji(enabled: Boolean) {
        context.fiberDataStore.edit { it[Keys.STRICT_NO_EMOJI] = enabled }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.fiberDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
