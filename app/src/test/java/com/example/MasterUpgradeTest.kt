package com.example

import com.example.data.ai.AssistantPromptBuilder
import com.example.data.local.MemoryEntity
import com.example.data.local.MemoryRepository
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.voice.LiveTurnAccumulator
import com.example.voice.LiveTurnEvent
import com.example.voice.LiveVoiceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterUpgradeTest {
    @Test
    fun detectExplicitMemoryCommandParsesEnglishAndHindi() {
        val enName = MemoryRepository.detectExplicitMemoryCommand("Remember that my name is Alex.")
        assertNotNull(enName)
        assertEquals("my name is Alex", enName?.content)
        assertEquals(MemoryEntity.CATEGORY_PROFILE, enName?.category)

        val enPref = MemoryRepository.detectExplicitMemoryCommand("Please remember that I prefer concise replies")
        assertNotNull(enPref)
        assertEquals("I prefer concise replies", enPref?.content)
        assertEquals(MemoryEntity.CATEGORY_PREFERENCE, enPref?.category)

        val hiName = MemoryRepository.detectExplicitMemoryCommand("याद रखो कि मेरा नाम आयुष है")
        assertNotNull(hiName)
        assertEquals("मेरा नाम आयुष है", hiName?.content)
        assertEquals(MemoryEntity.CATEGORY_PROFILE, hiName?.category)

        assertNull(MemoryRepository.detectExplicitMemoryCommand("What time is it right now?"))
        assertNull(MemoryRepository.detectExplicitMemoryCommand("Hi"))
    }

    @Test
    fun formatMemoriesForPromptEnforcesHonestyWhenEmptyAndScopedWhenPopulated() {
        val emptyBlock = MemoryRepository.formatMemoriesForPrompt(emptyList(), AssistantPersonality.JARVIS)
        assertTrue(emptyBlock.contains("NO saved user memories"))
        assertTrue(emptyBlock.contains("Never pretend to remember"))

        val memories = listOf(
            MemoryEntity(id = 1, content = "User likes dark mode", category = MemoryEntity.CATEGORY_PREFERENCE, personalityScope = MemoryEntity.SCOPE_ALL),
            MemoryEntity(id = 2, content = "Greet me as Captain", category = MemoryEntity.CATEGORY_PROFILE, personalityScope = "jarvis"),
            MemoryEntity(id = 3, content = "Remind me to rest", category = MemoryEntity.CATEGORY_NOTE, personalityScope = "mikasa"),
        )
        val jarvisBlock = MemoryRepository.formatMemoriesForPrompt(memories, AssistantPersonality.JARVIS)
        assertTrue(jarvisBlock.contains("User likes dark mode"))
        assertTrue(jarvisBlock.contains("Greet me as Captain"))
        assertFalse(jarvisBlock.contains("Remind me to rest"))

        val mikasaBlock = MemoryRepository.formatMemoriesForPrompt(memories, AssistantPersonality.MIKASA)
        assertTrue(mikasaBlock.contains("User likes dark mode"))
        assertTrue(mikasaBlock.contains("Remind me to rest"))
        assertFalse(mikasaBlock.contains("Greet me as Captain"))
    }

    @Test
    fun promptBuilderIncludesPersonaMemoryAndLiveVoiceRules() {
        val memories = listOf(MemoryEntity(id = 1, content = "Prefers Hindi greetings"))
        val mikasaPrompt = AssistantPromptBuilder.buildSystemInstruction(
            personality = AssistantPersonality.MIKASA,
            memories = memories,
            languageMode = LanguageMode.HINDI,
            isLiveVoice = true,
        )
        assertTrue(mikasaPrompt.contains("मीकासा"))
        assertTrue(mikasaPrompt.contains("Mee-Kaa-Saa"))
        assertTrue(mikasaPrompt.contains("Prefers Hindi greetings"))
        assertTrue(mikasaPrompt.contains("Stop cleanly if interrupted"))

        val jarvisPrompt = AssistantPromptBuilder.buildSystemInstruction(
            personality = AssistantPersonality.JARVIS,
            memories = memories,
            languageMode = LanguageMode.ENGLISH,
            isLiveVoice = true,
        )
        assertTrue(jarvisPrompt.contains("JARVIS"))
        assertTrue(jarvisPrompt.contains("male persona"))
        assertTrue(jarvisPrompt.contains("Prefers Hindi greetings"))
    }

    @Test
    fun liveTurnAccumulatorBuffersAndFlushesWithoutDuplicates() {
        val events = mutableListOf<LiveTurnEvent>()
        val accumulator = LiveTurnAccumulator(AssistantPersonality.MIKASA) { events.add(it) }

        val s1 = accumulator.onTranscriptChunk("Hey ", null)
        assertEquals(LiveVoiceState.LISTENING, s1)
        accumulator.onTranscriptChunk("Mikasa", null)
        assertEquals("Hey Mikasa", accumulator.currentUserTranscript)
        assertTrue(events.isEmpty())

        val s2 = accumulator.onTranscriptChunk(null, "I am ")
        assertEquals(LiveVoiceState.SPEAKING, s2)
        assertEquals(1, events.size)
        assertTrue(events[0].isUser)
        assertEquals("Hey Mikasa", events[0].text)

        accumulator.onTranscriptChunk(null, "right here.")
        accumulator.flushAll()
        assertEquals(2, events.size)
        assertFalse(events[1].isUser)
        assertEquals("I am right here.", events[1].text)

        // Calling flushAll again emits nothing new
        accumulator.flushAll()
        assertEquals(2, events.size)
    }
}
