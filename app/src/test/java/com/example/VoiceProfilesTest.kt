package com.example

import com.example.data.ai.AssistantPromptBuilder
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.data.model.PersonaVoiceConfig
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceProfiles
import com.example.data.model.VoiceSettings
import com.example.voice.SpeechTextProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceProfilesTest {
    @Test
    fun jarvisAndMikasaHaveFourDistinctVerifiedStylesEach() {
        val jarvisStyles = VoiceProfiles.featuredStylesFor(AssistantPersonality.JARVIS)
        val mikasaStyles = VoiceProfiles.featuredStylesFor(AssistantPersonality.MIKASA)

        assertEquals(4, jarvisStyles.size)
        assertEquals(4, mikasaStyles.size)

        assertTrue(jarvisStyles.all { it.gender == VoiceGender.MALE })
        assertTrue(mikasaStyles.all { it.gender == VoiceGender.FEMALE })

        // Distinct provider voice IDs across featured presets
        assertEquals(4, jarvisStyles.map { it.providerVoiceName }.toSet().size)
        assertEquals(4, mikasaStyles.map { it.providerVoiceName }.toSet().size)

        // Required style labels exist
        assertTrue(jarvisStyles.any { it.labelEn == "Deep Male" })
        assertTrue(jarvisStyles.any { it.labelEn == "Professional Male" })
        assertTrue(jarvisStyles.any { it.labelEn == "Calm Male" })
        assertTrue(jarvisStyles.any { it.labelEn == "Cinematic AI" })

        assertTrue(mikasaStyles.any { it.labelEn == "Young Girl" })
        assertTrue(mikasaStyles.any { it.labelEn == "Cute Anime Girl" })
        assertTrue(mikasaStyles.any { it.labelEn == "Soft Girl" })
        assertTrue(mikasaStyles.any { it.labelEn == "Natural Young Female" })
    }

    @Test
    fun perCharacterVoiceConfigsRemainIndependentAndResetCleanly() {
        val customJarvis = PersonaVoiceConfig(
            selectedVoiceId = "jarvis_deep",
            deviceFallbackVoiceName = "en-us-x-iom-local",
            rate = 0.85f,
            pitch = 0.88f,
        )
        val customMikasa = PersonaVoiceConfig(
            selectedVoiceId = "mikasa_anime_girl",
            deviceFallbackVoiceName = "en-us-x-sfg-local",
            rate = 1.05f,
            pitch = 1.12f,
        )
        val settings = VoiceSettings(
            jarvisVoiceConfig = customJarvis,
            mikasaVoiceConfig = customMikasa,
        )

        assertEquals("Algenib", settings.voiceOptionFor(AssistantPersonality.JARVIS).providerVoiceName)
        assertEquals("Zephyr", settings.voiceOptionFor(AssistantPersonality.MIKASA).providerVoiceName)
        assertNotEquals(settings.jarvisRate, settings.mikasaRate)
        assertNotEquals(settings.jarvisPitch, settings.mikasaPitch)

        val resetJarvis = settings.copy(
            jarvisVoiceConfig = VoiceProfiles.defaultConfigFor(AssistantPersonality.JARVIS)
        )
        assertEquals("Charon", resetJarvis.voiceOptionFor(AssistantPersonality.JARVIS).providerVoiceName)
        assertEquals("Zephyr", resetJarvis.voiceOptionFor(AssistantPersonality.MIKASA).providerVoiceName)
    }

    @Test
    fun selectedStylePromptReflectedInTtsAndLiveInstructions() {
        val softGirl = VoiceProfiles.findById("mikasa_soft_girl")!!
        val ttsPrompt = SpeechTextProcessor.buildNeuralTtsPrompt(
            preparedText = "I am Mee-kaa-saa.",
            personality = AssistantPersonality.MIKASA,
            languageTag = "en-US",
            voiceOption = softGirl,
        )
        assertTrue(ttsPrompt.contains("soft, delicate"))
        assertTrue(ttsPrompt.contains("MEE-KAA-SAA"))
        assertFalse(ttsPrompt.contains("adult male voice"))

        val deepMale = VoiceProfiles.findById("jarvis_deep")!!
        val livePrompt = AssistantPromptBuilder.buildSystemInstruction(
            personality = AssistantPersonality.JARVIS,
            memories = emptyList(),
            languageMode = LanguageMode.ENGLISH,
            isLiveVoice = true,
            voiceOption = deepMale,
        )
        assertTrue(livePrompt.contains("Deep Male"))
        assertTrue(livePrompt.contains("deep, resonant"))
    }

    @Test
    fun allThirtyVerifiedVoicesAreUniqueAndMikasaDefaultsToYouthfulLeda() {
        val all = VoiceProfiles.allNeuralVoices
        assertEquals(30, all.size)
        assertEquals(30, all.map { it.id }.toSet().size)
        assertEquals(30, all.map { it.providerVoiceName }.toSet().size)
        assertEquals(30, all.map { it.styleMetadataEn }.toSet().size)

        // MIKASA defaults to Leda (officially Youthful Female)
        assertEquals("Leda", VoiceProfiles.defaultOptionFor(AssistantPersonality.MIKASA).providerVoiceName)
        // JARVIS defaults to Charon (poised, deep, informative male)
        assertEquals("Charon", VoiceProfiles.defaultOptionFor(AssistantPersonality.JARVIS).providerVoiceName)
    }

    @Test
    fun speechMetadataAndLanguageCodeAndDeviceModeLabelWork() {
        assertEquals("hi-IN", SpeechTextProcessor.resolveBcp47LanguageCode("auto", "नमस्ते मीकासा"))
        assertEquals("en-US", SpeechTextProcessor.resolveBcp47LanguageCode("en-US", "Good morning"))
        assertEquals("en-IN", SpeechTextProcessor.resolveBcp47LanguageCode("en-IN", "Hello"))

        val animeOption = VoiceProfiles.findById("mikasa_anime_girl")!!
        val deepOption = VoiceProfiles.findById("jarvis_deep")!!
        val animeStyle = SpeechTextProcessor.buildSpeechStyleMetadata(AssistantPersonality.MIKASA, animeOption)
        val deepStyle = SpeechTextProcessor.buildSpeechStyleMetadata(AssistantPersonality.JARVIS, deepOption)
        assertNotEquals(animeStyle, deepStyle)
        assertTrue(animeStyle.contains("bright"))
        assertTrue(deepStyle.contains("gravelly"))

        val deviceVoices = listOf(
            com.example.data.model.DeviceVoiceInfo(
                name = "en-us-x-tpc-local",
                displayName = "Tpc (EN-US)",
                localeTag = "en-US",
                isNetwork = false,
                gender = VoiceGender.FEMALE,
            )
        )
        val settings = VoiceSettings(
            mikasaVoiceConfig = PersonaVoiceConfig(
                selectedVoiceId = "mikasa_young_girl",
                deviceFallbackVoiceName = "en-us-x-tpc-local",
                rate = 1.0f,
                pitch = 1.0f,
                voiceEngine = com.example.data.model.VoiceEngineMode.DEVICE,
            )
        )
        assertEquals("Tpc (EN-US)", settings.activeVoiceChipLabel(AssistantPersonality.MIKASA, deviceVoices))
        assertEquals("Cinematic AI", settings.activeVoiceChipLabel(AssistantPersonality.JARVIS, deviceVoices))
    }
}
