package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.CallSettingsState
import com.example.data.EventoUiState
import com.example.data.VoicePersona
import com.example.ui.components.EventoSubScreenTopBar
import com.example.ui.components.GlassAccentCard
import com.example.ui.components.GlassSurfaceContainer
import com.example.ui.components.GlassTone
import com.example.ui.components.ListenPillButton
import com.example.ui.theme.GlassRowBorder

@Composable
fun AssistantPreferencesScreen(
    uiState: EventoUiState,
    onBack: () -> Unit,
    onOpenSelectVoice: () -> Unit,
    onPreviewVoice: (String, VoicePersona, AssistantLanguage) -> Unit,
    onSaveCallSettings: (CallSettingsState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeVoice = uiState.selectedVoice
    var showScriptEditor by remember { mutableStateOf(false) }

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
                    title = stringResource(R.string.assistant_prefs_title),
                    onBack = onBack
                )
            }

            // Hero Assistant Voice Card
            item {
                GlassAccentCard(
                    tone = activeVoice.tone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.assistant_voice_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            IconButton(
                                onClick = onOpenSelectVoice,
                                modifier = Modifier.testTag("edit_assistant_voice_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
                                        .border(1.dp, GlassRowBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.cd_change_voice),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = activeVoice.displayName,
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = activeVoice.descriptor,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        val heroPlaybackId = "prefs_hero_${activeVoice.id}"
                        ListenPillButton(
                            isPlaying = uiState.activePlayingId == heroPlaybackId,
                            onClick = {
                                onPreviewVoice(heroPlaybackId, activeVoice, uiState.previewLanguage)
                            },
                            testTag = "prefs_hero_listen"
                        )
                    }
                }
            }

            // Assistant Languages Section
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
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.assistant_languages_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onOpenSelectVoice)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("change_language_link"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.action_change),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LanguagePreviewCard(
                            tone = GlassTone.MAGENTA,
                            roleLabel = stringResource(R.string.lang_primary),
                            languageLabel = stringResource(R.string.lang_english),
                            enabled = uiState.englishEnabled,
                            isPlaying = uiState.activePlayingId == "prefs_lang_en",
                            onListen = {
                                onPreviewVoice("prefs_lang_en", activeVoice, AssistantLanguage.ENGLISH)
                            },
                            testTag = "prefs_listen_en",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        LanguagePreviewCard(
                            tone = GlassTone.EMERALD,
                            roleLabel = stringResource(R.string.lang_additional),
                            languageLabel = stringResource(R.string.lang_hindi),
                            enabled = uiState.hindiEnabled,
                            isPlaying = uiState.activePlayingId == "prefs_lang_hi",
                            onListen = {
                                onPreviewVoice("prefs_lang_hi", activeVoice, AssistantLanguage.HINDI)
                            },
                            testTag = "prefs_listen_hi",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // Active Event Script Summary
            item {
                GlassSurfaceContainer(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { showScriptEditor = true }
                        .testTag("edit_script_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = uiState.profile.eventTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${uiState.callSettings.scriptSummary} • Tap to edit script",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScriptEditor) {
        ScriptEditorDialog(
            settings = uiState.callSettings,
            onDismiss = { showScriptEditor = false },
            onSave = { updated ->
                onSaveCallSettings(updated)
                showScriptEditor = false
            }
        )
    }
}

@Composable
private fun LanguagePreviewCard(
    tone: GlassTone,
    roleLabel: String,
    languageLabel: String,
    enabled: Boolean,
    isPlaying: Boolean,
    onListen: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    GlassAccentCard(tone = tone, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (enabled) roleLabel else "Paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Text(
                    text = languageLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            ListenPillButton(
                isPlaying = isPlaying,
                onClick = onListen,
                testTag = testTag
            )
        }
    }
}
