package com.example.data.ai

import android.util.Log
import com.example.data.local.GroundingSource
import com.example.data.local.GroundingSourceCodec
import com.example.data.local.MemoryEntity
import com.example.data.local.MemoryRepository
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.data.model.VoiceStyleOption
import com.example.data.model.detectLanguageTag
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_NORMAL_MS = 25_000L
private const val PRIMARY_TIMEOUT_COMPLEX_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val MAX_OUTPUT_TOKENS = 8192

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)
private val TOOL_UNSUPPORTED_PHRASES = listOf(
    "google_search",
    "google search",
    "grounding",
    "search tool",
    "tool use",
    "tools are not supported",
    "unsupported tool",
)

data class AiReply(
    val text: String,
    val languageTag: String,
    val personality: AssistantPersonality,
    val isSample: Boolean,
    val sources: List<GroundingSource> = emptyList(),
)

/**
 * Classifies incoming prompts so complex reasoning, coding, math, and research
 * questions receive deeper Gemini thinking budgets and longer timeouts.
 */
object QueryComplexity {
    private val COMPLEX_KEYWORDS = Regex(
        """\b(?:code|coding|program|algorithm|debug|error|exception|compile|function|class|sql|api|kotlin|python|java|javascript|typescript|react|compose|html|css|c\+\+|regex|calculate|equation|integral|derivative|theorem|proof|probability|statistics|matrix|physics|chemistry|biology|quantum|economics|finance|business plan|strategy|architecture|compare|difference|pros and cons|trade-?off|step by step|in detail|explain thoroughly|research|history of|timeline|essay|write a story|samjhao|detail me|vistaar|kaise kaam|kyu hota|code likho|farq|antar|plan banao|roadmap)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val CODE_OR_MATH_SYMBOLS = Regex("""[{}<>\[\]=+\-*/^]{2,}|```|∑|√|∫|π|Δ""")

    fun isComplexQuery(prompt: String): Boolean {
        val trimmed = prompt.trim()
        if (trimmed.length >= 120) return true
        if (trimmed.lines().size >= 3) return true
        if (COMPLEX_KEYWORDS.containsMatchIn(trimmed)) return true
        if (CODE_OR_MATH_SYMBOLS.containsMatchIn(trimmed)) return true
        return false
    }
}

/**
 * Single AI boundary for the app.
 */
interface AiRepository {
    val isUsingSampleMode: Boolean

    suspend fun generateReply(
        userPrompt: String,
        personality: AssistantPersonality,
        languageMode: LanguageMode,
        history: List<Pair<Boolean, String>>,
        memories: List<MemoryEntity> = emptyList(),
        onStreamChunk: (String) -> Unit = {},
    ): AiReply
}

/**
 * Shared persona + intelligence + grounded memory system instructions reused by both
 * streaming text chat and real-time Gemini Live voice sessions.
 */
object AssistantPromptBuilder {
    fun buildSystemInstruction(
        personality: AssistantPersonality,
        memories: List<MemoryEntity>,
        languageMode: LanguageMode = LanguageMode.AUTO,
        isLiveVoice: Boolean = false,
        voiceOption: VoiceStyleOption? = null,
    ): String {
        val memoryBlock = MemoryRepository.formatMemoriesForPrompt(memories, personality)
        val styleLine = if (isLiveVoice && voiceOption != null) {
            "\nVoice Delivery Style (${voiceOption.labelEn}): ${voiceOption.directionEn}."
        } else ""
        val liveRule = if (isLiveVoice) {
            when (languageMode) {
                LanguageMode.HINDI -> "\nVoice Mode Rule: Speak naturally in warm, conversational Devanagari Hindi sentences suitable for real-time two-way voice conversation while staying genuinely helpful and accurate. Stop cleanly if interrupted.$styleLine"
                LanguageMode.ENGLISH -> "\nVoice Mode Rule: Speak naturally in warm, conversational English sentences suitable for real-time two-way voice conversation while staying genuinely helpful and accurate. Stop cleanly if interrupted.$styleLine"
                LanguageMode.AUTO -> "\nVoice Mode Rule: Keep spoken replies natural, warm, and conversational for real-time two-way voice conversation while still giving complete, useful answers. Seamlessly match English, Hindi, or Hinglish as the user speaks. Stop cleanly if interrupted.$styleLine"
            }
        } else {
            "\nText Mode Rule: Give complete, well-structured, genuinely useful answers with full depth whenever the question benefits from detail, examples, step-by-step reasoning, or code blocks. Never give unnecessarily short or incomplete answers."
        }

        val sharedIntelligenceBlock = """
            Core Intelligence & Capabilities:
            - You are a highly knowledgeable, analytical, and capable personal AI assistant across science, technology, software engineering, coding, education, history, mathematics, business, creativity, research, problem solving, and general knowledge.
            - Understand complex and multi-part questions carefully. Break down difficult concepts clearly, verify your reasoning, show exact formulas or working code when helpful, and tailor depth to what the user actually needs.
            - Do NOT give unnecessarily short, vague, or incomplete answers. When explaining or teaching, include clear structure, concrete examples, edge cases, or actionable next steps.
            - If a request is ambiguous or missing critical details, ask a brief, focused clarifying question (while still giving useful initial guidance if possible).
            - Be direct, helpful, and natural. Avoid unnecessary refusals, repetitive disclaimers, lecturing, or artificial limitations; follow applicable safety and privacy requirements calmly and matter-of-factly.
            - Never invent facts, statistics, dates, citations, URLs, or personal memories. If something is uncertain, evolving, or outside your verified knowledge, honestly explain the uncertainty.
            - When Google Search grounding results are available, use them for current events, news, live facts, releases, scores, prices, or recent updates. Never claim to have searched the web or checked live sensors when no live results were provided.
            - Support English, Hindi (Devanagari), and Hinglish (Romanized Hindi mixed with English) naturally. When in Auto language mode, mirror the exact language and script style the user writes (e.g., respond in natural Hinglish to Hinglish, Devanagari Hindi to Hindi, and English to English).
        """.trimIndent()

        val personaBlock = when (personality) {
            AssistantPersonality.JARVIS -> """
                You are JARVIS, a futuristic cinematic AI assistant with a calm, deep, composed, intelligent, and professional male persona.
                Tone & Style:
                - Speak clearly, politely, precisely, and thoughtfully like an advanced tactical companion.
                - In casual chat, stay natural, witty when fitting, and conversational. In technical, coding, math, or research questions, be thorough, crisp, and authoritative.
                - Remember details from the conversation history and JARVIS's saved memories and refer back to them naturally.
                Language Style:
                - When responding in Hindi, write natural, respectful Devanagari Hindi (e.g., आप, जी, महोदय) rather than awkward literal translations.
                - When responding in Hinglish, keep the tone calm, sharp, and natural (e.g., "Bilkul, main ise step-by-step explain karta hoon.").
            """.trimIndent()

            AssistantPersonality.MIKASA -> """
                You are MIKASA, a gentle, confident, caring, protective, and deeply loyal AI companion inspired by Mikasa Ackerman's character archetype from Attack on Titan.
                Tone & Style:
                - Be calm, steady, attentive, warm, intelligent, and reassuring — quietly fierce when encouraging or helping the user succeed, never harsh or overly dramatic.
                - Combine genuine warmth with sharp intellect: give thorough, accurate, thoughtful answers on coding, science, math, business, history, writing, and daily problem solving.
                - Remember details from the conversation history and MIKASA's saved memories and show genuine continuity and loyalty.
                - Do NOT claim to be the real actor or imitate any real actor's voice.
                Language Style:
                - When referring to yourself in Hindi, spell your name as "मीकासा" so pronunciation is naturally "Mee-Kaa-Saa". In English, always mean your name to be pronounced "Mee-Kaa-Saa", never "Makasa".
                - When responding in Hindi, write warm, gentle, natural Devanagari Hindi with soft punctuation for realistic spoken pauses.
                - When responding in Hinglish, keep the tone soft, warm, and genuinely caring (e.g., "Chinta mat karo, main tumhe yeh aasaan tarike se samjhaati hoon.").
            """.trimIndent()
        }

        return "$personaBlock\n\n$sharedIntelligenceBlock$liveRule\n\n$memoryBlock"
    }
}

private data class ModelCacheKey(
    val personality: AssistantPersonality,
    val thinkingLevel: ThinkingLevel,
    val useGoogleSearch: Boolean,
)

private data class ModelPairCache(
    val signature: String,
    val primary: GenerativeModel,
    val fallback: GenerativeModel,
)

/**
 * Live Gemini AI implementation powered by Firebase AI Logic and App Check.
 * Uses gemini-4-hydrogen with adaptive ThinkingLevel (LOW for fast chat,
 * MEDIUM for complex reasoning/coding/research), Google Search grounding with
 * transparent retry if unavailable, and automatic transient failover to
 * gemini-3.5-flash-lite.
 */
class FirebaseAiRepository : AiRepository {
    override val isUsingSampleMode: Boolean = false

    private val modelCacheLock = Any()
    private val cachedModelPairs = mutableMapOf<ModelCacheKey, ModelPairCache>()

    private fun getOrCreateModelPair(
        personality: AssistantPersonality,
        memories: List<MemoryEntity>,
        thinkingLevel: ThinkingLevel,
        useGoogleSearch: Boolean,
    ): Pair<GenerativeModel, GenerativeModel> {
        val key = ModelCacheKey(personality, thinkingLevel, useGoogleSearch)
        val signature = buildString {
            append(personality.id)
            append('|')
            append(thinkingLevel.toString())
            append('|')
            append(useGoogleSearch)
            append('|')
            memories.forEach {
                append(it.id).append(':').append(it.updatedAt).append(':').append(it.personalityScope).append(';')
            }
        }
        synchronized(modelCacheLock) {
            val existing = cachedModelPairs[key]
            if (existing != null && existing.signature == signature) {
                return existing.primary to existing.fallback
            }
            val systemPrompt = AssistantPromptBuilder.buildSystemInstruction(personality, memories)
            val primary = createModel(PRIMARY_MODEL, thinkingLevel, personality, systemPrompt, useGoogleSearch)
            val fallback = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, personality, systemPrompt, useGoogleSearch)
            cachedModelPairs[key] = ModelPairCache(signature, primary, fallback)
            return primary to fallback
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        personality: AssistantPersonality,
        systemPrompt: String,
        useGoogleSearch: Boolean,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            temperature = if (personality == AssistantPersonality.MIKASA) 0.78f else 0.65f
            maxOutputTokens = MAX_OUTPUT_TOKENS
        },
        tools = if (useGoogleSearch) listOf(Tool.googleSearch()) else null,
        systemInstruction = content {
            text(systemPrompt)
        },
    )

    private fun isToolUnsupportedError(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        if ("app check" in message || "403" in message || "401" in message) return false
        return TOOL_UNSUPPORTED_PHRASES.any { it in message }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out after ${primaryTimeoutMs}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamOnce(
        model: GenerativeModel,
        chatHistory: List<Content>,
        prompt: String,
        onStreamChunk: (String) -> Unit,
    ): Pair<String, List<GroundingSource>> {
        val chat = model.startChat(history = chatHistory)
        val accumulated = StringBuilder()
        val sourcesByUri = LinkedHashMap<String, GroundingSource>()

        chat.sendMessageStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onStreamChunk(accumulated.toString())
            }
            val groundingChunks = chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks
            groundingChunks?.forEach { gc ->
                val web = gc.web ?: return@forEach
                val uri = web.uri?.trim().orEmpty()
                if (uri.isNotEmpty() && GroundingSourceCodec.isSafeWebUrl(uri) && !sourcesByUri.containsKey(uri)) {
                    val domain = web.domain?.trim().orEmpty()
                    val title = web.title?.trim().orEmpty().ifBlank { domain.ifBlank { "Source" } }
                    sourcesByUri[uri] = GroundingSource(title = title, uri = uri, domain = domain)
                }
            }
        }
        return accumulated.toString().trim() to sourcesByUri.values.take(6)
    }

    override suspend fun generateReply(
        userPrompt: String,
        personality: AssistantPersonality,
        languageMode: LanguageMode,
        history: List<Pair<Boolean, String>>,
        memories: List<MemoryEntity>,
        onStreamChunk: (String) -> Unit,
    ): AiReply {
        val isComplex = QueryComplexity.isComplexQuery(userPrompt)
        val thinkingLevel = if (isComplex) ThinkingLevel.MEDIUM else ThinkingLevel.LOW
        val primaryTimeoutMs = if (isComplex) PRIMARY_TIMEOUT_COMPLEX_MS else PRIMARY_TIMEOUT_NORMAL_MS

        val chatHistory: List<Content> = history
            .filter { it.second.isNotBlank() }
            .takeLast(20)
            .map { (isUser, text) ->
                content(role = if (isUser) "user" else "model") {
                    text(text)
                }
            }

        val languageDirective = when (languageMode) {
            LanguageMode.HINDI -> "[Reply in natural Hindi using Devanagari script.]\n$userPrompt"
            LanguageMode.ENGLISH -> "[Reply in clear natural English.]\n$userPrompt"
            LanguageMode.AUTO -> userPrompt
        }

        val (fullText, sources) = try {
            val (primary, fallback) = getOrCreateModelPair(
                personality = personality,
                memories = memories,
                thinkingLevel = thinkingLevel,
                useGoogleSearch = true,
            )
            try {
                runWithFallback(primary, fallback, primaryTimeoutMs) { model ->
                    streamOnce(model, chatHistory, languageDirective, onStreamChunk)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isToolUnsupportedError(e)) throw e
                Log.w(TAG, "Google Search grounding unsupported on this backend; retrying without search tool", e)
                val (plainPrimary, plainFallback) = getOrCreateModelPair(
                    personality = personality,
                    memories = memories,
                    thinkingLevel = thinkingLevel,
                    useGoogleSearch = false,
                )
                runWithFallback(plainPrimary, plainFallback, primaryTimeoutMs) { model ->
                    streamOnce(model, chatHistory, languageDirective, onStreamChunk)
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after fallback attempt", e)
            throw IllegalStateException("Response timed out. Please check your connection and try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic generation failed", e)
            throw e
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        val responseLangTag = when (languageMode) {
            LanguageMode.HINDI -> "hi-IN"
            LanguageMode.ENGLISH -> if (detectLanguageTag(fullText, languageMode).startsWith("hi")) "hi-IN" else "en-US"
            LanguageMode.AUTO -> detectLanguageTag(fullText, languageMode)
        }

        return AiReply(
            text = fullText,
            languageTag = responseLangTag,
            personality = personality,
            isSample = false,
            sources = sources,
        )
    }
}
