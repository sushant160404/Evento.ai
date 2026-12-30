package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class EventoCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing cloud data."
        }
        return uid
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64)
        return cleaned.ifBlank { UUID.randomUUID().toString().replace("-", "").take(20) }
    }

    fun observePlannerConfig(userId: String): Flow<CloudPlannerConfig?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docPath = "users/$userId/profile/config"
        emitAll(
            db.document(docPath)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        CloudPlannerConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    fun observeCallLogs(userId: String): Flow<List<GuestCallLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val colPath = "users/$userId/callLogs"
        emitAll(
            db.collection(colPath)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudCallLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, colPath)
                    }
                    throw error
                }
        )
    }

    fun observeTranscript(userId: String, callId: String): Flow<List<TranscriptMessage>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val safeCallId = sanitizeId(callId)
        val colPath = "users/$userId/callTranscripts"
        emitAll(
            db.collection(colPath)
                .whereEqualTo("callId", safeCallId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudTranscriptEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .sortedBy { it.sequence }
                        .map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, colPath)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureSeededForNewUser(): Result<Unit> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val configRef = db.document("users/$uid/profile/config")
            currentPath = configRef.path
            val existingConfig = configRef.get().await()
            if (!existingConfig.exists()) {
                val userName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Ananya Sharma"
                configRef.set(
                    mapOf(
                        "userId" to uid,
                        "plannerName" to userName.take(120),
                        "phoneNumber" to "+91 98201 44519",
                        "eventTitle" to "Ananya & Rohan • Nov 14",
                        "selectedVoiceId" to VoicePersona.CLARA.id,
                        "englishEnabled" to true,
                        "hindiEnabled" to true,
                        "previewLanguageCode" to AssistantLanguage.ENGLISH.code,
                        "campaignPaused" to false,
                        "quietHoursEnabled" to true,
                        "quietHoursWindow" to "9:30 PM – 8:30 AM IST",
                        "autoEscalateEnabled" to true,
                        "whatsappAlertsEnabled" to true,
                        "whatsappDietaryInstant" to true,
                        "recordingConsentEnabled" to true,
                        "customScriptPrompt" to DEFAULT_SCRIPT_PROMPT,
                        "venueFacts" to DEFAULT_VENUE_FACTS,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val logsCol = db.collection("users/$uid/callLogs")
            currentPath = logsCol.path
            val existingLogs = logsCol.limit(1).get().await()
            if (existingLogs.isEmpty) {
                val batch = db.batch()
                defaultCallLogs().forEach { log ->
                    val ref = logsCol.document(sanitizeId(log.id))
                    val payload = buildCallLogCreateMap(uid, log)
                    batch.set(ref, payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updatePlannerConfig(updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/config"
        return try {
            val uid = requireUserId()
            val ref = db.document("users/$uid/profile/config")
            docPath = ref.path
            val sanitized = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCallLog(log: GuestCallLog, isNew: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/callLogs/${log.id}"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(log.id)
            val ref = db.collection("users/$uid/callLogs").document(safeId)
            docPath = ref.path
            if (isNew) {
                ref.set(buildCallLogCreateMap(uid, log)).await()
            } else {
                val existingSnap = ref.get().await()
                if (!existingSnap.exists()) {
                    ref.set(buildCallLogCreateMap(uid, log)).await()
                } else {
                    val updateMap = buildCallLogUpdateMap(log)
                    ref.update(updateMap).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun batchImportGuests(drafts: List<ParsedGuestDraft>): Result<Int> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/callLogs"
        return try {
            val uid = requireUserId()
            val logsCol = db.collection("users/$uid/callLogs")
            colPath = logsCol.path
            val chunks = drafts.chunked(400)
            var count = 0
            chunks.forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { draft ->
                    val log = GuestCallLog(
                        id = sanitizeId(draft.id),
                        guestName = draft.guestName,
                        phoneNumber = draft.phoneNumber,
                        summary = draft.dietaryNote?.let { "Pending • $it" } ?: "Pending RSVP call",
                        highlightDetail = "Imported • Party of ${draft.partySize}",
                        durationLabel = "0:00",
                        status = CallStatus.PENDING,
                        transcriptQuote = "Not called yet. Tap AI Call, Call, or WhatsApp to reach out.",
                        dietaryNote = draft.dietaryNote,
                        language = draft.language,
                        partySize = draft.partySize
                    )
                    batch.set(logsCol.document(log.id), buildCallLogCreateMap(uid, log))
                    count++
                }
                batch.commit().await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCallLog(callId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/callLogs/$callId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(callId)
            val ref = db.collection("users/$uid/callLogs").document(safeId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTranscriptMessage(
        callId: String,
        message: TranscriptMessage,
        sequence: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/callTranscripts/${message.id}"
        return try {
            val uid = requireUserId()
            val safeCallId = sanitizeId(callId)
            val safeMsgId = sanitizeId(message.id)
            val ref = db.collection("users/$uid/callTranscripts").document(safeMsgId)
            docPath = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "callId" to safeCallId,
                "speakerName" to message.speakerName.take(120).ifBlank { "Speaker" },
                "assistant" to message.isAssistant,
                "host" to message.isHost,
                "text" to message.text.take(2000).ifBlank { "…" },
                "routingTag" to message.routingTag?.take(60),
                "sequence" to sequence.coerceIn(0, 100000),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTranscriptRoutingTag(messageId: String, routingTag: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/callTranscripts/$messageId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users/$uid/callTranscripts").document(sanitizeId(messageId))
            docPath = ref.path
            ref.update(mapOf("routingTag" to routingTag.take(60))).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun buildCallLogCreateMap(uid: String, log: GuestCallLog): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to uid,
            "guestName" to log.guestName.trim().take(120).ifBlank { "Guest" },
            "phoneNumber" to log.phoneNumber.trim().take(40).ifBlank { "+91 00000 00000" },
            "summary" to log.summary.trim().take(240),
            "highlightDetail" to log.highlightDetail.trim().take(280),
            "durationLabel" to log.durationLabel.trim().take(20).ifBlank { "0:00" },
            "status" to log.status.name,
            "transcriptQuote" to log.transcriptQuote.trim().take(2000),
            "dietaryNote" to log.dietaryNote?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
            "languageCode" to log.language.code,
            "partySize" to log.partySize.coerceIn(1, 50),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }

    private fun buildCallLogUpdateMap(log: GuestCallLog): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "guestName" to log.guestName.trim().take(120).ifBlank { "Guest" },
            "phoneNumber" to log.phoneNumber.trim().take(40).ifBlank { "+91 00000 00000" },
            "summary" to log.summary.trim().take(240),
            "highlightDetail" to log.highlightDetail.trim().take(280),
            "durationLabel" to log.durationLabel.trim().take(20).ifBlank { "0:00" },
            "status" to log.status.name,
            "transcriptQuote" to log.transcriptQuote.trim().take(2000),
            "dietaryNote" to log.dietaryNote?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
            "languageCode" to log.language.code,
            "partySize" to log.partySize.coerceIn(1, 50),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}
