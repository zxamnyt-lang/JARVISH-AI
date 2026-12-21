package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidVoice
import android.util.Log
import com.example.data.model.AssistantPersonality
import com.example.data.model.DeviceVoiceInfo
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceProfiles
import com.example.data.model.VoiceStyleOption
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice as GeminiVoice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceTtsManager"
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private const val PRIMARY_TTS_TIMEOUT_MS = 18_000L
private const val FALLBACK_TTS_TIMEOUT_MS = 22_000L
private const val MAX_CACHE_ENTRIES = 20

private val PCM_RATE_REGEX = Regex("""rate=(\d+)""", RegexOption.IGNORE_CASE)
private val TRANSIENT_HTTP_REGEX = Regex("""\b(?:429|503|504)\b""")
private val NON_TRANSIENT_HTTP_REGEX = Regex("""\b(?:400|401|403)\b""")

enum class ActiveVoiceEngine {
    NONE,
    GEMINI_NEURAL,
    DEVICE_TTS,
    UNAVAILABLE,
}

data class VoicePlaybackStatus(
    val persona: AssistantPersonality? = null,
    val engine: ActiveVoiceEngine = ActiveVoiceEngine.NONE,
    val requestedVoiceLabel: String = "",
    val actualVoiceId: String = "",
    val actualVoiceLabel: String = "",
    val isFallback: Boolean = false,
    val noticeMessage: String? = null,
)

data class VoiceMatchSummary(
    val jarvisVoiceName: String = "Charon • Cinematic AI",
    val mikasaVoiceName: String = "Leda • Young Girl",
    val hasDistinctEnglishVoices: Boolean = true,
    val hasDistinctHindiVoices: Boolean = true,
    val usingNeuralStudioVoices: Boolean = true,
)

private data class CachedAudio(
    val bytes: ByteArray,
    val mimeType: String,
)

/**
 * Dual-engine expressive TTS system that ALWAYS changes the real TTS voice ID
 * (never just pitch/speed) and reports honestly when a requested voice fails
 * or is unavailable instead of pretending it changed.
 *
 * 1. NEURAL mode: Gemini 3.8 Flash TTS via Firebase AI Logic using official
 *    `SpeechConfig(voice = Voice(voiceName), languageCode = bcp47)` and
 *    `TextPart(verbatimText, SpeechMetadata(style = ...))`.
 * 2. DEVICE mode: Explicit user-selected `android.speech.tts.Voice` from
 *    `TextToSpeech.voices` used identically for both previews and AI replies.
 */
class TextToSpeechManager(
    context: Context,
    private val onVoiceNotice: (String) -> Unit = {},
) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var androidTts: TextToSpeech? = TextToSpeech(appContext, this)
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var activeTempFile: File? = null
    private var synthesisJob: Job? = null

    private val modelCacheLock = Any()
    private val primaryTtsModels = mutableMapOf<String, GenerativeModel>()
    private val fallbackTtsModels = mutableMapOf<String, GenerativeModel>()

    private val audioCache = object : LinkedHashMap<String, CachedAudio>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedAudio>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    private val _isReady = MutableStateFlow(true)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private var androidTtsReady = false

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _previewingVoiceId = MutableStateFlow<String?>(null)
    val previewingVoiceId: StateFlow<String?> = _previewingVoiceId.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _hindiAvailable = MutableStateFlow(true)
    val hindiAvailable: StateFlow<Boolean> = _hindiAvailable.asStateFlow()

    private val _englishAvailable = MutableStateFlow(true)
    val englishAvailable: StateFlow<Boolean> = _englishAvailable.asStateFlow()

    private val _voiceSummary = MutableStateFlow(VoiceMatchSummary())
    val voiceSummary: StateFlow<VoiceMatchSummary> = _voiceSummary.asStateFlow()

    private val _playbackStatus = MutableStateFlow(VoicePlaybackStatus())
    val playbackStatus: StateFlow<VoicePlaybackStatus> = _playbackStatus.asStateFlow()

    private val _availableDeviceVoices = MutableStateFlow<List<DeviceVoiceInfo>>(emptyList())
    val availableDeviceVoices: StateFlow<List<DeviceVoiceInfo>> = _availableDeviceVoices.asStateFlow()

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateTtsModels(voiceName: String, languageCode: String): Pair<GenerativeModel, GenerativeModel> {
        val cacheKey = "$voiceName|$languageCode"
        synchronized(modelCacheLock) {
            val primary = primaryTtsModels.getOrPut(cacheKey) {
                Firebase.ai.generativeModel(
                    modelName = PRIMARY_TTS_MODEL,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(
                            voice = GeminiVoice(voiceName),
                            languageCode = languageCode,
                        )
                    },
                )
            }
            val fallback = fallbackTtsModels.getOrPut(cacheKey) {
                Firebase.ai.generativeModel(
                    modelName = FALLBACK_TTS_MODEL,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(
                            voice = GeminiVoice(voiceName),
                            languageCode = languageCode,
                        )
                    },
                )
            }
            return primary to fallback
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            androidTtsReady = false
            _availableDeviceVoices.value = emptyList()
            return
        }

        val engine = androidTts ?: return
        androidTtsReady = true

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { _isSpeaking.value = true }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    _isSpeaking.value = false
                    _speakingMessageId.value = null
                    _previewingVoiceId.value = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    _isSpeaking.value = false
                    _speakingMessageId.value = null
                    _previewingVoiceId.value = null
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    _isSpeaking.value = false
                    _speakingMessageId.value = null
                    _previewingVoiceId.value = null
                }
            }
        })

        // Publish only real on-device voices actually installed/supported by this Android device
        val realVoices = queryDeviceVoices(engine)
        _availableDeviceVoices.value = realVoices

        val hiSupport = engine.isLanguageAvailable(Locale("hi", "IN"))
        val enSupport = engine.isLanguageAvailable(Locale.US)
        _hindiAvailable.value = true // Gemini Neural TTS supports Hindi natively
        _englishAvailable.value = true

        Log.d(
            TAG,
            "Local TTS ready (en=${enSupport >= TextToSpeech.LANG_AVAILABLE}, hi=${hiSupport >= TextToSpeech.LANG_AVAILABLE}, deviceVoices=${realVoices.size})"
        )
    }

    private fun queryDeviceVoices(engine: TextToSpeech): List<DeviceVoiceInfo> {
        val rawVoices = try {
            engine.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        return rawVoices
            .filter { v ->
                val lang = v.locale.language.lowercase(Locale.ROOT)
                lang == "en" || lang == "hi"
            }
            .map { v ->
                val genderInt = classifyAndroidVoiceGender(v)
                val gender = when (genderInt) {
                    1 -> VoiceGender.MALE
                    -1 -> VoiceGender.FEMALE
                    else -> null
                }
                DeviceVoiceInfo(
                    name = v.name,
                    displayName = buildFriendlyDeviceVoiceName(v),
                    localeTag = v.locale.toLanguageTag(),
                    isNetwork = v.isNetworkConnectionRequired,
                    gender = gender,
                )
            }
            .sortedWith(
                compareBy<DeviceVoiceInfo> { it.isNetwork }
                    .thenBy { if (it.localeTag.startsWith("en")) 0 else 1 }
                    .thenBy { it.displayName }
            )
    }

    private fun buildFriendlyDeviceVoiceName(voice: AndroidVoice): String {
        val localeLabel = voice.locale.toLanguageTag().uppercase(Locale.ROOT)
        val shortName = voice.name
            .removePrefix("en-us-x-")
            .removePrefix("en-gb-x-")
            .removePrefix("en-in-x-")
            .removePrefix("hi-in-x-")
            .replace("-local", "")
            .replace("-network", "")
            .replace("_", " ")
            .replace("-", " ")
            .trim()
            .replaceFirstChar { it.uppercase() }
        return "$shortName ($localeLabel)"
    }

    /**
     * Unified speech synthesis entry point used by BOTH Preview buttons and actual AI replies.
     * Guarantees identical voice engine, voice ID, speed, and pitch behavior.
     */
    fun speak(
        text: String,
        languageTag: String,
        personality: AssistantPersonality,
        messageId: Long?,
        speechRate: Float,
        speechPitch: Float,
        voiceOption: VoiceStyleOption = VoiceProfiles.defaultOptionFor(personality),
        voiceEngine: VoiceEngineMode = VoiceEngineMode.NEURAL,
        preferredDeviceVoiceName: String? = null,
        previewTag: String? = null,
    ) {
        if (text.isBlank()) return
        stop()

        _speakingMessageId.value = messageId
        _previewingVoiceId.value = previewTag
        _isSpeaking.value = true

        // If the user explicitly selected a real on-device Android TTS voice, use THAT exact voice
        if (voiceEngine == VoiceEngineMode.DEVICE && !preferredDeviceVoiceName.isNullOrBlank()) {
            speakWithDeviceVoice(
                rawText = text,
                languageTag = languageTag,
                personality = personality,
                requestedVoiceName = preferredDeviceVoiceName,
                desiredGender = voiceOption.gender,
                userRate = speechRate,
                userPitch = speechPitch,
                isStrictDeviceSelection = true,
                fallbackReasonPrefix = null,
            )
            return
        }

        synthesisJob = scope.launch {
            val neuralPrepared = SpeechTextProcessor.prepareForSpeech(
                rawText = text,
                languageTag = languageTag,
                forNeuralTts = true,
            )
            val bcp47Lang = SpeechTextProcessor.resolveBcp47LanguageCode(languageTag, neuralPrepared)
            val styleMeta = SpeechTextProcessor.buildSpeechStyleMetadata(personality, voiceOption)
            val cacheKey = "${voiceOption.id}|${voiceOption.providerVoiceName}|$bcp47Lang|$styleMeta|$neuralPrepared"
            val requestedLabel = "${voiceOption.providerVoiceName} (${voiceOption.labelEn})"

            var failureReason: String? = null
            val audio = try {
                val cached = synchronized(audioCache) { audioCache[cacheKey] }
                if (cached != null) {
                    cached
                } else {
                    val generated = synthesizeWithGemini(
                        preparedText = neuralPrepared,
                        languageCode = bcp47Lang,
                        styleMetadata = styleMeta,
                        voiceOption = voiceOption,
                    )
                    if (generated != null) {
                        synchronized(audioCache) { audioCache[cacheKey] = generated }
                    } else {
                        failureReason = "Gemini TTS returned no audio for ${voiceOption.providerVoiceName}."
                    }
                    generated
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failureReason = describeTtsFailure(e, voiceOption.providerVoiceName)
                Log.w(TAG, "Gemini neural TTS failed for ${voiceOption.providerVoiceName}: $failureReason", e)
                null
            }

            if (!isActive) return@launch

            if (audio != null && audio.bytes.isNotEmpty()) {
                val summaryLabel = "${voiceOption.providerVoiceName} • ${voiceOption.labelEn}"
                _voiceSummary.value = _voiceSummary.value.let { current ->
                    if (personality == AssistantPersonality.MIKASA) {
                        current.copy(mikasaVoiceName = summaryLabel, usingNeuralStudioVoices = true)
                    } else {
                        current.copy(jarvisVoiceName = summaryLabel, usingNeuralStudioVoices = true)
                    }
                }
                _playbackStatus.value = VoicePlaybackStatus(
                    persona = personality,
                    engine = ActiveVoiceEngine.GEMINI_NEURAL,
                    requestedVoiceLabel = requestedLabel,
                    actualVoiceId = voiceOption.providerVoiceName,
                    actualVoiceLabel = summaryLabel,
                    isFallback = false,
                    noticeMessage = null,
                )
                playAudioBytes(
                    audio = audio,
                    voiceOption = voiceOption,
                    userRate = speechRate,
                    userPitch = speechPitch,
                )
            } else {
                val reason = failureReason ?: "Neural voice ${voiceOption.providerVoiceName} is unavailable right now."
                speakWithDeviceVoice(
                    rawText = text,
                    languageTag = languageTag,
                    personality = personality,
                    requestedVoiceName = preferredDeviceVoiceName,
                    desiredGender = voiceOption.gender,
                    userRate = speechRate,
                    userPitch = speechPitch,
                    isStrictDeviceSelection = false,
                    fallbackReasonPrefix = "$requestedLabel unavailable ($reason).",
                )
            }
        }
    }

    /**
     * Previews a real on-device Android TTS voice directly so the user hears that exact voice ID.
     */
    fun previewDeviceVoice(
        text: String,
        deviceVoice: DeviceVoiceInfo,
        personality: AssistantPersonality,
        speechRate: Float,
        speechPitch: Float,
    ) {
        if (text.isBlank()) return
        stop()
        val engine = androidTts
        if (engine == null || !androidTtsReady) {
            emitUnavailableStatus(
                persona = personality,
                requestedLabel = deviceVoice.displayName,
                notice = "Android Text-to-Speech is not ready on this device, so '${deviceVoice.displayName}' cannot be played right now.",
            )
            return
        }

        val matched = try {
            engine.voices?.firstOrNull { it.name == deviceVoice.name }
        } catch (_: Exception) {
            null
        }
        if (matched == null) {
            emitUnavailableStatus(
                persona = personality,
                requestedLabel = deviceVoice.displayName,
                notice = "Voice '${deviceVoice.displayName}' is no longer installed on this device.",
            )
            return
        }

        _previewingVoiceId.value = "device:${deviceVoice.name}"
        _isSpeaking.value = true

        try {
            engine.voice = matched
        } catch (_: Exception) {
            engine.setLanguage(matched.locale)
        }
        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.6f))
        engine.setPitch(speechPitch.coerceIn(0.6f, 1.5f))

        _playbackStatus.value = VoicePlaybackStatus(
            persona = personality,
            engine = ActiveVoiceEngine.DEVICE_TTS,
            requestedVoiceLabel = deviceVoice.displayName,
            actualVoiceId = matched.name,
            actualVoiceLabel = "${deviceVoice.displayName} (Device)",
            isFallback = false,
            noticeMessage = null,
        )

        val prepared = SpeechTextProcessor.prepareForSpeech(
            rawText = text,
            languageTag = deviceVoice.localeTag,
            forNeuralTts = false,
        )
        engine.speak(prepared, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    private fun describeTtsFailure(e: Exception, voiceName: String): String {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase(Locale.ROOT)
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException -> "request timed out"
            e is QuotaExceededException || "429" in lower || "quota" in lower -> "rate limit reached"
            "app check" in lower || "403" in lower -> "Firebase App Check rejected the request"
            "401" in lower -> "authentication error"
            "voice" in lower && ("not found" in lower || "invalid" in lower || "unsupported" in lower) ->
                "voice ID '$voiceName' was rejected by the backend"
            "unable to resolve host" in lower || "network" in lower || "connection" in lower -> "no internet connection"
            msg.isNotBlank() -> msg.take(90)
            else -> "service unavailable"
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                msg.contains("unavailable") ||
                msg.contains("overloaded") ||
                msg.contains("quota") ||
                msg.contains("deadline exceeded")
        }
        return false
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeWithGemini(
        preparedText: String,
        languageCode: String,
        styleMetadata: String,
        voiceOption: VoiceStyleOption,
    ): CachedAudio? = withContext(Dispatchers.IO) {
        val (primary, fallback) = getOrCreateTtsModels(voiceOption.providerVoiceName, languageCode)

        // Official Gemini 3.8 Flash TTS format: verbatim transcript + SpeechMetadata(style = ...)
        val prompt = content {
            text(
                text = preparedText,
                speechMetadata = SpeechMetadata(style = styleMetadata),
            )
        }

        suspend fun requestFrom(model: GenerativeModel): CachedAudio? {
            val response = model.generateContent(prompt)
            val audioPart = response.candidates
                .asSequence()
                .flatMap { it.content.parts.asSequence() }
                .filterIsInstance<InlineDataPart>()
                .firstOrNull { it.inlineData.isNotEmpty() }
                ?: return null
            return CachedAudio(
                bytes = audioPart.inlineData,
                mimeType = audioPart.mimeType.ifBlank { "audio/wav" },
            )
        }

        try {
            return@withContext withTimeout(PRIMARY_TTS_TIMEOUT_MS) { requestFrom(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary TTS ($PRIMARY_TTS_MODEL) timed out for ${voiceOption.providerVoiceName}; trying lite TTS")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary TTS ($PRIMARY_TTS_MODEL) transient failure; trying lite TTS", e)
        }

        return@withContext withTimeout(FALLBACK_TTS_TIMEOUT_MS) { requestFrom(fallback) }
    }

    private suspend fun playAudioBytes(
        audio: CachedAudio,
        voiceOption: VoiceStyleOption,
        userRate: Float,
        userPitch: Float,
    ) {
        val isWavOrEncoded = isRiffWav(audio.bytes) ||
            audio.mimeType.contains("wav", ignoreCase = true) ||
            audio.mimeType.contains("mpeg", ignoreCase = true) ||
            audio.mimeType.contains("mp3", ignoreCase = true) ||
            audio.mimeType.contains("ogg", ignoreCase = true) ||
            audio.mimeType.contains("mp4", ignoreCase = true)

        // Keep neural timbre faithful — only apply subtle modulation if user deviates from preset default
        val basePitch = voiceOption.defaultPitch
        val relativePitch = (1.0f + ((userPitch - basePitch) * 0.45f)).coerceIn(0.82f, 1.22f)
        val clampedRate = userRate.coerceIn(0.65f, 1.55f)

        if (isWavOrEncoded) {
            playWithMediaPlayer(audio, clampedRate, relativePitch)
        } else {
            val sampleRate = PCM_RATE_REGEX.find(audio.mimeType)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.coerceIn(8000, 48000)
                ?: 24000
            playRawPcmWithAudioTrack(audio.bytes, sampleRate, clampedRate, relativePitch)
        }
    }

    private suspend fun playWithMediaPlayer(
        audio: CachedAudio,
        rate: Float,
        pitch: Float,
    ) {
        val ext = when {
            audio.mimeType.contains("mpeg", ignoreCase = true) || audio.mimeType.contains("mp3", ignoreCase = true) -> ".mp3"
            audio.mimeType.contains("ogg", ignoreCase = true) -> ".ogg"
            else -> ".wav"
        }

        val tempFile = withContext(Dispatchers.IO) {
            File.createTempFile("jarvis_tts_", ext, appContext.cacheDir).apply {
                writeBytes(audio.bytes)
            }
        }
        activeTempFile = tempFile

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .build()
            )
            setDataSource(tempFile.absolutePath)
            setOnCompletionListener {
                mainHandler.post {
                    releasePlaybackResources()
                    _isSpeaking.value = false
                    _speakingMessageId.value = null
                    _previewingVoiceId.value = null
                }
            }
            setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                mainHandler.post {
                    releasePlaybackResources()
                    _isSpeaking.value = false
                    _speakingMessageId.value = null
                    _previewingVoiceId.value = null
                    onVoiceNotice("Audio playback failed on this device (error $what).")
                }
                true
            }
            prepare()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    playbackParams = PlaybackParams()
                        .setSpeed(rate)
                        .setPitch(pitch)
                } catch (e: Exception) {
                    Log.w(TAG, "PlaybackParams not supported on this device", e)
                }
            }
            start()
        }
        mediaPlayer = player
    }

    private suspend fun playRawPcmWithAudioTrack(
        pcmBytes: ByteArray,
        sampleRateHz: Int,
        rate: Float,
        pitch: Float,
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRateHz)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && (rate != 1.0f || pitch != 1.0f)) {
                try {
                    track.playbackParams = PlaybackParams()
                        .setSpeed(rate)
                        .setPitch(pitch)
                } catch (_: Exception) {
                }
            }
            track.play()
            var offset = 0
            while (offset < pcmBytes.size && isActive) {
                val len = (pcmBytes.size - offset).coerceAtMost(minBuf)
                val written = track.write(pcmBytes, offset, len)
                if (written <= 0) break
                offset += written
            }
        } finally {
            mainHandler.post {
                releasePlaybackResources()
                _isSpeaking.value = false
                _speakingMessageId.value = null
                _previewingVoiceId.value = null
            }
        }
    }

    private fun isRiffWav(bytes: ByteArray): Boolean {
        return bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
    }

    private fun emitUnavailableStatus(
        persona: AssistantPersonality,
        requestedLabel: String,
        notice: String,
    ) {
        _isSpeaking.value = false
        _speakingMessageId.value = null
        _previewingVoiceId.value = null
        _playbackStatus.value = VoicePlaybackStatus(
            persona = persona,
            engine = ActiveVoiceEngine.UNAVAILABLE,
            requestedVoiceLabel = requestedLabel,
            actualVoiceId = "",
            actualVoiceLabel = "Unavailable",
            isFallback = true,
            noticeMessage = notice,
        )
        onVoiceNotice(notice)
    }

    private fun speakWithDeviceVoice(
        rawText: String,
        languageTag: String,
        personality: AssistantPersonality,
        requestedVoiceName: String?,
        desiredGender: VoiceGender,
        userRate: Float,
        userPitch: Float,
        isStrictDeviceSelection: Boolean,
        fallbackReasonPrefix: String?,
    ) {
        val engine = androidTts
        if (engine == null || !androidTtsReady) {
            val notice = buildString {
                if (!fallbackReasonPrefix.isNullOrBlank()) append(fallbackReasonPrefix).append(' ')
                append("No local Android Text-to-Speech engine is ready on this device.")
            }
            emitUnavailableStatus(personality, requestedVoiceName.orEmpty(), notice)
            return
        }

        val desiredLocale = when {
            languageTag.startsWith("hi") -> Locale("hi", "IN")
            languageTag.equals("en-IN", ignoreCase = true) -> Locale("en", "IN")
            else -> Locale.US
        }

        val explicitVoice = requestedVoiceName?.takeIf { it.isNotBlank() }?.let { wantedName ->
            try {
                engine.voices?.firstOrNull { it.name == wantedName }
            } catch (_: Exception) {
                null
            }
        }

        val missingExplicitVoice = !requestedVoiceName.isNullOrBlank() && explicitVoice == null
        val chosenVoice = explicitVoice ?: selectStrictGenderVoice(engine, desiredLocale, desiredGender)

        if (chosenVoice != null) {
            try {
                engine.voice = chosenVoice
                Log.d(TAG, "Device TTS voice selected for ${personality.displayName}: ${chosenVoice.name}")
            } catch (_: Exception) {
                engine.setLanguage(desiredLocale)
            }
        } else {
            val result = engine.setLanguage(desiredLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallbackLocale = if (desiredLocale.language == "en") Locale.US else Locale("en", "IN")
                val fb = engine.setLanguage(fallbackLocale)
                if (fb == TextToSpeech.LANG_MISSING_DATA || fb == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.getDefault())
                }
            }
        }

        // Respect the user's pitch and speed directly when using a real device voice
        val effectivePitch = if (isStrictDeviceSelection) {
            userPitch.coerceIn(0.6f, 1.5f)
        } else if (desiredGender == VoiceGender.MALE) {
            userPitch.coerceIn(0.65f, 1.02f)
        } else {
            userPitch.coerceIn(0.95f, 1.40f)
        }
        val effectiveRate = userRate.coerceIn(0.6f, 1.6f)

        engine.setSpeechRate(effectiveRate)
        engine.setPitch(effectivePitch)

        val actualLabel = chosenVoice?.let { buildFriendlyDeviceVoiceName(it) } ?: "System default (${desiredLocale.toLanguageTag()})"
        val notice = when {
            !fallbackReasonPrefix.isNullOrBlank() ->
                "$fallbackReasonPrefix Using device voice '$actualLabel' instead."
            missingExplicitVoice ->
                "Selected device voice '$requestedVoiceName' is not installed on this device. Using '$actualLabel' instead."
            else -> null
        }

        _voiceSummary.value = _voiceSummary.value.let { current ->
            val label = "$actualLabel (Device)"
            if (personality == AssistantPersonality.MIKASA) {
                current.copy(mikasaVoiceName = label, usingNeuralStudioVoices = false)
            } else {
                current.copy(jarvisVoiceName = label, usingNeuralStudioVoices = false)
            }
        }
        _playbackStatus.value = VoicePlaybackStatus(
            persona = personality,
            engine = ActiveVoiceEngine.DEVICE_TTS,
            requestedVoiceLabel = if (isStrictDeviceSelection) requestedVoiceName.orEmpty() else fallbackReasonPrefix.orEmpty(),
            actualVoiceId = chosenVoice?.name ?: desiredLocale.toLanguageTag(),
            actualVoiceLabel = actualLabel,
            isFallback = notice != null,
            noticeMessage = notice,
        )
        if (notice != null) {
            onVoiceNotice(notice)
        }

        val prepared = SpeechTextProcessor.prepareForSpeech(
            rawText = rawText,
            languageTag = languageTag,
            forNeuralTts = false,
        )
        engine.speak(prepared, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    private fun classifyAndroidVoiceGender(voice: AndroidVoice): Int {
        val maleTokens = listOf(
            "#male", "-male", "_male", " male",
            "en-us-x-iom", "en-us-x-iol", "en-us-x-iog", "en-us-x-tpd",
            "en-gb-x-gbg", "en-gb-x-rjs", "en-gb-x-gbd",
            "en-in-x-enc", "en-in-x-end", "en-in-x-ene",
            "hi-in-x-hib", "hi-in-x-hid", "hi-in-x-hie",
            "daniel", "rishi", "david", "alex", "thomas", "arthur", "oliver",
            "james", "fred", "brian", "matthew", "joey", "george", "marcus",
        )
        val femaleTokens = listOf(
            "#female", "-female", "_female", " female",
            "en-us-x-sfg", "en-us-x-iob", "en-us-x-tpc", "en-us-x-tpf", "en-us-x-sfb",
            "en-gb-x-gba", "en-gb-x-gbc", "en-gb-x-fis",
            "en-in-x-ena", "en-in-x-enb", "en-in-x-ahp",
            "hi-in-x-hia", "hi-in-x-hic", "hi-in-x-cfn",
            "samantha", "lekha", "veena", "karen", "tessa", "moira", "zira",
            "aria", "jenny", "raveena", "aditi", "kajal", "priya", "neha", "ananya",
        )
        val combined = "${voice.name} ${voice.features?.joinToString(" ").orEmpty()}".lowercase(Locale.ROOT)
        val isExplicitMale = maleTokens.any { it in combined } && !combined.contains("female")
        val isExplicitFemale = femaleTokens.any { it in combined }
        return when {
            isExplicitMale && !isExplicitFemale -> 1
            isExplicitFemale && !isExplicitMale -> -1
            else -> 0
        }
    }

    private fun selectStrictGenderVoice(
        engine: TextToSpeech,
        locale: Locale,
        desiredGender: VoiceGender,
    ): AndroidVoice? {
        val allVoices = try {
            engine.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (allVoices.isEmpty()) return null

        val exactLocale = allVoices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true) &&
                it.locale.country.equals(locale.country, ignoreCase = true)
        }
        val sameLanguage = exactLocale.ifEmpty {
            allVoices.filter { it.locale.language.equals(locale.language, ignoreCase = true) }
        }
        if (sameLanguage.isEmpty()) return null

        val wantMale = desiredGender == VoiceGender.MALE
        val matching = sameLanguage.filter { v ->
            val g = classifyAndroidVoiceGender(v)
            if (wantMale) g != -1 else g != 1
        }
        val pool = matching.ifEmpty { sameLanguage }

        return pool.maxByOrNull { v ->
            val g = classifyAndroidVoiceGender(v)
            var score = if ((wantMale && g == 1) || (!wantMale && g == -1)) 100 else 0
            if (!v.isNetworkConnectionRequired) score += 5
            score += (v.quality / 100)
            score
        }
    }

    private fun releasePlaybackResources() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null

        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null

        activeTempFile?.let { file ->
            try {
                if (file.exists()) file.delete()
            } catch (_: Exception) {
            }
        }
        activeTempFile = null
    }

    fun stop() {
        synthesisJob?.cancel()
        synthesisJob = null
        releasePlaybackResources()
        try {
            androidTts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        _speakingMessageId.value = null
        _previewingVoiceId.value = null
    }

    fun destroy() {
        stop()
        scope.cancel()
        try {
            androidTts?.shutdown()
        } catch (_: Exception) {
        }
        androidTts = null
        synchronized(audioCache) { audioCache.clear() }
        synchronized(modelCacheLock) {
            primaryTtsModels.clear()
            fallbackTtsModels.clear()
        }
        androidTtsReady = false
    }
}
