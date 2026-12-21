package com.example

import com.example.data.model.AssistantPersonality
import com.example.voice.SpeechTextProcessor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextProcessorTest {
    @Test
    fun englishMikasaPronunciationUsesMeeKaaSaa() {
        val result = SpeechTextProcessor.prepareForSpeech(
            rawText = "Hello! I am **Mikasa**, always here for you.",
            languageTag = "en-US",
            forNeuralTts = true,
        )
        assertTrue(result.contains("Mee-kaa-saa"))
        assertFalse(result.contains("**"))
        assertFalse(Regex("""\bMikasa\b""").containsMatchIn(result))
    }

    @Test
    fun hindiMikasaPronunciationUsesDevanagari() {
        val result = SpeechTextProcessor.prepareForSpeech(
            rawText = "नमस्ते, मैं Mikasa हूँ — चिंता मत करो।",
            languageTag = "hi-IN",
            forNeuralTts = true,
        )
        assertTrue(result.contains("मीकासा"))
        assertFalse(result.contains("—"))
    }

    @Test
    fun offlineFallbackUsesSpacedPhoneticMikasa() {
        val result = SpeechTextProcessor.prepareForSpeech(
            rawText = "Mikasa is listening.",
            languageTag = "en-US",
            forNeuralTts = false,
        )
        assertTrue(result.contains("Mee kaa saa"))
    }

    @Test
    fun neuralPromptsEnforceDistinctMaleAndFemaleVoices() {
        val jarvisPrompt = SpeechTextProcessor.buildNeuralTtsPrompt(
            preparedText = "All systems online.",
            personality = AssistantPersonality.JARVIS,
            languageTag = "en-US",
        )
        val mikasaPrompt = SpeechTextProcessor.buildNeuralTtsPrompt(
            preparedText = "I am Mee-kaa-saa.",
            personality = AssistantPersonality.MIKASA,
            languageTag = "en-US",
        )

        assertTrue(jarvisPrompt.contains("adult male voice"))
        assertTrue(jarvisPrompt.contains("deep, calm, intelligent"))
        assertTrue(mikasaPrompt.contains("adult female voice"))
        assertTrue(mikasaPrompt.contains("youthful, natural young adult female"))
        assertTrue(mikasaPrompt.contains("MEE-KAA-SAA"))
    }
}
