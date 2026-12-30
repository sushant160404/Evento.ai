package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.CallSettingsState
import com.example.data.EventoUiState
import com.example.ui.components.EventoSubScreenTopBar
import com.example.ui.components.GlassSurfaceContainer
import com.example.ui.components.LocalAvatarImage

private enum class ActiveSettingsDialog {
    PERSONAL_DETAILS,
    SCRIPT_EDITOR,
    CALL_PREFERENCES,
    HEALTH_CHECK,
    WHATSAPP_ALERTS,
    ACCOUNT_DATA,
    HELP_CENTER
}

@Composable
fun SettingsScreen(
    uiState: EventoUiState,
    onBack: () -> Unit,
    onOpenAssistantPreferences: () -> Unit,
    onSaveProfile: (String, String, String) -> Unit,
    onSaveCallSettings: (CallSettingsState) -> Unit,
    onRunHealthCheck: () -> Unit,
    onExportSummary: () -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf<ActiveSettingsDialog?>(null) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            contentPadding = PaddingValues(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                EventoSubScreenTopBar(
                    title = stringResource(R.string.settings_title),
                    onBack = onBack
                )
            }

            // Planner Profile Pill Card
            item {
                GlassSurfaceContainer(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(CircleShape)
                        .clickable { activeDialog = ActiveSettingsDialog.PERSONAL_DETAILS }
                        .testTag("settings_profile_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LocalAvatarImage(
                            resId = R.drawable.img_planner_avatar,
                            contentDescription = stringResource(R.string.cd_planner_avatar),
                            size = 48.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = uiState.profile.plannerName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiState.profile.phoneNumber,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val syncSubtitle = when {
                                uiState.cloudError != null -> "Sync warning: ${uiState.cloudError}"
                                !uiState.signedInUserEmail.isNullOrBlank() -> "Synced • ${uiState.signedInUserEmail}"
                                uiState.isCloudSyncing -> "Syncing with Firestore…"
                                else -> null
                            }
                            if (syncSubtitle != null) {
                                Text(
                                    text = syncSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.cloudError != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = uiState.profile.planBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Personal Settings Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_personal_settings),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.Person,
                        title = stringResource(R.string.setting_personal_details),
                        subtitle = stringResource(R.string.setting_personal_details_sub),
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.PERSONAL_DETAILS },
                        testTag = "setting_personal_details"
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.SmartToy,
                        title = stringResource(R.string.setting_assistant_prefs),
                        subtitle = stringResource(R.string.setting_assistant_prefs_sub),
                        accentIcon = true,
                        onClick = onOpenAssistantPreferences,
                        testTag = "setting_assistant_preferences"
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.Description,
                        title = "AI Call Script & Venue Facts",
                        subtitle = uiState.callSettings.scriptSummary,
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.SCRIPT_EDITOR },
                        testTag = "setting_ai_script"
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.setting_call_prefs),
                        subtitle = stringResource(R.string.setting_call_prefs_sub),
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.CALL_PREFERENCES },
                        testTag = "setting_call_preferences"
                    )
                }
            }

            // Account & Support Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_account_support),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.setting_health_check),
                        subtitle = stringResource(R.string.setting_health_check_sub),
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.HEALTH_CHECK },
                        testTag = "setting_health_check"
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.Chat,
                        title = stringResource(R.string.setting_whatsapp_alerts),
                        subtitle = stringResource(R.string.setting_whatsapp_alerts_sub),
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.WHATSAPP_ALERTS },
                        testTag = "setting_whatsapp_alerts"
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = stringResource(R.string.setting_account_data),
                        subtitle = stringResource(R.string.setting_account_data_sub),
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.ACCOUNT_DATA },
                        testTag = "setting_account_data"
                    )
                    SettingsPillRow(
                        icon = Icons.Rounded.Call,
                        title = stringResource(R.string.setting_help_center),
                        subtitle = stringResource(R.string.setting_help_center_sub),
                        accentIcon = false,
                        onClick = { activeDialog = ActiveSettingsDialog.HELP_CENTER },
                        testTag = "setting_help_center"
                    )
                    SettingsPillRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "Sign Out",
                        subtitle = uiState.signedInUserEmail ?: "Disconnect Google account",
                        accentIcon = false,
                        onClick = onSignOut,
                        testTag = "sign_out_button"
                    )
                }
            }
        }
    }

    when (activeDialog) {
        ActiveSettingsDialog.PERSONAL_DETAILS -> PersonalDetailsDialog(
            profile = uiState.profile,
            onDismiss = { activeDialog = null },
            onSave = { name, phone, eventTitle ->
                onSaveProfile(name, phone, eventTitle)
                activeDialog = null
            }
        )
        ActiveSettingsDialog.SCRIPT_EDITOR -> ScriptEditorDialog(
            settings = uiState.callSettings,
            onDismiss = { activeDialog = null },
            onSave = { updated ->
                onSaveCallSettings(updated)
                activeDialog = null
            }
        )
        ActiveSettingsDialog.CALL_PREFERENCES -> CallPreferencesDialog(
            settings = uiState.callSettings,
            onDismiss = { activeDialog = null },
            onSave = { updated ->
                onSaveCallSettings(updated)
                if (updated.autoEscalateEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                activeDialog = null
            }
        )
        ActiveSettingsDialog.HEALTH_CHECK -> HealthCheckDialog(
            result = uiState.healthCheck,
            onRunCheck = onRunHealthCheck,
            onDismiss = { activeDialog = null }
        )
        ActiveSettingsDialog.WHATSAPP_ALERTS -> WhatsAppAlertsDialog(
            settings = uiState.callSettings,
            onSave = { updated ->
                onSaveCallSettings(updated)
                activeDialog = null
            },
            onDismiss = { activeDialog = null }
        )
        ActiveSettingsDialog.ACCOUNT_DATA -> AccountDataDialog(
            settings = uiState.callSettings,
            onSave = { updated ->
                onSaveCallSettings(updated)
            },
            onExportSummary = {
                onExportSummary()
                activeDialog = null
            },
            onDismiss = { activeDialog = null }
        )
        ActiveSettingsDialog.HELP_CENTER -> HelpCenterDialog(
            onDismiss = { activeDialog = null }
        )
        null -> Unit
    }
}

@Composable
private fun SettingsPillRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentIcon: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val circleBg = if (accentIcon) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.inverseSurface
    }
    val iconTint = if (accentIcon) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.inverseOnSurface
    }

    GlassSurfaceContainer(
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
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
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
