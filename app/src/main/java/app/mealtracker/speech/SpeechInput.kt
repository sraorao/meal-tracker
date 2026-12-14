package app.mealtracker.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Wraps Android's SpeechRecognizer for one-shot dictation.
 *
 * Privacy: the on-device recogniser is used when the phone has one (Android 12+ with
 * offline speech data), so audio never leaves the phone. Otherwise the phone's standard
 * recogniser is asked to prefer offline recognition; on some phones that service may still
 * use the network. Meal Tracker itself has no internet permission either way.
 *
 * Must be used from the main thread.
 */
class SpeechInput(private val context: Context) {
    enum class Status { IDLE, LISTENING }

    var status by mutableStateOf(Status.IDLE)
        private set
    /** Words recognised so far while listening. */
    var partial by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Whether the last session used the on-device recogniser. */
    var onDevice by mutableStateOf(false)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var onResult: ((String) -> Unit)? = null
    private var triedFallback = false

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context) || onDeviceAvailable()

    private fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun start(onResult: (String) -> Unit) {
        this.onResult = onResult
        triedFallback = false
        error = null
        begin(preferOnDevice = true)
    }

    fun stop() {
        recognizer?.stopListening()
    }

    fun destroy() {
        recognizer?.destroy()
        recognizer = null
        status = Status.IDLE
    }

    private fun begin(preferOnDevice: Boolean) {
        recognizer?.destroy()
        val useOnDevice = preferOnDevice && onDeviceAvailable()
        onDevice = useOnDevice
        recognizer = (if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)).apply {
            setRecognitionListener(listener)
            startListening(intent())
        }
        partial = ""
        status = Status.LISTENING
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            status = Status.IDLE
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            partial = ""
            if (text.isNotBlank()) onResult?.invoke(text) else error = "Didn't catch that. Try again."
        }

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                ?.let { partial = it }
        }

        override fun onError(code: Int) {
            // On-device recogniser present but no language pack: fall back once to the standard one.
            if (onDevice && !triedFallback && code in FALLBACK_ERRORS) {
                triedFallback = true
                begin(preferOnDevice = false)
                return
            }
            status = Status.IDLE
            error = message(code)
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    companion object {
        private val FALLBACK_ERRORS = setOf(
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_CLIENT,
        )

        fun message(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap the microphone and speak."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed for speech."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Speech needs offline speech data on this phone. Type instead, or download it in the phone's voice-typing settings."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognition is busy. Try again."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "Speech isn't available for your language offline. Type instead."
            else -> "Speech recognition failed (code $code). Type instead."
        }
    }
}
