package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantPersonality
import com.example.data.model.DeviceVoiceInfo
import com.example.data.model.LanguageMode
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceProfiles
import com.example.data.model.VoiceSettings
import com.example.data.model.VoiceStyleOption
import com.example.voice.ActiveVoiceEngine
import com.example.voice.VoicePlaybackStatus
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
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
import com.example.ui.theme.SteelText
import com.example.ui.theme.fontForScript
import java.util.Locale

@Composable
fun VoiceSettingsSheetContent(
    targetPersona: AssistantPersonality,
    settings: VoiceSettings,
    playbackStatus: VoicePlaybackStatus,
    availableDeviceVoices: List<DeviceVoiceInfo>,
    previewingVoiceId: String?,
    onSelectTargetPersona: (AssistantPersonality) -> Unit,
    onSelectVoiceOption: (AssistantPersonality, VoiceStyleOption) -> Unit,
    onSelectDeviceFallbackVoice: (AssistantPersonality, String?) -> Unit,
    onRateChange: (AssistantPersonality, Float) -> Unit,
    onPitchChange: (AssistantPersonality, Float) -> Unit,
    onPreviewNeuralVoice: (AssistantPersonality, VoiceStyleOption) -> Unit,
    onPreviewDeviceVoice: (AssistantPersonality, DeviceVoiceInfo) -> Unit,
    onPreviewActiveVoice: (AssistantPersonality) -> Unit,
    onStopPreview: () -> Unit,
    onResetPersona: (AssistantPersonality) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = settings.languageMode == LanguageMode.HINDI
    val isMikasa = targetPersona == AssistantPersonality.MIKASA
    val accent = if (isMikasa) MikasaCrimson else ArcCyan
    val onAccent = if (isMikasa) OnMikasaCrimson else OnArcCyan
    val container = if (isMikasa) MikasaContainer else ArcCyanContainer
    val outline = if (isMikasa) MikasaOutline else HudOutline

    val config = settings.voiceConfigFor(targetPersona)
    val selectedOption = VoiceProfiles.resolveFor(targetPersona, config.selectedVoiceId)
    val featuredStyles = remember(targetPersona) { VoiceProfiles.featuredStylesFor(targetPersona) }

    var browseGender by remember(targetPersona) {
        mutableStateOf(if (isMikasa) VoiceGender.FEMALE else VoiceGender.MALE)
    }
    var showAllNeuralVoices by remember { mutableStateOf(false) }

    val browsedVoices = remember(browseGender, targetPersona) {
        val featuredIds = featuredStyles.map { it.id }.toSet()
        VoiceProfiles.allVoicesByGender(browseGender).filterNot { it.id in featuredIds }
    }

    val filteredDeviceVoices = remember(availableDeviceVoices, browseGender) {
        val matched = availableDeviceVoices.filter { it.gender == browseGender || it.gender == null }
        matched.ifEmpty { availableDeviceVoices }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindiUi) {
                        "${targetPersona.displayNameHi} वॉयस सेटिंग्स"
                    } else {
                        "${targetPersona.displayName} VOICE SETTINGS"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = IceWhite,
                )
                Text(
                    text = if (isHindiUi) {
                        "सामान्य उत्तर और लाइव वॉयस दोनों पर लागू"
                    } else {
                        "Applies to normal replies & Gemini Live Voice"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelText,
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_panel),
                    tint = SteelText,
                )
            }
        }

        // Character Tab Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistantPersonality.entries.forEach { persona ->
                val selected = persona == targetPersona
                val pMikasa = persona == AssistantPersonality.MIKASA
                val pAccent = if (pMikasa) MikasaCrimson else ArcCyan
                val pContainer = if (pMikasa) MikasaContainer else ArcCyanContainer
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTargetPersona(persona) }
                        .testTag("voice_settings_tab_${persona.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) pContainer else ElevatedGlass,
                    border = BorderStroke(1.dp, if (selected) pAccent else HudOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (pMikasa) Icons.Rounded.Shield else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (selected) pAccent else SteelText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindiUi) persona.displayNameHi else persona.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) IceWhite else SteelText,
                        )
                    }
                }
            }
        }

        // Live Active Voice Status Card (honestly reports neural vs device vs fallback/unavailable)
        val isDeviceMode = config.voiceEngine == VoiceEngineMode.DEVICE && !config.deviceFallbackVoiceName.isNullOrBlank()
        val activeDeviceInfo = if (isDeviceMode) {
            availableDeviceVoices.firstOrNull { it.name == config.deviceFallbackVoiceName }
        } else null
        val activeLabel = if (isDeviceMode) {
            activeDeviceInfo?.displayName ?: "${config.deviceFallbackVoiceName} (Missing)"
        } else {
            "${selectedOption.providerVoiceName} • ${if (isHindiUi) selectedOption.labelHi else selectedOption.labelEn}"
        }
        val statusForPersona = playbackStatus.takeIf { it.persona == targetPersona && it.engine != ActiveVoiceEngine.NONE }
        val statusWarning = statusForPersona?.isFallback == true || (isDeviceMode && activeDeviceInfo == null)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("active_voice_status_${targetPersona.id}"),
            shape = RoundedCornerShape(12.dp),
            color = if (statusWarning) SolarAmber.copy(alpha = 0.14f) else PanelNavy,
            border = BorderStroke(1.dp, if (statusWarning) SolarAmber else accent.copy(alpha = 0.5f)),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = if (isDeviceMode) {
                        if (isHindiUi) "सक्रिय इंजन: डिवाइस Android TTS" else "ACTIVE ENGINE: DEVICE ANDROID TTS"
                    } else {
                        if (isHindiUi) "सक्रिय इंजन: Gemini न्यूरल वॉयस" else "ACTIVE ENGINE: GEMINI NEURAL VOICE"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (statusWarning) SolarAmber else accent,
                )
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isDeviceMode) {
                    Text(
                        text = if (activeDeviceInfo == null) {
                            if (isHindiUi) {
                                "यह डिवाइस आवाज़ अभी उपलब्ध नहीं है।"
                            } else {
                                "This saved device voice is not installed on this device."
                            }
                        } else if (isHindiUi) {
                            "प्रीव्यू और सामान्य उत्तर इस डिवाइस आवाज़ में चलेंगे। Live Voice ऑनलाइन Gemini आवाज़ उपयोग करता है।"
                        } else {
                            "Preview & normal replies use this exact device voice. Live Voice uses Gemini neural voice."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeDeviceInfo == null) SolarAmber else SteelText,
                    )
                }
                statusForPersona?.noticeMessage?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = SolarAmber,
                    )
                }
            }
        }

        // Featured 4 Character Styles
        Text(
            text = if (isHindiUi) {
                "${targetPersona.displayNameHi} के प्रमुख वॉयस स्टाइल"
            } else {
                "${targetPersona.displayName} SIGNATURE VOICE STYLES"
            },
            style = MaterialTheme.typography.labelMedium,
            color = accent,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            featuredStyles.forEach { option ->
                val isSelected = !isDeviceMode && selectedOption.id == option.id
                val previewTag = "${targetPersona.id}:${option.id}"
                val isPreviewing = previewingVoiceId == previewTag
                NeuralVoiceOptionCard(
                    option = option,
                    isHindiUi = isHindiUi,
                    isSelected = isSelected,
                    isPreviewing = isPreviewing,
                    accent = accent,
                    container = container,
                    outline = outline,
                    onSelect = { onSelectVoiceOption(targetPersona, option) },
                    onPreviewToggle = {
                        if (isPreviewing) onStopPreview()
                        else onPreviewNeuralVoice(targetPersona, option)
                    },
                )
            }
        }

        HorizontalDivider(color = HudOutline)

        // Pitch & Speaking Speed Controls (Saved independently per character)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PanelNavy,
            border = BorderStroke(1.dp, outline),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isHindiUi) "गति और पिच नियंत्रण" else "SPEED & PITCH",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                    )
                    val activePreviewTag = "${targetPersona.id}:active"
                    val isPreviewingActive = previewingVoiceId == activePreviewTag
                    OutlinedButton(
                        onClick = {
                            if (isPreviewingActive) onStopPreview()
                            else onPreviewActiveVoice(targetPersona)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preview_active_voice_${targetPersona.id}"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, accent),
                    ) {
                        Icon(
                            imageVector = if (isPreviewingActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPreviewingActive) {
                                if (isHindiUi) "रोकें" else "Stop"
                            } else {
                                if (isHindiUi) "सुनें" else "Preview"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (isHindiUi) "बोलने की गति (Speed)" else "Speaking Speed",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelText,
                    )
                    Text(
                        text = String.format(Locale.US, "%.2fx", config.rate),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }
                Slider(
                    value = config.rate,
                    onValueChange = { onRateChange(targetPersona, it) },
                    valueRange = 0.6f..1.6f,
                    modifier = Modifier.testTag("voice_sheet_rate_${targetPersona.id}"),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = HudOutline,
                    ),
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (isHindiUi) "आवाज़ की पिच (Pitch)" else "Voice Pitch",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelText,
                    )
                    Text(
                        text = String.format(Locale.US, "%.2fx", config.pitch),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }
                Slider(
                    value = config.pitch,
                    onValueChange = { onPitchChange(targetPersona, it) },
                    valueRange = 0.6f..1.5f,
                    modifier = Modifier.testTag("voice_sheet_pitch_${targetPersona.id}"),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = HudOutline,
                    ),
                )
            }
        }

        // Additional Supported Male & Female Voices (Verified Provider Voices)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { showAllNeuralVoices = !showAllNeuralVoices }
                .testTag("toggle_more_voices_button"),
            shape = RoundedCornerShape(14.dp),
            color = ElevatedGlass,
            border = BorderStroke(1.dp, HudOutline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isHindiUi) {
                        "सभी समर्थित पुरुष और महिला आवाज़ें (${VoiceProfiles.allNeuralVoices.size})"
                    } else {
                        "All Supported Male & Female Voices (${VoiceProfiles.allNeuralVoices.size})"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = IceWhite,
                )
                Text(
                    text = if (showAllNeuralVoices) (if (isHindiUi) "छुपाएँ" else "Hide") else (if (isHindiUi) "देखें" else "Browse"),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
        }

        if (showAllNeuralVoices) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VoiceGender.entries.forEach { gender ->
                    val selected = browseGender == gender
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { browseGender = gender }
                            .testTag("voice_gender_filter_${gender.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accent else ElevatedGlass,
                        border = BorderStroke(1.dp, if (selected) accent else HudOutline),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isHindiUi) gender.labelHi else gender.labelEn,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) onAccent else IceWhite,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                browsedVoices.forEach { option ->
                    val isSelected = !isDeviceMode && selectedOption.id == option.id
                    val previewTag = "${targetPersona.id}:${option.id}"
                    val isPreviewing = previewingVoiceId == previewTag
                    NeuralVoiceOptionCard(
                        option = option,
                        isHindiUi = isHindiUi,
                        isSelected = isSelected,
                        isPreviewing = isPreviewing,
                        accent = accent,
                        container = container,
                        outline = outline,
                        onSelect = { onSelectVoiceOption(targetPersona, option) },
                        onPreviewToggle = {
                            if (isPreviewing) onStopPreview()
                            else onPreviewNeuralVoice(targetPersona, option)
                        },
                    )
                }
            }
        }

        // Real On-Device Android TTS Voices (Directly Selectable!)
        HorizontalDivider(color = HudOutline)
        Text(
            text = if (isHindiUi) {
                "डिवाइस आवाज़ें — सीधे सक्रिय करें (Android TTS)"
            } else {
                "REAL ON-DEVICE VOICES (ANDROID TTS)"
            },
            style = MaterialTheme.typography.labelMedium,
            color = SteelText,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MutedSteel,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = if (isHindiUi) {
                    "यहाँ से कोई डिवाइस आवाज़ चुनने पर प्रीव्यू और सामान्य AI उत्तर दोनों उसी असली आवाज़ में बोलेंगे। वापस न्यूरल पर जाने के लिए कोई Gemini स्टाइल या ऑटो चुनें।"
                } else {
                    "Tap any installed device voice to switch BOTH Preview and normal AI replies to that exact voice ID. Pick a Gemini style or Auto below to switch back to Neural."
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = fontForScript(if (isHindiUi) "हि" else "EN"),
                ),
                color = MutedSteel,
            )
        }

        // Auto-select option (switches back to Gemini Neural mode)
        val isAutoNeuralMode = !isDeviceMode
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectDeviceFallbackVoice(targetPersona, null) }
                .testTag("device_voice_auto_${targetPersona.id}"),
            shape = RoundedCornerShape(12.dp),
            color = if (isAutoNeuralMode) container.copy(alpha = 0.7f) else PanelNavy,
            border = BorderStroke(1.dp, if (isAutoNeuralMode) accent else HudOutline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindiUi) "Gemini न्यूरल (स्वचालित फ़ॉलबैक)" else "Use Gemini Neural (Auto Fallback)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceWhite,
                    )
                    Text(
                        text = if (isHindiUi) "चुने गए Gemini वॉयस ID का उपयोग करें" else "Uses your selected Gemini neural voice ID above",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                    )
                }
                if (isAutoNeuralMode) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (filteredDeviceVoices.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = PanelNavy,
                border = BorderStroke(1.dp, HudOutline),
            ) {
                Text(
                    text = if (isHindiUi) {
                        "इस डिवाइस ने अभी कोई ऑफ़लाइन English/Hindi आवाज़ रिपोर्ट नहीं की है। न्यूरल Gemini आवाज़ें सामान्य रूप से सक्रिय रहेंगी।"
                    } else {
                        "No local English/Hindi Android TTS voices were reported by this device yet. Gemini neural voices remain active when online."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SolarAmber,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredDeviceVoices.take(30).forEach { deviceVoice ->
                    val isSelected = isDeviceMode && config.deviceFallbackVoiceName == deviceVoice.name
                    val isPreviewing = previewingVoiceId == "device:${deviceVoice.name}"
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectDeviceFallbackVoice(targetPersona, deviceVoice.name) }
                            .testTag("device_voice_${deviceVoice.name.hashCode()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) container.copy(alpha = 0.7f) else PanelNavy,
                        border = BorderStroke(1.dp, if (isSelected) accent else HudOutline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = deviceVoice.displayName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = IceWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(if (deviceVoice.isNetwork) "Network" else "Offline")
                                        deviceVoice.gender?.let { append(" • ${it.labelEn}") }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) accent else MutedSteel,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isPreviewing) onStopPreview()
                                    else onPreviewDeviceVoice(targetPersona, deviceVoice)
                                },
                                modifier = Modifier.testTag("preview_device_voice_${deviceVoice.name.hashCode()}"),
                            ) {
                                Icon(
                                    imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_preview_voice),
                                    tint = if (isPreviewing) EmeraldPulse else accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reset to Default Button
        HorizontalDivider(color = HudOutline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = { onResetPersona(targetPersona) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("reset_voice_default_${targetPersona.id}"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HudOutlineBright),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = SteelText,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHindiUi) "डिफ़ॉल्ट रीसेट" else "Reset to Default",
                    style = MaterialTheme.typography.labelLarge,
                    color = IceWhite,
                )
            }

            Button(
                onClick = onClose,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("voice_settings_done_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent,
                ),
            ) {
                Text(
                    text = if (isHindiUi) "हो गया" else "Done",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun NeuralVoiceOptionCard(
    option: VoiceStyleOption,
    isHindiUi: Boolean,
    isSelected: Boolean,
    isPreviewing: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    outline: androidx.compose.ui.graphics.Color,
    onSelect: () -> Unit,
    onPreviewToggle: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .testTag("voice_option_${option.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) container.copy(alpha = 0.85f) else ElevatedGlass.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, if (isSelected) accent else outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isHindiUi) option.labelHi else option.labelEn,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontForScript(if (isHindiUi) option.labelHi else option.labelEn),
                        ),
                        color = IceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = if (isHindiUi) option.subtitleHi else option.subtitleEn,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = fontForScript(if (isHindiUi) option.subtitleHi else option.subtitleEn),
                    ),
                    color = SteelText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = option.providerTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) accent else MutedSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onPreviewToggle,
                modifier = Modifier.testTag("preview_voice_${option.id}"),
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_preview_voice),
                    tint = if (isPreviewing) EmeraldPulse else accent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
