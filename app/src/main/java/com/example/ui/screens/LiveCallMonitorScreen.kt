package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.EventoUiState
import com.example.data.TranscriptMessage
import com.example.data.formatDuration
import com.example.ui.components.EventoSubScreenTopBar
import com.example.ui.components.GlassAccentCard
import com.example.ui.components.GlassSurfaceContainer
import com.example.ui.components.GlassTone
import com.example.ui.theme.GlassListenPillBg
import com.example.ui.theme.GlassListenPillBorder
import com.example.ui.theme.MonoSmStyle
import com.example.ui.theme.StatTileBg

@Composable
fun LiveCallMonitorScreen(
    uiState: EventoUiState,
    onBack: () -> Unit,
    onToggleMuteAi: () -> Unit,
    onTakeOver: () -> Unit,
    onEndCall: () -> Unit,
    onRestartCall: () -> Unit,
    onStartMicRecognition: () -> Unit,
    onStopMicRecognition: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onSendGuestMessage: (String) -> Unit,
    onRetryLastTurn: () -> Unit,
    onDismissAiError: () -> Unit,
    onGenerateCallSummary: () -> Unit,
    onToggleAutoListen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeCall = uiState.activeCall
    val listState = rememberLazyListState()
    var typedInput by remember { mutableStateOf("") }

    LaunchedEffect(activeCall.transcript.size, activeCall.isAiThinking) {
        if (activeCall.transcript.isNotEmpty()) {
            listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartMicRecognition()
        } else {
            onMicPermissionDenied()
        }
    }

    val onMicTap = {
        if (activeCall.isListeningMic) {
            onStopMicRecognition()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                onStartMicRecognition()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val statusText = when {
        activeCall.isEnded -> stringResource(R.string.monitor_ended_badge)
        activeCall.isAiThinking -> "Gemini AI Thinking…"
        activeCall.isListeningMic -> stringResource(R.string.monitor_listening_badge)
        activeCall.isHostConnected -> stringResource(R.string.monitor_connected_badge)
        activeCall.isAiMuted -> stringResource(R.string.monitor_muted_badge, uiState.selectedVoice.displayName)
        else -> "${uiState.selectedVoice.displayName} • Gemini Live"
    }

    val quickRoutingPrompts = listOf(
        "Confirm +2" to "Namaste, yes! My family of three will definitely attend the Sangeet and wedding.",
        "Jain / Veg" to "Please note Jain vegetarian meals with no onion or garlic for two guests.",
        "Valet?" to "What time does valet parking open at Taj Palace and what is the dress code?",
        "Airport cab" to "Can I speak to Ananya about airport pickup from Mumbai T2 for my parents?"
    )

    val submitTyped = {
        val text = typedInput.trim()
        if (text.isNotEmpty() && !activeCall.isAiThinking && !activeCall.isEnded) {
            onSendGuestMessage(text)
            typedInput = ""
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactHeight = maxHeight < 600.dp

        val heroCardContent: @Composable () -> Unit = {
            // Active Call Hero Glass Card
            GlassAccentCard(
                tone = GlassTone.TEAL,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StatTileBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (activeCall.isAiThinking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = activeCall.guestName,
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = activeCall.phoneNumber,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    LiveWaveformBars(
                        isAnimating = !activeCall.isEnded && (!activeCall.isAiMuted || activeCall.isListeningMic || activeCall.isAiThinking || activeCall.isHostConnected)
                    )

                    if (!activeCall.isEnded) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = onMicTap,
                                    enabled = !activeCall.isAiThinking,
                                    shape = CircleShape,
                                    color = if (activeCall.isListeningMic) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        GlassListenPillBg
                                    },
                                    border = BorderStroke(1.dp, GlassListenPillBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("live_mic_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (activeCall.isListeningMic) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                                            contentDescription = stringResource(R.string.action_voice_capture),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                if (activeCall.isListeningMic) R.string.action_stop_capture else R.string.action_voice_capture
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onToggleAutoListen,
                                    shape = CircleShape,
                                    color = if (activeCall.autoListenEnabled) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        GlassListenPillBg
                                    },
                                    border = BorderStroke(1.dp, GlassListenPillBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("auto_listen_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Hearing,
                                            contentDescription = "Auto-listen after AI reply",
                                            tint = if (activeCall.autoListenEnabled) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                Color.White
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (activeCall.autoListenEnabled) "Auto On" else "Auto",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (activeCall.autoListenEnabled) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                Color.White
                                            }
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Turn-based voice • Barge-in enabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    } else {
                        Surface(
                            onClick = onRestartCall,
                            shape = CircleShape,
                            color = GlassListenPillBg,
                            border = BorderStroke(1.dp, GlassListenPillBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("restart_call_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Reconnect Monitor",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Reconnect Monitor",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = activeCall.partialSpeechText.isNotBlank()) {
                        Text(
                            text = "“${activeCall.partialSpeechText}”",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        val sectionHeaderContent: @Composable () -> Unit = {
            // Section Header + AI Recap Action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.section_live_transcript),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    onClick = onGenerateCallSummary,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_ai_summary_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "AI Recap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        val errorBannerContent: @Composable () -> Unit = {
            AnimatedVisibility(visible = activeCall.aiError != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeCall.aiError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(onClick = onRetryLastTurn) {
                            Text(
                                text = "Retry",
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(onClick = onDismissAiError) {
                            Text(
                                text = "Hide",
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .padding(bottom = 12.dp)
        ) {
            EventoSubScreenTopBar(
                title = stringResource(R.string.monitor_title),
                onBack = onBack,
                trailingContent = {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = formatDuration(activeCall.elapsedSeconds),
                            style = MonoSmStyle,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (!isCompactHeight) {
                heroCardContent()
                Spacer(modifier = Modifier.height(12.dp))
                sectionHeaderContent()
                errorBannerContent()
                Spacer(modifier = Modifier.height(4.dp))
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isCompactHeight) {
                    item(key = "compact_hero") {
                        heroCardContent()
                    }
                    item(key = "compact_header") {
                        Column {
                            Spacer(modifier = Modifier.height(4.dp))
                            sectionHeaderContent()
                            errorBannerContent()
                        }
                    }
                }
                items(activeCall.transcript, key = { it.id }) { msg ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        TranscriptBubbleCard(message = msg)
                    }
                }
            }

            if (!activeCall.isEnded) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickRoutingPrompts) { (label, phrase) ->
                        Surface(
                            onClick = { onSendGuestMessage(phrase) },
                            enabled = !activeCall.isAiThinking,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("quick_route_${label.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Live Gemini Conversation Input Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = typedInput,
                        onValueChange = { typedInput = it },
                        placeholder = {
                            Text(
                                text = "Ask Gemini as guest…",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitTyped() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gemini_message_input")
                    )
                    IconButton(
                        onClick = submitTyped,
                        enabled = typedInput.isNotBlank() && !activeCall.isAiThinking,
                        modifier = Modifier.testTag("gemini_send_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (typedInput.isNotBlank() && !activeCall.isAiThinking) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send to Gemini AI",
                                tint = if (typedInput.isNotBlank() && !activeCall.isAiThinking) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Bottom 3-Column Call Control Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSurfaceContainer(
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(enabled = !activeCall.isEnded, onClick = onToggleMuteAi)
                        .testTag("mute_ai_button")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (activeCall.isAiMuted) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(
                                if (activeCall.isAiMuted) R.string.action_unmute_ai else R.string.action_mute_ai
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = onTakeOver,
                    enabled = !activeCall.isEnded,
                    shape = CircleShape,
                    color = if (activeCall.isHostConnected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("takeover_button")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (activeCall.isHostConnected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(
                                if (activeCall.isHostConnected) R.string.action_connected else R.string.action_take_over
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCall.isHostConnected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (activeCall.isEnded) {
                            onBack()
                        } else {
                            onEndCall()
                        }
                    },
                    shape = CircleShape,
                    color = if (activeCall.isEnded) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("end_call_button")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = null,
                            tint = if (activeCall.isEnded) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (activeCall.isEnded) {
                                "Done"
                            } else {
                                stringResource(R.string.action_end_call)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCall.isEnded) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveWaveformBars(isAnimating: Boolean) {
    val barSpecs: List<Pair<Dp, Color>> = listOf(
        16.dp to Color.White,
        28.dp to MaterialTheme.colorScheme.primary,
        20.dp to Color.White,
        32.dp to MaterialTheme.colorScheme.secondary,
        24.dp to Color.White,
        16.dp to MaterialTheme.colorScheme.primary
    )
    val transition = rememberInfiniteTransition(label = "waveform")

    Row(
        modifier = Modifier.height(34.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        barSpecs.forEachIndexed { index, (barHeight, barColor) ->
            val scaleY by transition.animateFloat(
                initialValue = 0.4f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 720,
                        delayMillis = index * 95,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$index"
            )
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(barHeight)
                    .graphicsLayer {
                        this.scaleY = if (isAnimating) scaleY else 0.35f
                    }
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun TranscriptBubbleCard(message: TranscriptMessage) {
    val labelColor = when {
        message.isAssistant -> MaterialTheme.colorScheme.primary
        message.isHost -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }

    GlassSurfaceContainer(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = message.speakerName,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
                if (message.routingTag != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = message.routingTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "“${message.text}”",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
