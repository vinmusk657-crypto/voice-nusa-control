package id.voicenusa

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceState(val listening: Boolean = false, val level: Float = 0f, val partial: String = "")

/** Sesi push-to-talk. Wake word nanti cukup memanggil start(). */
class VoiceSession(private val engine: SpeechEngine) {
    private val _state = MutableStateFlow(VoiceState())
    val state = _state.asStateFlow()

    fun start(allowOnline: Boolean, onText: (String) -> Unit, onError: (String) -> Unit) {
        _state.value = VoiceState(listening = true)
        engine.start(allowOnline, object : SpeechListener {
            override fun onLevel(level: Float) { _state.value = _state.value.copy(level = level) }
            override fun onPartial(text: String) { _state.value = _state.value.copy(partial = text) }
            override fun onResult(text: String) { _state.value = VoiceState(); onText(text) }
            override fun onError(message: String) { _state.value = VoiceState(); onError(message) }
        })
    }

    fun cancel() { engine.cancel(); _state.value = VoiceState() }
}
