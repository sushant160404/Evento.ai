package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.CallSettingsState
import com.example.data.CallStatus
import com.example.data.CsvGuestParser
import com.example.data.GuestCallLog
import java.util.UUID

@Composable
fun AddEditGuestDialog(
    initialGuest: GuestCallLog?,
    onDismiss: () -> Unit,
    onSave: (GuestCallLog, Boolean) -> Unit
) {
    val isNew = initialGuest == null
    var name by remember { mutableStateOf(initialGuest?.guestName.orEmpty()) }
    var phone by remember { mutableStateOf(initialGuest?.phoneNumber ?: "+91 ") }
    var partySizeText by remember { mutableStateOf((initialGuest?.partySize ?: 2).toString()) }
    var dietary by remember { mutableStateOf(initialGuest?.dietaryNote.orEmpty()) }
    var notes by remember { mutableStateOf(initialGuest?.transcriptQuote.orEmpty()) }
    var status by remember { mutableStateOf(initialGuest?.status ?: CallStatus.PENDING) }
    var language by remember { mutableStateOf(initialGuest?.language ?: AssistantLanguage.ENGLISH) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectableStatuses = listOf(
        CallStatus.PENDING,
        CallStatus.CONFIRMED,
        CallStatus.DECLINED,
        CallStatus.ESCALATED,
        CallStatus.VOICEMAIL
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (isNew) "Add Guest" else "Edit Guest") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(120)
                        validationError = null
                    },
                    label = { Text("Guest name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it.take(40)
                        validationError = null
                    },
                    label = { Text("Phone (+91...)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_phone_input")
                )
                OutlinedTextField(
                    value = partySizeText,
                    onValueChange = { partySizeText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Party size (1–50)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dietary,
                    onValueChange = { dietary = it.take(200) },
                    label = { Text("Dietary preference (optional)") },
                    placeholder = { Text("e.g. Jain Veg, Eggless, Nut-free") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Preferred language",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistantLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang.label) }
                        )
                    }
                }

                Text(
                    text = "RSVP status",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    selectableStatuses.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowItems.forEach { candidate ->
                                FilterChip(
                                    selected = status == candidate,
                                    onClick = { status = candidate },
                                    label = {
                                        Text(
                                            candidate.name.lowercase().replaceFirstChar { it.uppercase() },
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(2000) },
                    label = { Text("Notes / last quote") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val normalizedPhone = CsvGuestParser.normalizeIndianPhone(phone).trim()
                    if (trimmedName.isEmpty()) {
                        validationError = "Please enter the guest's name."
                        return@Button
                    }
                    if (normalizedPhone.filter { it.isDigit() }.length < 6) {
                        validationError = "Please enter a valid phone number."
                        return@Button
                    }
                    val party = (partySizeText.toIntOrNull() ?: 1).coerceIn(1, 50)
                    val cleanDietary = dietary.trim().takeIf { it.isNotEmpty() }
                    val statusLabel = status.name.lowercase().replaceFirstChar { it.uppercase() }
                    val summary = buildString {
                        append(statusLabel)
                        if (status == CallStatus.CONFIRMED && party > 1) append(" +${party - 1}")
                        if (cleanDietary != null) append(" • $cleanDietary")
                    }
                    val saved = GuestCallLog(
                        id = initialGuest?.id ?: UUID.randomUUID().toString().replace("-", "").take(20),
                        guestName = trimmedName,
                        phoneNumber = normalizedPhone,
                        summary = summary.take(240),
                        highlightDetail = "$statusLabel • Party of $party${cleanDietary?.let { " • $it" }.orEmpty()}".take(280),
                        durationLabel = initialGuest?.durationLabel ?: "0:00",
                        status = status,
                        transcriptQuote = notes.trim().ifEmpty {
                            "Added to guest list. Tap AI Call, Call, or WhatsApp to reach out."
                        },
                        dietaryNote = cleanDietary,
                        language = language,
                        partySize = party
                    )
                    onSave(saved, isNew)
                },
                modifier = Modifier.testTag("save_guest_button")
            ) {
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
fun DeleteGuestConfirmDialog(
    guestName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Remove guest?") },
        text = {
            Text(
                text = "Remove $guestName from your synced guest list and call logs?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier.testTag("confirm_delete_guest_button")
            ) {
                Text("Delete")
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
fun ScriptEditorDialog(
    settings: CallSettingsState,
    onDismiss: () -> Unit,
    onSave: (CallSettingsState) -> Unit
) {
    var scriptSummary by remember { mutableStateOf(settings.scriptSummary) }
    var scriptPrompt by remember { mutableStateOf(settings.customScriptPrompt) }
    var venueFacts by remember { mutableStateOf(settings.venueFacts) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Edit AI Call Script") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = scriptSummary,
                    onValueChange = { scriptSummary = it.take(80) },
                    label = { Text("Script title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scriptPrompt,
                    onValueChange = { scriptPrompt = it.take(2000) },
                    label = { Text("Assistant greeting & tone") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("script_prompt_input")
                )
                OutlinedTextField(
                    value = venueFacts,
                    onValueChange = { venueFacts = it.take(3000) },
                    label = { Text("Venue, schedule & catering facts") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("venue_facts_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            scriptSummary = scriptSummary.trim().ifEmpty { settings.scriptSummary },
                            customScriptPrompt = scriptPrompt.trim().ifEmpty { settings.customScriptPrompt },
                            venueFacts = venueFacts.trim().ifEmpty { settings.venueFacts }
                        )
                    )
                },
                modifier = Modifier.testTag("save_script_button")
            ) {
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
