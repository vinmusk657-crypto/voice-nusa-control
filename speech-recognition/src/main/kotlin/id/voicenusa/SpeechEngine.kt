package id.voicenusa

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

interface SpeechListener {
    fun onLevel(level: Float)
    fun onPartial(text: String)
    fun onResult(text: String)
    fun onError(message: String)
}

interface SpeechEngine {
    fun start(allowOnline: Boolean, listener: SpeechListener)
    fun cancel()
}

/** Harus dipanggil dari main thread. */
class AndroidSpeechEngine(private val context: Context) : SpeechEngine {
    private var recognizer: SpeechRecognizer? = null

    override fun start(allowOnline: Boolean, listener: SpeechListener) {
        val onDevice = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        when {
            onDevice -> begin(true, allowOnline, listener)
            !allowOnline -> listener.onError("Pengenalan lokal tidak tersedia. Aktifkan pengenalan online di Setelan.")
            SpeechRecognizer.isRecognitionAvailable(context) -> begin(false, true, listener)
            else -> listener.onError("HP ini tidak punya layanan pengenalan suara.")
        }
    }

    private fun begin(onDevice: Boolean, allowOnline: Boolean, listener: SpeechListener) {
        cancel()
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = first(results)
                if (text.isNullOrBlank()) listener.onError("Suara tidak terdengar jelas.") else listener.onResult(text)
            }
            override fun onPartialResults(partialResults: Bundle?) { first(partialResults)?.let(listener::onPartial) }
            override fun onRmsChanged(rmsdB: Float) = listener.onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            override fun onError(error: Int) {
                // 12 dan 13: bahasa tidak didukung / belum tersedia.
                if (onDevice && allowOnline && (error == 12 || error == 13)) begin(false, true, listener)
                else listener.onError(message(error))
            }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !allowOnline))
    }

    private fun first(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    private fun message(code: Int) = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Suara tidak terdengar jelas."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum diberikan."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Jaringan bermasalah."
        12, 13 -> "Paket bahasa Indonesia belum tersedia."
        else -> "Pengenalan suara gagal, kode $code."
    }

    override fun cancel() { recognizer?.cancel(); recognizer?.destroy(); recognizer = null }
}
