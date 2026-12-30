package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiCallAgent
import com.example.data.ActiveCallState
import com.example.data.AiSummaryState
import com.example.data.AssistantLanguage
import com.example.data.CallLogFilter
import com.example.data.CallSettingsState
import com.example.data.CallStatus
import com.example.data.CsvGuestParser
import com.example.data.EventoCloudRepository
import com.example.data.EventoPreferencesRepository
import com.example.data.EventoUiState
import com.example.data.GuestCallLog
import com.example.data.PlannerProfile
import com.example.data.RoutingOutcome
import com.example.data.TranscriptMessage
import com.example.data.VoicePersona
import com.example.data.applyCallTurnMetrics
import com.example.data.buildVoicePreviewPhrase
import com.example.data.computeMetricsFromLogs
import com.example.data.formatDuration
import com.example.util.EscalationNotifier
import com.example.voice.VoiceEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "EventoViewModel"

class EventoViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = EventoPreferencesRepository(application.applicationContext)
    private val cloudRepo by lazy { EventoCloudRepository(application.applicationContext) }
    private val geminiAgent = GeminiCallAgent()

    private val _uiState = MutableStateFlow(EventoUiState())
    val uiState: StateFlow<EventoUiState> = _uiState.asStateFlow()

    private val voiceEngine = VoiceEngine(
        context = application.applicationContext,
        onTtsReadyChanged = { ready ->
            _uiState.update { state ->
                state.copy(healthCheck = state.healthCheck.copy(ttsReady = ready))
            }
        },
        onPlaybackFinished = { playbackId ->
            val shouldAutoListen = _uiState.value.activeCall.let { call ->
                playbackId.startsWith("gemini_reply_") &&
                    call.autoListenEnabled &&
                    !call.isEnded &&
                    !call.isAiMuted &&
                    !call.isAiThinking
            }
            _uiState.update { state ->
                if (state.activePlayingId == playbackId) state.copy(activePlayingId = null) else state
            }
            if (shouldAutoListen) {
                startSpeechRecognition()
            }
        }
    )

    private var timerJob: Job? = null
    private var configListenerJob: Job? = null
    private var callLogsListenerJob: Job? = null
    private var transcriptListenerJob: Job? = null
    private var attachedUserId: String? = null

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { stored ->
                if (attachedUserId != null) return@collect
                val persona = VoicePersona.fromId(stored.selectedVoiceId)
                val previewLang = AssistantLanguage.fromCode(stored.previewLanguageCode)
                _uiState.update { current ->
                    current.copy(
                        profile = PlannerProfile(
                            plannerName = stored.plannerName,
                            phoneNumber = stored.plannerPhone,
                            eventTitle = stored.eventTitle
                        ),
                        selectedVoice = persona,
                        englishEnabled = stored.englishEnabled,
                        hindiEnabled = stored.hindiEnabled,
                        previewLanguage = previewLang,
                        campaignPaused = stored.campaignPaused,
                        callSettings = current.callSettings.copy(
                            quietHoursEnabled = stored.quietHoursEnabled,
                            quietHoursWindow = stored.quietHoursWindow,
                            autoEscalateEnabled = stored.autoEscalateEnabled,
                            whatsappAlertsEnabled = stored.whatsappAlertsEnabled,
                            whatsappDietaryInstant = stored.whatsappDietaryInstant,
                            recordingConsentEnabled = stored.recordingConsentEnabled
                        ),
                        healthCheck = current.healthCheck.copy(
                            speechRecognitionAvailable = voiceEngine.isSpeechRecognitionAvailable()
                        )
                    )
                }
            }
        }
        startCallTimer()
    }

    fun attachAuthenticatedUser(userId: String, email: String?) {
        if (userId.isBlank() || attachedUserId == userId) return
        detachCloudListeners()
        attachedUserId = userId
        _uiState.update { it.copy(signedInUserEmail = email, isCloudSyncing = true, cloudError = null) }

        viewModelScope.launch {
            val seedResult = cloudRepo.ensureSeededForNewUser()
            seedResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudError = err.localizedMessage ?: "Unable to initialize cloud workspace."
                    )
                }
            }
            if (attachedUserId == userId) {
                observeCloudState(userId)
            }
        }
    }

    private fun observeCloudState(userId: String) {
        configListenerJob = viewModelScope.launch {
            cloudRepo.observePlannerConfig(userId)
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isCloudSyncing = false,
                            cloudError = (fsError ?: error).localizedMessage ?: "Cloud config sync error"
                        )
                    }
                }
                .collect { cfg ->
                    if (cfg == null) return@collect
                    val voice = VoicePersona.fromId(cfg.selectedVoiceId)
                    val previewLang = AssistantLanguage.fromCode(cfg.previewLanguageCode)
                    _uiState.update { current ->
                        current.copy(
                            isCloudSyncing = false,
                            cloudError = null,
                            profile = PlannerProfile(
                                plannerName = cfg.plannerName,
                                phoneNumber = cfg.phoneNumber,
                                eventTitle = cfg.eventTitle
                            ),
                            selectedVoice = voice,
                            englishEnabled = cfg.englishEnabled,
                            hindiEnabled = cfg.hindiEnabled,
                            previewLanguage = previewLang,
                            campaignPaused = cfg.campaignPaused,
                            callSettings = current.callSettings.copy(
                                quietHoursEnabled = cfg.quietHoursEnabled,
                                quietHoursWindow = cfg.quietHoursWindow,
                                autoEscalateEnabled = cfg.autoEscalateEnabled,
                                whatsappAlertsEnabled = cfg.whatsappAlertsEnabled,
                                whatsappDietaryInstant = cfg.whatsappDietaryInstant,
                                recordingConsentEnabled = cfg.recordingConsentEnabled,
                                customScriptPrompt = cfg.customScriptPrompt,
                                venueFacts = cfg.venueFacts
                            )
                        )
                    }
                }
        }

        callLogsListenerJob = viewModelScope.launch {
            cloudRepo.observeCallLogs(userId)
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isCloudSyncing = false,
                            cloudError = (fsError ?: error).localizedMessage ?: "Cloud guest sync error"
                        )
                    }
                }
                .collect { logs ->
                    _uiState.update { current ->
                        val nextSelected = if (logs.any { it.id == current.selectedCallLogId }) {
                            current.selectedCallLogId
                        } else {
                            logs.firstOrNull()?.id ?: ""
                        }
                        current.copy(
                            isCloudSyncing = false,
                            cloudError = null,
                            callLogs = logs,
                            metrics = computeMetricsFromLogs(logs),
                            selectedCallLogId = nextSelected
                        )
                    }
                }
        }
    }

    fun detachCloudListeners() {
        configListenerJob?.cancel()
        callLogsListenerJob?.cancel()
        transcriptListenerJob?.cancel()
        configListenerJob = null
        callLogsListenerJob = null
        transcriptListenerJob = null
        attachedUserId = null
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { state ->
                    if (!state.campaignPaused && !state.activeCall.isEnded) {
                        val nextSeconds = state.activeCall.elapsedSeconds + 1
                        val updatedLogs = state.callLogs.map { log ->
                            if (log.id == state.activeCall.callId && log.status == CallStatus.LIVE) {
                                log.copy(durationLabel = formatDuration(nextSeconds))
                            } else log
                        }
                        state.copy(
                            activeCall = state.activeCall.copy(elapsedSeconds = nextSeconds),
                            callLogs = updatedLogs
                        )
                    } else state
                }
            }
        }
    }

    fun toggleCampaignPaused() {
        val next = !_uiState.value.campaignPaused
        _uiState.update { it.copy(campaignPaused = next) }
        viewModelScope.launch {
            prefsRepo.saveCampaignPaused(next)
            if (attachedUserId != null) {
                cloudRepo.updatePlannerConfig(mapOf("campaignPaused" to next))
            }
        }
    }

    fun selectCallLogFilter(filter: CallLogFilter) {
        _uiState.update { state ->
            val matching = filterLogs(state.callLogs, filter, state.callLogsSearchQuery)
            val nextSelected = if (matching.any { it.id == state.selectedCallLogId }) {
                state.selectedCallLogId
            } else {
                matching.firstOrNull()?.id ?: state.selectedCallLogId
            }
            state.copy(callLogsFilter = filter, selectedCallLogId = nextSelected)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            val matching = filterLogs(state.callLogs, state.callLogsFilter, query)
            val nextSelected = if (matching.any { it.id == state.selectedCallLogId }) {
                state.selectedCallLogId
            } else {
                matching.firstOrNull()?.id ?: state.selectedCallLogId
            }
            state.copy(callLogsSearchQuery = query, selectedCallLogId = nextSelected)
        }
    }

    private fun filterLogs(
        logs: List<GuestCallLog>,
        filter: CallLogFilter,
        query: String
    ): List<GuestCallLog> {
        val q = query.trim().lowercase()
        return logs.filter { log ->
            val statusMatch = when (filter) {
                CallLogFilter.ALL -> true
                CallLogFilter.CONFIRMED -> log.status == CallStatus.CONFIRMED || log.status == CallStatus.VOICEMAIL
                CallLogFilter.PENDING -> log.status == CallStatus.PENDING || log.status == CallStatus.LIVE
                CallLogFilter.DECLINED -> log.status == CallStatus.DECLINED
                CallLogFilter.ESCALATED -> log.status == CallStatus.ESCALATED
            }
            val queryMatch = q.isEmpty() ||
                log.guestName.lowercase().contains(q) ||
                log.phoneNumber.lowercase().contains(q) ||
                log.summary.lowercase().contains(q) ||
                log.dietaryNote.orEmpty().lowercase().contains(q)
            statusMatch && queryMatch
        }
    }

    fun selectCallLog(logId: String) {
        _uiState.update { it.copy(selectedCallLogId = logId) }
    }

    fun saveGuest(guest: GuestCallLog, isNew: Boolean) {
        _uiState.update { state ->
            val nextLogs = if (isNew) {
                listOf(guest) + state.callLogs
            } else {
                state.callLogs.map { if (it.id == guest.id) guest else it }
            }
            state.copy(
                callLogs = nextLogs,
                metrics = computeMetricsFromLogs(nextLogs),
                selectedCallLogId = guest.id,
                statusBannerMessage = if (isNew) "${guest.guestName} added." else "${guest.guestName} updated."
            )
        }
        if (attachedUserId != null) {
            viewModelScope.launch {
                cloudRepo.upsertCallLog(guest, isNew).onFailure { err ->
                    showStatusBanner("Cloud save failed: ${err.localizedMessage ?: "Retry later."}")
                }
            }
        }
    }

    fun deleteGuest(callId: String) {
        val removedName = _uiState.value.callLogs.find { it.id == callId }?.guestName ?: "Guest"
        _uiState.update { state ->
            val nextLogs = state.callLogs.filterNot { it.id == callId }
            val nextSelected = if (state.selectedCallLogId == callId) {
                nextLogs.firstOrNull()?.id.orEmpty()
            } else {
                state.selectedCallLogId
            }
            state.copy(
                callLogs = nextLogs,
                metrics = computeMetricsFromLogs(nextLogs),
                selectedCallLogId = nextSelected,
                statusBannerMessage = "$removedName removed."
            )
        }
        if (attachedUserId != null) {
            viewModelScope.launch {
                cloudRepo.deleteCallLog(callId).onFailure { err ->
                    showStatusBanner("Cloud delete failed: ${err.localizedMessage ?: "Retry later."}")
                }
            }
        }
    }

    fun importGuestsFromCsv(csvContent: String) {
        val drafts = CsvGuestParser.parse(csvContent)
        if (drafts.isEmpty()) {
            showStatusBanner("No valid guest rows found. Use: Name, Phone, PartySize, Language, Dietary")
            return
        }
        val uid = attachedUserId
        if (uid != null) {
            viewModelScope.launch {
                cloudRepo.batchImportGuests(drafts)
                    .onSuccess { count ->
                        showStatusBanner("Imported $count guests to your cloud list.")
                    }
                    .onFailure { err ->
                        showStatusBanner("CSV import failed: ${err.localizedMessage ?: "Unknown error"}")
                    }
            }
        } else {
            val importedLogs = drafts.map { draft ->
                GuestCallLog(
                    id = draft.id,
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
            }
            _uiState.update { state ->
                val merged = importedLogs + state.callLogs
                state.copy(
                    callLogs = merged,
                    metrics = computeMetricsFromLogs(merged),
                    selectedCallLogId = importedLogs.first().id,
                    statusBannerMessage = "Imported ${importedLogs.size} guests."
                )
            }
        }
    }

    fun startLiveCallForGuest(guest: GuestCallLog) {
        val voiceName = _uiState.value.selectedVoice.displayName
        val greeting = TranscriptMessage(
            id = UUID.randomUUID().toString().replace("-", "").take(20),
            speakerName = "$voiceName (AI)",
            isAssistant = true,
            text = "Namaste ${guest.guestName.substringBefore(' ')}, I'm calling for ${_uiState.value.profile.eventTitle}. Will you and your family be able to join us?"
        )
        _uiState.update { state ->
            val nextLogs = state.callLogs.map {
                if (it.id == guest.id) it.copy(status = CallStatus.LIVE, summary = "On call with $voiceName now")
                else it
            }
            state.copy(
                callLogs = nextLogs,
                metrics = computeMetricsFromLogs(nextLogs),
                activeCall = ActiveCallState(
                    callId = guest.id,
                    guestName = guest.guestName,
                    phoneNumber = guest.phoneNumber,
                    elapsedSeconds = 0,
                    autoListenEnabled = state.activeCall.autoListenEnabled,
                    transcript = listOf(greeting)
                )
            )
        }

        val uid = attachedUserId
        if (uid != null) {
            transcriptListenerJob?.cancel()
            transcriptListenerJob = viewModelScope.launch {
                cloudRepo.observeTranscript(uid, guest.id)
                    .catch { error ->
                        val fsError = unwrapFirestoreException(error)
                        if (fsError == null && error is CancellationException) throw error
                    }
                    .collect { cloudMessages ->
                        if (cloudMessages.isNotEmpty()) {
                            _uiState.update { state ->
                                if (state.activeCall.callId == guest.id && !state.activeCall.isAiThinking) {
                                    state.copy(activeCall = state.activeCall.copy(transcript = cloudMessages))
                                } else state
                            }
                        }
                    }
            }
            viewModelScope.launch {
                cloudRepo.saveTranscriptMessage(guest.id, greeting, 0)
                cloudRepo.upsertCallLog(
                    guest.copy(status = CallStatus.LIVE, summary = "On call with $voiceName now"),
                    isNew = false
                )
            }
        }
    }

    fun selectVoice(persona: VoicePersona) {
        _uiState.update { state ->
            val updatedTranscript = state.activeCall.transcript.map { msg ->
                if (msg.isAssistant) msg.copy(speakerName = "${persona.displayName} (AI)") else msg
            }
            val updatedLogs = state.callLogs.map { log ->
                if (log.id == state.activeCall.callId && log.status == CallStatus.LIVE) {
                    log.copy(summary = "On call with ${persona.displayName} now")
                } else log
            }
            state.copy(
                selectedVoice = persona,
                activeCall = state.activeCall.copy(transcript = updatedTranscript),
                callLogs = updatedLogs
            )
        }
        viewModelScope.launch {
            prefsRepo.saveVoice(persona.id)
            if (attachedUserId != null) {
                cloudRepo.updatePlannerConfig(mapOf("selectedVoiceId" to persona.id))
            }
        }
    }

    fun toggleLanguage(language: AssistantLanguage, enabled: Boolean) {
        val current = _uiState.value
        val nextEn = if (language == AssistantLanguage.ENGLISH) enabled else current.englishEnabled
        val nextHi = if (language == AssistantLanguage.HINDI) enabled else current.hindiEnabled
        if (!nextEn && !nextHi) {
            showStatusBanner("Keep at least one assistant language enabled.")
            return
        }
        val nextPreview = when {
            enabled -> language
            current.previewLanguage == language && nextEn -> AssistantLanguage.ENGLISH
            current.previewLanguage == language && nextHi -> AssistantLanguage.HINDI
            else -> current.previewLanguage
        }
        _uiState.update {
            it.copy(englishEnabled = nextEn, hindiEnabled = nextHi, previewLanguage = nextPreview)
        }
        viewModelScope.launch {
            prefsRepo.saveLanguageConfig(nextEn, nextHi, nextPreview.code)
            if (attachedUserId != null) {
                cloudRepo.updatePlannerConfig(
                    mapOf(
                        "englishEnabled" to nextEn,
                        "hindiEnabled" to nextHi,
                        "previewLanguageCode" to nextPreview.code
                    )
                )
            }
        }
    }

    fun selectPreviewLanguage(language: AssistantLanguage) {
        val current = _uiState.value
        val isEnabled = if (language == AssistantLanguage.ENGLISH) current.englishEnabled else current.hindiEnabled
        if (!isEnabled) return
        _uiState.update { it.copy(previewLanguage = language) }
        viewModelScope.launch {
            prefsRepo.saveLanguageConfig(current.englishEnabled, current.hindiEnabled, language.code)
            if (attachedUserId != null) {
                cloudRepo.updatePlannerConfig(mapOf("previewLanguageCode" to language.code))
            }
        }
    }

    fun toggleVoicePreview(
        playbackId: String,
        voice: VoicePersona = _uiState.value.selectedVoice,
        language: AssistantLanguage = _uiState.value.previewLanguage,
        customText: String? = null
    ) {
        if (_uiState.value.activePlayingId == playbackId) {
            voiceEngine.stopSpeaking()
            _uiState.update { it.copy(activePlayingId = null) }
            return
        }
        voiceEngine.stopSpeaking()
        _uiState.update { it.copy(activePlayingId = playbackId) }
        val phrase = customText ?: buildVoicePreviewPhrase(voice, language)
        voiceEngine.speak(phrase, voice, language, playbackId)
    }

    fun toggleAutoListen() {
        _uiState.update { state ->
            state.copy(activeCall = state.activeCall.copy(autoListenEnabled = !state.activeCall.autoListenEnabled))
        }
    }

    fun toggleMuteAi() {
        _uiState.update { state ->
            val nextMuted = !state.activeCall.isAiMuted
            if (nextMuted) voiceEngine.stopSpeaking()
            state.copy(activeCall = state.activeCall.copy(isAiMuted = nextMuted))
        }
    }

    fun toggleTakeOver() {
        val snapshot = _uiState.value
        if (snapshot.activeCall.isHostConnected) return
        val hostMessage = TranscriptMessage(
            id = UUID.randomUUID().toString().replace("-", "").take(20),
            speakerName = "${snapshot.profile.plannerName} (Host)",
            isAssistant = false,
            isHost = true,
            text = "Namaste ${snapshot.activeCall.guestName.substringBefore(' ')}, this is ${snapshot.profile.plannerName.substringBefore(' ')} joining in!",
            routingTag = "Live Takeover"
        )
        val nextSeq = snapshot.activeCall.transcript.size
        _uiState.update { state ->
            state.copy(
                activeCall = state.activeCall.copy(
                    isHostConnected = true,
                    isAiMuted = true,
                    transcript = state.activeCall.transcript + hostMessage
                )
            )
        }
        if (attachedUserId != null) {
            viewModelScope.launch {
                cloudRepo.saveTranscriptMessage(snapshot.activeCall.callId, hostMessage, nextSeq)
            }
        }
    }

    fun endActiveCall() {
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        val snapshot = _uiState.value
        val active = snapshot.activeCall
        val duration = formatDuration(active.elapsedSeconds)
        val nextStatus = when {
            active.hasDeclinedRsvp -> CallStatus.DECLINED
            active.hasConfirmedRsvp -> CallStatus.CONFIRMED
            active.latestRoutingOutcome == RoutingOutcome.ESCALATED -> CallStatus.ESCALATED
            else -> CallStatus.CONFIRMED
        }
        val latestGuestQuote = active.transcript.lastOrNull { !it.isAssistant && !it.isHost }?.text
        val dietary = active.recordedDietaryNotes.firstOrNull()
        val updatedLog = snapshot.callLogs.find { it.id == active.callId }?.copy(
            status = nextStatus,
            durationLabel = duration,
            summary = "${nextStatus.name.lowercase().replaceFirstChar { it.uppercase() }}${dietary?.let { " • $it" }.orEmpty()}",
            highlightDetail = "Completed live AI call ($duration)",
            transcriptQuote = latestGuestQuote ?: snapshot.callLogs.find { it.id == active.callId }?.transcriptQuote.orEmpty(),
            dietaryNote = dietary ?: snapshot.callLogs.find { it.id == active.callId }?.dietaryNote
        )

        _uiState.update { state ->
            val finalizedLogs = if (updatedLog != null) {
                state.callLogs.map { if (it.id == updatedLog.id) updatedLog else it }
            } else state.callLogs
            state.copy(
                activeCall = state.activeCall.copy(isEnded = true, isListeningMic = false, isAiThinking = false),
                callLogs = finalizedLogs,
                metrics = computeMetricsFromLogs(finalizedLogs),
                statusBannerMessage = "Call with ${active.guestName} saved."
            )
        }
        if (attachedUserId != null && updatedLog != null) {
            viewModelScope.launch {
                cloudRepo.upsertCallLog(updatedLog, isNew = false)
            }
        }
    }

    fun restartDemoCallIfEnded() {
        val state = _uiState.value
        if (!state.activeCall.isEnded) return
        val guest = state.callLogs.find { it.id == state.activeCall.callId }
        if (guest != null) {
            startLiveCallForGuest(guest)
        } else {
            _uiState.update { s -> s.copy(activeCall = ActiveCallState()) }
        }
    }

    fun startSpeechRecognition() {
        val state = _uiState.value
        if (state.activeCall.isEnded || state.activeCall.isAiThinking) return
        if (!voiceEngine.isSpeechRecognitionAvailable()) {
            showStatusBanner("On-device speech service unavailable. Type or tap a prompt to speak with Gemini AI.")
            return
        }
        _uiState.update {
            it.copy(
                activePlayingId = null,
                activeCall = it.activeCall.copy(isListeningMic = true, partialSpeechText = "", aiError = null),
                statusBannerMessage = null
            )
        }
        voiceEngine.startListening(
            language = state.previewLanguage,
            onPartialResult = { partial ->
                _uiState.update { current ->
                    current.copy(activeCall = current.activeCall.copy(partialSpeechText = partial))
                }
            },
            onFinalResult = { finalText ->
                _uiState.update { current ->
                    current.copy(activeCall = current.activeCall.copy(isListeningMic = false, partialSpeechText = ""))
                }
                processGuestUtterance(finalText)
            },
            onError = { errorMsg ->
                _uiState.update { current ->
                    current.copy(
                        activeCall = current.activeCall.copy(isListeningMic = false, partialSpeechText = ""),
                        statusBannerMessage = errorMsg
                    )
                }
            }
        )
    }

    fun stopSpeechRecognition() {
        voiceEngine.stopListening()
        _uiState.update { it.copy(activeCall = it.activeCall.copy(isListeningMic = false, partialSpeechText = "")) }
    }

    fun notifyMicPermissionDenied() {
        showStatusBanner("Microphone permission is needed for live speech recognition.")
    }

    fun dismissAiError() {
        _uiState.update { state ->
            state.copy(
                activeCall = state.activeCall.copy(
                    aiError = null,
                    lastFailedUtterance = null,
                    lastFailedGuestMessageId = null
                )
            )
        }
    }

    fun retryLastGuestUtterance() {
        val active = _uiState.value.activeCall
        val failed = active.lastFailedUtterance ?: return
        processGuestUtterance(
            rawText = failed,
            appendGuestBubble = false,
            retryMessageId = active.lastFailedGuestMessageId
        )
    }

    fun processGuestUtterance(
        rawText: String,
        appendGuestBubble: Boolean = true,
        retryMessageId: String? = null
    ) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return
        val snapshot = _uiState.value
        if (snapshot.activeCall.isEnded || snapshot.activeCall.isAiThinking) return

        val targetGuestMsgId = retryMessageId ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val historyBeforeTurn = if (retryMessageId != null) {
            snapshot.activeCall.transcript.filterNot { it.id == retryMessageId }
        } else {
            snapshot.activeCall.transcript
        }
        val guestMsg = TranscriptMessage(
            id = targetGuestMsgId,
            speakerName = "${snapshot.activeCall.guestName.substringBefore(' ')} (Guest)",
            isAssistant = false,
            text = cleaned,
            routingTag = "Gemini routing…"
        )
        val guestSeq = historyBeforeTurn.size

        _uiState.update { state ->
            val nextTranscript = if (appendGuestBubble) {
                state.activeCall.transcript + guestMsg
            } else {
                state.activeCall.transcript.map { msg ->
                    if (msg.id == targetGuestMsgId) msg.copy(routingTag = "Gemini routing…") else msg
                }
            }
            state.copy(
                activeCall = state.activeCall.copy(
                    isAiThinking = true,
                    aiError = null,
                    lastFailedUtterance = null,
                    lastFailedGuestMessageId = null,
                    transcript = nextTranscript
                )
            )
        }

        if (attachedUserId != null && appendGuestBubble) {
            viewModelScope.launch {
                cloudRepo.saveTranscriptMessage(snapshot.activeCall.callId, guestMsg, guestSeq)
            }
        }

        viewModelScope.launch {
            try {
                val result = geminiAgent.processGuestTurn(
                    guestUtterance = cleaned,
                    history = historyBeforeTurn,
                    guestName = snapshot.activeCall.guestName,
                    profile = snapshot.profile,
                    callSettings = snapshot.callSettings,
                    voice = snapshot.selectedVoice,
                    language = snapshot.previewLanguage,
                    alreadyConfirmed = snapshot.activeCall.hasConfirmedRsvp
                )

                val assistantMsg = TranscriptMessage(
                    id = UUID.randomUUID().toString().replace("-", "").take(20),
                    speakerName = "${snapshot.selectedVoice.displayName} (Gemini AI)",
                    isAssistant = true,
                    text = result.reply
                )

                _uiState.update { state ->
                    val updatedTranscript = state.activeCall.transcript.map { msg ->
                        if (msg.id == targetGuestMsgId || msg.routingTag == "Gemini routing…") {
                            msg.copy(routingTag = result.routingTag)
                        } else msg
                    } + if (!state.activeCall.isAiMuted) listOf(assistantMsg) else emptyList()

                    val (updatedMetrics, metricsCallState) = applyCallTurnMetrics(
                        metrics = state.metrics,
                        activeCall = state.activeCall,
                        outcome = result.outcome,
                        confirmedDelta = result.confirmedDelta,
                        dietaryNote = result.dietaryNote,
                        shouldEscalate = result.shouldEscalate
                    )

                    state.copy(
                        metrics = updatedMetrics,
                        activeCall = metricsCallState.copy(
                            isAiThinking = false,
                            aiError = null,
                            lastFailedUtterance = null,
                            lastFailedGuestMessageId = null,
                            latestRoutingOutcome = result.outcome,
                            transcript = updatedTranscript
                        )
                    )
                }

                if (attachedUserId != null) {
                    cloudRepo.updateTranscriptRoutingTag(targetGuestMsgId, result.routingTag)
                    if (!_uiState.value.activeCall.isAiMuted) {
                        cloudRepo.saveTranscriptMessage(snapshot.activeCall.callId, assistantMsg, guestSeq + 1)
                    }
                }

                if (result.shouldEscalate && snapshot.callSettings.autoEscalateEnabled) {
                    EscalationNotifier.postEscalationAlert(
                        context = getApplication(),
                        guestName = snapshot.activeCall.guestName,
                        detail = "${result.routingTag}: \"$cleaned\""
                    )
                }

                if (!_uiState.value.activeCall.isAiMuted) {
                    val playbackId = "gemini_reply_${assistantMsg.id}"
                    _uiState.update { it.copy(activePlayingId = playbackId) }
                    voiceEngine.speak(result.reply, snapshot.selectedVoice, snapshot.previewLanguage, playbackId)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini call turn timed out after fallback", e)
                markTurnError(targetGuestMsgId, cleaned, "Gemini AI timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini call turn failed", e)
                val message = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gemini AI could not process that turn."
                markTurnError(targetGuestMsgId, cleaned, message)
            }
        }
    }

    private fun markTurnError(guestMsgId: String, utterance: String, errorMessage: String) {
        _uiState.update { state ->
            val updatedTranscript = state.activeCall.transcript.map { msg ->
                if (msg.id == guestMsgId || msg.routingTag == "Gemini routing…") {
                    msg.copy(routingTag = "AI Error")
                } else msg
            }
            state.copy(
                activeCall = state.activeCall.copy(
                    isAiThinking = false,
                    aiError = errorMessage,
                    lastFailedUtterance = utterance,
                    lastFailedGuestMessageId = guestMsgId,
                    transcript = updatedTranscript
                )
            )
        }
    }

    fun generateActiveCallSummary() {
        val state = _uiState.value
        val transcriptText = state.activeCall.transcript.joinToString("\n") {
            "${it.speakerName}: ${it.text}"
        }
        streamSummaryFor(
            title = "AI Recap • ${state.activeCall.guestName}",
            guestName = state.activeCall.guestName,
            transcriptText = transcriptText
        )
    }

    fun generateCallLogSummary(call: GuestCallLog) {
        val transcriptText = "${call.guestName} (${call.status.name}, ${call.durationLabel}): ${call.transcriptQuote}\nNotes: ${call.highlightDetail}"
        streamSummaryFor(
            title = "AI Recap • ${call.guestName}",
            guestName = call.guestName,
            transcriptText = transcriptText
        )
    }

    private fun streamSummaryFor(title: String, guestName: String, transcriptText: String) {
        val state = _uiState.value
        _uiState.update { it.copy(aiSummaryState = AiSummaryState.Loading(title)) }
        viewModelScope.launch {
            try {
                val finalSummary = geminiAgent.streamCallSummary(
                    guestName = guestName,
                    eventTitle = state.profile.eventTitle,
                    transcriptText = transcriptText,
                    language = state.previewLanguage,
                    onPartialText = { partial ->
                        _uiState.update {
                            it.copy(aiSummaryState = AiSummaryState.Streaming(title, partial))
                        }
                    }
                )
                _uiState.update {
                    it.copy(aiSummaryState = AiSummaryState.Success(title, finalSummary))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini call summary timed out", e)
                _uiState.update {
                    it.copy(aiSummaryState = AiSummaryState.Error(title, "Summary request timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini call summary failed", e)
                _uiState.update {
                    it.copy(
                        aiSummaryState = AiSummaryState.Error(
                            title,
                            e.localizedMessage ?: "Unable to generate AI summary."
                        )
                    )
                }
            }
        }
    }

    fun dismissSummaryDialog() {
        _uiState.update { it.copy(aiSummaryState = AiSummaryState.Idle) }
    }

    fun updatePlannerProfile(name: String, phone: String, eventTitle: String) {
        val nextProfile = _uiState.value.profile.copy(
            plannerName = name.trim().ifEmpty { "Ananya Sharma" }.take(120),
            phoneNumber = phone.trim().ifEmpty { "+91 98201 44519" }.take(40),
            eventTitle = eventTitle.trim().ifEmpty { "Ananya & Rohan • Nov 14" }.take(160)
        )
        _uiState.update { it.copy(profile = nextProfile, statusBannerMessage = "Planner details saved.") }
        viewModelScope.launch {
            prefsRepo.saveProfile(nextProfile.plannerName, nextProfile.phoneNumber, nextProfile.eventTitle)
            if (attachedUserId != null) {
                cloudRepo.updatePlannerConfig(
                    mapOf(
                        "plannerName" to nextProfile.plannerName,
                        "phoneNumber" to nextProfile.phoneNumber,
                        "eventTitle" to nextProfile.eventTitle
                    )
                )
            }
        }
    }

    fun updateCallSettings(updated: CallSettingsState) {
        _uiState.update { it.copy(callSettings = updated, statusBannerMessage = "Preferences saved.") }
        viewModelScope.launch {
            prefsRepo.saveCallSettings(updated)
            if (attachedUserId != null) {
                cloudRepo.updatePlannerConfig(
                    mapOf(
                        "quietHoursEnabled" to updated.quietHoursEnabled,
                        "quietHoursWindow" to updated.quietHoursWindow.take(80),
                        "autoEscalateEnabled" to updated.autoEscalateEnabled,
                        "whatsappAlertsEnabled" to updated.whatsappAlertsEnabled,
                        "whatsappDietaryInstant" to updated.whatsappDietaryInstant,
                        "recordingConsentEnabled" to updated.recordingConsentEnabled,
                        "customScriptPrompt" to updated.customScriptPrompt.take(2000),
                        "venueFacts" to updated.venueFacts.take(3000)
                    )
                )
            }
        }
    }

    fun runAssistantHealthCheck() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(healthCheck = it.healthCheck.copy(isRunning = true, geminiError = null))
            }
            val recognizerOk = voiceEngine.isSpeechRecognitionAvailable()
            try {
                val latencyMs = geminiAgent.pingCheck()
                _uiState.update {
                    it.copy(
                        healthCheck = it.healthCheck.copy(
                            isRunning = false,
                            speechRecognitionAvailable = recognizerOk,
                            geminiReady = true,
                            geminiError = null,
                            latencyMs = latencyMs,
                            lastCheckedLabel = "Gemini AI online (${latencyMs} ms)"
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Health check timed out", e)
                _uiState.update {
                    it.copy(
                        healthCheck = it.healthCheck.copy(
                            isRunning = false,
                            speechRecognitionAvailable = recognizerOk,
                            geminiReady = false,
                            geminiError = "Timed out reaching Gemini AI",
                            lastCheckedLabel = "Gemini ping timed out"
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Health check failed", e)
                _uiState.update {
                    it.copy(
                        healthCheck = it.healthCheck.copy(
                            isRunning = false,
                            speechRecognitionAvailable = recognizerOk,
                            geminiReady = false,
                            geminiError = e.localizedMessage ?: "Gemini check failed",
                            lastCheckedLabel = "Connection error"
                        )
                    )
                }
            }
        }
    }

    fun showStatusBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun exportSummaryReport(): String {
        val s = _uiState.value
        return buildString {
            appendLine("Evento.ai RSVP Summary — ${s.profile.eventTitle}")
            appendLine(
                "Confirmed: ${s.metrics.confirmedCount} | Declined: ${s.metrics.declinedCount} | Pending: ${s.metrics.pendingCount} | Escalated: ${s.metrics.escalatedCount}"
            )
            appendLine("Response Rate: ${s.metrics.responseRatePercent}% | Dietary Notes: ${s.metrics.dietaryNotesCount}")
            appendLine("Active Voice: ${s.selectedVoice.displayName} (${s.selectedVoice.descriptor})")
            appendLine()
            s.callLogs.forEach { log ->
                appendLine("- ${log.guestName} (${log.phoneNumber}, ${log.durationLabel}): ${log.summary}")
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        detachCloudListeners()
        voiceEngine.release()
        super.onCleared()
    }
}
