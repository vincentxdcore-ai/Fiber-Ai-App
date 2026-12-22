package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.DeviceSecretCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fiberDataStore by preferencesDataStore(name = "fiber_settings")

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

data class FiberSettings(
    val unlockedUid: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val userAge: Int? = null,
    val hasCompletedOnboarding: Boolean = false,
    val selectedModelId: String = "gemini-4-hydrogen",
    val autoSpeakReplies: Boolean = false,
    val continuousVoice: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val strictNoEmoji: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val openAiApiKey: String = "",
    val customApiEndpoint: String = "",
    val customModelName: String = ""
)

class FiberPreferencesRepository(private val context: Context) {
    private object Keys {
        val UNLOCKED_UID = stringPreferencesKey("unlocked_uid")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_AGE = intPreferencesKey("user_age")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val MODEL_ID = stringPreferencesKey("selected_model_id")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val STRICT_NO_EMOJI = booleanPreferencesKey("strict_no_emoji")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OPENAI_API_KEY_ENC = stringPreferencesKey("openai_api_key_enc")
        val CUSTOM_API_ENDPOINT = stringPreferencesKey("custom_api_endpoint")
        val CUSTOM_MODEL_NAME = stringPreferencesKey("custom_model_name")
    }

    val settings: Flow<FiberSettings> = context.fiberDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        val themeMode = runCatching { ThemeMode.valueOf(rawTheme) }.getOrDefault(ThemeMode.LIGHT)
        val decodedApiKey = prefs[Keys.OPENAI_API_KEY_ENC]
            ?.let(DeviceSecretCipher::decrypt)
            .orEmpty()
        FiberSettings(
            unlockedUid = prefs[Keys.UNLOCKED_UID] ?: "",
            userName = prefs[Keys.USER_NAME] ?: "",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userAge = prefs[Keys.USER_AGE],
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            selectedModelId = prefs[Keys.MODEL_ID] ?: "gemini-4-hydrogen",
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            continuousVoice = prefs[Keys.CONTINUOUS_VOICE] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.0f,
            strictNoEmoji = prefs[Keys.STRICT_NO_EMOJI] ?: true,
            themeMode = themeMode,
            openAiApiKey = decodedApiKey,
            customApiEndpoint = prefs[Keys.CUSTOM_API_ENDPOINT] ?: "",
            customModelName = prefs[Keys.CUSTOM_MODEL_NAME] ?: ""
        )
    }

    suspend fun completeAuthenticatedSession(uid: String, email: String, name: String, age: Int) {
        context.fiberDataStore.edit { prefs ->
            prefs[Keys.UNLOCKED_UID] = uid.trim()
            prefs[Keys.USER_EMAIL] = email.trim().take(120)
            prefs[Keys.USER_NAME] = name.trim().take(40)
            prefs[Keys.USER_AGE] = age.coerceIn(1, 120)
            prefs[Keys.ONBOARDING_DONE] = true
        }
    }

    suspend fun resetProfile() {
        context.fiberDataStore.edit { prefs ->
            prefs.remove(Keys.UNLOCKED_UID)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_AGE)
            prefs.remove(Keys.OPENAI_API_KEY_ENC)
            prefs.remove(Keys.CUSTOM_API_ENDPOINT)
            prefs.remove(Keys.CUSTOM_MODEL_NAME)
            prefs[Keys.ONBOARDING_DONE] = false
        }
    }

    suspend fun updateUserName(name: String) {
        context.fiberDataStore.edit { it[Keys.USER_NAME] = name.trim().take(28) }
    }

    suspend fun updateUserAge(age: Int) {
        context.fiberDataStore.edit { it[Keys.USER_AGE] = age.coerceIn(1, 120) }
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

    suspend fun updateOpenAiApiKey(apiKey: String) {
        updateCustomApiConfig(apiKey = apiKey, customEndpoint = "", customModelName = "")
    }

    suspend fun updateCustomApiConfig(
        apiKey: String,
        customEndpoint: String,
        customModelName: String
    ) {
        val clean = apiKey.trim()
        val cleanEndpoint = customEndpoint.trim().trimEnd('/')
        val cleanModel = customModelName.trim()
        context.fiberDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.OPENAI_API_KEY_ENC)
                prefs.remove(Keys.CUSTOM_API_ENDPOINT)
                prefs.remove(Keys.CUSTOM_MODEL_NAME)
            } else {
                val encrypted = DeviceSecretCipher.encrypt(clean)
                if (encrypted.isNotEmpty()) {
                    prefs[Keys.OPENAI_API_KEY_ENC] = encrypted
                }
                if (cleanEndpoint.isEmpty()) {
                    prefs.remove(Keys.CUSTOM_API_ENDPOINT)
                } else {
                    prefs[Keys.CUSTOM_API_ENDPOINT] = cleanEndpoint
                }
                if (cleanModel.isEmpty()) {
                    prefs.remove(Keys.CUSTOM_MODEL_NAME)
                } else {
                    prefs[Keys.CUSTOM_MODEL_NAME] = cleanModel
                }
            }
        }
    }
}
