package com.example.voice

import com.example.data.model.AssistantPersonality
import com.example.data.model.containsDevanagari

object SpeechTextProcessor {
    private val MIKASA_EN_REGEX = Regex("""\bmikasa\b""", RegexOption.IGNORE_CASE)
    private val SAMPLE_NOTE_REGEX = Regex("""\((?:Sample|नमूना)[^)]*\)""")
    private val CODE_BLOCK_REGEX = Regex("""```[\s\S]*?```""")
    private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)]\([^)]+\)""")
    private val MARKDOWN_SYMBOLS_REGEX = Regex("""[*_~`#>]+""")
    private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
    private val MULTI_NEWLINE_REGEX = Regex("""\n{2,}""")

    /**
     * Cleans markdown and prepares natural human pauses and exact pronunciation
     * ("Mee-kaa-saa" / "मीकासा") for spoken TTS without modifying displayed chat text.
     */
    fun prepareForSpeech(
        rawText: String,
        languageTag: String,
        forNeuralTts: Boolean,
    ): String {
        val isHindi = languageTag.startsWith("hi") || containsDevanagari(rawText)

        var text = rawText
            .replace(SAMPLE_NOTE_REGEX, "")
            .replace(CODE_BLOCK_REGEX, if (isHindi) " कोड ब्लॉक। " else " code block. ")
            .replace(MARKDOWN_LINK_REGEX, "$1")
            .replace(MARKDOWN_SYMBOLS_REGEX, "")
            .replace(MULTI_NEWLINE_REGEX, ". ")
            .replace("\n", ", ")
            .replace("—", ", ")
            .replace("–", ", ")
            .replace("…", "... ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        // Enforce correct "Mee-Kaa-Saa" pronunciation (never "Makasa")
        text = if (isHindi) {
            text.replace(MIKASA_EN_REGEX, "मीकासा")
        } else if (forNeuralTts) {
            text.replace(MIKASA_EN_REGEX, "Mee-kaa-saa")
        } else {
            // Spaced phonetic form helps Android offline TTS avoid robotic hyphen stuttering
            text.replace(MIKASA_EN_REGEX, "Mee kaa saa")
        }

        return text.ifBlank { rawText.trim() }
    }

    /**
     * Resolves a clean BCP-47 language code for Gemini 3.8 Flash TTS SpeechConfig.
     */
    fun resolveBcp47LanguageCode(languageTag: String, text: String): String = when {
        languageTag.startsWith("hi", ignoreCase = true) || containsDevanagari(text) -> "hi-IN"
        languageTag.equals("en-IN", ignoreCase = true) -> "en-IN"
        languageTag.equals("en-GB", ignoreCase = true) -> "en-GB"
        else -> "en-US"
    }

    /**
     * Returns concise expressive SpeechMetadata.style tailored to the selected
     * Gemini prebuilt voice ID (without trying to override immutable age/gender traits).
     */
    fun buildSpeechStyleMetadata(
        personality: AssistantPersonality,
        voiceOption: com.example.data.model.VoiceStyleOption = com.example.data.model.VoiceProfiles.defaultOptionFor(personality),
    ): String {
        val base = voiceOption.styleMetadataEn.trim()
        return if (personality == AssistantPersonality.MIKASA) {
            "$base, natural pauses, sincere emotional warmth"
        } else {
            "$base, natural pauses, clear articulation"
        }
    }

    /**
     * Builds the descriptive reference prompt string (kept for prompt inspection & tests).
     * Runtime synthesis with gemini-3.8-flash-tts passes verbatim text + SpeechMetadata.
     */
    fun buildNeuralTtsPrompt(
        preparedText: String,
        personality: AssistantPersonality,
        languageTag: String,
        voiceOption: com.example.data.model.VoiceStyleOption = com.example.data.model.VoiceProfiles.defaultOptionFor(personality),
    ): String {
        val isHindi = languageTag.startsWith("hi") || containsDevanagari(preparedText)
        val langHint = if (isHindi) {
            "Speak in natural, native Indian Hindi with clear, accurate Devanagari pronunciation."
        } else {
            "Speak in natural, clear, fluent English."
        }

        val genderPhrase = if (voiceOption.gender == com.example.data.model.VoiceGender.MALE) {
            "natural, realistic adult male voice"
        } else {
            "natural, realistic adult female voice"
        }

        val direction = when (personality) {
            AssistantPersonality.JARVIS -> """
                Read the following transcript verbatim aloud using a $genderPhrase.
                Voice style: ${voiceOption.directionEn}.
                Pacing: unhurried, confident, natural human breathing and brief pauses at commas and periods. Never sound robotic or flat.
                $langHint
            """.trimIndent()

            AssistantPersonality.MIKASA -> """
                Read the following transcript verbatim aloud using a $genderPhrase.
                Voice style: ${voiceOption.directionEn} — sincere human warmth, never robotic or overly loud.
                Pacing: soft, relaxed, natural human breathing with gentle emotional pauses at commas and ellipses.
                Pronunciation rule: Always pronounce the name written as "Mee-kaa-saa" (or "मीकासा") softly and clearly as "MEE-KAA-SAA", never "Makasa".
                $langHint
            """.trimIndent()
        }

        return "$direction\n\nTranscript:\n$preparedText"
    }
}
