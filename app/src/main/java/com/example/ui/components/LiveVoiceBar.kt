package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.LanguageMode
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HudOutline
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
import com.example.voice.LiveVoiceState

@Composable
fun LiveVoiceBar(
    liveState: LiveVoiceState,
    personality: AssistantPersonality,
    languageMode: LanguageMode,
    backgroundVoiceEnabled: Boolean,
    memoryCount: Int,
    userCaption: String,
    modelCaption: String,
    onStartLive: () -> Unit,
    onEndLive: () -> Unit,
    onOpenMemories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    val isMikasa = personality == AssistantPersonality.MIKASA
    val isLiveActive = liveState in setOf(
        LiveVoiceState.CONNECTING,
        LiveVoiceState.LISTENING,
        LiveVoiceState.THINKING,
        LiveVoiceState.SPEAKING,
        LiveVoiceState.RECONNECTING,
    )

    val personaAccent by animateColorAsState(
        targetValue = if (isMikasa) MikasaCrimson else ArcCyan,
        animationSpec = tween(250),
        label = "live_bar_accent",
    )
    val onPersonaAccent = if (isMikasa) OnMikasaCrimson else OnArcCyan
    val containerBase = if (isMikasa) MikasaContainer else ArcCyanContainer
    val outlineColor = when {
        liveState == LiveVoiceState.LISTENING -> EmeraldPulse.copy(alpha = 0.7f)
        liveState == LiveVoiceState.SPEAKING -> personaAccent.copy(alpha = 0.8f)
        liveState == LiveVoiceState.THINKING || liveState == LiveVoiceState.CONNECTING || liveState == LiveVoiceState.RECONNECTING -> SolarAmber.copy(alpha = 0.65f)
        liveState == LiveVoiceState.ERROR -> CrimsonAlert.copy(alpha = 0.75f)
        isMikasa -> MikasaOutline
        else -> HudOutline
    }

    val statusDotColor = when (liveState) {
        LiveVoiceState.IDLE -> MutedSteel
        LiveVoiceState.CONNECTING, LiveVoiceState.RECONNECTING -> SolarAmber
        LiveVoiceState.LISTENING -> EmeraldPulse
        LiveVoiceState.THINKING -> SolarAmber
        LiveVoiceState.SPEAKING -> personaAccent
        LiveVoiceState.ERROR -> CrimsonAlert
    }

    val statusLabel = when (liveState) {
        LiveVoiceState.IDLE -> if (isHindiUi) "लाइव वॉयस तैयार" else "LIVE VOICE READY"
        LiveVoiceState.CONNECTING -> if (isHindiUi) "कनेक्ट हो रहा है…" else "CONNECTING…"
        LiveVoiceState.RECONNECTING -> if (isHindiUi) "पुनः कनेक्ट…" else "RECONNECTING…"
        LiveVoiceState.LISTENING -> if (isHindiUi) "सुन रहा हूँ • बोलें" else "LISTENING • SPEAK"
        LiveVoiceState.THINKING -> if (isHindiUi) "सोच रहा हूँ…" else "THINKING…"
        LiveVoiceState.SPEAKING -> if (isHindiUi) "बोल रहा हूँ • रोक सकते हैं" else "SPEAKING • INTERRUPT ANYTIME"
        LiveVoiceState.ERROR -> if (isHindiUi) "कनेक्शन त्रुटि" else "LIVE ERROR"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isLiveActive) PanelNavy.copy(alpha = 0.96f) else ElevatedGlass.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, outlineColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusDotColor),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontForScript(statusLabel),
                        ),
                        color = if (isLiveActive || liveState == LiveVoiceState.ERROR) statusDotColor else SteelText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            isLiveActive && backgroundVoiceEnabled ->
                                if (isHindiUi) "बैकग्राउंड सूचना सक्रिय • बंद करने के लिए Stop दबाएँ"
                                else "Background notification active • Stop anytime"
                            isLiveActive ->
                                if (isHindiUi) "दो-तरफ़ा बातचीत • बीच में बोल सकते हैं"
                                else "Two-way Gemini Live • Barge-in enabled"
                            memoryCount > 0 ->
                                if (isHindiUi) "$memoryCount सहेजी गई यादें सक्रिय"
                                else "$memoryCount saved ${if (memoryCount == 1) "memory" else "memories"} active"
                            else ->
                                if (isHindiUi) "हैंड्स-फ़्री रियल-टाइम बातचीत"
                                else "Hands-free real-time voice"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = fontForScript(if (isHindiUi) "हि" else "EN"),
                        ),
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Quick Memory Badge Pill
                Surface(
                    onClick = onOpenMemories,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("live_bar_memory_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = containerBase.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (memoryCount > 0) personaAccent.copy(alpha = 0.5f) else HudOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = stringResource(R.string.cd_open_memory),
                            tint = personaAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = memoryCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = IceWhite,
                        )
                    }
                }

                // Start Live / End Live Button
                Button(
                    onClick = if (isLiveActive) onEndLive else onStartLive,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(if (isLiveActive) "end_live_button" else "start_live_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLiveActive) CrimsonAlert else personaAccent,
                        contentColor = if (isLiveActive) IceWhite else onPersonaAccent,
                    ),
                ) {
                    Icon(
                        imageVector = if (isLiveActive) Icons.Rounded.CallEnd else Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(
                            if (isLiveActive) R.string.cd_end_live else R.string.cd_start_live
                        ),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLiveActive) {
                            if (isHindiUi) "End Live" else "End Live"
                        } else {
                            if (isHindiUi) "Start Live" else "Start Live"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Live streaming captions during active two-way session
        AnimatedVisibility(
            visible = isLiveActive && (userCaption.isNotBlank() || modelCaption.isNotBlank()),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = PanelNavy.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, HudOutline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (userCaption.isNotBlank()) {
                        Text(
                            text = "${if (isHindiUi) "आप" else "YOU"}: $userCaption",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = fontForScript(userCaption),
                            ),
                            color = EmeraldPulse,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (modelCaption.isNotBlank()) {
                        Text(
                            text = "${if (isHindiUi) personality.displayNameHi else personality.displayName}: $modelCaption",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = fontForScript(modelCaption),
                            ),
                            color = IceWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
