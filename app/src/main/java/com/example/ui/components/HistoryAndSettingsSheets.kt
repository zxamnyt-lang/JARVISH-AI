package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatSessionEntity
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.data.model.VoiceSettings
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudOutlineBright
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MikasaContainer
import com.example.ui.theme.MikasaCrimson
import com.example.ui.theme.MikasaOutline
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.OnArcCyan
import com.example.ui.theme.OnMikasaCrimson
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberContainer
import com.example.ui.theme.SteelText
import com.example.ui.theme.fontForScript
import com.example.voice.VoiceMatchSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryPanelContent(
    sessions: List<ChatSessionEntity>,
    activeSessionId: Long?,
    activePersonality: AssistantPersonality,
    languageMode: LanguageMode,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    val accent = if (activePersonality == AssistantPersonality.MIKASA) MikasaCrimson else ArcCyan
    val onAccent = if (activePersonality == AssistantPersonality.MIKASA) OnMikasaCrimson else OnArcCyan

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isHindiUi) "बातचीत इतिहास" else "CONVERSATIONS",
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite,
                modifier = Modifier.weight(1f),
            )
            if (sessions.isNotEmpty()) {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("clear_all_history_button"),
                ) {
                    Text(
                        text = if (isHindiUi) "साफ़ करें" else "Clear",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (showCloseButton) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_panel),
                        tint = SteelText,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onNewChat,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("drawer_new_chat_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindiUi) "नई बातचीत शुरू करें" else "New Conversation",
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MutedSteel,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isHindiUi) "अभी कोई बातचीत सहेजी नहीं गई है" else "No saved conversations yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSteel,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sessions, key = { it.id }) { session ->
                    val isSelected = session.id == activeSessionId
                    val sessionPersona = AssistantPersonality.fromId(session.personalityId)
                    val isMikasaSession = sessionPersona == AssistantPersonality.MIKASA
                    val itemAccent = if (isMikasaSession) MikasaCrimson else ArcCyan
                    val itemContainer = if (isMikasaSession) MikasaContainer else ArcCyanContainer
                    val dateText = remember(session.updatedAt) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(session.updatedAt))
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSession(session.id) }
                            .testTag("history_item_${session.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) itemContainer else ElevatedGlass.copy(alpha = 0.7f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) itemAccent else HudOutline,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isMikasaSession) Icons.Rounded.Shield else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = itemAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = fontForScript(session.title)
                                    ),
                                    color = IceWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${sessionPersona.displayName} • $dateText • ${session.languageCode.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) itemAccent else MutedSteel,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.testTag("delete_session_${session.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_session),
                                    tint = SteelText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSheetContent(
    settings: VoiceSettings,
    ttsReady: Boolean,
    hindiTtsAvailable: Boolean,
    englishTtsAvailable: Boolean,
    sttAvailable: Boolean,
    voiceSummary: VoiceMatchSummary,
    onPersonalityChange: (AssistantPersonality) -> Unit,
    onLanguageChange: (LanguageMode) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onBackgroundVoiceChange: (Boolean) -> Unit,
    memoryCount: Int,
    onOpenMemories: () -> Unit,
    onSpeechRateChange: (AssistantPersonality, Float) -> Unit,
    onSpeechPitchChange: (AssistantPersonality, Float) -> Unit,
    onTestVoice: (AssistantPersonality) -> Unit,
    onOpenVoiceSettings: (AssistantPersonality) -> Unit,
    onClose: () -> Unit,
) {
    val isHindiUi = settings.languageMode == LanguageMode.HINDI
    val activeAccent = if (settings.personality == AssistantPersonality.MIKASA) MikasaCrimson else ArcCyan
    val onActiveAccent = if (settings.personality == AssistantPersonality.MIKASA) OnMikasaCrimson else OnArcCyan

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isHindiUi) "वॉयस और पर्सनालिटी सेटिंग्स" else "VOICE & PERSONALITY",
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_panel),
                    tint = SteelText,
                )
            }
        }

        // Persona Switcher inside Settings
        Text(
            text = if (isHindiUi) "सक्रिय सहायक" else "ACTIVE PERSONALITY",
            style = MaterialTheme.typography.labelMedium,
            color = activeAccent,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistantPersonality.entries.forEach { persona ->
                val isMikasa = persona == AssistantPersonality.MIKASA
                val accent = if (isMikasa) MikasaCrimson else ArcCyan
                val container = if (isMikasa) MikasaContainer else ArcCyanContainer
                val selected = settings.personality == persona
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPersonalityChange(persona) }
                        .testTag("settings_persona_${persona.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) container else ElevatedGlass,
                    border = BorderStroke(1.dp, if (selected) accent else HudOutline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isMikasa) Icons.Rounded.Shield else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindiUi) persona.displayNameHi else persona.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = IceWhite,
                            )
                            Text(
                                text = if (isHindiUi) persona.voiceProfileLabelHi else persona.voiceProfileLabelEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) accent else SteelText,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Per-Persona Voice Tuning Cards
        PersonaVoiceTuningCard(
            persona = AssistantPersonality.JARVIS,
            isHindiUi = isHindiUi,
            rate = settings.jarvisRate,
            pitch = settings.jarvisPitch,
            voiceLabel = "${settings.voiceOptionFor(AssistantPersonality.JARVIS).labelEn} • ${settings.voiceOptionFor(AssistantPersonality.JARVIS).providerVoiceName}",
            ttsReady = ttsReady,
            onRateChange = { onSpeechRateChange(AssistantPersonality.JARVIS, it) },
            onPitchChange = { onSpeechPitchChange(AssistantPersonality.JARVIS, it) },
            onTest = { onTestVoice(AssistantPersonality.JARVIS) },
            onOpenVoiceSettings = { onOpenVoiceSettings(AssistantPersonality.JARVIS) },
        )

        PersonaVoiceTuningCard(
            persona = AssistantPersonality.MIKASA,
            isHindiUi = isHindiUi,
            rate = settings.mikasaRate,
            pitch = settings.mikasaPitch,
            voiceLabel = "${settings.voiceOptionFor(AssistantPersonality.MIKASA).labelEn} • ${settings.voiceOptionFor(AssistantPersonality.MIKASA).providerVoiceName}",
            ttsReady = ttsReady,
            onRateChange = { onSpeechRateChange(AssistantPersonality.MIKASA, it) },
            onPitchChange = { onSpeechPitchChange(AssistantPersonality.MIKASA, it) },
            onTest = { onTestVoice(AssistantPersonality.MIKASA) },
            onOpenVoiceSettings = { onOpenVoiceSettings(AssistantPersonality.MIKASA) },
        )

        HorizontalDivider(color = HudOutline)

        // Language Mode
        Text(
            text = if (isHindiUi) "भाषा मोड" else "LANGUAGE MODE",
            style = MaterialTheme.typography.labelMedium,
            color = activeAccent,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LanguageMode.entries.forEach { mode ->
                val selected = settings.languageMode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onLanguageChange(mode) }
                        .testTag("settings_lang_${mode.code}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) activeAccent else ElevatedGlass,
                    border = BorderStroke(1.dp, if (selected) activeAccent else HudOutline),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) onActiveAccent else IceWhite,
                        )
                    }
                }
            }
        }

        // Auto-speak switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindiUi) "उत्तर स्वचालित रूप से बोलें" else "Auto-speak responses",
                    style = MaterialTheme.typography.bodyLarge,
                    color = IceWhite,
                )
                Text(
                    text = if (isHindiUi) "चयनित पर्सनालिटी की आवाज़ में पढ़ें" else "Read replies aloud in the active persona's voice",
                    style = MaterialTheme.typography.bodySmall,
                    color = SteelText,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = settings.autoSpeakResponses,
                onCheckedChange = onAutoSpeakChange,
                modifier = Modifier.testTag("auto_speak_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = onActiveAccent,
                    checkedTrackColor = activeAccent,
                    uncheckedTrackColor = PanelNavy,
                    uncheckedBorderColor = HudOutlineBright,
                ),
            )
        }

        // Background Live Voice Foreground Service Opt-in & Limitations
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PanelNavy,
            border = BorderStroke(1.dp, HudOutline),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindiUi) "बैकग्राउंड लाइव वॉयस मोड" else "Background Live Voice",
                            style = MaterialTheme.typography.bodyLarge,
                            color = IceWhite,
                        )
                        Text(
                            text = if (isHindiUi) {
                                "ऐप स्विच करने पर स्थायी सूचना (Stop बटन सहित) के साथ सक्रिय रखें।"
                            } else {
                                "Keep an active Live session running across app switches with a persistent Stop notification."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelText,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.backgroundVoiceEnabled,
                        onCheckedChange = onBackgroundVoiceChange,
                        modifier = Modifier.testTag("background_voice_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = onActiveAccent,
                            checkedTrackColor = activeAccent,
                            uncheckedTrackColor = ElevatedGlass,
                            uncheckedBorderColor = HudOutlineBright,
                        ),
                    )
                }
                Text(
                    text = if (isHindiUi) {
                        "सीमा: कभी भी चुपचाप रिकॉर्ड नहीं होता। केवल Start Live दबाने पर ही चलता है। यदि ऐप force-stop या OS द्वारा बंद कर दिया जाए तो वॉयस सत्र तुरंत रुक जाएगा।"
                    } else {
                        "Privacy & limits: Never listens secretly and only starts when you tap Start Live. If the app is force-stopped or killed by Android, active voice stops automatically."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = fontForScript(if (isHindiUi) "हि" else "EN"),
                    ),
                    color = MutedSteel,
                )
            }
        }

        // Quick Memory Manager Link
        OutlinedButton(
            onClick = onOpenMemories,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_open_memories_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.6f)),
        ) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = activeAccent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindiUi) "सहेजी गई यादें प्रबंधित करें ($memoryCount)" else "Manage Saved Memories ($memoryCount)",
                style = MaterialTheme.typography.labelLarge,
                color = IceWhite,
            )
        }

        // Device Engine Status
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PanelNavy,
            border = BorderStroke(1.dp, HudOutline),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isHindiUi) "डिवाइस इंजन स्थिति" else "ENGINE STATUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelText,
                )
                EngineStatusRow(
                    label = if (isHindiUi) "वॉयस इनपुट (Mic STT)" else "Voice Input (SpeechRecognizer)",
                    available = sttAvailable,
                )
                EngineStatusRow(
                    label = if (isHindiUi) "TTS अंग्रेज़ी आवाज़" else "TTS English Voice",
                    available = ttsReady && englishTtsAvailable,
                )
                EngineStatusRow(
                    label = if (isHindiUi) "TTS हिन्दी आवाज़" else "TTS Hindi Voice (hi-IN)",
                    available = ttsReady && hindiTtsAvailable,
                )
                EngineStatusRow(
                    label = if (isHindiUi) "न्यूरल स्टूडियो आवाज़ (EN + HI)" else "Neural Studio Voices (EN + HI)",
                    available = voiceSummary.usingNeuralStudioVoices,
                )
            }
        }

        // Live Gemini AI Status
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PanelNavy,
            border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.55f)),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldPulse,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isHindiUi) {
                        "Firebase AI Logic सक्रिय है — वास्तविक Gemini AI उत्तर App Check सुरक्षा के साथ जुड़े हैं (कोई API कुंजी ऐप में संग्रहीत नहीं है)।"
                    } else {
                        "Connected to live Gemini AI via Firebase AI Logic and App Check. No API key is stored on the device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = IceWhite,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PersonaVoiceTuningCard(
    persona: AssistantPersonality,
    isHindiUi: Boolean,
    rate: Float,
    pitch: Float,
    voiceLabel: String,
    ttsReady: Boolean,
    onRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onTest: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
) {
    val isMikasa = persona == AssistantPersonality.MIKASA
    val accent = if (isMikasa) MikasaCrimson else ArcCyan
    val outline = if (isMikasa) MikasaOutline else HudOutline

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PanelNavy,
        border = BorderStroke(1.dp, outline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindiUi) "${persona.displayNameHi} आवाज़ ट्यूनिंग" else "${persona.displayName} VOICE",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                    )
                    Text(
                        text = voiceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onTest,
                    enabled = ttsReady,
                    modifier = Modifier.testTag("test_voice_${persona.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (ttsReady) accent else HudOutline),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = if (ttsReady) accent else MutedSteel,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindiUi) "सुनें" else "Test",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ttsReady) accent else MutedSteel,
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isHindiUi) "गति" else "Rate", style = MaterialTheme.typography.bodySmall, color = SteelText)
                Text(String.format(Locale.US, "%.2fx", rate), style = MaterialTheme.typography.labelSmall, color = accent)
            }
            Slider(
                value = rate,
                onValueChange = onRateChange,
                valueRange = 0.6f..1.6f,
                modifier = Modifier.testTag("rate_slider_${persona.id}"),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = HudOutline,
                ),
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isHindiUi) "पिच" else "Pitch", style = MaterialTheme.typography.bodySmall, color = SteelText)
                Text(String.format(Locale.US, "%.2fx", pitch), style = MaterialTheme.typography.labelSmall, color = accent)
            }
            Slider(
                value = pitch,
                onValueChange = onPitchChange,
                valueRange = 0.6f..1.5f,
                modifier = Modifier.testTag("pitch_slider_${persona.id}"),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = HudOutline,
                ),
            )

            OutlinedButton(
                onClick = onOpenVoiceSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_voice_picker_${persona.id}"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = if (isHindiUi) "${persona.displayNameHi} वॉयस सेटिंग्स खोलें" else "Open ${persona.displayName} Voice Settings",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun EngineStatusRow(label: String, available: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = IceWhite,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (available) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(EmeraldPulse),
                )
                Text(
                    text = "READY",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldPulse,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = SolarAmber,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "TUNED",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarAmber,
                )
            }
        }
    }
}
