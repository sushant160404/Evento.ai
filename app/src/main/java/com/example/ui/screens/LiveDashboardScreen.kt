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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.CallStatus
import com.example.data.EventoUiState
import com.example.data.GuestCallLog
import com.example.ui.components.EventoBrandHeader
import com.example.ui.components.GlassAccentCard
import com.example.ui.components.GlassSurfaceContainer
import com.example.ui.components.GlassTone
import com.example.ui.theme.GlassListenPillBg
import com.example.ui.theme.GlassListenPillBorder
import com.example.ui.theme.MonoSmStyle
import com.example.ui.theme.StatTileBg

@Composable
fun LiveDashboardScreen(
    uiState: EventoUiState,
    onTogglePause: () -> Unit,
    onOpenLiveMonitor: () -> Unit,
    onOpenCallLogs: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recentCalls = uiState.callLogs.take(3)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                EventoBrandHeader(
                    eventSubtitle = uiState.profile.eventTitle,
                    onOpenSettings = onOpenSettings
                )
            }

            item {
                HeroCampaignCard(
                    confirmed = uiState.metrics.confirmedCount,
                    pending = uiState.metrics.pendingCount,
                    escalated = uiState.metrics.escalatedCount,
                    paused = uiState.campaignPaused,
                    onTogglePause = onTogglePause,
                    onMonitorLive = onOpenLiveMonitor,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricGlassCard(
                        tone = GlassTone.MAGENTA,
                        label = stringResource(R.string.card_response_rate),
                        value = "${uiState.metrics.responseRatePercent}%",
                        badge = stringResource(R.string.card_response_delta),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    MetricGlassCard(
                        tone = GlassTone.EMERALD,
                        label = stringResource(R.string.card_dietary_notes),
                        value = uiState.metrics.dietaryNotesCount.toString(),
                        badge = stringResource(R.string.card_dietary_status),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.section_recent_calls),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onOpenCallLogs(null) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("dashboard_view_all_calls"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.action_view_all),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(recentCalls, key = { it.id }) { call ->
                CallActivityPillRow(
                    call = call,
                    onClick = {
                        if (call.status == CallStatus.LIVE) {
                            onOpenLiveMonitor()
                        } else {
                            onOpenCallLogs(call.id)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun HeroCampaignCard(
    confirmed: Int,
    pending: Int,
    escalated: Int,
    paused: Boolean,
    onTogglePause: () -> Unit,
    onMonitorLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassAccentCard(
        tone = GlassTone.TEAL,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.dashboard_campaign_eyebrow),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Text(
                        text = stringResource(R.string.dashboard_campaign_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (paused) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = stringResource(if (paused) R.string.status_paused else R.string.status_live),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (paused) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampaignStatTile(
                    value = confirmed.toString(),
                    label = stringResource(R.string.metric_confirmed),
                    modifier = Modifier.weight(1f)
                )
                CampaignStatTile(
                    value = pending.toString(),
                    label = stringResource(R.string.metric_pending),
                    modifier = Modifier.weight(1f)
                )
                CampaignStatTile(
                    value = escalated.toString(),
                    label = stringResource(R.string.metric_escalated),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onTogglePause,
                    shape = CircleShape,
                    color = GlassListenPillBg,
                    border = BorderStroke(1.dp, GlassListenPillBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pause_campaign_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(
                                if (paused) R.string.action_resume_calls else R.string.action_pause_calls
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = onMonitorLive,
                    shape = CircleShape,
                    color = GlassListenPillBg,
                    border = BorderStroke(1.dp, GlassListenPillBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_live_button")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_monitor_live),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.inverseSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.action_monitor_live),
                                tint = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampaignStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StatTileBg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MetricGlassCard(
    tone: GlassTone,
    label: String,
    value: String,
    badge: String,
    modifier: Modifier = Modifier
) {
    GlassAccentCard(tone = tone, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
fun CallActivityPillRow(
    call: GuestCallLog,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = call.status == CallStatus.LIVE
    val icon = when (call.status) {
        CallStatus.CONFIRMED -> Icons.Rounded.CheckCircle
        CallStatus.LIVE -> Icons.Rounded.Call
        CallStatus.PENDING -> Icons.Rounded.Schedule
        CallStatus.ESCALATED -> Icons.Rounded.SupportAgent
        CallStatus.VOICEMAIL -> Icons.Rounded.Voicemail
        CallStatus.DECLINED -> Icons.Rounded.Call
    }
    val circleBg = if (isLive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.inverseSurface
    }
    val iconTint = if (isLive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.inverseOnSurface
    }

    GlassSurfaceContainer(
        shape = CircleShape,
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("call_row_${call.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(circleBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = call.status.name,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = call.guestName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = call.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isLive) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.status_live),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(
                    text = call.durationLabel,
                    style = MonoSmStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
