package id.voicenusa

enum class Direction { UP, DOWN, LEFT, RIGHT }

sealed interface Command {
    data class OpenApp(val name: String) : Command
    data object Back : Command
    data object Home : Command
    data object Recents : Command
    data class Scroll(val direction: Direction) : Command
    data class Click(val label: String) : Command
    data class ClickNumber(val number: Int) : Command
    data object ShowNumbers : Command
    data object ReadScreen : Command
    data class TypeText(val text: String) : Command
    data object ClearText : Command
    data object Stop : Command
}

sealed interface ParseResult {
    data class Ok(val commands: List<Command>) : ParseResult
    data class Clarify(val question: String) : ParseResult
    data object Unknown : ParseResult
}

/** Rule-based, lokal. Menghasilkan perintah terstruktur; tidak pernah mengeksekusi. */
object IntentEngine {
    private val typing = Regex("^(?:(?:tolong|coba|mohon)\\s+)?(?:ketikkan|ketik|tuliskan|tulis)\\b\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val chain = Regex("\\s*(?:,\\s*)?\\b(?:lalu|kemudian|terus|setelah itu|habis itu)\\b\\s*", RegexOption.IGNORE_CASE)
    private val polite = Regex("^(?:(?:tolong|coba|mohon|bisakah kamu|bisa)\\s+)+")
    private val tail = Regex("(?:\\s+(?:dong|ya|deh|sih|donk))+$")
    private val negation = Regex("^(?:jangan|tidak usah|nggak usah|gak usah)\\b")
    private val words = listOf("satu", "dua", "tiga", "empat", "lima", "enam", "tujuh", "delapan", "sembilan", "sepuluh",
        "sebelas", "dua belas", "tiga belas", "empat belas", "lima belas", "enam belas", "tujuh belas", "delapan belas",
        "sembilan belas", "dua puluh")
    private val appAlias = mapOf("wa" to "whatsapp", "w a" to "whatsapp", "yt" to "youtube", "you tube" to "youtube",
        "what's app" to "whatsapp", "pengaturan" to "settings", "setelan" to "settings", "setting" to "settings")

    fun parse(input: String): ParseResult {
        var rest = input.trim()
        if (rest.isEmpty()) return ParseResult.Unknown
        val result = mutableListOf<Command>()
        while (rest.isNotEmpty()) {
            val typed = typing.find(rest)
            if (typed != null) {
                // Teks yang diketik diambil utuh, termasuk kata "lalu" di dalamnya.
                val text = typed.groupValues[1].trim()
                if (text.isEmpty()) return ParseResult.Clarify("Teks apa yang ingin diketik?")
                result += Command.TypeText(text)
                break
            }
            val cut = chain.find(rest)
            val segment = if (cut == null) rest else rest.substring(0, cut.range.first)
            rest = if (cut == null) "" else rest.substring(cut.range.last + 1).trim()
            when (val one = parseOne(segment)) {
                is ParseResult.Ok -> result += one.commands
                else -> return one
            }
        }
        return if (result.isEmpty()) ParseResult.Unknown else ParseResult.Ok(result)
    }

    fun normalize(s: String): String = s.lowercase().replace(Regex("[.!?,]"), " ").replace(Regex("\\s+"), " ").trim()
        .replace(polite, "").replace(tail, "")

    fun number(s: String): Int? = s.toIntOrNull() ?: (words.indexOf(s) + 1).takeIf { it > 0 }

    private fun ok(c: Command) = ParseResult.Ok(listOf(c))

    private fun parseOne(raw: String): ParseResult {
        val t = normalize(raw)
        if (negation.containsMatchIn(t)) return ParseResult.Unknown
        if (t in setOf("stop", "berhenti", "stop darurat", "batalkan semua")) return ok(Command.Stop)
        if (t in setOf("kembali", "balik", "mundur", "tombol kembali")) return ok(Command.Back)
        if (t in setOf("home", "beranda", "ke beranda", "ke home", "layar utama", "ke layar utama", "kembali ke beranda")) return ok(Command.Home)
        if (t in setOf("aplikasi terakhir", "buka aplikasi terakhir", "daftar aplikasi terbuka", "ganti aplikasi")) return ok(Command.Recents)
        if (t in setOf("tampilkan nomor", "tunjukkan nomor", "beri nomor")) return ok(Command.ShowNumbers)
        if (t in setOf("baca layar", "bacakan layar", "apa isi layar")) return ok(Command.ReadScreen)
        if (t in setOf("hapus teks", "hapus tulisan", "kosongkan teks", "hapus semua teks")) return ok(Command.ClearText)
        Regex("^(?:scroll|skrol|geser|gulir|usap)(?: (.*))?$").find(t)?.let {
            val d = direction(it.groupValues[1]) ?: return ParseResult.Clarify("Geser ke atas, bawah, kiri, atau kanan?")
            return ok(Command.Scroll(d))
        }
        if (t == "turun") return ok(Command.Scroll(Direction.DOWN))
        if (t == "naik") return ok(Command.Scroll(Direction.UP))
        Regex("^(?:(?:klik|pilih|tekan|ketuk) )?nomor (.+)$").find(t)?.let {
            val n = number(it.groupValues[1]) ?: return ParseResult.Clarify("Nomor berapa?")
            return ok(Command.ClickNumber(n))
        }
        Regex("^(?:klik|pilih|tekan|ketuk)(?: (?:tombol|menu))?(?: (.*))?$").find(t)?.let {
            val label = it.groupValues[1]
            return if (label.isEmpty()) ParseResult.Clarify("Tombol mana yang dipilih?") else ok(Command.Click(label))
        }
        Regex("^(?:buka|bukain|bukakan|jalankan|pindah ke)(?: (?:aplikasi|app))?(?: (.*))?$").find(t)?.let {
            val name = it.groupValues[1].removeSuffix(" saya")
            return if (name.isEmpty() || name == "aplikasi") ParseResult.Clarify("Aplikasi apa yang ingin dibuka?")
            else ok(Command.OpenApp(appAlias[name] ?: name))
        }
        return ParseResult.Unknown
    }

    private fun direction(s: String): Direction? = when (s.removePrefix("layar ").removePrefix("ke ").trim()) {
        "bawah" -> Direction.DOWN
        "atas" -> Direction.UP
        "kiri" -> Direction.LEFT
        "kanan" -> Direction.RIGHT
        else -> null
    }
}
