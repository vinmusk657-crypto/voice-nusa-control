package id.voicenusa

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NusaApplication : Application() {
    lateinit var controller: NusaController
        private set
    override fun onCreate() { super.onCreate(); controller = NusaController(this) }
}

class NusaController(private val app: Application) : UiActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val consentStore = ConsentStore(app)
    private val dao = NusaDatabase.open(app).history()
    private val speaker = Speaker(app)
    private val voice = VoiceSession(AndroidSpeechEngine(app))
    private var consent = Consent()
    private val runner = CommandRunner(AndroidExecutor(AppController(app), TextController()) { consent.accessibility })
    private val mutex = Mutex()
    private var work: Job = SupervisorJob()
    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()
    var askMicPermission: () -> Unit = {}

    init {
        NusaAccessibilityService.onMic = ::mic
        NusaAccessibilityService.onStop = ::stop
        scope.launch { consentStore.flow.collect { c -> consent = c; refresh() } }
        scope.launch { voice.state.collect { v -> _state.update { it.copy(listening = v.listening, level = v.level, partial = v.partial) } } }
        scope.launch {
            val format = SimpleDateFormat("dd/MM HH:mm", Locale("id"))
            dao.recent().collect { list -> _state.update { s -> s.copy(history = list.map { "${format.format(Date(it.time))}  ${it.heard}\n${it.reply}" }) } }
        }
    }

    private fun micGranted() = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun refresh() {
        _state.update { it.copy(micGranted = micGranted(), serviceOn = NusaAccessibilityService.instance != null,
            accessConsent = consent.accessibility, onlineSpeech = consent.onlineSpeech, stopped = runner.stopped) }
    }

    private fun show(message: String, confirming: Boolean = false) {
        _state.update { it.copy(reply = message, confirming = confirming, stopped = runner.stopped) }
        speaker.say(message)
    }

    override fun mic() {
        if (runner.stopped) return show("Stop darurat aktif. Aktifkan kembali dari aplikasi.")
        if (!micGranted()) return show("Buka aplikasi lalu izinkan mikrofon.")
        speaker.stop()
        voice.start(consent.onlineSpeech, onText = ::submit, onError = { show(it) })
    }

    override fun submit(text: String) {
        val parsed = IntentEngine.parse(text)
        if (parsed is ParseResult.Ok && Command.Stop in parsed.commands) return stop()
        if (!work.isActive) work = SupervisorJob()
        scope.launch(work) {
            mutex.withLock {
                val reply = runner.handle(text)
                show(reply.message, reply.needsConfirmation)
                dao.add(HistoryEntry(time = System.currentTimeMillis(), heard = redactForHistory(text),
                    reply = historyReply(text, reply.message)))
            }
        }
    }

    override fun stop() {
        runner.stop(); work.cancel(); voice.cancel(); speaker.stop()
        NusaAccessibilityService.instance?.hideNumbers()
        show("Dihentikan. Aktifkan kembali dari aplikasi.")
    }

    override fun resume() { runner.resume(); show("Siap menerima perintah.") }
    override fun requestMic() = askMicPermission()
    override fun agreeAccessibility() {
        scope.launch {
            consentStore.setAccessibility(true)
            app.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    override fun setOnlineSpeech(value: Boolean) { scope.launch { consentStore.setOnlineSpeech(value) } }
    override fun clearHistory() { scope.launch { dao.clear() } }
}
