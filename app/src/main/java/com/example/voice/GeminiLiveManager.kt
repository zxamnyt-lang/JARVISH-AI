package com.example.voice

import android.annotation.SuppressLint
import android.util.Log
import com.example.data.ai.AssistantPromptBuilder
import com.example.data.local.MemoryEntity
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.data.model.VoiceProfiles
import com.example.data.model.VoiceStyleOption
import com.google.firebase.Firebase
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.ContextWindowCompressionConfig
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SessionResumptionConfig
import com.google.firebase.ai.type.SlidingWindow
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiLiveManager"
private const val LIVE_MODEL_NAME = "gemini-3.8-live"
private const val CONNECT_TIMEOUT_MS = 20_000L
private const val MAX_RECONNECT_ATTEMPTS = 2

enum class LiveVoiceState {
    IDLE,
    CONNECTING,
    LISTENING,
    THINKING,
    SPEAKING,
    RECONNECTING,
    ERROR,
}

data class LiveTurnEvent(
    val isUser: Boolean,
    val text: String,
    val personality: AssistantPersonality,
)

/**
 * Buffers streaming Gemini Live input/output transcript deltas into clean turn events
 * and drives the Listening / Thinking / Speaking indicators without duplicate writes.
 */
class LiveTurnAccumulator(
    private val personality: AssistantPersonality,
    private val onTurnCommitted: (LiveTurnEvent) -> Unit,
) {
    private val userBuffer = StringBuilder()
    private val modelBuffer = StringBuilder()

    val currentUserTranscript: String
        get() = userBuffer.toString().trim()

    val currentModelTranscript: String
        get() = modelBuffer.toString().trim()

    /**
     * Processes a transcript callback. Returns the updated state hint based on which speaker emitted text.
     */
    fun onTranscriptChunk(inputText: String?, outputText: String?): LiveVoiceState? {
        var nextState: LiveVoiceState? = null
        val cleanIn = inputText?.takeIf { it.isNotEmpty() }
        val cleanOut = outputText?.takeIf { it.isNotEmpty() }

        if (cleanIn != null) {
            if (modelBuffer.isNotEmpty()) {
                flushModel()
            }
            userBuffer.append(cleanIn)
            nextState = LiveVoiceState.LISTENING
        }

        if (cleanOut != null) {
            if (userBuffer.isNotEmpty()) {
                flushUser()
            }
            modelBuffer.append(cleanOut)
            nextState = LiveVoiceState.SPEAKING
        }

        return nextState
    }

    fun flushAll() {
        flushUser()
        flushModel()
    }

    private fun flushUser() {
        val text = userBuffer.toString().trim()
        userBuffer.setLength(0)
        if (text.isNotEmpty()) {
            onTurnCommitted(LiveTurnEvent(isUser = true, text = text, personality = personality))
        }
    }

    private fun flushModel() {
        val text = modelBuffer.toString().trim()
        modelBuffer.setLength(0)
        if (text.isNotEmpty()) {
            onTurnCommitted(LiveTurnEvent(isUser = false, text = text, personality = personality))
        }
    }
}

/**
 * Real-time bidirectional voice conversation manager backed by Firebase AI Logic
 * Gemini Live API (`gemini-3.8-live`). Supports native barge-in interruptions,
 * separate male/female HD voices (Charon / Aoede), input & output transcriptions,
 * context window compression, conversation history seeding, and GoAway reconnection.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveManager(
    private val onTurnCommitted: (LiveTurnEvent) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeSession: LiveSession? = null
    private var sessionJob: Job? = null
    private var thinkingTimerJob: Job? = null
    private var accumulator: LiveTurnAccumulator? = null
    private var reconnectAttempts = 0
    private var manuallyStopped = false

    private var lastPersonality: AssistantPersonality = AssistantPersonality.JARVIS
    private var lastLanguageMode: LanguageMode = LanguageMode.AUTO
    private var lastVoiceOption: VoiceStyleOption = VoiceProfiles.defaultOptionFor(AssistantPersonality.JARVIS)
    private var lastHistory: List<Pair<Boolean, String>> = emptyList()
    private var lastMemories: List<MemoryEntity> = emptyList()

    private val _liveState = MutableStateFlow(LiveVoiceState.IDLE)
    val liveState: StateFlow<LiveVoiceState> = _liveState.asStateFlow()

    private val _userCaption = MutableStateFlow("")
    val userCaption: StateFlow<String> = _userCaption.asStateFlow()

    private val _modelCaption = MutableStateFlow("")
    val modelCaption: StateFlow<String> = _modelCaption.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val isActive: Boolean
        get() = _liveState.value in setOf(
            LiveVoiceState.CONNECTING,
            LiveVoiceState.LISTENING,
            LiveVoiceState.THINKING,
            LiveVoiceState.SPEAKING,
            LiveVoiceState.RECONNECTING,
        )

    @OptIn(PublicPreviewAPI::class)
    private fun createLiveModel(
        personality: AssistantPersonality,
        languageMode: LanguageMode,
        voiceOption: VoiceStyleOption,
        memories: List<MemoryEntity>,
    ): LiveGenerativeModel {
        val voiceName = voiceOption.providerVoiceName
        val systemPrompt = AssistantPromptBuilder.buildSystemInstruction(
            personality = personality,
            memories = memories,
            languageMode = languageMode,
            isLiveVoice = true,
            voiceOption = voiceOption,
        )
        val liveLangCode = when (languageMode) {
            LanguageMode.HINDI -> "hi-IN"
            LanguageMode.ENGLISH -> "en-US"
            LanguageMode.AUTO -> null
        }
        return Firebase.ai.liveModel(
            modelName = LIVE_MODEL_NAME,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = if (liveLangCode != null) {
                    SpeechConfig(voice = Voice(voiceName), languageCode = liveLangCode)
                } else {
                    SpeechConfig(voice = Voice(voiceName))
                }
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
                contextWindowCompression = ContextWindowCompressionConfig(
                    slidingWindow = SlidingWindow(),
                )
            },
            systemInstruction = content {
                text(systemPrompt)
            },
        )
    }

    /**
     * Starts a live two-way voice conversation. Caller MUST verify RECORD_AUDIO is granted.
     */
    fun startLiveSession(
        personality: AssistantPersonality,
        languageMode: LanguageMode,
        voiceOption: VoiceStyleOption = VoiceProfiles.defaultOptionFor(personality),
        history: List<Pair<Boolean, String>>,
        memories: List<MemoryEntity>,
    ) {
        stopInternal(resetStateToIdle = false)

        manuallyStopped = false
        reconnectAttempts = 0
        lastPersonality = personality
        lastLanguageMode = languageMode
        lastVoiceOption = voiceOption
        lastHistory = history.takeLast(10)
        lastMemories = memories
        _errorMessage.value = null
        _userCaption.value = ""
        _modelCaption.value = ""
        _liveState.value = LiveVoiceState.CONNECTING

        connectAndRun(isReconnect = false)
    }

    @SuppressLint("MissingPermission")
    @OptIn(PublicPreviewAPI::class)
    private fun connectAndRun(isReconnect: Boolean) {
        val personality = lastPersonality
        val languageMode = lastLanguageMode
        val voiceOption = lastVoiceOption
        val historySnapshot = lastHistory
        val memoriesSnapshot = lastMemories

        val turnAccumulator = LiveTurnAccumulator(
            personality = personality,
            onTurnCommitted = { event ->
                if (event.isUser) {
                    _userCaption.value = event.text
                } else {
                    _modelCaption.value = event.text
                }
                lastHistory = (lastHistory + (event.isUser to event.text)).takeLast(10)
                onTurnCommitted(event)
            },
        )
        accumulator = turnAccumulator

        sessionJob = scope.launch {
            try {
                if (isReconnect) {
                    _liveState.value = LiveVoiceState.RECONNECTING
                } else {
                    _liveState.value = LiveVoiceState.CONNECTING
                }

                val liveModel = createLiveModel(personality, languageMode, voiceOption, memoriesSnapshot)
                val session = withTimeout(CONNECT_TIMEOUT_MS) {
                    if (isReconnect) {
                        liveModel.connect(SessionResumptionConfig())
                    } else {
                        liveModel.connect()
                    }
                }
                activeSession = session

                // Seed recent text chat turns so live voice preserves conversation context
                if (historySnapshot.isNotEmpty()) {
                    for ((isUser, text) in historySnapshot) {
                        if (text.isBlank()) continue
                        session.send(
                            content = content(role = if (isUser) "user" else "model") {
                                text(text)
                            },
                            turnComplete = false,
                        )
                    }
                }

                _liveState.value = LiveVoiceState.LISTENING
                reconnectAttempts = 0

                val audioConfig = liveAudioConversationConfig {
                    enableInterruptions = true
                    transcriptHandler = { input, output ->
                        val stateHint = turnAccumulator.onTranscriptChunk(
                            inputText = input?.text,
                            outputText = output?.text,
                        )
                        _userCaption.value = turnAccumulator.currentUserTranscript
                        _modelCaption.value = turnAccumulator.currentModelTranscript

                        if (stateHint == LiveVoiceState.LISTENING) {
                            _liveState.value = LiveVoiceState.LISTENING
                            scheduleThinkingTransition()
                        } else if (stateHint == LiveVoiceState.SPEAKING) {
                            thinkingTimerJob?.cancel()
                            _liveState.value = LiveVoiceState.SPEAKING
                            scheduleReturnToListening()
                        }
                    }
                    goAwayHandler = { goAway ->
                        Log.w(TAG, "Live session GoAway received: timeLeft=${goAway.timeLeft}")
                        if (!manuallyStopped) {
                            attemptReconnect()
                        }
                    }
                }

                session.startAudioConversation(audioConfig)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini Live connection timed out", e)
                handleFailure("Live voice connection timed out. Check your network and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Log.e(TAG, "Microphone permission denied for Live voice", e)
                handleFailure("Microphone permission is required for Live Voice mode.")
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live session failed", e)
                if (!manuallyStopped && reconnectAttempts < MAX_RECONNECT_ATTEMPTS && isTransientDisconnect(e)) {
                    attemptReconnect()
                } else {
                    val detail = e.localizedMessage?.take(180)
                        ?: "Unable to connect to Gemini Live Voice ($LIVE_MODEL_NAME)."
                    handleFailure(detail)
                }
            }
        }
    }

    private fun isTransientDisconnect(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        if ("403" in msg || "app check" in msg || "400" in msg || "401" in msg || "permission" in msg) {
            return false
        }
        return "closed" in msg || "reset" in msg || "timeout" in msg ||
            "network" in msg || "503" in msg || "unavailable" in msg || "websocket" in msg
    }

    private fun attemptReconnect() {
        if (manuallyStopped) return
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            handleFailure("Live connection ended after repeated reconnect attempts.")
            return
        }
        reconnectAttempts += 1
        scope.launch {
            accumulator?.flushAll()
            closeCurrentSessionOnly()
            _liveState.value = LiveVoiceState.RECONNECTING
            delay(1_200L * reconnectAttempts)
            if (!manuallyStopped) {
                connectAndRun(isReconnect = true)
            }
        }
    }

    private fun scheduleThinkingTransition() {
        thinkingTimerJob?.cancel()
        thinkingTimerJob = scope.launch {
            delay(1_500L)
            if (!manuallyStopped && _liveState.value == LiveVoiceState.LISTENING && _userCaption.value.isNotBlank()) {
                _liveState.value = LiveVoiceState.THINKING
            }
        }
    }

    private fun scheduleReturnToListening() {
        thinkingTimerJob?.cancel()
        thinkingTimerJob = scope.launch {
            delay(2_200L)
            if (!manuallyStopped && _liveState.value == LiveVoiceState.SPEAKING) {
                accumulator?.flushAll()
                _liveState.value = LiveVoiceState.LISTENING
            }
        }
    }

    private fun handleFailure(message: String) {
        accumulator?.flushAll()
        closeCurrentSessionOnly()
        _errorMessage.value = message
        _liveState.value = LiveVoiceState.ERROR
        onError(message)
    }

    private fun closeCurrentSessionOnly() {
        thinkingTimerJob?.cancel()
        thinkingTimerJob = null
        val session = activeSession
        activeSession = null
        if (session != null) {
            try {
                session.stopAudioConversation()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping audio conversation", e)
            }
            scope.launch {
                try {
                    session.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun stopInternal(resetStateToIdle: Boolean) {
        manuallyStopped = true
        thinkingTimerJob?.cancel()
        thinkingTimerJob = null
        accumulator?.flushAll()
        accumulator = null
        sessionJob?.cancel()
        sessionJob = null
        closeCurrentSessionOnly()
        _userCaption.value = ""
        _modelCaption.value = ""
        if (resetStateToIdle) {
            _errorMessage.value = null
            _liveState.value = LiveVoiceState.IDLE
        }
    }

    fun stopLiveSession() {
        stopInternal(resetStateToIdle = true)
    }

    fun destroy() {
        stopInternal(resetStateToIdle = true)
        scope.cancel()
    }
}
