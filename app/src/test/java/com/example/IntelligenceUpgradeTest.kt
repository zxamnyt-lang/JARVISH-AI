package com.example

import com.example.data.ai.AssistantPromptBuilder
import com.example.data.ai.QueryComplexity
import com.example.data.local.GroundingSource
import com.example.data.local.GroundingSourceCodec
import com.example.data.local.MemoryEntity
import com.example.data.local.MemoryRepository
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IntelligenceUpgradeTest {

    @Test
    fun detectExplicitMemoryCommandSupportsHinglish() {
        val hinglishName = MemoryRepository.detectExplicitMemoryCommand("yaad rakhna ki mera naam Ayush hai.")
        assertNotNull(hinglishName)
        assertEquals("mera naam Ayush hai", hinglishName?.content)
        assertEquals(MemoryEntity.CATEGORY_PROFILE, hinglishName?.category)

        val hinglishPref = MemoryRepository.detectExplicitMemoryCommand("yaad rakho I prefer Kotlin over Java")
        assertNotNull(hinglishPref)
        assertEquals("I prefer Kotlin over Java", hinglishPref?.content)
        assertEquals(MemoryEntity.CATEGORY_PREFERENCE, hinglishPref?.category)

        val saveCmd = MemoryRepository.detectExplicitMemoryCommand("memory me save karo exam Friday ko hai")
        assertNotNull(saveCmd)
        assertEquals("exam Friday ko hai", saveCmd?.content)
    }

    @Test
    fun separateMemoryScopesPreventCrossLeakageAndLabelScopes() {
        val memories = listOf(
            MemoryEntity(id = 1, content = "Uses dark mode", personalityScope = MemoryEntity.SCOPE_ALL),
            MemoryEntity(id = 2, content = "Building a rocket sim", personalityScope = "jarvis"),
            MemoryEntity(id = 3, content = "Needs study breaks every hour", personalityScope = "mikasa"),
        )

        val jarvisBlock = MemoryRepository.formatMemoriesForPrompt(memories, AssistantPersonality.JARVIS)
        assertTrue(jarvisBlock.contains("[shared • preference] Uses dark mode"))
        assertTrue(jarvisBlock.contains("[jarvis • preference] Building a rocket sim"))
        assertFalse(jarvisBlock.contains("Needs study breaks every hour"))
        assertTrue(jarvisBlock.contains("Do NOT claim to know facts saved privately for the other assistant"))

        val mikasaBlock = MemoryRepository.formatMemoriesForPrompt(memories, AssistantPersonality.MIKASA)
        assertTrue(mikasaBlock.contains("[shared • preference] Uses dark mode"))
        assertTrue(mikasaBlock.contains("[mikasa • preference] Needs study breaks every hour"))
        assertFalse(mikasaBlock.contains("Building a rocket sim"))
    }

    @Test
    fun groundingSourceCodecRoundTripsAndRejectsUnsafeUrls() {
        val mixed = listOf(
            GroundingSource(title = "Android Docs", uri = "https://developer.android.com/jetpack", domain = "developer.android.com"),
            GroundingSource(title = "Evil JS", uri = "javascript:alert(1)", domain = "evil"),
            GroundingSource(title = "Local File", uri = "file:///etc/passwd", domain = "local"),
            GroundingSource(title = "HTTP Site", uri = "http://example.org/info", domain = "example.org"),
        )
        val encoded = GroundingSourceCodec.encode(mixed)
        assertTrue(encoded.isNotBlank())

        val decoded = GroundingSourceCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals("https://developer.android.com/jetpack", decoded[0].uri)
        assertEquals("developer.android.com", decoded[0].domain)
        assertEquals("http://example.org/info", decoded[1].uri)

        assertFalse(GroundingSourceCodec.isSafeWebUrl("javascript:void(0)"))
        assertFalse(GroundingSourceCodec.isSafeWebUrl("data:text/html,<script>"))
        assertTrue(GroundingSourceCodec.decode("not valid json").isEmpty())
    }

    @Test
    fun queryComplexityClassifiesSimpleVsComplexPrompts() {
        assertFalse(QueryComplexity.isComplexQuery("Hi Jarvis"))
        assertFalse(QueryComplexity.isComplexQuery("How are you?"))
        assertFalse(QueryComplexity.isComplexQuery("नमस्ते मीकासा"))

        assertTrue(QueryComplexity.isComplexQuery("Write Kotlin code for a binary search tree"))
        assertTrue(QueryComplexity.isComplexQuery("Explain quantum entanglement step by step"))
        assertTrue(QueryComplexity.isComplexQuery("Photosynthesis kaise kaam karta hai detail me samjhao"))
        assertTrue(QueryComplexity.isComplexQuery("Solve integral of x^2 + 3x dx"))
        assertTrue(QueryComplexity.isComplexQuery("Compare microservices vs monolith architecture and give trade-offs for an early-stage startup building an AI assistant app."))
    }

    @Test
    fun promptBuilderIncludesIntelligenceHinglishHonestyAndPersonaRules() {
        val jarvisText = AssistantPromptBuilder.buildSystemInstruction(
            personality = AssistantPersonality.JARVIS,
            memories = emptyList(),
            languageMode = LanguageMode.AUTO,
            isLiveVoice = false,
        )
        assertTrue(jarvisText.contains("Hinglish"))
        assertTrue(jarvisText.contains("Never invent facts"))
        assertTrue(jarvisText.contains("clarifying question"))
        assertTrue(jarvisText.contains("Never give unnecessarily short or incomplete answers"))
        assertTrue(jarvisText.contains("Google Search grounding"))
        assertTrue(jarvisText.contains("science, technology, software engineering, coding"))

        val mikasaText = AssistantPromptBuilder.buildSystemInstruction(
            personality = AssistantPersonality.MIKASA,
            memories = emptyList(),
            languageMode = LanguageMode.AUTO,
            isLiveVoice = false,
        )
        assertTrue(mikasaText.contains("मीकासा"))
        assertTrue(mikasaText.contains("Mee-Kaa-Saa"))
        assertTrue(mikasaText.contains("Hinglish"))
        assertTrue(mikasaText.contains("warmth with sharp intellect"))
    }
}
