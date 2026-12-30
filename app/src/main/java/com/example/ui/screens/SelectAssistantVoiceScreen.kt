package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.EventoUiState
import com.example.data.VoicePersona
import com.example.data.buildVoicePreviewPhrase
import com.example.ui.components.EventoSubScreenTopBar
import com.example.ui.components.GlassAccentCard
import com.example.ui.components.GlassSurfaceContainer
import com.example.ui.components.ListenPillButton
import com.example.ui.theme.VoiceTealBaseTop

@Composable
fun SelectAssistantVoiceScreen(
    uiState: EventoUiState,
    onBack: () -> Unit,
    onSelectVoice: (VoicePersona) -> Unit,
    onPreviewVoice: (String, VoicePersona, AssistantLanguage) -> Unit,
    onToggleLanguage: (AssistantLanguage, Boolean) -> Unit,
    onSelectPreviewLanguage: (AssistantLanguage) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val previewPhrase = buildVoicePreviewPhrase(uiState.selectedVoice, uiState.previewLanguage)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                EventoSubScreenTopBar(
                    title = stringResource(R.string.select_voice_topbar),
                    onBack = onBack
                )
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.select_voice_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.select_voice_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 2x2 Voice Persona Grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoicePersonaCard(
                            voice = VoicePersona.CLARA,
                            isSelected = uiState.selectedVoice == VoicePersona.CLARA,
                            isPlaying = uiState.activePlayingId == "grid_${VoicePersona.CLARA.id}",
                            onSelect = { onSelectVoice(VoicePersona.CLARA) },
                            onListen = {
                                onPreviewVoice(
                                    "grid_${VoicePersona.CLARA.id}",
                                    VoicePersona.CLARA,
                                    uiState.previewLanguage
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        VoicePersonaCard(
                            voice = VoicePersona.ORION,
                            isSelected = uiState.selectedVoice == VoicePersona.ORION,
                            isPlaying = uiState.activePlayingId == "grid_${VoicePersona.ORION.id}",
                            onSelect = { onSelectVoice(VoicePersona.ORION) },
                            onListen = {
                                onPreviewVoice(
                                    "grid_${VoicePersona.ORION.id}",
                                    VoicePersona.ORION,
                                    uiState.previewLanguage
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoicePersonaCard(
                            voice = VoicePersona.ARIA,
                            isSelected = uiState.selectedVoice == VoicePersona.ARIA,
                            isPlaying = uiState.activePlayingId == "grid_${VoicePersona.ARIA.id}",
                            onSelect = { onSelectVoice(VoicePersona.ARIA) },
                            onListen = {
                                onPreviewVoice(
                                    "grid_${VoicePersona.ARIA.id}",
                                    VoicePersona.ARIA,
                                    uiState.previewLanguage
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        VoicePersonaCard(
                            voice = VoicePersona.NOVA,
                            isSelected = uiState.selectedVoice == VoicePersona.NOVA,
                            isPlaying = uiState.activePlayingId == "grid_${VoicePersona.NOVA.id}",
                            onSelect = { onSelectVoice(VoicePersona.NOVA) },
                            onListen = {
                                onPreviewVoice(
                                    "grid_${VoicePersona.NOVA.id}",
                                    VoicePersona.NOVA,
                                    uiState.previewLanguage
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // Bottom Language Preview Card
            item {
                GlassSurfaceContainer(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.language_preview_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (uiState.englishEnabled && uiState.hindiEnabled) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PreviewLanguageChip(
                                            label = "EN",
                                            selected = uiState.previewLanguage == AssistantLanguage.ENGLISH,
                                            onClick = { onSelectPreviewLanguage(AssistantLanguage.ENGLISH) },
                                            testTag = "preview_lang_en"
                                        )
                                        PreviewLanguageChip(
                                            label = "HI",
                                            selected = uiState.previewLanguage == AssistantLanguage.HINDI,
                                            onClick = { onSelectPreviewLanguage(AssistantLanguage.HINDI) },
                                            testTag = "preview_lang_hi"
                                        )
                                    }
                                }
                            }
                            Text(
                                text = previewPhrase,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LanguageTogglePill(
                                label = stringResource(R.string.lang_english),
                                checked = uiState.englishEnabled,
                                isHighlighted = uiState.englishEnabled && uiState.previewLanguage == AssistantLanguage.ENGLISH,
                                onCheckedChange = { onToggleLanguage(AssistantLanguage.ENGLISH, it) },
                                testTag = "switch_language_en",
                                modifier = Modifier.weight(1f)
                            )
                            LanguageTogglePill(
                                label = stringResource(R.string.lang_hindi),
                                checked = uiState.hindiEnabled,
                                isHighlighted = uiState.hindiEnabled && uiState.previewLanguage == AssistantLanguage.HINDI,
                                onCheckedChange = { onToggleLanguage(AssistantLanguage.HINDI, it) },
                                testTag = "switch_language_hi",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoicePersonaCard(
    voice: VoicePersona,
    isSelected: Boolean,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onListen: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassAccentCard(
        tone = voice.tone,
        selected = isSelected,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .semantics { selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .testTag("voice_card_${voice.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = voice.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = voice.descriptor,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            ListenPillButton(
                isPlaying = isPlaying,
                onClick = onListen,
                testTag = "voice_listen_${voice.id}"
            )
        }
    }
}

@Composable
private fun LanguageTogglePill(
    label: String,
    checked: Boolean,
    isHighlighted: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isHighlighted) {
        VoiceTealBaseTop
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isHighlighted) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                uncheckedThumbColor = MaterialTheme.colorScheme.inverseSurface,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedBorderColor = Color.Transparent,
                checkedBorderColor = Color.Transparent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PreviewLanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { this.selected = selected }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
