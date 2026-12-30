package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.ActiveCallState
import com.example.data.AssistantLanguage
import com.example.data.CallLogFilter
import com.example.data.CallStatus
import com.example.data.CampaignMetrics
import com.example.data.CsvGuestParser
import com.example.data.EventoPreferencesRepository
import com.example.data.EventoUiState
import com.example.data.GuestCallLog
import com.example.data.RoutingOutcome
import com.example.data.VoicePersona
import com.example.data.applyCallTurnMetrics
import com.example.data.buildVoicePreviewPhrase
import com.example.data.computeMetricsFromLogs
import com.example.data.formatDuration
import com.example.ui.screens.AssistantPreferencesScreen
import com.example.ui.screens.CallLogsScreen
import com.example.ui.screens.LiveCallMonitorScreen
import com.example.ui.screens.LiveDashboardScreen
import com.example.ui.screens.SelectAssistantVoiceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EventoTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class EventoAppTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // --- Unit Tests: Domain Logic & Localization ---

    @Test
    fun `formatDuration formats seconds safely`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:05", formatDuration(5))
        assertEquals("0:59", formatDuration(59))
        assertEquals("1:00", formatDuration(60))
        assertEquals("2:05", formatDuration(125))
        assertEquals("0:00", formatDuration(-10))
    }

    @Test
    fun `responseRatePercent calculates accurately and guards zero division`() {
        val defaults = CampaignMetrics()
        // (118 + 6) * 100 / (118 + 18 + 6) = 87
        assertEquals(87, defaults.responseRatePercent)

        val empty = CampaignMetrics(confirmedCount = 0, pendingCount = 0, escalatedCount = 0)
        assertEquals(0, empty.responseRatePercent)

        val withDeclined = CampaignMetrics(
            confirmedCount = 10,
            declinedCount = 5,
            pendingCount = 5,
            escalatedCount = 0
        )
        assertEquals(75, withDeclined.responseRatePercent)
    }

    @Test
    fun `applyCallTurnMetrics tracks declined RSVPs and deduplicates dietary notes`() {
        val baseMetrics = CampaignMetrics(confirmedCount = 10, pendingCount = 5, escalatedCount = 1, declinedCount = 0, dietaryNotesCount = 2)
        val baseCall = ActiveCallState()

        val (afterDecline, callAfterDecline) = applyCallTurnMetrics(
            metrics = baseMetrics,
            activeCall = baseCall,
            outcome = RoutingOutcome.RSVP_DECLINED,
            confirmedDelta = 0,
            dietaryNote = "Jain Vegetarian",
            shouldEscalate = false
        )
        assertEquals(1, afterDecline.declinedCount)
        assertEquals(4, afterDecline.pendingCount)
        assertEquals(3, afterDecline.dietaryNotesCount)

        // Repeat decline + duplicate dietary note (different casing/whitespace) should NOT double-count
        val (afterRepeat, _) = applyCallTurnMetrics(
            metrics = afterDecline,
            activeCall = callAfterDecline,
            outcome = RoutingOutcome.RSVP_DECLINED,
            confirmedDelta = 0,
            dietaryNote = "  jain vegetarian  ",
            shouldEscalate = false
        )
        assertEquals(1, afterRepeat.declinedCount)
        assertEquals(4, afterRepeat.pendingCount)
        assertEquals(3, afterRepeat.dietaryNotesCount)
    }

    @Test
    fun `voicePersona and language fallback safely on unknown ids`() {
        assertEquals(VoicePersona.CLARA, VoicePersona.fromId("unknown"))
        assertEquals(VoicePersona.ORION, VoicePersona.fromId("orion"))
        assertEquals(AssistantLanguage.ENGLISH, AssistantLanguage.fromCode("fr"))
        assertEquals(AssistantLanguage.HINDI, AssistantLanguage.fromCode("hi"))
    }

    @Test
    fun `voice preview phrases are localized for India in English and Hindi`() {
        val enPhrase = buildVoicePreviewPhrase(VoicePersona.CLARA, AssistantLanguage.ENGLISH)
        val hiPhrase = buildVoicePreviewPhrase(VoicePersona.ARIA, AssistantLanguage.HINDI)

        assertTrue(enPhrase.contains("Namaste"))
        assertTrue(enPhrase.contains("Clara"))
        assertTrue(enPhrase.contains("Ananya & Rohan"))
        assertTrue(hiPhrase.contains("नमस्ते"))
        assertTrue(hiPhrase.contains("Aria"))
        assertTrue(hiPhrase.contains("अनन्या और रोहन"))
    }

    @Test
    fun `dataStore persists planner profile voice and Hindi language settings`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = EventoPreferencesRepository(context)

        repo.saveProfile("Priya Verma", "+91 98765 43210", "Priya & Kabir • Dec 20")
        repo.saveVoice(VoicePersona.NOVA.id)
        repo.saveLanguageConfig(englishEnabled = false, hindiEnabled = true, previewCode = "hi")
        repo.saveCampaignPaused(true)

        val stored = repo.preferencesFlow.first()
        assertEquals("Priya Verma", stored.plannerName)
        assertEquals("+91 98765 43210", stored.plannerPhone)
        assertEquals("Priya & Kabir • Dec 20", stored.eventTitle)
        assertEquals("nova", stored.selectedVoiceId)
        assertEquals(false, stored.englishEnabled)
        assertEquals(true, stored.hindiEnabled)
        assertEquals("hi", stored.previewLanguageCode)
        assertEquals(true, stored.campaignPaused)
    }

    @Test
    fun `csvGuestParser handles quoted names headers Indian phone normalization and Hindi`() {
        val csv = """
            Name,Phone,PartySize,Language,Dietary
            "Sharma, Rajesh",9876543210,3,hi,"Jain, no garlic"
            Anita Desai,+91 98111 22334,2,en,Veg
            Bad Row Only One Column
        """.trimIndent()

        val parsed = CsvGuestParser.parse(csv)
        assertEquals(2, parsed.size)
        assertEquals("Sharma, Rajesh", parsed[0].guestName)
        assertEquals("+91 98765 43210", parsed[0].phoneNumber)
        assertEquals(3, parsed[0].partySize)
        assertEquals(AssistantLanguage.HINDI, parsed[0].language)
        assertEquals("Jain, no garlic", parsed[0].dietaryNote)
        assertEquals("Anita Desai", parsed[1].guestName)
        assertEquals(AssistantLanguage.ENGLISH, parsed[1].language)
    }

    @Test
    fun `computeMetricsFromLogs counts statuses and unique dietary notes accurately`() {
        val logs = listOf(
            GuestCallLog("1", "A", "+91 90000 00001", "", "", "0:30", CallStatus.CONFIRMED, "", "Jain Veg", partySize = 2),
            GuestCallLog("2", "B", "+91 90000 00002", "", "", "0:00", CallStatus.PENDING, "", " jain veg ", partySize = 1),
            GuestCallLog("3", "C", "+91 90000 00003", "", "", "1:00", CallStatus.DECLINED, "", null, partySize = 1),
            GuestCallLog("4", "D", "+91 90000 00004", "", "", "1:10", CallStatus.ESCALATED, "", "Nut-free", partySize = 3),
            GuestCallLog("5", "E", "+91 90000 00005", "", "", "0:40", CallStatus.VOICEMAIL, "", null, partySize = 1)
        )
        val metrics = computeMetricsFromLogs(logs)
        assertEquals(1, metrics.confirmedCount)
        assertEquals(2, metrics.pendingCount)
        assertEquals(1, metrics.declinedCount)
        assertEquals(1, metrics.escalatedCount)
        assertEquals(2, metrics.dietaryNotesCount)
        assertEquals(5, metrics.totalCallsCount)
    }

    // --- Robolectric Compose UI Tests (CUJs) ---

    @Test
    fun `dashboard renders India defaults and triggers pause and monitor callbacks`() {
        var pausedToggled = false
        var monitorClicked = false

        composeTestRule.setContent {
            EventoTheme {
                LiveDashboardScreen(
                    uiState = EventoUiState(),
                    onTogglePause = { pausedToggled = true },
                    onOpenLiveMonitor = { monitorClicked = true },
                    onOpenCallLogs = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Evento.ai").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ananya & Rohan • Nov 14").assertIsDisplayed()
        composeTestRule.onNodeWithText("RSVP Outreach").assertIsDisplayed()
        composeTestRule.onNodeWithText("118").assertIsDisplayed()

        composeTestRule.onNodeWithTag("pause_campaign_button").performClick()
        composeTestRule.onNodeWithTag("monitor_live_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(pausedToggled)
        assertTrue(monitorClicked)
    }

    @Test
    fun `call logs filter keeps highlight card aligned with Escalated filter and passes quote language`() {
        var playedLang: AssistantLanguage? = null

        composeTestRule.setContent {
            EventoTheme {
                CallLogsScreen(
                    uiState = EventoUiState(
                        callLogsFilter = CallLogFilter.ESCALATED,
                        selectedCallLogId = "kavya",
                        previewLanguage = AssistantLanguage.HINDI
                    ),
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSelectCallLog = {},
                    onSaveGuest = { _, _ -> },
                    onDeleteGuest = {},
                    onImportCsvClick = {},
                    onStartAiCall = {},
                    onDialGuest = {},
                    onWhatsAppGuest = {},
                    onPlayTranscript = { _, _, lang -> playedLang = lang },
                    onSummarizeCall = {},
                    onOpenLiveMonitor = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Highlight card must switch to Arjun (Escalated) and NOT display Kavya (Confirmed)
        composeTestRule.onNodeWithText("Arjun Reddy").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kavya Mehta").assertDoesNotExist()
        composeTestRule.onNodeWithText("No calls match this filter yet.").assertDoesNotExist()

        composeTestRule.onNodeWithTag("transcript_listen_button").performClick()
        assertEquals(AssistantLanguage.ENGLISH, playedLang)
    }

    @Test
    fun `live call monitor sends typed guest utterance and shows error retry controls`() {
        var sentText = ""
        var retried = false
        var ended = false
        var backed = false

        composeTestRule.setContent {
            EventoTheme {
                LiveCallMonitorScreen(
                    uiState = EventoUiState(
                        activeCall = ActiveCallState(
                            aiError = "Simulated Gemini timeout",
                            lastFailedUtterance = "Do you serve Jain food?"
                        )
                    ),
                    onBack = { backed = true },
                    onToggleMuteAi = {},
                    onTakeOver = {},
                    onEndCall = { ended = true },
                    onRestartCall = {},
                    onStartMicRecognition = {},
                    onStopMicRecognition = {},
                    onMicPermissionDenied = {},
                    onSendGuestMessage = { sentText = it },
                    onRetryLastTurn = { retried = true },
                    onDismissAiError = {},
                    onGenerateCallSummary = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Priya Nair").assertIsDisplayed()
        composeTestRule.onNodeWithText("Simulated Gemini timeout").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)

        composeTestRule.onNodeWithTag("gemini_message_input").performTextInput("Need Jain thali")
        composeTestRule.onNodeWithTag("gemini_send_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Need Jain thali", sentText)

        // End Call must end the call without immediately popping back
        composeTestRule.onNodeWithTag("end_call_button").performClick()
        assertTrue(ended)
        assertEquals(false, backed)
    }

    @Test
    fun `select assistant voice switches persona exposes Hindi toggle and preview pills`() {
        var selectedVoice: VoicePersona? = null
        var toggledLang: AssistantLanguage? = null
        var selectedPreviewLang: AssistantLanguage? = null

        composeTestRule.setContent {
            EventoTheme {
                SelectAssistantVoiceScreen(
                    uiState = EventoUiState(),
                    onBack = {},
                    onSelectVoice = { selectedVoice = it },
                    onPreviewVoice = { _, _, _ -> },
                    onToggleLanguage = { lang, _ -> toggledLang = lang },
                    onSelectPreviewLanguage = { selectedPreviewLang = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_card_orion").performClick()
        composeTestRule.onNodeWithTag("preview_lang_hi").performClick()
        composeTestRule.onNodeWithTag("switch_language_hi").performClick()
        composeTestRule.waitForIdle()

        assertEquals(VoicePersona.ORION, selectedVoice)
        assertEquals(AssistantLanguage.HINDI, selectedPreviewLang)
        assertEquals(AssistantLanguage.HINDI, toggledLang)
    }

    @Test
    fun `assistant preferences and settings render India content and open health check`() {
        var openedVoiceEditor = false

        composeTestRule.setContent {
            EventoTheme {
                AssistantPreferencesScreen(
                    uiState = EventoUiState(),
                    onBack = {},
                    onOpenSelectVoice = { openedVoiceEditor = true },
                    onPreviewVoice = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Clara").assertIsDisplayed()
        composeTestRule.onNodeWithText("English").assertIsDisplayed()
        composeTestRule.onNodeWithText("Hindi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_assistant_voice_button").performClick()
        assertTrue(openedVoiceEditor)
    }

    @Test
    fun `settings displays Ananya Sharma profile and opens health check dialog`() {
        composeTestRule.setContent {
            EventoTheme {
                SettingsScreen(
                    uiState = EventoUiState(),
                    onBack = {},
                    onOpenAssistantPreferences = {},
                    onSaveProfile = { _, _, _ -> },
                    onSaveCallSettings = {},
                    onRunHealthCheck = {},
                    onExportSummary = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Ananya Sharma").assertIsDisplayed()
        composeTestRule.onNodeWithText("+91 98201 44519").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_health_check").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Gemini AI (Firebase AI Logic)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Run Check").assertIsDisplayed()
    }
}
