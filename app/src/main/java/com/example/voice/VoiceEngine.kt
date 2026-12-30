package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Handler
import android.os.Looper
import com.example.data.AssistantLanguage
import com.example.data.VoicePersona
import java.util.Locale
import java.util.UUID

class VoiceEngine(
    private val context: Context,
    private val onTtsReadyChanged: (Boolean) -> Unit,
    private val onPlaybackFinished: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady: Boolean = false
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                isTtsReady = status == TextToSpeech.SUCCESS
                onTtsReadyChanged(isTtsReady)
                if (isTtsReady) {
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            if (utteranceId != null) {
                                mainHandler.post { onPlaybackFinished(utteranceId) }
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId != null) {
                                mainHandler.post { onPlaybackFinished(utteranceId) }
                            }
                        }
                    })
                }
            }
        } catch (_: Throwable) {
            isTtsReady = false
            onTtsReadyChanged(false)
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Throwable) {
            false
        }
    }

    fun speak(
        text: String,
        voice: VoicePersona,
        language: AssistantLanguage,
        playbackId: String = UUID.randomUUID().toString()
    ): Boolean {
        val tts = textToSpeech
        if (!isTtsReady || tts == null) {
            // Gracefully auto-clear playing indicator if TTS engine isn't installed on emulator
            mainHandler.postDelayed({ onPlaybackFinished(playbackId) }, 1600L)
            return false
        }
        return try {
            val locale = Locale.forLanguageTag(language.localeTag)
            tts.language = locale
            tts.setPitch(voice.pitch)
            tts.setSpeechRate(voice.speechRate)
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, playbackId)
            }
            val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, playbackId)
            if (result != TextToSpeech.SUCCESS) {
                mainHandler.postDelayed({ onPlaybackFinished(playbackId) }, 1600L)
                false
            } else {
                true
            }
        } catch (_: Throwable) {
            mainHandler.postDelayed({ onPlaybackFinished(playbackId) }, 1600L)
            false
        }
    }

    fun stopSpeaking() {
        try {
            textToSpeech?.stop()
        } catch (_: Throwable) {
            // ignore
        }
    }

    fun startListening(
        language: AssistantLanguage,
        onPartialResult: (String) -> Unit,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isSpeechRecognitionAvailable()) {
            onError("Speech recognition service unavailable on this device.")
            return
        }
        // Barge-in: cut off active AI speech so the assistant never talks over the guest
        stopSpeaking()
        stopListening()
        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        val message = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Try again or pick a sample phrase."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network unavailable for speech service."
                            else -> "Could not recognize speech right now."
                        }
                        mainHandler.post { onError(message) }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) {
                            mainHandler.post { onFinalResult(text) }
                        } else {
                            mainHandler.post { onError("No speech recognized.") }
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) {
                            mainHandler.post { onPartialResult(text) }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Throwable) {
            onError("Unable to start microphone recognition.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Throwable) {
            // ignore
        } finally {
            speechRecognizer = null
        }
    }

    fun release() {
        stopListening()
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Throwable) {
            // ignore
        } finally {
            textToSpeech = null
        }
    }
}
