package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.HudOutline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MikasaContainer
import com.example.ui.theme.MikasaCrimson
import com.example.ui.theme.MikasaOutline
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.OnArcCyan
import com.example.ui.theme.OnMikasaCrimson
import com.example.ui.theme.SteelText
import com.example.ui.theme.fontForScript

@Composable
fun PersonaSwitcher(
    selectedPersonality: AssistantPersonality,
    languageMode: LanguageMode,
    jarvisVoiceLabel: String = "",
    mikasaVoiceLabel: String = "",
    onOpenVoiceSettings: (AssistantPersonality) -> Unit = {},
    onSelect: (AssistantPersonality) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    val borderColor by animateColorAsState(
        targetValue = if (selectedPersonality == AssistantPersonality.MIKASA) MikasaOutline else HudOutline,
        animationSpec = tween(280),
        label = "switcher_border",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(18.dp),
            color = DeepSlate.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AssistantPersonality.entries.forEach { persona ->
                    val isSelected = persona == selectedPersonality
                    val isMikasa = persona == AssistantPersonality.MIKASA
                    val accent = if (isMikasa) MikasaCrimson else ArcCyan
                    val containerColor by animateColorAsState(
                        targetValue = when {
                            isSelected && isMikasa -> MikasaContainer
                            isSelected -> ArcCyanContainer
                            else -> Color.Transparent
                        },
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                        label = "persona_pill_bg_${persona.id}",
                    )
                    val activeStroke = if (isSelected) BorderStroke(1.dp, accent.copy(alpha = 0.85f)) else null
                    val badgeBg = if (isSelected) accent else HudOutline.copy(alpha = 0.45f)
                    val badgeIconTint = if (isSelected) {
                        if (isMikasa) OnMikasaCrimson else OnArcCyan
                    } else {
                        SteelText
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("persona_switch_${persona.id}")
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(persona) },
                        shape = RoundedCornerShape(14.dp),
                        color = containerColor,
                        border = activeStroke,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isMikasa) Icons.Rounded.Shield else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = badgeIconTint,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isHindiUi) persona.displayNameHi else persona.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = if (isHindiUi) 0.sp else 1.4.sp,
                                        fontFamily = fontForScript(if (isHindiUi) persona.displayNameHi else persona.displayName),
                                    ),
                                    color = if (isSelected) IceWhite else SteelText,
                                )
                                Text(
                                    text = when {
                                        isMikasa && isHindiUi -> "महिला • सुरक्षात्मक"
                                        isMikasa -> "FEMALE • PROTECTIVE"
                                        isHindiUi -> "पुरुष • शांत"
                                        else -> "MALE • TACTICAL"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = if (isSelected) accent else MutedSteel,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Compact Voice Settings shortcut buttons for both JARVIS and MIKASA
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AssistantPersonality.entries.forEach { persona ->
            val isMikasa = persona == AssistantPersonality.MIKASA
            val accent = if (isMikasa) MikasaCrimson else ArcCyan
            val outline = if (isMikasa) MikasaOutline else HudOutline
            val voiceLabel = if (isMikasa) mikasaVoiceLabel else jarvisVoiceLabel
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_settings_button_${persona.id}")
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenVoiceSettings(persona) },
                shape = RoundedCornerShape(12.dp),
                color = DeepSlate.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindiUi) {
                            "${persona.displayNameHi} वॉइस"
                        } else if (voiceLabel.isNotBlank()) {
                            "${persona.displayName} • $voiceLabel"
                        } else {
                            "${persona.displayName} Voice"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFamily = fontForScript(if (isHindiUi) "हि" else voiceLabel),
                        ),
                        color = IceWhite,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    }
}
