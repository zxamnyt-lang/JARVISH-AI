package com.example.data.local

import android.content.Context
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.data.model.PersonaVoiceConfig
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceProfiles
import com.example.data.model.VoiceSettings

class PreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun loadSettings(): VoiceSettings {
        val jarvisDefault = VoiceProfiles.defaultConfigFor(AssistantPersonality.JARVIS)
        val mikasaDefault = VoiceProfiles.defaultConfigFor(AssistantPersonality.MIKASA)

        val jarvisVoiceId = VoiceProfiles.resolveFor(
            AssistantPersonality.JARVIS,
            prefs.getString(KEY_JARVIS_VOICE_ID, jarvisDefault.selectedVoiceId),
        ).id
        val mikasaVoiceId = VoiceProfiles.resolveFor(
            AssistantPersonality.MIKASA,
            prefs.getString(KEY_MIKASA_VOICE_ID, mikasaDefault.selectedVoiceId),
        ).id

        val jarvisDeviceVoice = prefs.getString(KEY_JARVIS_DEVICE_VOICE, null)?.takeIf { it.isNotBlank() }
        val mikasaDeviceVoice = prefs.getString(KEY_MIKASA_DEVICE_VOICE, null)?.takeIf { it.isNotBlank() }

        val jarvisEngine = parseEngineMode(prefs.getString(KEY_JARVIS_ENGINE, null), jarvisDeviceVoice)
        val mikasaEngine = parseEngineMode(prefs.getString(KEY_MIKASA_ENGINE, null), mikasaDeviceVoice)

        return VoiceSettings(
            personality = AssistantPersonality.fromId(
                prefs.getString(KEY_PERSONALITY, AssistantPersonality.JARVIS.id)
            ),
            languageMode = LanguageMode.fromCode(
                prefs.getString(KEY_LANGUAGE, LanguageMode.AUTO.code)
            ),
            autoSpeakResponses = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            backgroundVoiceEnabled = prefs.getBoolean(KEY_BACKGROUND_VOICE, false),
            jarvisVoiceConfig = PersonaVoiceConfig(
                selectedVoiceId = jarvisVoiceId,
                deviceFallbackVoiceName = jarvisDeviceVoice,
                rate = prefs.getFloat(KEY_JARVIS_RATE, jarvisDefault.rate).coerceIn(0.6f, 1.6f),
                pitch = prefs.getFloat(KEY_JARVIS_PITCH, jarvisDefault.pitch).coerceIn(0.6f, 1.5f),
                voiceEngine = jarvisEngine,
            ),
            mikasaVoiceConfig = PersonaVoiceConfig(
                selectedVoiceId = mikasaVoiceId,
                deviceFallbackVoiceName = mikasaDeviceVoice,
                rate = prefs.getFloat(KEY_MIKASA_RATE, mikasaDefault.rate).coerceIn(0.6f, 1.6f),
                pitch = prefs.getFloat(KEY_MIKASA_PITCH, mikasaDefault.pitch).coerceIn(0.6f, 1.5f),
                voiceEngine = mikasaEngine,
            ),
        )
    }

    private fun parseEngineMode(raw: String?, deviceVoiceName: String?): VoiceEngineMode {
        val parsed = VoiceEngineMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: VoiceEngineMode.NEURAL
        return if (parsed == VoiceEngineMode.DEVICE && deviceVoiceName.isNullOrBlank()) {
            VoiceEngineMode.NEURAL
        } else {
            parsed
        }
    }

    fun saveSettings(settings: VoiceSettings) {
        prefs.edit()
            .putString(KEY_PERSONALITY, settings.personality.id)
            .putString(KEY_LANGUAGE, settings.languageMode.code)
            .putBoolean(KEY_AUTO_SPEAK, settings.autoSpeakResponses)
            .putBoolean(KEY_BACKGROUND_VOICE, settings.backgroundVoiceEnabled)
            .putString(KEY_JARVIS_VOICE_ID, settings.jarvisVoiceConfig.selectedVoiceId)
            .putString(KEY_JARVIS_DEVICE_VOICE, settings.jarvisVoiceConfig.deviceFallbackVoiceName.orEmpty())
            .putString(KEY_JARVIS_ENGINE, settings.jarvisVoiceConfig.voiceEngine.name)
            .putFloat(KEY_JARVIS_RATE, settings.jarvisVoiceConfig.rate)
            .putFloat(KEY_JARVIS_PITCH, settings.jarvisVoiceConfig.pitch)
            .putString(KEY_MIKASA_VOICE_ID, settings.mikasaVoiceConfig.selectedVoiceId)
            .putString(KEY_MIKASA_DEVICE_VOICE, settings.mikasaVoiceConfig.deviceFallbackVoiceName.orEmpty())
            .putString(KEY_MIKASA_ENGINE, settings.mikasaVoiceConfig.voiceEngine.name)
            .putFloat(KEY_MIKASA_RATE, settings.mikasaVoiceConfig.rate)
            .putFloat(KEY_MIKASA_PITCH, settings.mikasaVoiceConfig.pitch)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_preferences"
        private const val KEY_PERSONALITY = "personality_id"
        private const val KEY_LANGUAGE = "language_mode"
        private const val KEY_AUTO_SPEAK = "auto_speak_responses"
        private const val KEY_BACKGROUND_VOICE = "background_voice_enabled"
        private const val KEY_JARVIS_VOICE_ID = "jarvis_voice_id"
        private const val KEY_JARVIS_DEVICE_VOICE = "jarvis_device_voice_name"
        private const val KEY_JARVIS_ENGINE = "jarvis_voice_engine"
        private const val KEY_JARVIS_RATE = "jarvis_rate"
        private const val KEY_JARVIS_PITCH = "jarvis_pitch"
        private const val KEY_MIKASA_VOICE_ID = "mikasa_voice_id"
        private const val KEY_MIKASA_DEVICE_VOICE = "mikasa_device_voice_name"
        private const val KEY_MIKASA_ENGINE = "mikasa_voice_engine"
        private const val KEY_MIKASA_RATE = "mikasa_rate"
        private const val KEY_MIKASA_PITCH = "mikasa_pitch"
    }
}
