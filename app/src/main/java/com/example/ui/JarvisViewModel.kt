package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.FirebaseAiRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatRepository
import com.example.data.local.ChatSessionEntity
import com.example.data.local.GroundingSourceCodec
import com.example.data.local.JarvisDatabase
import com.example.data.local.MemoryEntity
import com.example.data.local.MemoryRepository
import com.example.data.local.PreferencesStore
import com.example.data.model.AssistantCoreState
import com.example.data.model.AssistantPersonality
import com.example.data.model.DeviceVoiceInfo
import com.example.data.model.LanguageMode
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceProfiles
import com.example.data.model.VoiceSettings
import com.example.data.model.VoiceStyleOption
import com.example.data.model.detectLanguageTag
import com.example.service.BackgroundVoiceService
import com.example.voice.GeminiLiveManager
import com.example.voice.LiveTurnEvent
import com.example.voice.LiveVoiceState
import com.example.voice.TextToSpeechManager
import com.example.voice.VoiceInputManager
import com.example.voice.VoiceMatchSummary
import com.example.voice.VoicePlaybackStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JarvisUiState(
    val sessions: List<ChatSessionEntity> = emptyList(),
    val activeSessionId: Long? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val memories: List<MemoryEntity> = emptyList(),
    val draftText: String = "",
    val settings: VoiceSettings = VoiceSettings(),
    val coreState: AssistantCoreState = AssistantCoreState.IDLE,
    val isThinking: Boolean = false,
    val streamingReplyText: String = "",
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val isSpeaking: Boolean = false,
    val speakingMessageId: Long? = null,
    val liveState: LiveVoiceState = LiveVoiceState.IDLE,
    val liveUserCaption: String = "",
    val liveModelCaption: String = "",
    val isUsingSampleMode: Boolean = false,
    val statusBannerMessage: String? = null,
    val ttsReady: Boolean = false,
    val hindiTtsAvailable: Boolean = false,
    val englishTtsAvailable: Boolean = false,
    val sttAvailable: Boolean = false,
    val voiceSummary: VoiceMatchSummary = VoiceMatchSummary(),
    val voicePlaybackStatus: VoicePlaybackStatus = VoicePlaybackStatus(),
    val availableDeviceVoices: List<DeviceVoiceInfo> = emptyList(),
    val previewingVoiceId: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = JarvisDatabase.getInstance(application)
    private val preferencesStore = PreferencesStore(application)
    private val chatRepository = ChatRepository(database.chatDao())
    private val memoryRepository = MemoryRepository(database.memoryDao())
    private val aiRepository: AiRepository = FirebaseAiRepository()

    private val ttsManager = TextToSpeechManager(
        context = application,
        onVoiceNotice = { notice -> showStatusBanner(notice) },
    )
    private val voiceManager = VoiceInputManager(
        context = application,
        onFinalTranscript = { transcript -> handleVoiceResult(transcript) },
        onErrorEvent = { error -> showStatusBanner(error) },
    )
    private val geminiLiveManager = GeminiLiveManager(
        onTurnCommitted = { event -> persistLiveTurn(event) },
        onError = { error ->
            BackgroundVoiceService.stop(appContext)
            showStatusBanner(error)
        },
    )

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    private val _draftText = MutableStateFlow("")
    private val _settings = MutableStateFlow(preferencesStore.loadSettings())
    private val _isThinking = MutableStateFlow(false)
    private val _streamingReplyText = MutableStateFlow("")
    private val _statusBannerMessage = MutableStateFlow<String?>(null)

    private var backgroundServiceActive = false

    private val sessionsFlow = chatRepository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val memoriesFlow = memoryRepository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val messagesFlow = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId == null) flowOf(emptyList())
            else chatRepository.messagesForSession(sessionId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private data class VoiceSnapshot(
        val isListening: Boolean,
        val partial: String,
        val rms: Float,
        val isSpeaking: Boolean,
        val speakingId: Long?,
    )

    private data class LiveSnapshot(
        val state: LiveVoiceState,
        val userCaption: String,
        val modelCaption: String,
        val memories: List<MemoryEntity>,
    )

    private data class EngineSnapshot(
        val ttsReady: Boolean,
        val hiAvailable: Boolean,
        val enAvailable: Boolean,
        val sttAvailable: Boolean,
        val voiceSummary: VoiceMatchSummary,
        val playbackStatus: VoicePlaybackStatus,
        val deviceVoices: List<DeviceVoiceInfo>,
        val previewingVoiceId: String?,
    )

    private data class ChatSnapshot(
        val sessions: List<ChatSessionEntity>,
        val activeId: Long?,
        val messages: List<ChatMessageEntity>,
        val draft: String,
        val thinking: Boolean,
        val streamingText: String,
    )

    private val voiceSnapshotFlow = combine(
        voiceManager.isListening,
        voiceManager.partialTranscript,
        voiceManager.rmsLevel,
        ttsManager.isSpeaking,
        ttsManager.speakingMessageId,
    ) { listening, partial, rms, speaking, speakingId ->
        VoiceSnapshot(listening, partial, rms, speaking, speakingId)
    }

    private val liveSnapshotFlow = combine(
        geminiLiveManager.liveState,
        geminiLiveManager.userCaption,
        geminiLiveManager.modelCaption,
        memoriesFlow,
    ) { liveState, userCap, modelCap, memories ->
        LiveSnapshot(liveState, userCap, modelCap, memories)
    }

    private val engineSnapshotFlow = combine(
        combine(
            ttsManager.isReady,
            ttsManager.hindiAvailable,
            ttsManager.englishAvailable,
            voiceManager.isAvailable,
        ) { ttsReady, hi, en, stt -> listOf(ttsReady, hi, en, stt) },
        combine(
            ttsManager.voiceSummary,
            ttsManager.playbackStatus,
            ttsManager.availableDeviceVoices,
            ttsManager.previewingVoiceId,
        ) { summary, status, deviceVoices, previewId -> listOf<Any?>(summary, status, deviceVoices, previewId) },
    ) { flags, voiceData ->
        @Suppress("UNCHECKED_CAST")
        EngineSnapshot(
            ttsReady = flags[0],
            hiAvailable = flags[1],
            enAvailable = flags[2],
            sttAvailable = flags[3],
            voiceSummary = voiceData[0] as VoiceMatchSummary,
            playbackStatus = voiceData[1] as VoicePlaybackStatus,
            deviceVoices = voiceData[2] as List<DeviceVoiceInfo>,
            previewingVoiceId = voiceData[3] as String?,
        )
    }

    private val chatSnapshotFlow = combine(
        combine(sessionsFlow, _activeSessionId, messagesFlow) { sessions, activeId, messages ->
            Triple(sessions, activeId, messages)
        },
        combine(_draftText, _isThinking, _streamingReplyText) { draft, thinking, streaming ->
            Triple(draft, thinking, streaming)
        },
    ) { (sessions, activeId, messages), (draft, thinking, streaming) ->
        ChatSnapshot(sessions, activeId, messages, draft, thinking, streaming)
    }

    private val metaSnapshotFlow = combine(
        _settings,
        liveSnapshotFlow,
        _statusBannerMessage,
    ) { settings, live, banner ->
        Triple(settings, live, banner)
    }

    val uiState: StateFlow<JarvisUiState> = combine(
        chatSnapshotFlow,
        voiceSnapshotFlow,
        engineSnapshotFlow,
        metaSnapshotFlow,
    ) { chat, voice, engine, (settings, live, banner) ->
        val coreState = when {
            live.state == LiveVoiceState.LISTENING -> AssistantCoreState.LISTENING
            live.state == LiveVoiceState.THINKING || live.state == LiveVoiceState.CONNECTING || live.state == LiveVoiceState.RECONNECTING -> AssistantCoreState.THINKING
            live.state == LiveVoiceState.SPEAKING -> AssistantCoreState.SPEAKING
            live.state == LiveVoiceState.ERROR -> AssistantCoreState.ERROR
            voice.isListening -> AssistantCoreState.LISTENING
            chat.thinking -> AssistantCoreState.THINKING
            voice.isSpeaking -> AssistantCoreState.SPEAKING
            banner != null -> AssistantCoreState.ERROR
            else -> AssistantCoreState.IDLE
        }

        JarvisUiState(
            sessions = chat.sessions,
            activeSessionId = chat.activeId,
            messages = chat.messages,
            memories = live.memories,
            draftText = chat.draft,
            settings = settings,
            coreState = coreState,
            isThinking = chat.thinking,
            streamingReplyText = chat.streamingText,
            isListening = voice.isListening || live.state == LiveVoiceState.LISTENING,
            partialTranscript = voice.partial,
            rmsLevel = voice.rms,
            isSpeaking = voice.isSpeaking || live.state == LiveVoiceState.SPEAKING,
            speakingMessageId = voice.speakingId,
            liveState = live.state,
            liveUserCaption = live.userCaption,
            liveModelCaption = live.modelCaption,
            isUsingSampleMode = aiRepository.isUsingSampleMode,
            statusBannerMessage = banner,
            ttsReady = engine.ttsReady,
            hindiTtsAvailable = engine.hiAvailable,
            englishTtsAvailable = engine.enAvailable,
            sttAvailable = engine.sttAvailable,
            voiceSummary = engine.voiceSummary,
            voicePlaybackStatus = engine.playbackStatus,
            availableDeviceVoices = engine.deviceVoices,
            previewingVoiceId = engine.previewingVoiceId,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JarvisUiState())

    init {
        viewModelScope.launch {
            sessionsFlow.collect { sessions ->
                if (_activeSessionId.value == null && sessions.isNotEmpty()) {
                    _activeSessionId.value = sessions.first().id
                }
            }
        }

        // Stop Live Voice immediately when user taps Stop in the persistent foreground notification
        viewModelScope.launch {
            BackgroundVoiceService.stopRequestedEvents.collect {
                endLiveVoice()
            }
        }

        // Keep foreground notification status synced with Live Voice state
        viewModelScope.launch {
            geminiLiveManager.liveState.collect { liveState ->
                if (liveState == LiveVoiceState.IDLE || liveState == LiveVoiceState.ERROR) {
                    if (backgroundServiceActive) {
                        backgroundServiceActive = false
                        BackgroundVoiceService.stop(appContext)
                    }
                } else if (backgroundServiceActive) {
                    val statusText = when (liveState) {
                        LiveVoiceState.CONNECTING -> "Connecting…"
                        LiveVoiceState.RECONNECTING -> "Reconnecting…"
                        LiveVoiceState.LISTENING -> "Listening"
                        LiveVoiceState.THINKING -> "Thinking"
                        LiveVoiceState.SPEAKING -> "Speaking"
                        else -> "Active"
                    }
                    BackgroundVoiceService.updateStatus(
                        context = appContext,
                        personaName = _settings.value.personality.displayName,
                        statusLabel = statusText,
                    )
                }
            }
        }
    }

    fun updateDraftText(value: String) {
        _draftText.value = value
    }

    fun dismissStatusBanner() {
        _statusBannerMessage.value = null
    }

    fun showStatusBanner(message: String) {
        _statusBannerMessage.value = message
    }

    fun setPersonality(personality: AssistantPersonality) {
        if (_settings.value.personality == personality) return
        ttsManager.stop()
        endLiveVoice()
        val updated = _settings.value.copy(personality = personality)
        _settings.value = updated
        preferencesStore.saveSettings(updated)
        _statusBannerMessage.value = null
    }

    fun setLanguageMode(mode: LanguageMode) {
        val updated = _settings.value.copy(languageMode = mode)
        _settings.value = updated
        preferencesStore.saveSettings(updated)
        _statusBannerMessage.value = null
    }

    fun setAutoSpeak(enabled: Boolean) {
        val updated = _settings.value.copy(autoSpeakResponses = enabled)
        _settings.value = updated
        preferencesStore.saveSettings(updated)
        if (!enabled) {
            ttsManager.stop()
        }
    }

    fun setBackgroundVoiceEnabled(enabled: Boolean) {
        val updated = _settings.value.copy(backgroundVoiceEnabled = enabled)
        _settings.value = updated
        preferencesStore.saveSettings(updated)
        if (!enabled && backgroundServiceActive) {
            backgroundServiceActive = false
            BackgroundVoiceService.stop(appContext)
        }
    }

    fun setSpeechRate(persona: AssistantPersonality, rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.6f)
        val current = _settings.value
        val updated = if (persona == AssistantPersonality.MIKASA) {
            current.copy(mikasaVoiceConfig = current.mikasaVoiceConfig.copy(rate = clamped))
        } else {
            current.copy(jarvisVoiceConfig = current.jarvisVoiceConfig.copy(rate = clamped))
        }
        _settings.value = updated
        preferencesStore.saveSettings(updated)
    }

    fun setSpeechPitch(persona: AssistantPersonality, pitch: Float) {
        val clamped = pitch.coerceIn(0.6f, 1.5f)
        val current = _settings.value
        val updated = if (persona == AssistantPersonality.MIKASA) {
            current.copy(mikasaVoiceConfig = current.mikasaVoiceConfig.copy(pitch = clamped))
        } else {
            current.copy(jarvisVoiceConfig = current.jarvisVoiceConfig.copy(pitch = clamped))
        }
        _settings.value = updated
        preferencesStore.saveSettings(updated)
    }

    fun setVoiceOption(persona: AssistantPersonality, option: VoiceStyleOption) {
        val current = _settings.value
        val updatedConfig = current.voiceConfigFor(persona).copy(
            selectedVoiceId = option.id,
            voiceEngine = VoiceEngineMode.NEURAL,
            rate = option.defaultRate,
            pitch = option.defaultPitch,
        )
        val updated = if (persona == AssistantPersonality.MIKASA) {
            current.copy(mikasaVoiceConfig = updatedConfig)
        } else {
            current.copy(jarvisVoiceConfig = updatedConfig)
        }
        _settings.value = updated
        preferencesStore.saveSettings(updated)

        // If Live Voice is currently running for this character, restart seamlessly with the new voice
        if (geminiLiveManager.isActive && current.personality == persona) {
            startLiveVoice()
        }
    }

    /**
     * Switches a character's active voice between NEURAL (when deviceVoiceName == null)
     * and an explicit real on-device Android TTS voice ID (applied to BOTH previews & replies).
     */
    fun setDeviceFallbackVoice(persona: AssistantPersonality, deviceVoiceName: String?) {
        val cleanedName = deviceVoiceName?.takeIf { it.isNotBlank() }
        val current = _settings.value
        val updatedConfig = current.voiceConfigFor(persona).copy(
            deviceFallbackVoiceName = cleanedName,
            voiceEngine = if (cleanedName != null) VoiceEngineMode.DEVICE else VoiceEngineMode.NEURAL,
        )
        val updated = if (persona == AssistantPersonality.MIKASA) {
            current.copy(mikasaVoiceConfig = updatedConfig)
        } else {
            current.copy(jarvisVoiceConfig = updatedConfig)
        }
        _settings.value = updated
        preferencesStore.saveSettings(updated)
    }

    fun resetVoiceSettings(persona: AssistantPersonality) {
        val defaults = VoiceProfiles.defaultConfigFor(persona)
        val current = _settings.value
        val updated = if (persona == AssistantPersonality.MIKASA) {
            current.copy(mikasaVoiceConfig = defaults)
        } else {
            current.copy(jarvisVoiceConfig = defaults)
        }
        _settings.value = updated
        preferencesStore.saveSettings(updated)
        val isHindi = current.languageMode == LanguageMode.HINDI
        showStatusBanner(
            if (isHindi) "${persona.displayNameHi} वॉयस सेटिंग्स डिफ़ॉल्ट पर रीसेट की गईं।"
            else "${persona.displayName} voice reset to default."
        )
        if (geminiLiveManager.isActive && current.personality == persona) {
            startLiveVoice()
        }
    }

    fun addMemory(
        content: String,
        category: String = MemoryEntity.CATEGORY_PREFERENCE,
        scope: String = _settings.value.personality.id,
    ) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            try {
                memoryRepository.saveMemory(cleaned, category, personalityScope = scope)
                val isHindi = _settings.value.languageMode == LanguageMode.HINDI
                showStatusBanner(if (isHindi) "मेमोरी सहेज ली गई।" else "Saved to memory.")
            } catch (e: Exception) {
                Log.e("JarvisViewModel", "Failed to save memory", e)
                showStatusBanner("Unable to save memory right now.")
            }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteMemory(id)
        }
    }

    fun clearMemoriesForScope(scope: String) {
        viewModelScope.launch {
            memoryRepository.clearMemoriesForScope(scope)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepository.clearAllMemories()
        }
    }

    fun startNewSession() {
        ttsManager.stop()
        voiceManager.stopListening()
        endLiveVoice()
        _activeSessionId.value = null
        _draftText.value = ""
        _statusBannerMessage.value = null
    }

    fun selectSession(sessionId: Long) {
        if (_activeSessionId.value == sessionId) return
        ttsManager.stop()
        voiceManager.stopListening()
        endLiveVoice()
        _activeSessionId.value = sessionId
        _statusBannerMessage.value = null
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                ttsManager.stop()
                endLiveVoice()
                _activeSessionId.value = null
            }
            chatRepository.deleteSession(sessionId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            ttsManager.stop()
            voiceManager.stopListening()
            endLiveVoice()
            _activeSessionId.value = null
            chatRepository.clearAllSessions()
        }
    }

    fun startVoiceInput() {
        endLiveVoice()
        ttsManager.stop()
        _statusBannerMessage.value = null
        val localeTag = _settings.value.languageMode.sttLocaleTag
        voiceManager.startListening(localeTag)
    }

    fun stopVoiceInput() {
        voiceManager.stopListening()
    }

    /**
     * Starts real-time bidirectional Gemini Live voice mode.
     * Caller MUST verify RECORD_AUDIO permission is granted before calling.
     */
    fun startLiveVoice() {
        ttsManager.stop()
        voiceManager.stopListening()
        _statusBannerMessage.value = null

        viewModelScope.launch {
            val currentSettings = _settings.value
            val activePersona = currentSettings.personality
            if (_activeSessionId.value == null) {
                _activeSessionId.value = chatRepository.createSession(
                    title = "${activePersona.displayName} Live Voice",
                    languageCode = currentSettings.languageMode.code,
                    personalityId = activePersona.id,
                )
            }

            if (currentSettings.backgroundVoiceEnabled) {
                backgroundServiceActive = BackgroundVoiceService.start(
                    context = appContext,
                    personaName = activePersona.displayName,
                    statusLabel = "Connecting…",
                )
            }

            val historyPairs = messagesFlow.value.takeLast(10).map { it.isUser to it.text }
            val currentMemories = memoryRepository.getAllSnapshot()
            val selectedVoice = currentSettings.voiceOptionFor(activePersona)

            geminiLiveManager.startLiveSession(
                personality = activePersona,
                languageMode = currentSettings.languageMode,
                voiceOption = selectedVoice,
                history = historyPairs,
                memories = currentMemories,
            )
        }
    }

    fun endLiveVoice() {
        geminiLiveManager.stopLiveSession()
        if (backgroundServiceActive) {
            backgroundServiceActive = false
            BackgroundVoiceService.stop(appContext)
        }
    }

    private fun persistLiveTurn(event: LiveTurnEvent) {
        viewModelScope.launch {
            val currentSettings = _settings.value
            val isFirstMessage = _activeSessionId.value == null || messagesFlow.value.isEmpty()
            val sessionId = _activeSessionId.value ?: chatRepository.createSession(
                title = event.text.take(38),
                languageCode = currentSettings.languageMode.code,
                personalityId = event.personality.id,
            ).also { _activeSessionId.value = it }

            val langTag = detectLanguageTag(event.text, currentSettings.languageMode)
            chatRepository.addMessage(
                sessionId = sessionId,
                isUser = event.isUser,
                text = event.text,
                languageTag = langTag,
                personalityId = event.personality.id,
                isSampleResponse = false,
                updateTitleIfFirst = isFirstMessage && event.isUser,
            )

            if (event.isUser) {
                val detected = MemoryRepository.detectExplicitMemoryCommand(event.text)
                if (detected != null) {
                    memoryRepository.saveMemory(
                        content = detected.content,
                        category = detected.category,
                        personalityScope = event.personality.id,
                    )
                    showStatusBanner(
                        if (currentSettings.languageMode == LanguageMode.HINDI) {
                            "${event.personality.displayNameHi} मेमोरी में सहेजा गया: ${detected.content.take(40)}"
                        } else {
                            "Saved to ${event.personality.displayName} memory: ${detected.content.take(40)}"
                        }
                    )
                }
            }
        }
    }

    fun toggleSpeakMessage(message: ChatMessageEntity) {
        if (ttsManager.speakingMessageId.value == message.id && ttsManager.isSpeaking.value) {
            ttsManager.stop()
            return
        }
        endLiveVoice()
        val currentSettings = _settings.value
        val persona = AssistantPersonality.fromId(message.personalityId)
        val voiceConfig = currentSettings.voiceConfigFor(persona)
        ttsManager.speak(
            text = message.text,
            languageTag = message.languageTag,
            personality = persona,
            messageId = message.id,
            speechRate = voiceConfig.rate,
            speechPitch = voiceConfig.pitch,
            voiceOption = VoiceProfiles.resolveFor(persona, voiceConfig.selectedVoiceId),
            voiceEngine = voiceConfig.voiceEngine,
            preferredDeviceVoiceName = voiceConfig.deviceFallbackVoiceName,
        )
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun testVoiceOutput(persona: AssistantPersonality = _settings.value.personality) {
        val currentSettings = _settings.value
        val config = currentSettings.voiceConfigFor(persona)
        if (config.voiceEngine == VoiceEngineMode.DEVICE && !config.deviceFallbackVoiceName.isNullOrBlank()) {
            val matched = ttsManager.availableDeviceVoices.value
                .firstOrNull { it.name == config.deviceFallbackVoiceName }
            if (matched != null) {
                previewDeviceVoice(persona, matched)
                return
            }
            showStatusBanner("Selected device voice '${config.deviceFallbackVoiceName}' is unavailable on this device.")
            return
        }
        val option = currentSettings.voiceOptionFor(persona)
        previewNeuralVoice(persona, option, previewTag = "${persona.id}:active")
    }

    fun previewNeuralVoice(
        persona: AssistantPersonality,
        voiceOption: VoiceStyleOption,
        previewTag: String = "${persona.id}:${voiceOption.id}",
    ) {
        endLiveVoice()
        val currentSettings = _settings.value
        val voiceConfig = currentSettings.voiceConfigFor(persona)
        val isHindi = currentSettings.languageMode == LanguageMode.HINDI
        val text = when (persona) {
            AssistantPersonality.JARVIS ->
                if (isHindi) "नमस्ते। मैं जार्विस हूँ... यह ${voiceOption.labelHi} आवाज़ है। आज मैं आपकी क्या सहायता करूँ?"
                else "Good day. I am Jarvis... This is the ${voiceOption.labelEn} voice. How may I assist you?"
            AssistantPersonality.MIKASA ->
                if (isHindi) "नमस्ते... मैं मीकासा हूँ। यह ${voiceOption.labelHi} आवाज़ है... मैं हमेशा तुम्हारे साथ हूँ।"
                else "Hey... I'm Mikasa. This is the ${voiceOption.labelEn} voice... I'll stay right here beside you."
        }
        ttsManager.speak(
            text = text,
            languageTag = if (isHindi) "hi-IN" else "en-US",
            personality = persona,
            messageId = null,
            speechRate = if (voiceConfig.selectedVoiceId == voiceOption.id && voiceConfig.voiceEngine == VoiceEngineMode.NEURAL) voiceConfig.rate else voiceOption.defaultRate,
            speechPitch = if (voiceConfig.selectedVoiceId == voiceOption.id && voiceConfig.voiceEngine == VoiceEngineMode.NEURAL) voiceConfig.pitch else voiceOption.defaultPitch,
            voiceOption = voiceOption,
            voiceEngine = VoiceEngineMode.NEURAL,
            preferredDeviceVoiceName = voiceConfig.deviceFallbackVoiceName,
            previewTag = previewTag,
        )
    }

    fun previewDeviceVoice(persona: AssistantPersonality, deviceVoice: DeviceVoiceInfo) {
        endLiveVoice()
        val currentSettings = _settings.value
        val voiceConfig = currentSettings.voiceConfigFor(persona)
        val isHindi = deviceVoice.localeTag.startsWith("hi")
        val text = when (persona) {
            AssistantPersonality.JARVIS ->
                if (isHindi) "नमस्ते, मैं जार्विस हूँ। यह मेरी डिवाइस आवाज़ है।" else "Good day. I am Jarvis. This is my device voice."
            AssistantPersonality.MIKASA ->
                if (isHindi) "नमस्ते, मैं मीकासा हूँ। मैं हमेशा तुम्हारे साथ हूँ।" else "Hey, I'm Mikasa. I'll stay right here beside you."
        }
        ttsManager.previewDeviceVoice(
            text = text,
            deviceVoice = deviceVoice,
            personality = persona,
            speechRate = voiceConfig.rate,
            speechPitch = voiceConfig.pitch,
        )
    }

    fun sendCurrentDraft() {
        val text = _draftText.value.trim()
        if (text.isEmpty() || _isThinking.value) return
        _draftText.value = ""
        sendMessage(text)
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isThinking.value) return

        endLiveVoice()
        ttsManager.stop()
        voiceManager.stopListening()
        _statusBannerMessage.value = null

        viewModelScope.launch {
            val currentSettings = _settings.value
            val activePersona = currentSettings.personality
            val isFirstMessage = _activeSessionId.value == null || messagesFlow.value.isEmpty()
            val sessionId = _activeSessionId.value ?: chatRepository.createSession(
                title = text.take(38),
                languageCode = currentSettings.languageMode.code,
                personalityId = activePersona.id,
            ).also { newId ->
                _activeSessionId.value = newId
            }

            // Detect explicit memory save command ("Remember that..." / "याद रखो..." / "yaad rakhna...")
            val detectedMemory = MemoryRepository.detectExplicitMemoryCommand(text)
            if (detectedMemory != null) {
                memoryRepository.saveMemory(
                    content = detectedMemory.content,
                    category = detectedMemory.category,
                    personalityScope = activePersona.id,
                )
                showStatusBanner(
                    if (currentSettings.languageMode == LanguageMode.HINDI) {
                        "${activePersona.displayNameHi} मेमोरी में सहेजा गया: ${detectedMemory.content.take(40)}"
                    } else {
                        "Saved to ${activePersona.displayName} memory: ${detectedMemory.content.take(40)}"
                    }
                )
            }

            val userLangTag = detectLanguageTag(text, currentSettings.languageMode)
            chatRepository.addMessage(
                sessionId = sessionId,
                isUser = true,
                text = text,
                languageTag = userLangTag,
                personalityId = activePersona.id,
                isSampleResponse = false,
                updateTitleIfFirst = isFirstMessage,
            )

            _isThinking.value = true
            _streamingReplyText.value = ""
            try {
                // Exclude the just-inserted user message from prior history so startChat sends it once
                val historyPairs = messagesFlow.value
                    .dropLast(1)
                    .takeLast(20)
                    .map { it.isUser to it.text }
                val savedMemories = memoryRepository.getAllSnapshot()

                val reply = aiRepository.generateReply(
                    userPrompt = text,
                    personality = activePersona,
                    languageMode = currentSettings.languageMode,
                    history = historyPairs,
                    memories = savedMemories,
                    onStreamChunk = { partial ->
                        _streamingReplyText.value = partial
                    },
                )
                _streamingReplyText.value = ""
                val savedMessageId = chatRepository.addMessage(
                    sessionId = sessionId,
                    isUser = false,
                    text = reply.text,
                    languageTag = reply.languageTag,
                    personalityId = reply.personality.id,
                    isSampleResponse = reply.isSample,
                    sourcesJson = GroundingSourceCodec.encode(reply.sources),
                    updateTitleIfFirst = false,
                )

                if (currentSettings.autoSpeakResponses) {
                    val voiceConfig = currentSettings.voiceConfigFor(reply.personality)
                    ttsManager.speak(
                        text = reply.text,
                        languageTag = reply.languageTag,
                        personality = reply.personality,
                        messageId = savedMessageId,
                        speechRate = voiceConfig.rate,
                        speechPitch = voiceConfig.pitch,
                        voiceOption = VoiceProfiles.resolveFor(reply.personality, voiceConfig.selectedVoiceId),
                        voiceEngine = voiceConfig.voiceEngine,
                        preferredDeviceVoiceName = voiceConfig.deviceFallbackVoiceName,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("JarvisViewModel", "Failed to generate live Gemini reply", e)
                showStatusBanner(e.localizedMessage ?: "Unable to reach Gemini AI. Please try again.")
            } finally {
                _streamingReplyText.value = ""
                _isThinking.value = false
            }
        }
    }

    private fun handleVoiceResult(transcript: String) {
        if (transcript.isBlank()) return
        sendMessage(transcript)
    }

    override fun onCleared() {
        super.onCleared()
        endLiveVoice()
        geminiLiveManager.destroy()
        voiceManager.destroy()
        ttsManager.destroy()
    }
}
