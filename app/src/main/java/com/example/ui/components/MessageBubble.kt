package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GroundingSourceCodec
import com.example.data.model.AssistantPersonality
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudOutlineBright
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MikasaContainer
import com.example.ui.theme.MikasaCrimson
import com.example.ui.theme.MikasaOutline
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberContainer
import com.example.ui.theme.SteelText
import com.example.ui.theme.fontForScript
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageBubble(
    message: ChatMessageEntity,
    isSpeakingThis: Boolean,
    onToggleSpeak: () -> Unit,
    onCopiedFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val timeLabel = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }
    val isHindiMessage = message.languageTag.startsWith("hi")
    val scriptFont = remember(message.text) { fontForScript(message.text) }
    val persona = remember(message.personalityId) { AssistantPersonality.fromId(message.personalityId) }
    val sources = remember(message.sourcesJson) { GroundingSourceCodec.decode(message.sourcesJson) }
    val isMikasa = persona == AssistantPersonality.MIKASA
    val personaAccent = if (isMikasa) MikasaCrimson else ArcCyan
    val personaContainer = if (isMikasa) MikasaContainer else ArcCyanContainer
    val personaOutline = if (isMikasa) MikasaOutline else HudOutline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
    ) {
        if (!message.isUser) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, end = 8.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(personaContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isMikasa) Icons.Rounded.Shield else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = personaAccent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .weight(1f, fill = false),
            shape = if (message.isUser) {
                RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
            } else {
                RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
            },
            color = if (message.isUser) ElevatedGlass else PanelNavy.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isSpeakingThis -> personaAccent
                    message.isUser -> HudOutlineBright
                    else -> personaOutline
                },
            ),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 11.dp,
                    bottom = if (message.isUser) 9.dp else 4.dp,
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (message.isUser) {
                            if (isHindiMessage) "आप" else "YOU"
                        } else {
                            persona.displayName
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isUser) SteelText else personaAccent,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = personaContainer.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = if (isHindiMessage) "हिं" else "EN",
                            style = MaterialTheme.typography.labelSmall,
                            color = personaAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                    if (!message.isUser && message.isSampleResponse) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SolarAmberContainer,
                            border = BorderStroke(0.5.dp, SolarAmber.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isHindiMessage) R.string.badge_sample_hi else R.string.badge_sample_en
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = scriptFont),
                    color = IceWhite,
                )

                if (!message.isUser && sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isHindiMessage) "स्रोत" else "SOURCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sources.forEachIndexed { idx, source ->
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (GroundingSourceCodec.isSafeWebUrl(source.uri)) {
                                            runCatching { uriHandler.openUri(source.uri) }
                                        }
                                    }
                                    .testTag("source_chip_${message.id}_$idx"),
                                shape = RoundedCornerShape(10.dp),
                                color = ElevatedGlass.copy(alpha = 0.85f),
                                border = BorderStroke(0.75.dp, personaOutline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = personaAccent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = source.domain.ifBlank { source.title },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.cd_open_source),
                                        tint = SteelText,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (!message.isUser) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onToggleSpeak,
                            modifier = Modifier.testTag("speak_message_${message.id}"),
                        ) {
                            Icon(
                                imageVector = if (isSpeakingThis) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                contentDescription = stringResource(
                                    if (isSpeakingThis) R.string.cd_stop_speaking else R.string.cd_speak_message
                                ),
                                tint = if (isSpeakingThis) SolarAmber else personaAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.text))
                                onCopiedFeedback()
                            },
                            modifier = Modifier.testTag("copy_message_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_message),
                                tint = SteelText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (isSpeakingThis) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindiMessage) "बोल रहा है…" else "SPEAKING…",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarAmber,
                            )
                        }
                    }
                }
            }
        }
    }
}
