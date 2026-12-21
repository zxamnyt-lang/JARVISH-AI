package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.MemoryEntity
import com.example.data.model.AssistantPersonality
import com.example.data.model.LanguageMode
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedGlass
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
import com.example.ui.theme.SteelText
import com.example.ui.theme.fontForScript

@Composable
fun MemorySheetContent(
    memories: List<MemoryEntity>,
    activePersonality: AssistantPersonality,
    languageMode: LanguageMode,
    onAddMemory: (content: String, category: String, scope: String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearScope: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHindiUi = languageMode == LanguageMode.HINDI
    var selectedScope by remember(activePersonality) { mutableStateOf(activePersonality.id) }
    var draftMemory by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MemoryEntity.CATEGORY_PREFERENCE) }

    val isMikasaScope = selectedScope == AssistantPersonality.MIKASA.id
    val accent = when (selectedScope) {
        AssistantPersonality.MIKASA.id -> MikasaCrimson
        AssistantPersonality.JARVIS.id -> ArcCyan
        else -> if (activePersonality == AssistantPersonality.MIKASA) MikasaCrimson else ArcCyan
    }
    val onAccent = if (accent == MikasaCrimson) OnMikasaCrimson else OnArcCyan
    val accentContainer = if (accent == MikasaCrimson) MikasaContainer else ArcCyanContainer
    val outline = if (isMikasaScope) MikasaOutline else HudOutline

    val filteredMemories = remember(memories, selectedScope) {
        memories.filter { it.personalityScope.equals(selectedScope, ignoreCase = true) }
    }

    val scopes = listOf(
        AssistantPersonality.JARVIS.id to "JARVIS",
        AssistantPersonality.MIKASA.id to "MIKASA",
        MemoryEntity.SCOPE_ALL to (if (isHindiUi) "साझा" else "SHARED"),
    )

    val categories = listOf(
        MemoryEntity.CATEGORY_PROFILE to (if (isHindiUi) "परिचय" else "Profile"),
        MemoryEntity.CATEGORY_PREFERENCE to (if (isHindiUi) "पसंद" else "Preference"),
        MemoryEntity.CATEGORY_NOTE to (if (isHindiUi) "नोट" else "Note"),
    )

    val scopeDisplayName = when (selectedScope) {
        AssistantPersonality.JARVIS.id -> if (isHindiUi) "जार्विस" else "JARVIS"
        AssistantPersonality.MIKASA.id -> if (isHindiUi) "मीकासा" else "MIKASA"
        else -> if (isHindiUi) "साझा" else "Shared"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindiUi) "सहेजी गई यादें" else "SAVED MEMORIES",
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite,
                modifier = Modifier.weight(1f),
            )
            if (filteredMemories.isNotEmpty()) {
                TextButton(
                    onClick = { onClearScope(selectedScope) },
                    modifier = Modifier.testTag("clear_scope_memories_button"),
                ) {
                    Text(
                        text = if (isHindiUi) "हटाएँ" else "Clear $scopeDisplayName",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_panel),
                    tint = SteelText,
                )
            }
        }

        // Separate memory scope selector: JARVIS | MIKASA | SHARED
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            scopes.forEach { (scopeId, label) ->
                val selected = selectedScope == scopeId
                val chipAccent = when (scopeId) {
                    AssistantPersonality.MIKASA.id -> MikasaCrimson
                    AssistantPersonality.JARVIS.id -> ArcCyan
                    else -> IceWhite
                }
                val chipContainer = when (scopeId) {
                    AssistantPersonality.MIKASA.id -> MikasaContainer
                    AssistantPersonality.JARVIS.id -> ArcCyanContainer
                    else -> ElevatedGlass
                }
                val count = remember(memories, scopeId) {
                    memories.count { it.personalityScope.equals(scopeId, ignoreCase = true) }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedScope = scopeId }
                        .testTag("memory_scope_$scopeId"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) chipContainer else PanelNavy,
                    border = BorderStroke(1.dp, if (selected) chipAccent else HudOutline),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = if (count > 0) "$label ($count)" else label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) chipAccent else SteelText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Grounded privacy note
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PanelNavy,
            border = BorderStroke(1.dp, HudOutline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (isHindiUi) {
                        "JARVIS और मीकासा की निजी यादें अलग-अलग सुरक्षित रहती हैं। \"साझा\" यादें दोनों उपयोग कर सकते हैं। आप चैट में \"याद रखो...\" या \"yaad rakhna...\" भी बोल सकते हैं।"
                    } else {
                        "JARVIS and MIKASA keep separate private memories on your device, plus an optional Shared list. You can also say \"Remember that...\", \"याद रखो...\", or \"yaad rakhna...\"."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = fontForScript(if (isHindiUi) "हि" else "EN"),
                    ),
                    color = SteelText,
                )
            }
        }

        // Category selector chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { (catId, label) ->
                val selected = selectedCategory == catId
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedCategory = catId }
                        .testTag("memory_category_$catId"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentContainer else ElevatedGlass,
                    border = BorderStroke(1.dp, if (selected) accent else HudOutline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) accent else SteelText,
                        )
                    }
                }
            }
        }

        // Add Memory Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draftMemory,
                onValueChange = { if (it.length <= 280) draftMemory = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("memory_input_field"),
                placeholder = {
                    Text(
                        text = if (isHindiUi) {
                            "$scopeDisplayName के लिए नई याद लिखें…"
                        } else {
                            "Save to $scopeDisplayName memory…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = false,
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = IceWhite,
                    fontFamily = fontForScript(draftMemory),
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = HudOutlineBright,
                    cursorColor = accent,
                ),
            )
            Button(
                onClick = {
                    val trimmed = draftMemory.trim()
                    if (trimmed.isNotEmpty()) {
                        onAddMemory(trimmed, selectedCategory, selectedScope)
                        draftMemory = ""
                    }
                },
                enabled = draftMemory.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_memory_button"),
                shape = RoundedCornerShape(12.dp),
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
            }
        }

        HorizontalDivider(color = HudOutline)

        if (filteredMemories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isHindiUi) {
                        "$scopeDisplayName के लिए अभी कोई मेमोरी नहीं है"
                    } else {
                        "No $scopeDisplayName memories saved yet"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSteel,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filteredMemories, key = { it.id }) { memory ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_item_${memory.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedGlass.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, outline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$scopeDisplayName • ${memory.category}".uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = memory.content,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = fontForScript(memory.content),
                                    ),
                                    color = IceWhite,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMemory(memory.id) },
                                modifier = Modifier.testTag("delete_memory_${memory.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_memory),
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
