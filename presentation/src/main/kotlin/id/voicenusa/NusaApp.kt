package id.voicenusa

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin

data class UiState(
    val listening: Boolean = false, val level: Float = 0f, val partial: String = "",
    val reply: String = "Tekan mikrofon lalu bicara.", val confirming: Boolean = false, val stopped: Boolean = false,
    val micGranted: Boolean = false, val serviceOn: Boolean = false, val accessConsent: Boolean = false, val onlineSpeech: Boolean = false,
    val history: List<String> = emptyList()
)

interface UiActions {
    fun mic()
    fun submit(text: String)
    fun stop()
    fun resume()
    fun requestMic()
    fun agreeAccessibility()
    fun setOnlineSpeech(value: Boolean)
    fun clearHistory()
}

private val Cyan = Color(0xFF4DE8F4)
private val Ice = Color(0xFFB8E6FF)

@Composable
fun NusaApp(state: UiState, actions: UiActions) {
    val tabs = listOf("Beranda", "Perintah", "Riwayat", "Daftar", "Setelan", "Izin & Keamanan")
    var tab by remember { mutableIntStateOf(0) }
    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Ice, background = Color(0xFF06111C), surface = Color(0xFF0C1C2B))) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF0B2233), Color(0xFF05090F)))).systemBarsPadding()) {
                Text("VOICE NUSA CONTROL", Modifier.padding(16.dp), color = Ice, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                ScrollableTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                    tabs.forEachIndexed { i, name -> Tab(tab == i, { tab = i }, text = { Text(name) }) }
                }
                if (state.stopped) Panel {
                    Text("Stop darurat aktif.", color = MaterialTheme.colorScheme.error)
                    Button(actions::resume) { Text("Aktifkan kembali") }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        0 -> Home(state, actions)
                        1 -> CommandCenter(state, actions)
                        2 -> History(state, actions)
                        3 -> Supported()
                        4 -> SettingsPage(state, actions)
                        else -> Permissions(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.07f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Home(s: UiState, a: UiActions) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(Modifier.fillMaxWidth().height(90.dp).padding(horizontal = 24.dp)) {
            val bars = 32
            for (i in 0 until bars) {
                val x = size.width * (i + 0.5f) / bars
                val h = 4f + size.height * s.level * abs(sin(i * 0.7f))
                drawLine(Cyan, Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), strokeWidth = 6f)
            }
        }
        Button(a::mic, Modifier.size(150.dp), shape = CircleShape, enabled = !s.stopped) {
            Text(if (s.listening) "Dengar…" else "🎤", fontSize = if (s.listening) 18.sp else 44.sp)
        }
        Text(s.partial, Modifier.padding(8.dp), color = Ice)
        Panel {
            Text(s.reply)
            if (s.confirming) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ a.submit("ya") }) { Text("Ya") }
                OutlinedButton({ a.submit("batal") }) { Text("Batal") }
            }
        }
        OutlinedButton(a::stop) { Text("STOP DARURAT") }
        if (!s.micGranted || !s.serviceOn || !s.accessConsent) Text("Lengkapi tab Izin & Keamanan.", color = Ice)
    }
}

@Composable
private fun CommandCenter(s: UiState, a: UiActions) {
    var text by remember { mutableStateOf("") }
    Column {
        Panel {
            Text("Uji perintah dengan teks. Klik dan geser berlaku pada layar yang sedang aktif.")
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Perintah") })
            Button({ a.submit(text) }, enabled = text.isNotBlank()) { Text("Jalankan") }
        }
        Panel { Text(s.reply) }
    }
}

@Composable
private fun History(s: UiState, a: UiActions) {
    Column {
        TextButton(a::clearHistory) { Text("Hapus riwayat") }
        LazyColumn { items(s.history) { line -> Panel { Text(line) } } }
    }
}

@Composable
private fun Supported() {
    val list = listOf("buka WhatsApp / YouTube / pengaturan", "kembali · beranda · ganti aplikasi", "scroll ke bawah / atas / kiri / kanan",
        "tampilkan nomor, lalu: nomor tiga", "klik cari", "ketik halo apa kabar · hapus teks", "baca layar",
        "buka YouTube lalu scroll ke bawah", "stop (atau tekan lama mikrofon melayang)")
    LazyColumn { items(list) { line -> Panel { Text(line) } } }
}

@Composable
private fun SettingsPage(s: UiState, a: UiActions) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Izinkan pengenalan suara online", Modifier.weight(1f))
            Switch(s.onlineSpeech, a::setOnlineSpeech)
        }
        Text("Jika aktif, suara Anda dapat dikirim ke server penyedia pengenalan suara HP.")
    }
}

@Composable
private fun Permissions(s: UiState, a: UiActions) {
    LazyColumn {
        item {
            Panel {
                Text("Mikrofon: " + if (s.micGranted) "diizinkan" else "belum")
                Text("Dipakai hanya setelah Anda menekan tombol mikrofon.")
                if (!s.micGranted) Button(a::requestMic) { Text("Izinkan mikrofon") }
            }
        }
        item {
            Panel {
                Text("Layanan Aksesibilitas: " + if (s.serviceOn && s.accessConsent) "aktif" else "belum aktif")
                Text("Voice Nusa memakai AccessibilityService untuk membaca teks dan tombol di layar, lalu menekan, menggeser, " +
                    "atau mengetik hanya atas perintah Anda. Isi layar tidak disimpan dan tidak dikirim ke mana pun. " +
                    "Tindakan sensitif selalu meminta konfirmasi.")
                Button(a::agreeAccessibility) { Text("Saya setuju, buka setelan") }
                Text("Jika diblokir: Setelan > Aplikasi > Voice Nusa > menu ⋮ > Izinkan setelan terbatas.")
            }
        }
    }
}
