package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudPlannerConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plannerName: String = "Ananya Sharma",
    val phoneNumber: String = "+91 98201 44519",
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
    val recordingConsentEnabled: Boolean = true,
    val customScriptPrompt: String = DEFAULT_SCRIPT_PROMPT,
    val venueFacts: String = DEFAULT_VENUE_FACTS,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCallLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val guestName: String = "",
    val phoneNumber: String = "",
    val summary: String = "",
    val highlightDetail: String = "",
    val durationLabel: String = "0:00",
    val status: String = CallStatus.PENDING.name,
    val transcriptQuote: String = "",
    val dietaryNote: String? = null,
    val languageCode: String = AssistantLanguage.ENGLISH.code,
    val partySize: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): GuestCallLog = GuestCallLog(
        id = id,
        guestName = guestName.ifBlank { "Guest" },
        phoneNumber = phoneNumber,
        summary = summary.ifBlank { "Pending RSVP call" },
        highlightDetail = highlightDetail.ifBlank { "Awaiting outreach" },
        durationLabel = durationLabel.ifBlank { "0:00" },
        status = CallStatus.entries.firstOrNull { it.name == status } ?: CallStatus.PENDING,
        transcriptQuote = transcriptQuote,
        dietaryNote = dietaryNote?.takeIf { it.isNotBlank() },
        language = AssistantLanguage.fromCode(languageCode),
        partySize = partySize.toInt().coerceIn(1, 50)
    )
}

@Keep
@IgnoreExtraProperties
data class CloudTranscriptEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callId: String = "",
    val speakerName: String = "",
    val assistant: Boolean = false,
    val host: Boolean = false,
    val text: String = "",
    val routingTag: String? = null,
    val sequence: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): TranscriptMessage = TranscriptMessage(
        id = id,
        speakerName = speakerName,
        isAssistant = assistant,
        isHost = host,
        text = text,
        routingTag = routingTag?.takeIf { it.isNotBlank() }
    )
}
