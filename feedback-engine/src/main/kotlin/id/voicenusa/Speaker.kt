package id.voicenusa

import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

/** Toast selalu tampil; suara hanya jika suara Indonesia tersedia. */
class Speaker(private val context: Context) {
    private var ready = false
    private lateinit var tts: TextToSpeech
    init {
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS && tts.setLanguage(Locale("id", "ID")) >= TextToSpeech.LANG_AVAILABLE
        }
    }
    fun say(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        if (ready) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "nusa")
    }
    fun stop() { tts.stop() }
}
