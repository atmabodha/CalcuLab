package com.example.calculator.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import java.util.Locale

enum class VoiceErrorType {
    PERMISSION_DENIED,
    UNAVAILABLE,
    NO_MATCH,
    TIMEOUT,
    MODEL_DOWNLOADING,
    GENERAL_ERROR
}

sealed interface VoiceRecognitionEvent {
    data object Ready : VoiceRecognitionEvent
    data class AudioLevel(val level: Float) : VoiceRecognitionEvent
    data class PartialTranscript(val text: String) : VoiceRecognitionEvent
    data class FinalTranscript(val candidates: List<String>) : VoiceRecognitionEvent
    data class Error(val errorType: VoiceErrorType) : VoiceRecognitionEvent
}

/**
 * Local on-device Speech-to-Text controller that prioritizes Android's offline
 * on-device speech recognition engine (API 31+ createOnDeviceSpeechRecognizer,
 * with EXTRA_PREFER_OFFLINE fallback on older Android versions) so voice
 * calculations work without an internet connection.
 */
class LocalVoiceRecognizer(
    private val context: Context,
    private val onEvent: (VoiceRecognitionEvent) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var isUsingDedicatedOnDeviceEngine: Boolean = false
    private var isListening: Boolean = false

    fun startListening() {
        stopListening()

        val recognizer = createLocalRecognizer()
        if (recognizer == null) {
            onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.UNAVAILABLE))
            return
        }
        speechRecognizer = recognizer

        val intent = buildOfflineIntent()
        recognizer.setRecognitionListener(createListener())

        // On Android 13+, verify the offline speech pack for the current locale is installed,
        // and trigger an on-device model download if needed.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isUsingDedicatedOnDeviceEngine) {
            checkAndStartWithModelSupport(recognizer, intent)
        } else {
            beginRecognition(recognizer, intent)
        }
    }

    fun stopListening() {
        isListening = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Safe cleanup if recognizer was already released
        } finally {
            speechRecognizer = null
        }
    }

    fun release() {
        stopListening()
    }

    private fun createLocalRecognizer(): SpeechRecognizer? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                isUsingDedicatedOnDeviceEngine = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
                isUsingDedicatedOnDeviceEngine = false
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildOfflineIntent(): Intent {
        val localeTag = Locale.getDefault().toLanguageTag()
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun checkAndStartWithModelSupport(recognizer: SpeechRecognizer, intent: Intent) {
        try {
            val targetLocale = Locale.getDefault().toLanguageTag()
            recognizer.checkRecognitionSupport(
                intent,
                context.mainExecutor,
                object : RecognitionSupportCallback {
                    override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                        val installed = recognitionSupport.installedOnDeviceLanguages
                        val supported = recognitionSupport.supportedOnDeviceLanguages
                        val hasInstalled = installed.any {
                            it.equals(targetLocale, ignoreCase = true) ||
                                it.startsWith(Locale.getDefault().language, ignoreCase = true)
                        }
                        val canDownload = supported.any {
                            it.equals(targetLocale, ignoreCase = true) ||
                                it.startsWith(Locale.getDefault().language, ignoreCase = true)
                        }

                        if (hasInstalled || installed.isNotEmpty() || !canDownload) {
                            beginRecognition(recognizer, intent)
                        } else {
                            // Local offline model pack is supported but not yet downloaded
                            triggerOfflineModelDownload(recognizer, intent)
                        }
                    }

                    override fun onError(error: Int) {
                        // Proceed with direct startListening if support probe isn't implemented
                        beginRecognition(recognizer, intent)
                    }
                }
            )
        } catch (_: Exception) {
            beginRecognition(recognizer, intent)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun triggerOfflineModelDownload(recognizer: SpeechRecognizer, intent: Intent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                recognizer.triggerModelDownload(
                    intent,
                    context.mainExecutor,
                    object : ModelDownloadListener {
                        override fun onProgress(completedPercent: Int) {
                            onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.MODEL_DOWNLOADING))
                        }

                        override fun onSuccess() {
                            beginRecognition(recognizer, intent)
                        }

                        override fun onScheduled() {
                            onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.MODEL_DOWNLOADING))
                        }

                        override fun onError(error: Int) {
                            onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.UNAVAILABLE))
                        }
                    }
                )
            } else {
                recognizer.triggerModelDownload(intent)
                onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.MODEL_DOWNLOADING))
            }
        } catch (_: Exception) {
            beginRecognition(recognizer, intent)
        }
    }

    private fun beginRecognition(recognizer: SpeechRecognizer, intent: Intent) {
        try {
            isListening = true
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListening = false
            onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.UNAVAILABLE))
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            onEvent(VoiceRecognitionEvent.Ready)
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            // Normalize typical SpeechRecognizer rmsdB range (-2f..10f) into 0f..1f
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            onEvent(VoiceRecognitionEvent.AudioLevel(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            isListening = false
            val mapped = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceErrorType.PERMISSION_DENIED
                SpeechRecognizer.ERROR_NO_MATCH -> VoiceErrorType.NO_MATCH
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceErrorType.TIMEOUT
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceErrorType.UNAVAILABLE
                else -> VoiceErrorType.GENERAL_ERROR
            }
            onEvent(VoiceRecognitionEvent.Error(mapped))
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            val matches = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (matches.isEmpty()) {
                onEvent(VoiceRecognitionEvent.Error(VoiceErrorType.NO_MATCH))
            } else {
                onEvent(VoiceRecognitionEvent.FinalTranscript(matches))
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
            if (!partial.isNullOrEmpty()) {
                onEvent(VoiceRecognitionEvent.PartialTranscript(partial))
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
