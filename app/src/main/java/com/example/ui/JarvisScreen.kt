package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AssistantCoreState
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.ChatComposer
import com.example.ui.components.HistoryPanelContent
import com.example.ui.components.HudTopBar
import com.example.ui.components.LiveVoiceBar
import com.example.ui.components.MemorySheetContent
import com.example.ui.components.MessageBubble
import com.example.ui.components.PersonaSwitcher
import com.example.ui.components.SettingsSheetContent
import com.example.ui.components.VoiceSettingsSheetContent
import com.example.voice.LiveVoiceState
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HudOutline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MikasaContainer
import com.example.ui.theme.MikasaCrimson
import com.example.ui.theme.MikasaOutline
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberContainer
import com.example.ui.theme.SteelText
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.fontForScript
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisScreen(
    viewModel: JarvisViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showHistorySheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMemorySheet by remember { mutableStateOf(false) }
    var voiceSettingsPersona by remember { mutableStateOf<AssistantPersonality?>(null) }
    var pendingLiveStart by remember { mutableStateOf(false) }

    val isHindiUi = state.settings.languageMode == LanguageMode.HINDI
    val activePersonality = state.settings.personality
    val isLiveActive = state.liveState in setOf(
        LiveVoiceState.CONNECTING,
        LiveVoiceState.LISTENING,
        LiveVoiceState.THINKING,
        LiveVoiceState.SPEAKING,
        LiveVoiceState.RECONNECTING,
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.showStatusBanner(
                if (isHindiUi) {
                    "बैकग्राउंड सूचना के लिए नोटिफिकेशन अनुमति अनुशंसित है।"
                } else {
                    "Notification permission lets Android show the persistent Stop control in the background."
                }
            )
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val startLive = pendingLiveStart
        pendingLiveStart = false
        if (granted) {
            if (startLive) {
                if (state.settings.backgroundVoiceEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasNotif = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasNotif) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.startLiveVoice()
            } else {
                viewModel.startVoiceInput()
            }
        } else {
            viewModel.showStatusBanner(
                if (isHindiUi) {
                    "वॉयस मोड के लिए माइक्रोफ़ोन की अनुमति आवश्यक है।"
                } else {
                    "Microphone permission is required for voice features."
                }
            )
        }
    }

    val onStartLiveAction: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            if (state.settings.backgroundVoiceEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasNotif = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasNotif) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            viewModel.startLiveVoice()
        } else {
            pendingLiveStart = true
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onMicAction: () -> Unit = {
        if (isLiveActive) {
            viewModel.endLiveVoice()
        } else if (state.isListening) {
            viewModel.stopVoiceInput()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                viewModel.startVoiceInput()
            } else {
                pendingLiveStart = false
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian),
    ) {
        val isExpandedWidth = maxWidth >= 840.dp

        // Subtle atmospheric HUD backdrop art
        Image(
            painter = painterResource(id = R.drawable.img_jarvis_backdrop),
            contentDescription = stringResource(R.string.cd_backdrop),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.55f),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpandedWidth) {
                Surface(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight(),
                    color = DeepSlate.copy(alpha = 0.92f),
                ) {
                    HistoryPanelContent(
                        sessions = state.sessions,
                        activeSessionId = state.activeSessionId,
                        activePersonality = activePersonality,
                        languageMode = state.settings.languageMode,
                        showCloseButton = false,
                        onClose = {},
                        onNewChat = { viewModel.startNewSession() },
                        onSelectSession = { viewModel.selectSession(it) },
                        onDeleteSession = { viewModel.deleteSession(it) },
                        onClearAll = { viewModel.clearAllHistory() },
                    )
                }
                VerticalDivider(color = HudOutline, thickness = 1.dp)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    HudTopBar(
                        personality = activePersonality,
                        languageMode = state.settings.languageMode,
                        coreState = state.coreState,
                        showHistoryButton = !isExpandedWidth,
                        onOpenHistory = { showHistorySheet = true },
                        onNewChat = { viewModel.startNewSession() },
                        onLanguageSelected = { viewModel.setLanguageMode(it) },
                        onOpenMemories = { showMemorySheet = true },
                        onOpenSettings = { showSettingsSheet = true },
                    )

                    // Prominent JARVIS / MIKASA Voice & Personality Switcher
                    PersonaSwitcher(
                        selectedPersonality = activePersonality,
                        languageMode = state.settings.languageMode,
                        jarvisVoiceLabel = state.settings.activeVoiceChipLabel(AssistantPersonality.JARVIS, state.availableDeviceVoices),
                        mikasaVoiceLabel = state.settings.activeVoiceChipLabel(AssistantPersonality.MIKASA, state.availableDeviceVoices),
                        onOpenVoiceSettings = { persona -> voiceSettingsPersona = persona },
                        onSelect = { viewModel.setPersonality(it) },
                    )

                    // Real-Time Gemini Live Voice Bar & Saved Memory Count
                    LiveVoiceBar(
                        liveState = state.liveState,
                        personality = activePersonality,
                        languageMode = state.settings.languageMode,
                        backgroundVoiceEnabled = state.settings.backgroundVoiceEnabled,
                        memoryCount = state.memories.size,
                        userCaption = state.liveUserCaption,
                        modelCaption = state.liveModelCaption,
                        onStartLive = onStartLiveAction,
                        onEndLive = { viewModel.endLiveVoice() },
                        onOpenMemories = { showMemorySheet = true },
                    )

                    // Required transparent Firebase notice while in sample mode
                    if (state.isUsingSampleMode) {
                        FirebaseNoticeStrip(isHindi = isHindiUi)
                    }

                    // Transient status / error banner
                    AnimatedVisibility(
                        visible = state.statusBannerMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        state.statusBannerMessage?.let { msg ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = PanelNavy,
                                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.65f)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = fontForScript(msg)
                                        ),
                                        color = IceWhite,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { viewModel.dismissStatusBanner() }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_close_panel),
                                            tint = SteelText,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.messages.isEmpty()) {
                            JarvisHeroEmptyState(
                                coreState = state.coreState,
                                personality = activePersonality,
                                rmsLevel = state.rmsLevel,
                                languageMode = state.settings.languageMode,
                                onTapCore = onMicAction,
                                onQuickPrompt = { viewModel.sendMessage(it) },
                            )
                        } else {
                            ActiveConversationStream(
                                state = state,
                                onToggleSpeak = { viewModel.toggleSpeakMessage(it) },
                                onCopied = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (isHindiUi) "क्लिपबोर्ड पर कॉपी हो गया" else "Copied to clipboard"
                                        )
                                    }
                                },
                            )
                        }
                    }

                    ChatComposer(
                        draftText = state.draftText,
                        personality = activePersonality,
                        languageMode = state.settings.languageMode,
                        isListening = state.isListening,
                        isThinking = state.isThinking,
                        isSpeaking = state.isSpeaking,
                        isUsingSampleMode = state.isUsingSampleMode,
                        partialTranscript = state.partialTranscript,
                        onDraftChange = { viewModel.updateDraftText(it) },
                        onSend = { viewModel.sendCurrentDraft() },
                        onMicToggle = onMicAction,
                        onStopSpeaking = { viewModel.stopSpeaking() },
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 112.dp),
                )
            }
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = DeepSlate,
            contentColor = IceWhite,
        ) {
            HistoryPanelContent(
                sessions = state.sessions,
                activeSessionId = state.activeSessionId,
                activePersonality = activePersonality,
                languageMode = state.settings.languageMode,
                showCloseButton = true,
                onClose = { showHistorySheet = false },
                onNewChat = {
                    viewModel.startNewSession()
                    showHistorySheet = false
                },
                onSelectSession = {
                    viewModel.selectSession(it)
                    showHistorySheet = false
                },
                onDeleteSession = { viewModel.deleteSession(it) },
                onClearAll = { viewModel.clearAllHistory() },
            )
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = DeepSlate,
            contentColor = IceWhite,
        ) {
            SettingsSheetContent(
                settings = state.settings,
                ttsReady = state.ttsReady,
                hindiTtsAvailable = state.hindiTtsAvailable,
                englishTtsAvailable = state.englishTtsAvailable,
                sttAvailable = state.sttAvailable,
                voiceSummary = state.voiceSummary,
                onPersonalityChange = { viewModel.setPersonality(it) },
                onLanguageChange = { viewModel.setLanguageMode(it) },
                onAutoSpeakChange = { viewModel.setAutoSpeak(it) },
                onBackgroundVoiceChange = { enabled ->
                    viewModel.setBackgroundVoiceEnabled(enabled)
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasNotif = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasNotif) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                },
                memoryCount = state.memories.size,
                onOpenMemories = {
                    showSettingsSheet = false
                    showMemorySheet = true
                },
                onSpeechRateChange = { persona, rate -> viewModel.setSpeechRate(persona, rate) },
                onSpeechPitchChange = { persona, pitch -> viewModel.setSpeechPitch(persona, pitch) },
                onTestVoice = { persona -> viewModel.testVoiceOutput(persona) },
                onOpenVoiceSettings = { persona ->
                    showSettingsSheet = false
                    voiceSettingsPersona = persona
                },
                onClose = { showSettingsSheet = false },
            )
        }
    }

    voiceSettingsPersona?.let { targetPersona ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                viewModel.stopSpeaking()
                voiceSettingsPersona = null
            },
            sheetState = sheetState,
            containerColor = DeepSlate,
            contentColor = IceWhite,
        ) {
            VoiceSettingsSheetContent(
                targetPersona = targetPersona,
                settings = state.settings,
                playbackStatus = state.voicePlaybackStatus,
                availableDeviceVoices = state.availableDeviceVoices,
                previewingVoiceId = state.previewingVoiceId,
                onSelectTargetPersona = { voiceSettingsPersona = it },
                onSelectVoiceOption = { persona, option -> viewModel.setVoiceOption(persona, option) },
                onSelectDeviceFallbackVoice = { persona, voiceName -> viewModel.setDeviceFallbackVoice(persona, voiceName) },
                onRateChange = { persona, rate -> viewModel.setSpeechRate(persona, rate) },
                onPitchChange = { persona, pitch -> viewModel.setSpeechPitch(persona, pitch) },
                onPreviewNeuralVoice = { persona, option -> viewModel.previewNeuralVoice(persona, option) },
                onPreviewDeviceVoice = { persona, deviceVoice -> viewModel.previewDeviceVoice(persona, deviceVoice) },
                onPreviewActiveVoice = { persona -> viewModel.testVoiceOutput(persona) },
                onStopPreview = { viewModel.stopSpeaking() },
                onResetPersona = { persona -> viewModel.resetVoiceSettings(persona) },
                onClose = {
                    viewModel.stopSpeaking()
                    voiceSettingsPersona = null
                },
            )
        }
    }

    if (showMemorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMemorySheet = false },
            sheetState = sheetState,
            containerColor = DeepSlate,
            contentColor = IceWhite,
        ) {
            MemorySheetContent(
                memories = state.memories,
                activePersonality = activePersonality,
                languageMode = state.settings.languageMode,
                onAddMemory = { content, category, scope -> viewModel.addMemory(content, category, scope) },
                onDeleteMemory = { id -> viewModel.deleteMemory(id) },
                onClearScope = { scope -> viewModel.clearMemoriesForScope(scope) },
                onClose = { showMemorySheet = false },
            )
        }
    }
}

@Composable
private fun FirebaseNoticeStrip(isHindi: Boolean) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        shape = RoundedCornerShape(12.dp),
        color = SolarAmberContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = SolarAmber,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(
                    if (isHindi) R.string.firebase_notice_hi else R.string.firebase_notice_en
                ),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = fontForScript(if (isHindi) "हि" else "EN")
                ),
                color = IceWhite,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JarvisHeroEmptyState(
    coreState: AssistantCoreState,
    personality: AssistantPersonality,
    rmsLevel: Float,
    languageMode: LanguageMode,
    onTapCore: () -> Unit,
    onQuickPrompt: (String) -> Unit,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    val isMikasa = personality == AssistantPersonality.MIKASA
    val personaAccent = if (isMikasa) MikasaCrimson else ArcCyan
    val personaOutline = if (isMikasa) MikasaOutline else HudOutline

    val quickPrompts = remember(languageMode, personality) {
        when {
            isMikasa && languageMode == LanguageMode.HINDI -> listOf(
                "नमस्ते मिकासा",
                "आज मैं थोड़ा थक गया हूँ",
                "अभी समय क्या हुआ है?",
                "मेरा नाम आयुष है",
            )
            isMikasa && languageMode == LanguageMode.ENGLISH -> listOf(
                "Hey Mikasa",
                "I had a rough day",
                "What time is it?",
                "My name is Alex",
            )
            isMikasa -> listOf(
                "Hey Mikasa",
                "नमस्ते मिकासा",
                "I feel tired today",
                "अभी समय क्या हुआ है?",
            )
            languageMode == LanguageMode.HINDI -> listOf(
                "नमस्ते जार्विस",
                "अभी समय क्या हुआ है?",
                "आज की तारीख बताओ",
                "मेरा नाम आयुष है",
            )
            languageMode == LanguageMode.ENGLISH -> listOf(
                "Hello Jarvis",
                "What time is it?",
                "Tell me a joke",
                "My name is Alex",
            )
            else -> listOf(
                "Hello Jarvis",
                "नमस्ते जार्विस",
                "What time is it?",
                "आज की तारीख बताओ",
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .testTag("hero_arc_reactor_button")
                .clickable(onClick = onTapCore),
            contentAlignment = Alignment.Center,
        ) {
            ArcReactorCore(
                state = coreState,
                personality = personality,
                rmsLevel = rmsLevel,
                size = 196.dp,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = when {
                coreState == AssistantCoreState.LISTENING ->
                    if (isHindiUi) "मैं सुन रहा हूँ…" else "I'm listening…"
                isMikasa && isHindiUi -> "मैं मिकासा हूँ — हमेशा तुम्हारे साथ"
                isMikasa -> "I'm right here beside you."
                isHindiUi -> "नमस्ते, मैं जार्विस हूँ"
                else -> "How can I assist you?"
            },
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = fontForScript(if (isHindiUi) "हि" else "EN")
            ),
            color = IceWhite,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = if (coreState == AssistantCoreState.LISTENING) EmeraldPulse else personaAccent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (isHindiUi) {
                    "बोलने के लिए ऑर्ब या माइक पर टैप करें"
                } else {
                    "Tap the core or mic to speak in English or हिन्दी"
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = fontForScript(if (isHindiUi) "हि" else "EN")
                ),
                color = SteelText,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        FlowRow(
            modifier = Modifier.widthIn(max = 560.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            quickPrompts.forEach { prompt ->
                Surface(
                    modifier = Modifier
                        .testTag("quick_prompt_${prompt.hashCode()}")
                        .clickable { onQuickPrompt(prompt) },
                    shape = RoundedCornerShape(16.dp),
                    color = ElevatedGlass.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, personaOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isMikasa) Icons.Rounded.Shield else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = personaAccent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = fontForScript(prompt)
                            ),
                            color = IceWhite,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveConversationStream(
    state: JarvisUiState,
    onToggleSpeak: (com.example.data.local.ChatMessageEntity) -> Unit,
    onCopied: () -> Unit,
) {
    val listState = rememberLazyListState()
    val isHindiUi = state.settings.languageMode == LanguageMode.HINDI
    val persona = state.settings.personality
    val isMikasa = persona == AssistantPersonality.MIKASA
    val personaAccent = if (isMikasa) MikasaCrimson else ArcCyan
    val personaContainer = if (isMikasa) MikasaContainer else ArcCyanContainer

    LaunchedEffect(state.messages.size, state.isThinking) {
        val targetIndex = state.messages.size + if (state.isThinking) 0 else -1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = state.isListening || state.isThinking || state.isSpeaking,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                ArcReactorCore(
                    state = state.coreState,
                    personality = persona,
                    rmsLevel = state.rmsLevel,
                    size = 44.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = when {
                        state.isListening -> if (isHindiUi) "माइक सक्रिय • सुन रहा हूँ…" else "MIC ACTIVE • LISTENING…"
                        state.isThinking -> if (isHindiUi) "${persona.displayNameHi} उत्तर तैयार कर रहा है…" else "${persona.displayName} THINKING…"
                        else -> if (isHindiUi) "${persona.displayNameHi} बोल रहा है…" else "${persona.displayName} SPEAKING…"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        state.isListening -> EmeraldPulse
                        state.isThinking -> SolarAmber
                        else -> personaAccent
                    },
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(state.messages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp),
                ) {
                    MessageBubble(
                        message = msg,
                        isSpeakingThis = state.isSpeaking && state.speakingMessageId == msg.id,
                        onToggleSpeak = { onToggleSpeak(msg) },
                        onCopiedFeedback = onCopied,
                    )
                }
            }

            if (state.isThinking) {
                item(key = "thinking_indicator") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(min = 160.dp, max = 520.dp),
                            shape = RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 20.dp,
                                bottomStart = 20.dp,
                                bottomEnd = 20.dp,
                            ),
                            color = PanelNavy,
                            border = BorderStroke(1.dp, personaAccent.copy(alpha = 0.55f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = if (state.streamingReplyText.isNotBlank()) {
                                        "${persona.displayName} • LIVE"
                                    } else if (isHindiUi) {
                                        "${persona.displayNameHi} सोच रहा है…"
                                    } else {
                                        "${persona.displayName} THINKING…"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = personaAccent,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                if (state.streamingReplyText.isNotBlank()) {
                                    Text(
                                        text = state.streamingReplyText,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = fontForScript(state.streamingReplyText)
                                        ),
                                        color = IceWhite,
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .width(140.dp)
                                            .height(3.dp),
                                        color = personaAccent,
                                        trackColor = personaContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
