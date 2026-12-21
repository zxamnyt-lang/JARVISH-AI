package com.example.data.model

enum class AssistantPersonality(
    val id: String,
    val displayName: String,
    val displayNameHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val defaultPitch: Float,
    val defaultRate: Float,
    val voiceProfileLabelEn: String,
    val voiceProfileLabelHi: String,
) {
    JARVIS(
        id = "jarvis",
        displayName = "JARVIS",
        displayNameHi = "जार्विस",
        subtitleEn = "CALM • ANALYTICAL • TACTICAL",
        subtitleHi = "शांत • बुद्धिमान • रणनीतिक",
        defaultPitch = 0.96f,
        defaultRate = 0.96f,
        voiceProfileLabelEn = "Charon • Deep calm male neural voice",
        voiceProfileLabelHi = "Charon • गहरी, शांत पुरुष न्यूरल आवाज़",
    ),
    MIKASA(
        id = "mikasa",
        displayName = "MIKASA",
        displayNameHi = "मिकासा",
        subtitleEn = "GENTLE • PROTECTIVE • LOYAL",
        subtitleHi = "सौम्य • सुरक्षात्मक • वफ़ादार",
        defaultPitch = 1.02f,
        defaultRate = 0.96f,
        voiceProfileLabelEn = "Leda • Youthful natural young female neural voice",
        voiceProfileLabelHi = "Leda • युवा, प्राकृतिक महिला न्यूरल आवाज़",
    );

    companion object {
        fun fromId(id: String?): AssistantPersonality =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: JARVIS
    }
}

enum class LanguageMode(
    val code: String,
    val label: String,
    val displayNameEn: String,
    val displayNameHi: String,
    val sttLocaleTag: String,
    val ttsLanguageTag: String,
) {
    ENGLISH(
        code = "en",
        label = "EN",
        displayNameEn = "English",
        displayNameHi = "अंग्रेज़ी (English)",
        sttLocaleTag = "en-US",
        ttsLanguageTag = "en-US",
    ),
    HINDI(
        code = "hi",
        label = "हिं",
        displayNameEn = "Hindi (हिन्दी)",
        displayNameHi = "हिन्दी",
        sttLocaleTag = "hi-IN",
        ttsLanguageTag = "hi-IN",
    ),
    AUTO(
        code = "auto",
        label = "AUTO",
        displayNameEn = "Auto (EN / HI)",
        displayNameHi = "ऑटो (EN / HI)",
        sttLocaleTag = "hi-IN",
        ttsLanguageTag = "en-IN",
    );

    companion object {
        fun fromCode(code: String?): LanguageMode =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class AssistantCoreState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

data class VoiceSettings(
    val personality: AssistantPersonality = AssistantPersonality.JARVIS,
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val autoSpeakResponses: Boolean = true,
    val backgroundVoiceEnabled: Boolean = false,
    val jarvisVoiceConfig: PersonaVoiceConfig = VoiceProfiles.defaultConfigFor(AssistantPersonality.JARVIS),
    val mikasaVoiceConfig: PersonaVoiceConfig = VoiceProfiles.defaultConfigFor(AssistantPersonality.MIKASA),
) {
    fun voiceConfigFor(persona: AssistantPersonality): PersonaVoiceConfig =
        if (persona == AssistantPersonality.MIKASA) mikasaVoiceConfig else jarvisVoiceConfig

    fun voiceOptionFor(persona: AssistantPersonality): VoiceStyleOption =
        VoiceProfiles.resolveFor(persona, voiceConfigFor(persona).selectedVoiceId)

    fun activeVoiceChipLabel(persona: AssistantPersonality, deviceVoices: List<DeviceVoiceInfo> = emptyList()): String {
        val cfg = voiceConfigFor(persona)
        if (cfg.voiceEngine == VoiceEngineMode.DEVICE && !cfg.deviceFallbackVoiceName.isNullOrBlank()) {
            val matched = deviceVoices.firstOrNull { it.name == cfg.deviceFallbackVoiceName }
            return matched?.displayName?.take(22) ?: "Device Voice"
        }
        return voiceOptionFor(persona).labelEn
    }

    fun rateFor(persona: AssistantPersonality): Float = voiceConfigFor(persona).rate
    fun pitchFor(persona: AssistantPersonality): Float = voiceConfigFor(persona).pitch

    val jarvisRate: Float get() = jarvisVoiceConfig.rate
    val jarvisPitch: Float get() = jarvisVoiceConfig.pitch
    val mikasaRate: Float get() = mikasaVoiceConfig.rate
    val mikasaPitch: Float get() = mikasaVoiceConfig.pitch

    val activeRate: Float get() = rateFor(personality)
    val activePitch: Float get() = pitchFor(personality)
}

fun containsDevanagari(text: String): Boolean =
    text.any { it in '\u0900'..'\u097F' }

fun detectLanguageTag(text: String, fallback: LanguageMode): String {
    if (containsDevanagari(text)) return "hi-IN"
    val lower = text.lowercase()
    val hinglishHints = listOf(
        "namaste", "kaise ho", "kya hai", "shukriya", "dhanyavad",
        "mera naam", "aaj", "mausam", "samay", "batao", "madad", "kaise", "hai",
        "tumhara naam", "kya haal", "theek ho", "yaad hai",
    )
    if (fallback == LanguageMode.HINDI) return "hi-IN"
    if (fallback == LanguageMode.AUTO && hinglishHints.count { it in lower } >= 2) {
        return "hi-IN"
    }
    return if (fallback == LanguageMode.ENGLISH) "en-US" else "en-IN"
}
