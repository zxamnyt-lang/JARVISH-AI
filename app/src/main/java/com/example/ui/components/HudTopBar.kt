package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AssistantCoreState
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HudOutline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MikasaContainer
import com.example.ui.theme.MikasaCrimson
import com.example.ui.theme.MikasaOutline
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.OnArcCyan
import com.example.ui.theme.OnMikasaCrimson
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SteelText

@Composable
fun HudTopBar(
    personality: AssistantPersonality,
    languageMode: LanguageMode,
    coreState: AssistantCoreState,
    showHistoryButton: Boolean,
    onOpenHistory: () -> Unit,
    onNewChat: () -> Unit,
    onLanguageSelected: (LanguageMode) -> Unit,
    onOpenMemories: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    val isMikasa = personality == AssistantPersonality.MIKASA
    val personaAccent by animateColorAsState(
        targetValue = if (isMikasa) MikasaCrimson else ArcCyan,
        animationSpec = tween(280),
        label = "topbar_persona_accent",
    )
    val onPersonaAccent = if (isMikasa) OnMikasaCrimson else OnArcCyan

    val statusColor = when (coreState) {
        AssistantCoreState.IDLE -> personaAccent
        AssistantCoreState.LISTENING -> EmeraldPulse
        AssistantCoreState.THINKING -> SolarAmber
        AssistantCoreState.SPEAKING -> personaAccent
        AssistantCoreState.ERROR -> CrimsonAlert
    }
    val statusText = when (coreState) {
        AssistantCoreState.IDLE -> if (isHindiUi) "तैयार" else "ONLINE"
        AssistantCoreState.LISTENING -> if (isHindiUi) "सुन रहा है" else "LISTENING"
        AssistantCoreState.THINKING -> if (isHindiUi) "सोच रहा है" else "PROCESSING"
        AssistantCoreState.SPEAKING -> if (isHindiUi) "बोल रहा है" else "SPEAKING"
        AssistantCoreState.ERROR -> if (isHindiUi) "सूचना" else "NOTICE"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(DeepSlate.copy(alpha = 0.9f))
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showHistoryButton) {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("open_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.cd_open_history),
                        tint = SteelText,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = personality.displayName,
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.8.sp),
                    color = IceWhite,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                    )
                }
            }

            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("new_chat_top_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_new_chat),
                    tint = personaAccent,
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onOpenMemories,
                modifier = Modifier.testTag("open_memory_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = stringResource(R.string.cd_open_memory),
                    tint = SteelText,
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_open_settings),
                    tint = SteelText,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isHindiUi) personality.subtitleHi else personality.subtitleEn,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel,
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = (if (isMikasa) MikasaContainer else ArcCyanContainer).copy(alpha = 0.45f),
                border = BorderStroke(1.dp, if (isMikasa) MikasaOutline else HudOutline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LanguageMode.entries.forEach { mode ->
                        val selected = mode == languageMode
                        Box(
                            modifier = Modifier
                                .testTag("lang_chip_${mode.code}")
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) personaAccent else Color.Transparent)
                                .clickable { onLanguageSelected(mode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) onPersonaAccent else SteelText,
                            )
                        }
                    }
                }
            }
        }
    }
}
