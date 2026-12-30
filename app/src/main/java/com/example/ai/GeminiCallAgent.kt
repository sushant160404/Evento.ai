package com.example.ai

import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.CallSettingsState
import com.example.data.PlannerProfile
import com.example.data.RoutingOutcome
import com.example.data.TranscriptMessage
import com.example.data.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiCallAgent"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeminiCallTurnResult(
    val reply: String,
    val outcome: RoutingOutcome,
    val routingTag: String,
    val confirmedDelta: Int,
    val dietaryNote: String?,
    val shouldEscalate: Boolean
)

class GeminiCallAgent {

    private val callTurnSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Warm, concise spoken response (1 to 2 sentences max) suitable for a live phone call."
            ),
            "routingOutcome" to Schema.enumeration(
                values = listOf(
                    "RSVP_CONFIRMED",
                    "DIETARY_SYNCED",
                    "VENUE_FAQ",
                    "ESCALATED",
                    "RSVP_DECLINED",
                    "CLARIFICATION"
                ),
                description = "The primary automated call-routing classification for the guest utterance."
            ),
            "routingTag" to Schema.string(
                description = "Short 2 to 3 word badge label summarizing the routing action, e.g. 'RSVP Confirmed', 'Dietary Logged', 'Valet Answered', 'Routed to Host'."
            ),
            "confirmedDelta" to Schema.integer(
                description = "1 if the guest newly confirmed attendance on this turn, otherwise 0."
            ),
            "dietaryNote" to Schema.string(
                description = "Extracted dietary preference or allergy if mentioned, else empty string.",
                nullable = true
            ),
            "shouldEscalate" to Schema.boolean(
                description = "True if the guest needs human planner follow-up (e.g. airport pickup, hotel room block, accessibility, custom requests, or explicitly asks for Ananya)."
            )
        ),
        optionalProperties = listOf("dietaryNote")
    )

    private val systemPrompt: Content = content("system") {
        text(
            """
            You are an AI voice call concierge for Evento.ai in India, managing live Indian wedding RSVP phone calls warmly and respectfully (greet politely with "Namaste" when appropriate).
            Event facts you can answer accurately:
            - Venue: The Taj Palace Lawn, Mumbai. Complimentary valet parking opens at 5:00 PM at the main gate.
            - Schedule: Haldi on Nov 13 at 10:30 AM; Sangeet on Nov 13 at 7:00 PM; Baraat & Wedding Ceremony (Muhurat) on Nov 14 at 5:30 PM; Reception Dinner at 8:00 PM.
            - Dress code: Festive Indian Traditional or Indo-Western.
            - Catering: Pure Vegetarian, Jain (no onion, no garlic), Eggless desserts, Vegan, Gluten-free, and Nut-free menus are all supported.
            - Outstation airport/station pickups (Mumbai T2 / CSMT), hotel room blocks, senior citizen or wheelchair assistance, or requests to speak directly with the planner (Ananya) should be escalated to the host.
            Language behavior: If the active language is Hindi (or the guest speaks Hindi/Hinglish), reply warmly in clear, polite conversational Hindi (Devanagari script for clean TTS playback). If English, reply in natural Indian English.
            Keep replies crisp, respectful, and natural for Text-to-Speech playback (no markdown, no emojis, 1-2 sentences).
            """.trimIndent()
        )
    }

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = callTurnSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAgentModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackAgentModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primarySummaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackSummaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun processGuestTurn(
        guestUtterance: String,
        history: List<TranscriptMessage>,
        guestName: String,
        profile: PlannerProfile,
        callSettings: CallSettingsState = CallSettingsState(),
        voice: VoicePersona,
        language: AssistantLanguage,
        alreadyConfirmed: Boolean
    ): GeminiCallTurnResult {
        val chatHistory = history.takeLast(12).map { msg ->
            content(role = if (msg.isAssistant) "model" else "user") {
                text("${msg.speakerName}: ${msg.text}")
            }
        }

        val recordingRule = if (callSettings.recordingConsentEnabled && history.size <= 1) {
            "Briefly mention this is an AI assistant call if introducing yourself."
        } else {
            ""
        }

        val turnPrompt = """
            Planner custom script guidance:
            ${callSettings.customScriptPrompt}
            Event & venue facts (override defaults if updated):
            ${callSettings.venueFacts}
            $recordingRule
            Active voice persona: ${voice.displayName} (${voice.descriptor}).
            Respond in language: ${language.label}.
            Event: ${profile.eventTitle}. Planner: ${profile.plannerName}.
            Guest: $guestName. Already confirmed on this call: $alreadyConfirmed.
            Latest guest utterance: "$guestUtterance"
            Return the structured JSON call-routing decision and natural spoken reply.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryAgentModel,
            fallback = fallbackAgentModel
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(turnPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val reply = json.getString("reply").trim()
        val outcomeName = json.optString("routingOutcome", "CLARIFICATION")
        val outcome = runCatching { RoutingOutcome.valueOf(outcomeName) }
            .getOrDefault(RoutingOutcome.CLARIFICATION)
        val routingTag = json.optString("routingTag", outcome.label).ifBlank { outcome.label }
        val confirmedDelta = json.optInt("confirmedDelta", 0).coerceIn(0, 1)
        val dietaryNote = json.optString("dietaryNote", "").trim().takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }
        val shouldEscalate = json.optBoolean("shouldEscalate", outcome == RoutingOutcome.ESCALATED)

        return GeminiCallTurnResult(
            reply = reply,
            outcome = outcome,
            routingTag = routingTag,
            confirmedDelta = confirmedDelta,
            dietaryNote = dietaryNote,
            shouldEscalate = shouldEscalate
        )
    }

    suspend fun streamCallSummary(
        guestName: String,
        eventTitle: String,
        transcriptText: String,
        language: AssistantLanguage,
        onPartialText: (String) -> Unit
    ): String {
        val prompt = """
            Create a brief event planner call recap for $guestName ($eventTitle) in ${language.label}.
            Include:
            1) Key Outcome (RSVP status & any dietary/logistics notes)
            2) Suggested Follow-up SMS (1 friendly sentence)
            Keep it concise and plain text (no markdown headers or asterisks).
            Transcript:
            $transcriptText
        """.trimIndent()

        val fullText = runWithFallback(
            primary = primarySummaryModel,
            fallback = fallbackSummaryModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty summary.")
        }
        return fullText
    }

    suspend fun pingCheck(): Int {
        val startMs = System.currentTimeMillis()
        runWithFallback(
            primary = primarySummaryModel,
            fallback = fallbackSummaryModel
        ) { model ->
            model.generateContent("Respond with OK")
        }
        return (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
    }
}
