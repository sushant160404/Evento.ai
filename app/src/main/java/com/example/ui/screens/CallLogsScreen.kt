package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.CallLogFilter
import com.example.data.CallStatus
import com.example.data.EventoUiState
import com.example.data.GuestCallLog
import com.example.ui.components.EventoBrandHeader
import com.example.ui.components.GlassAccentCard
import com.example.ui.components.GlassTone
import com.example.ui.components.ListenPillButton
import com.example.ui.theme.GlassListenPillBg
import com.example.ui.theme.GlassListenPillBorder
import com.example.ui.theme.GlassRowBorder

@Composable
fun CallLogsScreen(
    uiState: EventoUiState,
    onSelectFilter: (CallLogFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCallLog: (String) -> Unit,
    onSaveGuest: (GuestCallLog, Boolean) -> Unit,
    onDeleteGuest: (String) -> Unit,
    onImportCsvClick: () -> Unit,
    onStartAiCall: (GuestCallLog) -> Unit,
    onDialGuest: (GuestCallLog) -> Unit,
    onWhatsAppGuest: (GuestCallLog) -> Unit,
    onPlayTranscript: (String, String, AssistantLanguage) -> Unit,
    onSummarizeCall: (GuestCallLog) -> Unit,
    onOpenLiveMonitor: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingGuest by remember { mutableStateOf<GuestCallLog?>(null) }
    var showAddGuestDialog by remember { mutableStateOf(false) }
    var guestToDelete by remember { mutableStateOf<GuestCallLog?>(null) }

    val query = uiState.callLogsSearchQuery.trim().lowercase()
    val matchingCalls = uiState.callLogs.filter { log ->
        val statusMatch = when (uiState.callLogsFilter) {
            CallLogFilter.ALL -> true
            CallLogFilter.CONFIRMED -> log.status == CallStatus.CONFIRMED || log.status == CallStatus.VOICEMAIL
            CallLogFilter.PENDING -> log.status == CallStatus.PENDING || log.status == CallStatus.LIVE
            CallLogFilter.DECLINED -> log.status == CallStatus.DECLINED
            CallLogFilter.ESCALATED -> log.status == CallStatus.ESCALATED
        }
        val queryMatch = query.isEmpty() ||
            log.guestName.lowercase().contains(query) ||
            log.phoneNumber.lowercase().contains(query) ||
            log.summary.lowercase().contains(query) ||
            log.dietaryNote.orEmpty().lowercase().contains(query)
        statusMatch && queryMatch
    }
    val selectedCall = matchingCalls.find { it.id == uiState.selectedCallLogId }
        ?: matchingCalls.firstOrNull()
    val filteredCalls = matchingCalls.filter { it.id != selectedCall?.id }

    val playbackId = selectedCall?.let { "transcript_${it.id}" }
    val isPlaying = playbackId != null && uiState.activePlayingId == playbackId

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                EventoBrandHeader(
                    eventSubtitle = uiState.profile.eventTitle,
                    onOpenSettings = onOpenSettings
                )
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.call_logs_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActionPillChip(
                                icon = Icons.Rounded.UploadFile,
                                label = "CSV",
                                emphasized = false,
                                onClick = onImportCsvClick,
                                testTag = "import_csv_button"
                            )
                            ActionPillChip(
                                icon = Icons.Rounded.Add,
                                label = "Guest",
                                emphasized = true,
                                onClick = { showAddGuestDialog = true },
                                testTag = "add_guest_button"
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.callLogsSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Search guests, phone, or dietary notes…",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (uiState.callLogsSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = GlassRowBorder,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("call_logs_search_input")
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterPillChip(
                                label = stringResource(R.string.filter_all_format, uiState.metrics.totalCallsCount),
                                selected = uiState.callLogsFilter == CallLogFilter.ALL,
                                onClick = { onSelectFilter(CallLogFilter.ALL) },
                                testTag = "filter_all"
                            )
                        }
                        item {
                            FilterPillChip(
                                label = stringResource(R.string.filter_confirmed),
                                selected = uiState.callLogsFilter == CallLogFilter.CONFIRMED,
                                onClick = { onSelectFilter(CallLogFilter.CONFIRMED) },
                                testTag = "filter_confirmed"
                            )
                        }
                        item {
                            FilterPillChip(
                                label = "Pending",
                                selected = uiState.callLogsFilter == CallLogFilter.PENDING,
                                onClick = { onSelectFilter(CallLogFilter.PENDING) },
                                testTag = "filter_pending"
                            )
                        }
                        item {
                            FilterPillChip(
                                label = "Declined",
                                selected = uiState.callLogsFilter == CallLogFilter.DECLINED,
                                onClick = { onSelectFilter(CallLogFilter.DECLINED) },
                                testTag = "filter_declined"
                            )
                        }
                        item {
                            FilterPillChip(
                                label = stringResource(R.string.filter_escalated),
                                selected = uiState.callLogsFilter == CallLogFilter.ESCALATED,
                                onClick = { onSelectFilter(CallLogFilter.ESCALATED) },
                                testTag = "filter_escalated"
                            )
                        }
                    }
                }
            }

            // Selected Call Transcript & Outreach Highlight Card
            if (selectedCall != null && playbackId != null) {
                item {
                    GlassAccentCard(
                        tone = GlassTone.TEAL,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                        text = selectedCall.guestName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${selectedCall.phoneNumber} • Party ${selectedCall.partySize}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = Color.White.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = selectedCall.highlightDetail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                ListenPillButton(
                                    isPlaying = isPlaying,
                                    onClick = {
                                        onPlayTranscript(
                                            playbackId,
                                            selectedCall.transcriptQuote,
                                            selectedCall.language
                                        )
                                    },
                                    testTag = "transcript_listen_button"
                                )
                            }

                            Text(
                                text = "“${selectedCall.transcriptQuote}”",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.94f)
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item {
                                    CardActionPill(
                                        icon = Icons.Rounded.Mic,
                                        label = "AI Call",
                                        onClick = { onStartAiCall(selectedCall) },
                                        testTag = "guest_ai_call_button"
                                    )
                                }
                                item {
                                    CardActionPill(
                                        icon = Icons.Rounded.Call,
                                        label = "Call",
                                        onClick = { onDialGuest(selectedCall) },
                                        testTag = "guest_dial_button"
                                    )
                                }
                                item {
                                    CardActionPill(
                                        icon = Icons.Rounded.Chat,
                                        label = "WhatsApp",
                                        onClick = { onWhatsAppGuest(selectedCall) },
                                        testTag = "guest_whatsapp_button"
                                    )
                                }
                                item {
                                    CardActionPill(
                                        icon = Icons.Rounded.AutoAwesome,
                                        label = "Gemini Recap",
                                        onClick = { onSummarizeCall(selectedCall) },
                                        testTag = "call_log_ai_recap_button"
                                    )
                                }
                                item {
                                    CardActionPill(
                                        icon = Icons.Rounded.Edit,
                                        label = "Edit",
                                        onClick = { editingGuest = selectedCall },
                                        testTag = "guest_edit_button"
                                    )
                                }
                                item {
                                    CardActionPill(
                                        icon = Icons.Rounded.DeleteOutline,
                                        label = "Delete",
                                        onClick = { guestToDelete = selectedCall },
                                        testTag = "guest_delete_button"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedCall == null && filteredCalls.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.empty_calls_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredCalls, key = { it.id }) { call ->
                    CallActivityPillRow(
                        call = call,
                        onClick = {
                            if (call.status == CallStatus.LIVE) {
                                onOpenLiveMonitor()
                            } else {
                                onSelectCallLog(call.id)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }

    if (showAddGuestDialog) {
        AddEditGuestDialog(
            initialGuest = null,
            onDismiss = { showAddGuestDialog = false },
            onSave = { guest, isNew ->
                onSaveGuest(guest, isNew)
                showAddGuestDialog = false
            }
        )
    }

    val currentEditing = editingGuest
    if (currentEditing != null) {
        AddEditGuestDialog(
            initialGuest = currentEditing,
            onDismiss = { editingGuest = null },
            onSave = { guest, isNew ->
                onSaveGuest(guest, isNew)
                editingGuest = null
            }
        )
    }

    val deleting = guestToDelete
    if (deleting != null) {
        DeleteGuestConfirmDialog(
            guestName = deleting.guestName,
            onConfirm = {
                onDeleteGuest(deleting.id)
                guestToDelete = null
            },
            onDismiss = { guestToDelete = null }
        )
    }
}

@Composable
private fun ActionPillChip(
    icon: ImageVector,
    label: String,
    emphasized: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)
        },
        border = if (emphasized) null else BorderStroke(1.dp, GlassRowBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CardActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = GlassListenPillBg,
        border = BorderStroke(1.dp, GlassListenPillBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f)
        },
        animationSpec = tween(140),
        label = "filterChipBg"
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        border = if (selected) null else BorderStroke(1.dp, GlassRowBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}
