package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eventoDataStore: DataStore<Preferences> by preferencesDataStore(name = "evento_in_prefs")

data class StoredEventoPreferences(
    val plannerName: String = "Ananya Sharma",
    val plannerPhone: String = "+91 98201 44519",
    val eventTitle: String = "Ananya & Rohan • Nov 14",
    val selectedVoiceId: String = VoicePersona.CLARA.id,
    val englishEnabled: Boolean = true,
    val hindiEnabled: Boolean = true,
    val previewLanguageCode: String = AssistantLanguage.ENGLISH.code,
    val campaignPaused: Boolean = false,
    val quietHoursEnabled: Boolean = true,
    val quietHoursWindow: String = "9:30 PM – 8:30 AM IST",
    val autoEscalateEnabled: Boolean = true,
    val whatsappAlertsEnabled: Boolean = true,
    val whatsappDietaryInstant: Boolean = true,
    val recordingConsentEnabled: Boolean = true
)

class EventoPreferencesRepository(private val context: Context) {

    private object Keys {
        val PLANNER_NAME = stringPreferencesKey("planner_name")
        val PLANNER_PHONE = stringPreferencesKey("planner_phone")
        val EVENT_TITLE = stringPreferencesKey("event_title")
        val SELECTED_VOICE_ID = stringPreferencesKey("selected_voice_id")
        val ENGLISH_ENABLED = booleanPreferencesKey("english_enabled")
        val HINDI_ENABLED = booleanPreferencesKey("hindi_enabled")
        val PREVIEW_LANG = stringPreferencesKey("preview_lang")
        val CAMPAIGN_PAUSED = booleanPreferencesKey("campaign_paused")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_WINDOW = stringPreferencesKey("quiet_hours_window")
        val AUTO_ESCALATE_ENABLED = booleanPreferencesKey("auto_escalate_enabled")
        val WHATSAPP_ALERTS = booleanPreferencesKey("whatsapp_alerts")
        val WHATSAPP_DIETARY = booleanPreferencesKey("whatsapp_dietary")
        val RECORDING_CONSENT = booleanPreferencesKey("recording_consent")
    }

    val preferencesFlow: Flow<StoredEventoPreferences> = context.eventoDataStore.data.map { prefs ->
        StoredEventoPreferences(
            plannerName = prefs[Keys.PLANNER_NAME] ?: "Ananya Sharma",
            plannerPhone = prefs[Keys.PLANNER_PHONE] ?: "+91 98201 44519",
            eventTitle = prefs[Keys.EVENT_TITLE] ?: "Ananya & Rohan • Nov 14",
            selectedVoiceId = prefs[Keys.SELECTED_VOICE_ID] ?: VoicePersona.CLARA.id,
            englishEnabled = prefs[Keys.ENGLISH_ENABLED] ?: true,
            hindiEnabled = prefs[Keys.HINDI_ENABLED] ?: true,
            previewLanguageCode = prefs[Keys.PREVIEW_LANG] ?: AssistantLanguage.ENGLISH.code,
            campaignPaused = prefs[Keys.CAMPAIGN_PAUSED] ?: false,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: true,
            quietHoursWindow = prefs[Keys.QUIET_HOURS_WINDOW] ?: "9:30 PM – 8:30 AM IST",
            autoEscalateEnabled = prefs[Keys.AUTO_ESCALATE_ENABLED] ?: true,
            whatsappAlertsEnabled = prefs[Keys.WHATSAPP_ALERTS] ?: true,
            whatsappDietaryInstant = prefs[Keys.WHATSAPP_DIETARY] ?: true,
            recordingConsentEnabled = prefs[Keys.RECORDING_CONSENT] ?: true
        )
    }

    suspend fun saveProfile(name: String, phone: String, eventTitle: String) {
        context.eventoDataStore.edit { prefs ->
            prefs[Keys.PLANNER_NAME] = name.trim().ifEmpty { "Ananya Sharma" }
            prefs[Keys.PLANNER_PHONE] = phone.trim().ifEmpty { "+91 98201 44519" }
            prefs[Keys.EVENT_TITLE] = eventTitle.trim().ifEmpty { "Ananya & Rohan • Nov 14" }
        }
    }

    suspend fun saveVoice(voiceId: String) {
        context.eventoDataStore.edit { prefs ->
            prefs[Keys.SELECTED_VOICE_ID] = voiceId
        }
    }

    suspend fun saveLanguageConfig(englishEnabled: Boolean, hindiEnabled: Boolean, previewCode: String) {
        context.eventoDataStore.edit { prefs ->
            prefs[Keys.ENGLISH_ENABLED] = englishEnabled
            prefs[Keys.HINDI_ENABLED] = hindiEnabled
            prefs[Keys.PREVIEW_LANG] = previewCode
        }
    }

    suspend fun saveCampaignPaused(paused: Boolean) {
        context.eventoDataStore.edit { prefs ->
            prefs[Keys.CAMPAIGN_PAUSED] = paused
        }
    }

    suspend fun saveCallSettings(settings: CallSettingsState) {
        context.eventoDataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_ENABLED] = settings.quietHoursEnabled
            prefs[Keys.QUIET_HOURS_WINDOW] = settings.quietHoursWindow
            prefs[Keys.AUTO_ESCALATE_ENABLED] = settings.autoEscalateEnabled
            prefs[Keys.WHATSAPP_ALERTS] = settings.whatsappAlertsEnabled
            prefs[Keys.WHATSAPP_DIETARY] = settings.whatsappDietaryInstant
            prefs[Keys.RECORDING_CONSENT] = settings.recordingConsentEnabled
        }
    }
}
