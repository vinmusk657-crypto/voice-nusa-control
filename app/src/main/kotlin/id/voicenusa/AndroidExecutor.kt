package id.voicenusa

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import kotlinx.coroutines.delay

class AndroidExecutor(private val apps: AppController, private val text: TextController, private val consented: () -> Boolean) : Executor {
    private val service get() = NusaAccessibilityService.instance
    private var snapshot = listOf<ScreenElement>()
    private var numberedKey = ""

    override val controlReady get() = service != null && consented()

    override fun matches(label: String): List<Target> {
        snapshot = service?.elements().orEmpty()
        val all = snapshot.mapIndexed { i, e -> Target(i, e.label) }
        return all.filter { it.label.equals(label, true) }.ifEmpty { all.filter { it.label.contains(label, true) } }
    }

    override fun numbered(number: Int): Target? {
        // Nomor hanya berlaku untuk layar tempat nomor itu ditampilkan.
        if (service?.targetKey() != numberedKey) return null
        return snapshot.getOrNull(number - 1)?.let { Target(number - 1, it.label) }
    }

    override fun screenKey() = service?.targetKey().orEmpty()

    override suspend fun execute(command: Command, target: Target?): Outcome {
        if (command is Command.OpenApp) return apps.open(command.name)
        val s = service ?: return Outcome.Failed("Layanan aksesibilitas tidak aktif.")
        s.hideNumbers()
        return when (command) {
            Command.Back -> global(s, AccessibilityService.GLOBAL_ACTION_BACK, "Kembali.")
            Command.Home -> global(s, AccessibilityService.GLOBAL_ACTION_HOME, "Ke beranda.")
            Command.Recents -> global(s, AccessibilityService.GLOBAL_ACTION_RECENTS, "Daftar aplikasi terbuka.")
            is Command.Scroll -> verify(s, "Layar digeser.") {
                s.scroll(when (command.direction) {
                    Direction.DOWN -> AccessibilityAction.ACTION_SCROLL_DOWN
                    Direction.UP -> AccessibilityAction.ACTION_SCROLL_UP
                    Direction.LEFT -> AccessibilityAction.ACTION_SCROLL_LEFT
                    Direction.RIGHT -> AccessibilityAction.ACTION_SCROLL_RIGHT
                })
            }
            is Command.Click, is Command.ClickNumber -> {
                val element = target?.let { snapshot.getOrNull(it.id) }
                if (target == null || element == null || !element.node.refresh() || s.labelOf(element.node) != target.label)
                    Outcome.Failed("Tombolnya sudah berubah. Ulangi perintah.")
                else verify(s, "Sudah ditekan.") { element.node.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
            }
            Command.ShowNumbers -> {
                snapshot = s.elements()
                if (snapshot.isEmpty()) Outcome.Failed("Tidak ada tombol yang terbaca.")
                else {
                    numberedKey = s.targetKey(); s.showNumbers(snapshot)
                    Outcome.Success("Ada ${snapshot.size} pilihan. Sebutkan nomornya.")
                }
            }
            Command.ReadScreen -> s.visibleTexts().let {
                if (it.isEmpty()) Outcome.Failed("Tidak ada teks yang terbaca.") else Outcome.Success(it.take(12).joinToString(". "))
            }
            is Command.TypeText -> text.type(command.text)
            Command.ClearText -> text.clear()
            is Command.OpenApp, Command.Stop -> Outcome.Failed("Perintah tidak dapat dijalankan.")
        }
    }

    private suspend fun global(s: NusaAccessibilityService, action: Int, done: String) = verify(s, done) { s.performGlobalAction(action) }

    private suspend fun verify(s: NusaAccessibilityService, done: String, act: () -> Boolean): Outcome {
        val before = s.contentKey()
        if (!act()) return Outcome.Failed("Sistem menolak tindakan.")
        delay(700)
        return if (s.contentKey() != before) Outcome.Success(done) else Outcome.Unverified("Layar tidak terlihat berubah.")
    }
}
