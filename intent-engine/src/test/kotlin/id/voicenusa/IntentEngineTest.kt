package id.voicenusa

import id.voicenusa.Command.*
import id.voicenusa.Direction.*
import org.junit.Assert.assertEquals
import org.junit.Test

class IntentEngineTest {
    private fun check(vararg cases: Pair<String, Command>) = cases.forEach { (s, c) ->
        assertEquals(s, ParseResult.Ok(listOf(c)), IntentEngine.parse(s))
    }

    @Test fun bukaAplikasi() = check("buka whatsapp" to OpenApp("whatsapp"), "Tolong bukain WA dong" to OpenApp("whatsapp"),
        "buka aplikasi youtube" to OpenApp("youtube"), "buka pengaturan" to OpenApp("settings"), "jalankan yt ya" to OpenApp("youtube"),
        "pindah ke kamera" to OpenApp("kamera"), "coba buka setelan." to OpenApp("settings"))

    @Test fun navigasi() = check("kembali" to Back, "balik dong" to Back, "ke beranda" to Home, "layar utama" to Home,
        "ganti aplikasi" to Recents, "scroll ke bawah" to Scroll(DOWN), "geser atas" to Scroll(UP), "gulir ke kiri" to Scroll(LEFT),
        "geser layar ke kanan" to Scroll(RIGHT), "turun" to Scroll(DOWN))

    @Test fun elemenDanTeks() = check("klik tombol kirim" to Click("kirim"), "pilih menu akun" to Click("akun"),
        "nomor tiga" to ClickNumber(3), "pilih nomor 12" to ClickNumber(12), "klik nomor dua belas" to ClickNumber(12),
        "tampilkan nomor" to ShowNumbers, "baca layar" to ReadScreen, "hapus teks" to ClearText,
        "ketik Halo, apa kabar?" to TypeText("Halo, apa kabar?"), "tulis saya pergi lalu pulang" to TypeText("saya pergi lalu pulang"),
        "stop" to Stop)

    @Test fun rantai() {
        assertEquals(ParseResult.Ok(listOf(OpenApp("youtube"), Scroll(DOWN))), IntentEngine.parse("buka youtube lalu scroll ke bawah"))
        assertEquals(ParseResult.Ok(listOf(Click("cari"), TypeText("resep soto"))), IntentEngine.parse("klik cari, terus ketik resep soto"))
    }

    @Test fun ambiguMintaKlarifikasi() = listOf("buka", "klik", "geser", "ketik", "nomor banyak", "buka wa lalu geser")
        .forEach { assertEquals(it, true, IntentEngine.parse(it) is ParseResult.Clarify) }

    @Test fun tidakDipahami() = listOf("", "jangan buka whatsapp", "gak usah dikirim", "apa kabar", "buka wa lalu nyanyi")
        .forEach { assertEquals(it, ParseResult.Unknown, IntentEngine.parse(it)) }
}
