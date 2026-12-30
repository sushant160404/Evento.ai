package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallSettingsState
import com.example.data.HealthCheckResult
import com.example.data.PlannerProfile

@Composable
fun PersonalDetailsDialog(
    profile: PlannerProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(profile.plannerName) }
    var phone by remember { mutableStateOf(profile.phoneNumber) }
    var eventTitle by remember { mutableStateOf(profile.eventTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.setting_personal_details)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Planner name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Callback phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = eventTitle,
                    onValueChange = { eventTitle = it },
                    label = { Text("Active event") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, phone, eventTitle) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun CallPreferencesDialog(
    settings: CallSettingsState,
    onDismiss: () -> Unit,
    onSave: (CallSettingsState) -> Unit
) {
    var quietHours by remember { mutableStateOf(settings.quietHoursEnabled) }
    var autoEscalate by remember { mutableStateOf(settings.autoEscalateEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.setting_call_prefs)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ToggleRow(
                    title = "Quiet Hours",
                    subtitle = settings.quietHoursWindow,
                    checked = quietHours,
                    onCheckedChange = { quietHours = it }
                )
                ToggleRow(
                    title = "Auto-Escalate Guest Questions",
                    subtitle = "Route shuttle, accessibility & VIP requests to host",
                    checked = autoEscalate,
                    onCheckedChange = { autoEscalate = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    settings.copy(
                        quietHoursEnabled = quietHours,
                        autoEscalateEnabled = autoEscalate
                    )
                )
            }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun HealthCheckDialog(
    result: HealthCheckResult,
    onRunCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.setting_health_check)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusCheckRow(
                    label = "Gemini AI (Firebase AI Logic)",
                    ok = result.geminiReady != false,
                    detail = when (result.geminiReady) {
                        true -> result.latencyMs?.let { "Online • ${it} ms" } ?: "Online"
                        false -> result.geminiError ?: "Unavailable"
                        null -> "Tap Run Check to ping Gemini"
                    }
                )
                StatusCheckRow(
                    label = "Speech Recognition",
                    ok = result.speechRecognitionAvailable,
                    detail = if (result.speechRecognitionAvailable) "Available" else "Unavailable on device"
                )
                StatusCheckRow(
                    label = "Voice Synthesis (TTS)",
                    ok = result.ttsReady,
                    detail = if (result.ttsReady) "Ready" else "Initializing / fallback active"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onRunCheck,
                enabled = !result.isRunning
            ) {
                if (result.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(stringResource(R.string.action_run_check))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun WhatsAppAlertsDialog(
    settings: CallSettingsState,
    onSave: (CallSettingsState) -> Unit,
    onDismiss: () -> Unit
) {
    var alertsEnabled by remember { mutableStateOf(settings.whatsappAlertsEnabled) }
    var dietaryInstant by remember { mutableStateOf(settings.whatsappDietaryInstant) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.setting_whatsapp_alerts)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ToggleRow(
                    title = "Instant RSVP Summaries",
                    subtitle = "Send confirmation updates right after each AI call",
                    checked = alertsEnabled,
                    onCheckedChange = { alertsEnabled = it }
                )
                ToggleRow(
                    title = "Dietary & Allergy Alerts",
                    subtitle = "Notify catering team immediately on dietary notes",
                    checked = dietaryInstant,
                    onCheckedChange = { dietaryInstant = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    settings.copy(
                        whatsappAlertsEnabled = alertsEnabled,
                        whatsappDietaryInstant = dietaryInstant
                    )
                )
            }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun AccountDataDialog(
    settings: CallSettingsState,
    onSave: (CallSettingsState) -> Unit,
    onExportSummary: () -> Unit,
    onDismiss: () -> Unit
) {
    var recordingConsent by remember { mutableStateOf(settings.recordingConsentEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.setting_account_data)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ToggleRow(
                    title = "Recording Disclosure",
                    subtitle = "Play brief AI assistant greeting before recording",
                    checked = recordingConsent,
                    onCheckedChange = {
                        recordingConsent = it
                        onSave(settings.copy(recordingConsentEnabled = it))
                    }
                )
                OutlinedButton(
                    onClick = onExportSummary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "  Share RSVP Summary",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.action_done))
            }
        }
    )
}

@Composable
fun HelpCenterDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.setting_help_center)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Live Speech Routing",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Open Monitor Live to capture guest speech, talk with the Gemini AI agent, and automatically route RSVPs, Jain/veg dietary notes, or Taj Palace venue questions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Voice & Language Setup",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Go to Assistant Preferences to preview Clara, Orion, Aria, or Nova in Indian English and Hindi using on-device voice synthesis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.action_done))
            }
        }
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StatusCheckRow(
    label: String,
    ok: Boolean,
    detail: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
