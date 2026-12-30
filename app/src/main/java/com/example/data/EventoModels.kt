package com.example.data

import com.example.ui.components.GlassTone

enum class VoicePersona(
    val id: String,
    val displayName: String,
    val descriptor: String,
    val tone: GlassTone,
    val pitch: Float,
    val speechRate: Float
) {
    CLARA("clara", "Clara", "Calm & Easygoing", GlassTone.TEAL, pitch = 1.02f, speechRate = 0.94f),
    ORION("orion", "Orion", "Warm & Friendly", GlassTone.AMBER, pitch = 0.84f, speechRate = 0.98f),
    ARIA("aria", "Aria", "Bright & Youthful", GlassTone.MAGENTA, pitch = 1.18f, speechRate = 1.06f),
    NOVA("nova", "Nova", "Firm & Assured", GlassTone.EMERALD, pitch = 0.92f, speechRate = 1.0f);

    companion object {
        fun fromId(id: String): VoicePersona = entries.find { it.id == id } ?: CLARA
    }
}

enum class AssistantLanguage(
    val code: String,
    val label: String,
    val localeTag: String
) {
    ENGLISH("en", "English", "en-IN"),
    HINDI("hi", "Hindi", "hi-IN");

    companion object {
        fun fromCode(code: String): AssistantLanguage =
            entries.find { it.code == code } ?: ENGLISH
    }
}

enum class CallStatus {
    CONFIRMED, LIVE, PENDING, ESCALATED, VOICEMAIL, DECLINED
}

enum class CallLogFilter {
    ALL, CONFIRMED, PENDING, DECLINED, ESCALATED
}

enum class RoutingOutcome(val label: String) {
    RSVP_CONFIRMED("Confirmed RSVP"),
    DIETARY_SYNCED("Dietary Synced"),
    VENUE_FAQ("Venue Info Sent"),
    ESCALATED("Routed to Host"),
    RSVP_DECLINED("Declined RSVP"),
    CLARIFICATION("Clarifying Intent")
}

data class GuestCallLog(
    val id: String,
    val guestName: String,
    val phoneNumber: String,
    val summary: String,
    val highlightDetail: String,
    val durationLabel: String,
    val status: CallStatus,
    val transcriptQuote: String,
    val dietaryNote: String? = null,
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val partySize: Int = 1
)

data class TranscriptMessage(
    val id: String,
    val speakerName: String,
    val isAssistant: Boolean,
    val isHost: Boolean = false,
    val text: String,
    val routingTag: String? = null
)

data class PlannerProfile(
    val plannerName: String = "Ananya Sharma",
    val phoneNumber: String = "+91 98201 44519",
    val eventTitle: String = "Ananya & Rohan • Nov 14",
    val planBadge: String = "Pro"
)

const val DEFAULT_SCRIPT_PROMPT =
    "You are an AI voice call concierge for Evento.ai in India, managing live Indian wedding RSVP phone calls warmly and respectfully (greet politely with \"Namaste\" when appropriate). Keep replies crisp, respectful, and natural for Text-to-Speech playback (no markdown, no emojis, 1-2 sentences)."

const val DEFAULT_VENUE_FACTS =
    "- Venue: The Taj Palace Lawn, Mumbai. Complimentary valet parking opens at 5:00 PM at the main gate.\n" +
        "- Schedule: Haldi on Nov 13 at 10:30 AM; Sangeet on Nov 13 at 7:00 PM; Baraat & Wedding Ceremony (Muhurat) on Nov 14 at 5:30 PM; Reception Dinner at 8:00 PM.\n" +
        "- Dress code: Festive Indian Traditional or Indo-Western.\n" +
        "- Catering: Pure Vegetarian, Jain (no onion, no garlic), Eggless desserts, Vegan, Gluten-free, and Nut-free menus are all supported.\n" +
        "- Escalate: Outstation airport/station pickups (Mumbai T2 / CSMT), hotel room blocks, senior citizen or wheelchair assistance, or requests to speak directly with the planner (Ananya)."

data class CallSettingsState(
    val quietHoursEnabled: Boolean = true,
    val quietHoursWindow: String = "9:30 PM – 8:30 AM IST",
    val autoEscalateEnabled: Boolean = true,
    val whatsappAlertsEnabled: Boolean = true,
    val whatsappDietaryInstant: Boolean = true,
    val recordingConsentEnabled: Boolean = true,
    val scriptSummary: String = "RSVP & Jain/veg call script active",
    val customScriptPrompt: String = DEFAULT_SCRIPT_PROMPT,
    val venueFacts: String = DEFAULT_VENUE_FACTS
)

data class CampaignMetrics(
    val confirmedCount: Int = 118,
    val pendingCount: Int = 18,
    val escalatedCount: Int = 6,
    val declinedCount: Int = 0,
    val dietaryNotesCount: Int = 24,
    val totalCallsCount: Int = 142
) {
    val responseRatePercent: Int
        get() {
            val total = (confirmedCount + pendingCount + escalatedCount + declinedCount).coerceAtLeast(1)
            return ((confirmedCount + escalatedCount + declinedCount) * 100) / total
        }
}

sealed interface AiSummaryState {
    data object Idle : AiSummaryState
    data class Loading(val title: String) : AiSummaryState
    data class Streaming(val title: String, val text: String) : AiSummaryState
    data class Success(val title: String, val text: String) : AiSummaryState
    data class Error(val title: String, val message: String) : AiSummaryState
}

data class ActiveCallState(
    val callId: String = "priya",
    val guestName: String = "Priya Nair",
    val phoneNumber: String = "+91 98112 73842",
    val elapsedSeconds: Int = 34,
    val isAiMuted: Boolean = false,
    val isHostConnected: Boolean = false,
    val isEnded: Boolean = false,
    val isListeningMic: Boolean = false,
    val isAiThinking: Boolean = false,
    val autoListenEnabled: Boolean = false,
    val aiError: String? = null,
    val lastFailedUtterance: String? = null,
    val lastFailedGuestMessageId: String? = null,
    val hasConfirmedRsvp: Boolean = false,
    val hasDeclinedRsvp: Boolean = false,
    val recordedDietaryNotes: Set<String> = emptySet(),
    val partialSpeechText: String = "",
    val latestRoutingOutcome: RoutingOutcome? = null,
    val transcript: List<TranscriptMessage> = listOf(
        TranscriptMessage(
            id = "m1",
            speakerName = "Clara (AI)",
            isAssistant = true,
            text = "Namaste Priya, I'm calling for Ananya and Rohan's wedding on November 14 at Taj Palace. Will you and your family be able to join us?"
        ),
        TranscriptMessage(
            id = "m2",
            speakerName = "Priya (Guest)",
            isAssistant = false,
            text = "Yes, we'll definitely attend the Sangeet and wedding! Is there valet parking at Taj Palace?",
            routingTag = "Venue Info Sent"
        )
    )
)

data class HealthCheckResult(
    val isRunning: Boolean = false,
    val speechRecognitionAvailable: Boolean = true,
    val ttsReady: Boolean = true,
    val geminiReady: Boolean? = null,
    val geminiError: String? = null,
    val latencyMs: Int? = null,
    val lastCheckedLabel: String = "Not run yet"
)

data class EventoUiState(
    val profile: PlannerProfile = PlannerProfile(),
    val callSettings: CallSettingsState = CallSettingsState(),
    val campaignPaused: Boolean = false,
    val metrics: CampaignMetrics = CampaignMetrics(),
    val selectedVoice: VoicePersona = VoicePersona.CLARA,
    val englishEnabled: Boolean = true,
    val hindiEnabled: Boolean = true,
    val previewLanguage: AssistantLanguage = AssistantLanguage.ENGLISH,
    val activePlayingId: String? = null,
    val callLogsFilter: CallLogFilter = CallLogFilter.ALL,
    val callLogsSearchQuery: String = "",
    val selectedCallLogId: String = "kavya",
    val callLogs: List<GuestCallLog> = defaultCallLogs(),
    val activeCall: ActiveCallState = ActiveCallState(),
    val aiSummaryState: AiSummaryState = AiSummaryState.Idle,
    val healthCheck: HealthCheckResult = HealthCheckResult(),
    val statusBannerMessage: String? = null,
    val signedInUserEmail: String? = null,
    val isCloudSyncing: Boolean = false,
    val cloudError: String? = null
)

fun defaultCallLogs(): List<GuestCallLog> = listOf(
    GuestCallLog(
        id = "kavya",
        guestName = "Kavya Mehta",
        phoneNumber = "+91 98204 51920",
        summary = "Confirmed +2 • Jain Veg",
        highlightDetail = "Confirmed +2 • Pure Veg / Jain menu",
        durationLabel = "0:42",
        status = CallStatus.CONFIRMED,
        transcriptQuote = "Yes, Vikram and I will be attending with our son! Could you please note Jain vegetarian meals without onion or garlic? Thank you, Clara.",
        dietaryNote = "Jain Vegetarian"
    ),
    GuestCallLog(
        id = "priya",
        guestName = "Priya Nair",
        phoneNumber = "+91 98112 73842",
        summary = "On call with Clara now",
        highlightDetail = "Live call • Taj Palace valet question",
        durationLabel = "0:34",
        status = CallStatus.LIVE,
        transcriptQuote = "Yes, we'll definitely attend the Sangeet and wedding! Is there valet parking at Taj Palace?"
    ),
    GuestCallLog(
        id = "rohan_k",
        guestName = "Rohan Kulkarni",
        phoneNumber = "+91 98450 22914",
        summary = "Confirmed • Eggless dessert",
        highlightDetail = "Confirmed • Pure Veg & eggless sweets",
        durationLabel = "0:51",
        status = CallStatus.CONFIRMED,
        transcriptQuote = "Count me in for the Baraat and reception! Looking forward to celebrating with Ananya and Rohan. Just eggless mithai and cake please.",
        dietaryNote = "Eggless"
    ),
    GuestCallLog(
        id = "arjun",
        guestName = "Arjun Reddy",
        phoneNumber = "+91 98861 40318",
        summary = "Escalated • Airport cab pickup",
        highlightDetail = "Escalated • Mumbai T2 pickup request",
        durationLabel = "1:15",
        status = CallStatus.ESCALATED,
        transcriptQuote = "My parents are landing at Mumbai T2 around 3:00 PM. Is there a wedding cab arranged from the airport to the hotel?"
    ),
    GuestCallLog(
        id = "neha",
        guestName = "Neha Iyer",
        phoneNumber = "+91 99102 68453",
        summary = "Personalized voicemail left",
        highlightDetail = "Voicemail delivered in English & Hindi",
        durationLabel = "0:29",
        status = CallStatus.VOICEMAIL,
        transcriptQuote = "Namaste Neha, this is Clara calling for Ananya & Rohan's wedding on November 14 at Taj Palace. Call or WhatsApp anytime to confirm your RSVP."
    )
)

fun computeMetricsFromLogs(logs: List<GuestCallLog>): CampaignMetrics {
    val confirmed = logs.count { it.status == CallStatus.CONFIRMED }
    val pending = logs.count {
        it.status == CallStatus.PENDING || it.status == CallStatus.LIVE || it.status == CallStatus.VOICEMAIL
    }
    val escalated = logs.count { it.status == CallStatus.ESCALATED }
    val declined = logs.count { it.status == CallStatus.DECLINED }
    val dietary = logs
        .mapNotNull { it.dietaryNote?.trim()?.lowercase()?.takeIf { n -> n.isNotEmpty() } }
        .toSet()
        .size
    return CampaignMetrics(
        confirmedCount = confirmed,
        pendingCount = pending,
        escalatedCount = escalated,
        declinedCount = declined,
        dietaryNotesCount = dietary,
        totalCallsCount = logs.size
    )
}

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}

fun applyCallTurnMetrics(
    metrics: CampaignMetrics,
    activeCall: ActiveCallState,
    outcome: RoutingOutcome,
    confirmedDelta: Int,
    dietaryNote: String?,
    shouldEscalate: Boolean
): Pair<CampaignMetrics, ActiveCallState> {
    val newlyConfirmed = confirmedDelta > 0 && !activeCall.hasConfirmedRsvp
    val newlyDeclined = outcome == RoutingOutcome.RSVP_DECLINED && !activeCall.hasDeclinedRsvp && !activeCall.hasConfirmedRsvp
    val normalizedDietary = dietaryNote?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val isNewDietary = normalizedDietary != null && normalizedDietary !in activeCall.recordedDietaryNotes

    val updatedMetrics = metrics.copy(
        confirmedCount = if (newlyConfirmed) metrics.confirmedCount + 1 else metrics.confirmedCount,
        declinedCount = if (newlyDeclined) metrics.declinedCount + 1 else metrics.declinedCount,
        pendingCount = if ((newlyConfirmed || newlyDeclined) && metrics.pendingCount > 0) {
            metrics.pendingCount - 1
        } else {
            metrics.pendingCount
        },
        dietaryNotesCount = if (isNewDietary) metrics.dietaryNotesCount + 1 else metrics.dietaryNotesCount,
        escalatedCount = if (shouldEscalate) metrics.escalatedCount + 1 else metrics.escalatedCount
    )

    val updatedCall = activeCall.copy(
        hasConfirmedRsvp = activeCall.hasConfirmedRsvp || newlyConfirmed,
        hasDeclinedRsvp = activeCall.hasDeclinedRsvp || newlyDeclined,
        recordedDietaryNotes = if (isNewDietary) {
            activeCall.recordedDietaryNotes + normalizedDietary
        } else {
            activeCall.recordedDietaryNotes
        }
    )

    return updatedMetrics to updatedCall
}

fun buildVoicePreviewPhrase(
    voice: VoicePersona,
    language: AssistantLanguage
): String = when (language) {
    AssistantLanguage.ENGLISH ->
        "Namaste, I'm ${voice.displayName} from Evento.ai calling to confirm your RSVP for Ananya & Rohan's wedding."
    AssistantLanguage.HINDI ->
        "नमस्ते, मैं Evento.ai से ${voice.displayName} बोल रही हूँ, अनन्या और रोहन की शादी के लिए आपकी उपस्थिति कन्फर्म करने के लिए कॉल कर रही हूँ।"
}
