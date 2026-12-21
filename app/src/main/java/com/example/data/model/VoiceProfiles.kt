package com.example.data.model

enum class VoiceGender(val labelEn: String, val labelHi: String) {
    MALE("Male", "पुरुष"),
    FEMALE("Female", "महिला"),
}

/**
 * Selects which real TTS engine actively speaks BOTH previews and AI replies.
 * - NEURAL: Uses Gemini 3.8 Flash TTS / Live API with verified provider voice IDs.
 * - DEVICE: Uses an explicit real on-device Android TextToSpeech voice ID.
 */
enum class VoiceEngineMode {
    NEURAL,
    DEVICE,
}

/**
 * Verified Gemini neural voice style backed by a real voice ID supported by
 * Firebase AI Logic (Gemini 3.8 Flash TTS & Gemini 3.8 Live).
 * Never contains fake or unsupported voice names.
 */
data class VoiceStyleOption(
    val id: String,
    val providerVoiceName: String,
    val providerTag: String,
    val labelEn: String,
    val labelHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val gender: VoiceGender,
    val defaultRate: Float,
    val defaultPitch: Float,
    val directionEn: String,
    val styleMetadataEn: String,
    val isPrimaryPreset: Boolean = false,
)

/**
 * Real on-device Android TextToSpeech voice reported by TextToSpeech.voices.
 */
data class DeviceVoiceInfo(
    val name: String,
    val displayName: String,
    val localeTag: String,
    val isNetwork: Boolean,
    val gender: VoiceGender?,
)

/**
 * Independently persisted voice settings for one AI personality.
 */
data class PersonaVoiceConfig(
    val selectedVoiceId: String,
    val deviceFallbackVoiceName: String? = null,
    val rate: Float,
    val pitch: Float,
    val voiceEngine: VoiceEngineMode = VoiceEngineMode.NEURAL,
)

/**
 * Complete catalog of all 30 official verified Gemini prebuilt voices from
 * Firebase AI Logic documentation (`kb://firebase/docs/ai-logic/generate-speech`).
 */
object VoiceProfiles {
    const val DEFAULT_JARVIS_VOICE_ID = "jarvis_cinematic"
    const val DEFAULT_MIKASA_VOICE_ID = "mikasa_young_girl"

    // ── JARVIS Featured Styles (4 very distinct verified male voices) ──
    val jarvisFeaturedStyles: List<VoiceStyleOption> = listOf(
        VoiceStyleOption(
            id = "jarvis_deep",
            providerVoiceName = "Algenib",
            providerTag = "Algenib • Gravelly Deep Male",
            labelEn = "Deep Male",
            labelHi = "गहरी पुरुष आवाज़",
            subtitleEn = "Rich, deep, gravelly bass authority",
            subtitleHi = "गहरी, भारी और प्रभावशाली पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.93f,
            defaultPitch = 0.92f,
            directionEn = "deep, resonant, rich adult male voice with grounded authority, natural pauses, and steady warmth",
            styleMetadataEn = "deeply resonant, commanding, gravelly, calm, measured cadence with natural pauses",
            isPrimaryPreset = true,
        ),
        VoiceStyleOption(
            id = "jarvis_professional",
            providerVoiceName = "Orus",
            providerTag = "Orus • Firm Male",
            labelEn = "Professional Male",
            labelHi = "प्रोफेशनल पुरुष",
            subtitleEn = "Crisp, firm, executive precision",
            subtitleHi = "स्पष्ट, सटीक और आत्मविश्वास भरी आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 1.00f,
            defaultPitch = 0.98f,
            directionEn = "crisp, firm, highly articulate professional male voice with calm precision and clear executive pacing",
            styleMetadataEn = "crisp, firm, articulate, confident, executive clarity, brisk balanced pacing",
            isPrimaryPreset = true,
        ),
        VoiceStyleOption(
            id = "jarvis_calm",
            providerVoiceName = "Algieba",
            providerTag = "Algieba • Smooth Male",
            labelEn = "Calm Male",
            labelHi = "शांत पुरुष",
            subtitleEn = "Silky, smooth, serene composure",
            subtitleHi = "सौम्य, शांत और भरोसेमंद आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.92f,
            defaultPitch = 0.95f,
            directionEn = "smooth, calm, serene, reassuring adult male voice with relaxed human breathing and gentle cadence",
            styleMetadataEn = "silky smooth, unhurried, serene, warm, relaxed and reassuring",
            isPrimaryPreset = true,
        ),
        VoiceStyleOption(
            id = DEFAULT_JARVIS_VOICE_ID,
            providerVoiceName = "Charon",
            providerTag = "Charon • Informative Male",
            labelEn = "Cinematic AI",
            labelHi = "सिनेमैटिक AI",
            subtitleEn = "Poised, deep, intelligent butler AI",
            subtitleHi = "बुद्धिमान, शांत और सिनेमैटिक AI शैली",
            gender = VoiceGender.MALE,
            defaultRate = 0.96f,
            defaultPitch = 0.96f,
            directionEn = "deep, calm, intelligent, poised, warm-professional adult male voice inspired by a refined cinematic AI butler",
            styleMetadataEn = "composed, informative, intelligent, poised, subtle warmth, refined cinematic delivery",
            isPrimaryPreset = true,
        ),
    )

    // ── MIKASA Featured Styles (4 very distinct verified youthful female voices) ──
    val mikasaFeaturedStyles: List<VoiceStyleOption> = listOf(
        VoiceStyleOption(
            id = DEFAULT_MIKASA_VOICE_ID,
            providerVoiceName = "Leda",
            providerTag = "Leda • Youthful Female",
            labelEn = "Young Girl",
            labelHi = "यंग गर्ल",
            subtitleEn = "Youthful, natural young adult anime feel",
            subtitleHi = "ताज़ा, प्यारी और युवा एनीमे-शैली आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.96f,
            defaultPitch = 1.02f,
            directionEn = "youthful, natural young adult female anime-inspired voice with sincere warmth, gentle phrasing, and quiet confidence",
            styleMetadataEn = "youthful, earnest, gentle, warm, sincere, quietly protective with natural breathing",
            isPrimaryPreset = true,
        ),
        VoiceStyleOption(
            id = "mikasa_anime_girl",
            providerVoiceName = "Zephyr",
            providerTag = "Zephyr • Bright Female",
            labelEn = "Cute Anime Girl",
            labelHi = "क्यूट एनीमे गर्ल",
            subtitleEn = "Bright, sweet, expressive anime energy",
            subtitleHi = "मधुर, जीवंत और एनीमे-प्रेरित आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 1.00f,
            defaultPitch = 1.05f,
            directionEn = "cute, bright, expressive anime-inspired young female voice that stays gentle, sincere, and naturally human — never harsh or shrill",
            styleMetadataEn = "bright, sweet, expressive, lively, affectionate and playful while staying natural",
            isPrimaryPreset = true,
        ),
        VoiceStyleOption(
            id = "mikasa_soft_girl",
            providerVoiceName = "Achernar",
            providerTag = "Achernar • Soft Female",
            labelEn = "Soft Girl",
            labelHi = "सॉफ्ट गर्ल",
            subtitleEn = "Delicate, hushed, tender & soothing",
            subtitleHi = "बेहद कोमल, धीमी और सुकून देने वाली आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.91f,
            defaultPitch = 1.00f,
            directionEn = "soft, delicate, tender, soothing young female voice with gentle breathing and warm emotional pauses",
            styleMetadataEn = "soft, delicate, tender, hushed, gentle pauses and comforting warmth",
            isPrimaryPreset = true,
        ),
        VoiceStyleOption(
            id = "mikasa_natural_female",
            providerVoiceName = "Aoede",
            providerTag = "Aoede • Breezy Female",
            labelEn = "Natural Young Female",
            labelHi = "नेचुरल यंग फीमेल",
            subtitleEn = "Breezy, caring, protective & loyal",
            subtitleHi = "स्वाभाविक, स्नेही और सुरक्षात्मक आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.95f,
            defaultPitch = 1.00f,
            directionEn = "natural, soft, sweet, gentle, caring, quietly confident, and protective young female voice with sincere human warmth",
            styleMetadataEn = "breezy, relaxed, caring, calm, quietly confident and emotionally grounded",
            isPrimaryPreset = true,
        ),
    )

    // ── Remaining 22 Official Verified Gemini Prebuilt Voices ──
    val extraNeuralVoices: List<VoiceStyleOption> = listOf(
        // Male (12 total extra -> 16 total male voices)
        VoiceStyleOption(
            id = "neural_achird",
            providerVoiceName = "Achird",
            providerTag = "Achird • Friendly Male",
            labelEn = "Friendly Male",
            labelHi = "मित्रवत पुरुष",
            subtitleEn = "Warm, approachable conversational male",
            subtitleHi = "सहज और गर्मजोशी भरी पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.98f,
            defaultPitch = 1.00f,
            directionEn = "friendly, warm, approachable adult male voice with natural conversational pacing",
            styleMetadataEn = "friendly, warm, approachable, easy conversational flow",
        ),
        VoiceStyleOption(
            id = "neural_alnilam",
            providerVoiceName = "Alnilam",
            providerTag = "Alnilam • Firm Male",
            labelEn = "Command Male",
            labelHi = "दमदार पुरुष",
            subtitleEn = "Steady, decisive, strong male tone",
            subtitleHi = "दृढ़, स्थिर और प्रभावशाली आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.96f,
            defaultPitch = 0.94f,
            directionEn = "firm, steady, confident adult male voice with disciplined clarity",
            styleMetadataEn = "firm, decisive, disciplined, strong steady projection",
        ),
        VoiceStyleOption(
            id = "neural_enceladus",
            providerVoiceName = "Enceladus",
            providerTag = "Enceladus • Breathy Male",
            labelEn = "Soft Male",
            labelHi = "धीमी पुरुष आवाज़",
            subtitleEn = "Quiet, gentle breathy male tone",
            subtitleHi = "धीमी, शांत और सौम्य पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.92f,
            defaultPitch = 0.96f,
            directionEn = "soft, quiet, gentle adult male voice with subtle breath warmth and calm pauses",
            styleMetadataEn = "quiet, breathy, intimate, gentle calm pauses",
        ),
        VoiceStyleOption(
            id = "neural_fenrir",
            providerVoiceName = "Fenrir",
            providerTag = "Fenrir • Excitable Male",
            labelEn = "Energetic Male",
            labelHi = "ऊर्जावान पुरुष",
            subtitleEn = "Bold, dynamic, energetic male voice",
            subtitleHi = "उत्साही, जोशीली और दमदार आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 1.02f,
            defaultPitch = 1.00f,
            directionEn = "energetic, dynamic, expressive adult male voice with bold enthusiasm",
            styleMetadataEn = "energetic, expressive, dynamic, enthusiastic pacing",
        ),
        VoiceStyleOption(
            id = "neural_iapetus",
            providerVoiceName = "Iapetus",
            providerTag = "Iapetus • Clear Male",
            labelEn = "Clear Male",
            labelHi = "स्पष्ट पुरुष",
            subtitleEn = "Clean, crisp studio narration male",
            subtitleHi = "साफ़ और स्टूडियो-स्तरीय पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.98f,
            defaultPitch = 0.99f,
            directionEn = "clear, balanced, natural studio male voice with easy-to-follow articulation",
            styleMetadataEn = "clear, crisp, neutral-warm studio articulation",
        ),
        VoiceStyleOption(
            id = "neural_puck",
            providerVoiceName = "Puck",
            providerTag = "Puck • Upbeat Male",
            labelEn = "Upbeat Male",
            labelHi = "प्रसन्न पुरुष",
            subtitleEn = "Light, cheerful, witty male delivery",
            subtitleHi = "हल्की, खुशमिज़ाज और चुटीली आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 1.02f,
            defaultPitch = 1.02f,
            directionEn = "upbeat, cheerful, witty adult male voice with crisp lively energy",
            styleMetadataEn = "upbeat, witty, cheerful, lively conversational charm",
        ),
        VoiceStyleOption(
            id = "neural_rasalgethi",
            providerVoiceName = "Rasalgethi",
            providerTag = "Rasalgethi • Informative Male",
            labelEn = "Scholar Male",
            labelHi = "विद्वान पुरुष",
            subtitleEn = "Thoughtful, educational narrator tone",
            subtitleHi = "शैक्षणिक और स्पष्ट व्याख्या करने वाली आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.96f,
            defaultPitch = 0.98f,
            directionEn = "thoughtful, informative, articulate male voice ideal for explaining complex topics",
            styleMetadataEn = "thoughtful, clear, informative, patient explanatory rhythm",
        ),
        VoiceStyleOption(
            id = "neural_sadachbia",
            providerVoiceName = "Sadachbia",
            providerTag = "Sadachbia • Lively Male",
            labelEn = "Lively Male",
            labelHi = "जीवंत पुरुष",
            subtitleEn = "Spirited, engaging, expressive male",
            subtitleHi = "जीवंत और रोचक पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 1.01f,
            defaultPitch = 1.00f,
            directionEn = "lively, spirited, engaging adult male voice with natural expressive warmth",
            styleMetadataEn = "lively, engaging, expressive, spirited cadence",
        ),
        VoiceStyleOption(
            id = "neural_sadaltager",
            providerVoiceName = "Sadaltager",
            providerTag = "Sadaltager • Knowledgeable Male",
            labelEn = "Mentor Male",
            labelHi = "मार्गदर्शक पुरुष",
            subtitleEn = "Wise, measured, knowledgeable tone",
            subtitleHi = "बुद्धिमान और भरोसेमंद मार्गदर्शक आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.94f,
            defaultPitch = 0.96f,
            directionEn = "knowledgeable, measured, trustworthy adult male mentor voice",
            styleMetadataEn = "wise, measured, knowledgeable, calm authority",
        ),
        VoiceStyleOption(
            id = "neural_schedar",
            providerVoiceName = "Schedar",
            providerTag = "Schedar • Even Male",
            labelEn = "Balanced Male",
            labelHi = "संतुलित पुरुष",
            subtitleEn = "Even, composed, analytical delivery",
            subtitleHi = "संतुलित और विश्लेषणात्मक आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.96f,
            defaultPitch = 0.97f,
            directionEn = "even, composed, neutral-warm analytical male voice",
            styleMetadataEn = "even, composed, steady, balanced analytical tone",
        ),
        VoiceStyleOption(
            id = "neural_umbriel",
            providerVoiceName = "Umbriel",
            providerTag = "Umbriel • Easy-going Male",
            labelEn = "Relaxed Male",
            labelHi = "सहज पुरुष",
            subtitleEn = "Laid-back, natural, easy-going male",
            subtitleHi = "आरामदायक और सहज पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.95f,
            defaultPitch = 0.98f,
            directionEn = "relaxed, easy-going, unhurried adult male voice",
            styleMetadataEn = "relaxed, easy-going, casual natural flow",
        ),
        VoiceStyleOption(
            id = "neural_zubenelgenubi",
            providerVoiceName = "Zubenelgenubi",
            providerTag = "Zubenelgenubi • Casual Male",
            labelEn = "Casual Male",
            labelHi = "कैज़ुअल पुरुष",
            subtitleEn = "Natural, everyday friend-like male",
            subtitleHi = "दोस्ताना और रोज़मर्रा की पुरुष आवाज़",
            gender = VoiceGender.MALE,
            defaultRate = 0.98f,
            defaultPitch = 0.99f,
            directionEn = "casual, natural, everyday conversational male voice",
            styleMetadataEn = "casual, unscripted, relaxed everyday friendliness",
        ),
        // Female (10 total extra -> 14 total female voices)
        VoiceStyleOption(
            id = "neural_autonoe",
            providerVoiceName = "Autonoe",
            providerTag = "Autonoe • Bright Female",
            labelEn = "Lively Female",
            labelHi = "जीवंत महिला",
            subtitleEn = "Cheerful, light, energetic female tone",
            subtitleHi = "प्रसन्न, हल्की और ऊर्जावान महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 1.00f,
            defaultPitch = 1.03f,
            directionEn = "bright, cheerful, lively young female voice with warm natural energy",
            styleMetadataEn = "bright, cheerful, lively, radiant warmth",
        ),
        VoiceStyleOption(
            id = "neural_callirrhoe",
            providerVoiceName = "Callirrhoe",
            providerTag = "Callirrhoe • Easy-going Female",
            labelEn = "Easy-going Female",
            labelHi = "सहज महिला",
            subtitleEn = "Natural, relaxed, friendly female",
            subtitleHi = "सरल, सहज और दोस्ताना महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.96f,
            defaultPitch = 1.00f,
            directionEn = "easy-going, relaxed, approachable female voice with soft warmth",
            styleMetadataEn = "easy-going, relaxed, warm conversational softness",
        ),
        VoiceStyleOption(
            id = "neural_despina",
            providerVoiceName = "Despina",
            providerTag = "Despina • Smooth Female",
            labelEn = "Smooth Female",
            labelHi = "मधुर महिला",
            subtitleEn = "Silky, fluid, calm female voice",
            subtitleHi = "मधुर, शांत और प्रवाहपूर्ण महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.95f,
            defaultPitch = 1.00f,
            directionEn = "smooth, flowing, calm adult female voice with natural elegance",
            styleMetadataEn = "silky smooth, poised, graceful, calm cadence",
        ),
        VoiceStyleOption(
            id = "neural_erinome",
            providerVoiceName = "Erinome",
            providerTag = "Erinome • Clear Female",
            labelEn = "Clear Female",
            labelHi = "स्पष्ट महिला",
            subtitleEn = "Bright, crisp, clear female delivery",
            subtitleHi = "साफ़ और सुस्पष्ट महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.98f,
            defaultPitch = 1.01f,
            directionEn = "clear, articulate, friendly adult female voice with effortless pronunciation",
            styleMetadataEn = "clear, articulate, poised, effortless pronunciation",
        ),
        VoiceStyleOption(
            id = "neural_gacrux",
            providerVoiceName = "Gacrux",
            providerTag = "Gacrux • Mature Female",
            labelEn = "Mature Female",
            labelHi = "परिपक्व महिला",
            subtitleEn = "Composed, grounded, warm mature tone",
            subtitleHi = "गंभीर, शांत और परिपक्व महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.94f,
            defaultPitch = 0.97f,
            directionEn = "composed, mature, reassuring adult female voice with quiet depth",
            styleMetadataEn = "composed, grounded, calm confidence, rich warmth",
        ),
        VoiceStyleOption(
            id = "neural_kore",
            providerVoiceName = "Kore",
            providerTag = "Kore • Firm Female",
            labelEn = "Confident Female",
            labelHi = "आत्मविश्वासी महिला",
            subtitleEn = "Resolute, focused, protective tone",
            subtitleHi = "दृढ़, आत्मविश्वासी और सुरक्षात्मक आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.97f,
            defaultPitch = 1.00f,
            directionEn = "firm, focused, quietly fierce and protective young female voice",
            styleMetadataEn = "firm, resolute, steady, protective focus",
        ),
        VoiceStyleOption(
            id = "neural_laomedeia",
            providerVoiceName = "Laomedeia",
            providerTag = "Laomedeia • Upbeat Female",
            labelEn = "Upbeat Female",
            labelHi = "उत्साही महिला",
            subtitleEn = "Sparkling, optimistic, joyful female",
            subtitleHi = "खुशमिज़ाज और सकारात्मक महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 1.01f,
            defaultPitch = 1.03f,
            directionEn = "upbeat, sparkling, optimistic young female voice",
            styleMetadataEn = "upbeat, optimistic, sparkling, joyful warmth",
        ),
        VoiceStyleOption(
            id = "neural_pulcherrima",
            providerVoiceName = "Pulcherrima",
            providerTag = "Pulcherrima • Forward Female",
            labelEn = "Expressive Female",
            labelHi = "प्रखर महिला",
            subtitleEn = "Direct, crisp, emotive female tone",
            subtitleHi = "स्पष्ट, सीधी और भावपूर्ण महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.98f,
            defaultPitch = 1.01f,
            directionEn = "direct, expressive, engaging female voice with clear emotional nuance",
            styleMetadataEn = "direct, expressive, clear forward projection",
        ),
        VoiceStyleOption(
            id = "neural_sulafat",
            providerVoiceName = "Sulafat",
            providerTag = "Sulafat • Warm Female",
            labelEn = "Warm Female",
            labelHi = "स्नेही महिला",
            subtitleEn = "Rich, affectionate, cozy female voice",
            subtitleHi = "गर्मजोशी और स्नेह भरी महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.94f,
            defaultPitch = 1.00f,
            directionEn = "warm, affectionate, reassuring adult female voice with natural human softness",
            styleMetadataEn = "deeply warm, affectionate, comforting, gentle cadence",
        ),
        VoiceStyleOption(
            id = "neural_vindemiatrix",
            providerVoiceName = "Vindemiatrix",
            providerTag = "Vindemiatrix • Gentle Female",
            labelEn = "Gentle Female",
            labelHi = "सौम्य महिला",
            subtitleEn = "Kind, gentle, comforting female tone",
            subtitleHi = "दयालु और सुकून देने वाली महिला आवाज़",
            gender = VoiceGender.FEMALE,
            defaultRate = 0.93f,
            defaultPitch = 1.00f,
            directionEn = "gentle, kind, comforting adult female voice with calm emotional grace",
            styleMetadataEn = "gentle, kind, serene, empathetic warmth",
        ),
    )

    val allNeuralVoices: List<VoiceStyleOption> =
        jarvisFeaturedStyles + mikasaFeaturedStyles + extraNeuralVoices

    fun featuredStylesFor(personality: AssistantPersonality): List<VoiceStyleOption> =
        if (personality == AssistantPersonality.MIKASA) mikasaFeaturedStyles else jarvisFeaturedStyles

    fun defaultOptionFor(personality: AssistantPersonality): VoiceStyleOption {
        val defaultId = if (personality == AssistantPersonality.MIKASA) {
            DEFAULT_MIKASA_VOICE_ID
        } else {
            DEFAULT_JARVIS_VOICE_ID
        }
        return allNeuralVoices.first { it.id == defaultId }
    }

    fun defaultConfigFor(personality: AssistantPersonality): PersonaVoiceConfig {
        val defaultOption = defaultOptionFor(personality)
        return PersonaVoiceConfig(
            selectedVoiceId = defaultOption.id,
            deviceFallbackVoiceName = null,
            rate = defaultOption.defaultRate,
            pitch = defaultOption.defaultPitch,
            voiceEngine = VoiceEngineMode.NEURAL,
        )
    }

    fun findById(id: String?): VoiceStyleOption? =
        if (id.isNullOrBlank()) null else allNeuralVoices.firstOrNull { it.id == id }

    fun resolveFor(personality: AssistantPersonality, selectedVoiceId: String?): VoiceStyleOption =
        findById(selectedVoiceId) ?: defaultOptionFor(personality)

    fun allVoicesByGender(gender: VoiceGender): List<VoiceStyleOption> =
        allNeuralVoices.filter { it.gender == gender }
}
