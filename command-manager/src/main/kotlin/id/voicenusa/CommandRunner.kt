package id.voicenusa

data class Target(val id: Int, val label: String)

sealed interface Outcome {
    data class Success(val message: String) : Outcome
    data class Failed(val message: String) : Outcome
    /** Aksi dikirim tetapi hasilnya tidak bisa dipastikan. */
    data class Unverified(val message: String) : Outcome
}

interface Executor {
    val controlReady: Boolean
    fun matches(label: String): List<Target>
    fun numbered(number: Int): Target?
    /** Penanda layar aktif, untuk memastikan layar tidak berubah saat menunggu konfirmasi. */
    fun screenKey(): String
    suspend fun execute(command: Command, target: Target?): Outcome
}

data class Reply(val message: String, val needsConfirmation: Boolean = false)

object Policy {
    private val sensitive = Regex("\\b(kirim\\w*|send|bayar\\w*|pay|transfer|beli|buy|checkout|pesan sekarang|hapus\\w*|delete|remove|" +
        "konfirmasi|confirm|setuju|izinkan|allow|install|pasang|uninstall|copot|reset|keluar|logout|panggil|telepon|call|posting|publikasikan|ok|oke|ya|yes|lanjutkan|continue)\\b")

    /** Label kosong = tombol tidak dikenal, diperlakukan sensitif. */
    fun isSensitive(label: String) = label.isBlank() || sensitive.containsMatchIn(label.lowercase())
    fun needsControl(c: Command) = c !is Command.OpenApp && c !is Command.Stop
}

/** Satu-satunya pintu menuju Executor. */
class CommandRunner(private val executor: Executor, private val now: () -> Long = System::currentTimeMillis) {
    @Volatile var stopped = false
        private set
    private class Pending(val commands: List<Command>, val target: Target, val screen: String, val at: Long)
    private var pending: Pending? = null

    fun stop() { stopped = true; pending = null }
    fun resume() { stopped = false }

    suspend fun handle(spoken: String): Reply {
        val parsed = IntentEngine.parse(spoken)
        if (parsed is ParseResult.Ok && parsed.commands.any { it is Command.Stop }) {
            stop(); return Reply("Dihentikan. Aktifkan kembali dari aplikasi.")
        }
        if (stopped) return Reply("Stop darurat aktif. Aktifkan kembali dari aplikasi.")
        pending?.let { p ->
            pending = null
            val answer = IntentEngine.normalize(spoken)
            if (answer in setOf("ya", "iya", "lanjut", "lanjutkan", "ya lanjutkan")) return confirmed(p)
            if (answer in setOf("tidak", "batal", "batalkan", "jangan", "enggak", "gak")) return Reply("Dibatalkan.")
        }
        return when (parsed) {
            is ParseResult.Ok -> run(parsed.commands)
            is ParseResult.Clarify -> Reply(parsed.question)
            ParseResult.Unknown -> Reply("Perintah belum saya pahami.")
        }
    }

    private suspend fun confirmed(p: Pending): Reply {
        if (now() - p.at > 20_000) return Reply("Konfirmasi kedaluwarsa. Ulangi perintahnya.")
        if (executor.screenKey() != p.screen) return Reply("Layar sudah berubah. Demi keamanan, ulangi perintahnya.")
        return run(p.commands, approved = p.target)
    }

    private suspend fun run(commands: List<Command>, approved: Target? = null): Reply {
        val done = mutableListOf<String>()
        fun reply(last: String, confirm: Boolean = false) = Reply((done + last).joinToString(" "), confirm)
        for ((i, c) in commands.withIndex()) {
            if (stopped) return reply("Dihentikan.")
            if (Policy.needsControl(c) && !executor.controlReady) return reply("Layanan aksesibilitas belum aktif.")
            val preApproved = if (i == 0) approved else null
            var target: Target? = preApproved
            if (target == null && c is Command.Click) {
                val found = executor.matches(c.label)
                if (found.isEmpty()) return reply("Tombol ${c.label} tidak ditemukan.")
                if (found.size > 1) return reply("Ada ${found.size} pilihan ${c.label}. Ucapkan tampilkan nomor, lalu pilih nomornya.")
                target = found.single()
            }
            if (target == null && c is Command.ClickNumber)
                target = executor.numbered(c.number) ?: return reply("Nomor ${c.number} tidak ada. Ucapkan tampilkan nomor.")
            if (preApproved == null && target != null && Policy.isSensitive(target.label)) {
                pending = Pending(commands.drop(i), target, executor.screenKey(), now())
                return reply("Tindakan sensitif: ${target.label.ifBlank { "tombol tanpa nama" }}. Lanjutkan? Jawab ya atau batal.", true)
            }
            when (val r = executor.execute(c, target)) {
                is Outcome.Success -> done += r.message
                is Outcome.Failed -> return reply("Gagal. ${r.message}")
                is Outcome.Unverified -> return reply("Belum bisa dipastikan. ${r.message}")
            }
        }
        return Reply(done.joinToString(" "))
    }
}

/** Isi ketikan tidak disimpan di riwayat. */
fun redactForHistory(spoken: String): String {
    val p = IntentEngine.parse(spoken)
    return if (p is ParseResult.Ok && p.commands.any { it is Command.TypeText }) "ketik [disembunyikan]" else spoken
}

/** Isi layar yang dibacakan tidak disimpan, termasuk bila bagian dari perintah berantai. */
fun historyReply(spoken: String, reply: String): String {
    val p = IntentEngine.parse(spoken)
    return if (p is ParseResult.Ok && Command.ReadScreen in p.commands) "[isi layar tidak disimpan]" else reply
}
