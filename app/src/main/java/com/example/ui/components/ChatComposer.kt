package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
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
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberContainer
import com.example.ui.theme.SteelText
import com.example.ui.theme.fontForScript

@Composable
fun ChatComposer(
    draftText: String,
    personality: AssistantPersonality,
    languageMode: LanguageMode,
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    isUsingSampleMode: Boolean,
    partialTranscript: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicToggle: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    val isMikasa = personality == AssistantPersonality.MIKASA
    val personaAccent by animateColorAsState(
        targetValue = if (isMikasa) MikasaCrimson else ArcCyan,
        label = "composer_accent",
    )
    val personaContainer by animateColorAsState(
        targetValue = if (isMikasa) MikasaContainer else ArcCyanContainer,
        label = "composer_container",
    )
    val onPersonaAccent = if (isMikasa) OnMikasaCrimson else OnArcCyan

    val micBg by animateColorAsState(
        targetValue = if (isListening) CrimsonAlert else personaContainer,
        label = "mic_bg",
    )
    val micTint by animateColorAsState(
        targetValue = if (isListening) IceWhite else personaAccent,
        label = "mic_tint",
    )
    val canSend = draftText.isNotBlank() && !isThinking

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(DeepSlate.copy(alpha = 0.94f))
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
        ) {
            AnimatedVisibility(
                visible = isListening || isSpeaking,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isListening) personaContainer.copy(alpha = 0.8f) else SolarAmberContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isListening) EmeraldPulse.copy(alpha = 0.55f) else SolarAmber.copy(alpha = 0.5f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isListening) EmeraldPulse else SolarAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isListening && partialTranscript.isNotBlank() -> partialTranscript
                                isListening -> if (isHindiUi) "सुन रहा हूँ… (${languageMode.label})" else "Listening… (${languageMode.label})"
                                isMikasa -> if (isHindiUi) "मिकासा बोल रही है…" else "Mikasa is speaking…"
                                else -> if (isHindiUi) "जार्विस बोल रहा है…" else "Jarvis is speaking…"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = fontForScript(partialTranscript.ifBlank { if (isHindiUi) "हि" else "EN" })
                            ),
                            color = IceWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSpeaking && !isListening) {
                            IconButton(
                                onClick = onStopSpeaking,
                                modifier = Modifier.testTag("stop_tts_banner_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_speaking),
                                    tint = SolarAmber,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = ElevatedGlass,
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        isListening -> EmeraldPulse
                        isMikasa -> MikasaOutline
                        else -> HudOutlineBright
                    },
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onMicToggle,
                        modifier = Modifier
                            .testTag("voice_input_button")
                            .padding(start = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(micBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                tint = micTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    TextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field"),
                        placeholder = {
                            val name = if (isHindiUi) personality.displayNameHi else personality.displayName.replaceFirstChar { it.uppercase() }.lowercase().replaceFirstChar { it.uppercase() }
                            Text(
                                text = when (languageMode) {
                                    LanguageMode.HINDI -> "$name से बोलें या लिखें…"
                                    LanguageMode.ENGLISH -> "Ask $name or tap the mic…"
                                    LanguageMode.AUTO -> "Message $name (EN / हिन्दी)…"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = IceWhite,
                            fontFamily = fontForScript(draftText),
                        ),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = { if (canSend) onSend() }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = personaAccent,
                        ),
                    )

                    IconButton(
                        onClick = onSend,
                        enabled = canSend,
                        modifier = Modifier
                            .testTag("send_message_button")
                            .padding(end = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (canSend) personaAccent else HudOutline.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = if (canSend) onPersonaAccent else SteelText,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isHindiUi) {
                        "${personality.displayNameHi} • ${languageMode.sttLocaleTag}"
                    } else {
                        "${personality.displayName} • ${languageMode.sttLocaleTag}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                )
                Text(
                    text = when {
                        isUsingSampleMode && isHindiUi -> "नमूना मोड • FIREBASE आवश्यक"
                        isUsingSampleMode -> "SAMPLE MODE • FIREBASE REQUIRED"
                        isHindiUi -> "लाइव GEMINI AI • सुरक्षित"
                        else -> "LIVE GEMINI AI • SECURED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUsingSampleMode) SolarAmber.copy(alpha = 0.85f) else EmeraldPulse.copy(alpha = 0.85f),
                )
            }
        }
    }
}
