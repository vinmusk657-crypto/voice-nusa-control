package id.voicenusa

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CommandRunnerTest {
    private class Fake : Executor {
        override var controlReady = true
        var screen = "a"
        var buttons = listOf("Cari", "Kirim", "Akun", "Akun saya", "")
        var result: (Command) -> Outcome = { Outcome.Success("ok.") }
        val ran = mutableListOf<Command>()
        override fun matches(label: String) = buttons.mapIndexed { i, b -> Target(i + 1, b) }.filter { it.label.contains(label, true) }
        override fun numbered(number: Int) = buttons.getOrNull(number - 1)?.let { Target(number, it) }
        override fun screenKey() = screen
        override suspend fun execute(command: Command, target: Target?): Outcome { ran += command; return result(command) }
    }
    private val fake = Fake()
    private var clock = 0L
    private val runner = CommandRunner(fake) { clock }
    private fun say(s: String) = runBlocking { runner.handle(s) }

    @Test fun sensitifButuhKonfirmasi() {
        assertTrue(say("klik kirim").needsConfirmation); assertTrue(fake.ran.isEmpty())
        say("ya"); assertEquals(1, fake.ran.size)
    }
    @Test fun nomorTombolTanpaNamaJugaSensitif() { assertTrue(say("nomor lima").needsConfirmation); assertTrue(fake.ran.isEmpty()) }
    @Test fun batal() { say("klik kirim"); say("batal"); say("ya"); assertTrue(fake.ran.isEmpty()) }
    @Test fun layarBerubah() { say("klik kirim"); fake.screen = "b"; say("ya"); assertTrue(fake.ran.isEmpty()) }
    @Test fun kedaluwarsa() { say("klik kirim"); clock = 30_000; say("ya"); assertTrue(fake.ran.isEmpty()) }
    @Test fun perintahLainMembatalkanKonfirmasi() { say("klik kirim"); say("kembali"); say("ya"); assertEquals(listOf<Command>(Command.Back), fake.ran) }
    @Test fun rantaiBerhentiSaatGagal() {
        fake.result = { Outcome.Failed("x") }; assertTrue(say("kembali lalu home").message.startsWith("Gagal")); assertEquals(1, fake.ran.size)
    }
    @Test fun tidakPastiBukanBerhasil() { fake.result = { Outcome.Unverified("x") }; assertTrue(say("kembali lalu home").message.contains("Belum bisa")); assertEquals(1, fake.ran.size) }
    @Test fun konfirmasiDiTengahRantaiMelanjutkanSisa() { say("klik cari lalu klik kirim lalu kembali"); say("ya"); assertEquals(3, fake.ran.size) }
    @Test fun banyakPilihan() { assertTrue(say("klik akun").message.contains("2 pilihan")); assertTrue(fake.ran.isEmpty()) }
    @Test fun stopDarurat() { say("stop"); say("kembali"); assertTrue(fake.ran.isEmpty()); runner.resume(); say("kembali"); assertEquals(1, fake.ran.size) }
    @Test fun tanpaLayanan() { fake.controlReady = false; say("kembali"); assertTrue(fake.ran.isEmpty()); say("buka wa"); assertEquals(1, fake.ran.size) }
    @Test fun riwayatTanpaIsiKetikan() { assertEquals("ketik [disembunyikan]", redactForHistory("ketik rahasia saya")) }
}
