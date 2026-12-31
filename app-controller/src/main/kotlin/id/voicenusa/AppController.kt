package id.voicenusa

import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.delay

class AppController(private val context: Context) {
    private fun launchers(): List<Pair<String, String>> {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0).map { it.loadLabel(pm).toString() to it.activityInfo.packageName }.distinctBy { it.second }
    }

    suspend fun open(name: String): Outcome {
        val intent: Intent
        val label: String
        var expected: String? = null
        if (name == "settings") {
            intent = Intent(Settings.ACTION_SETTINGS); label = "Setelan"
            expected = intent.resolveActivity(context.packageManager)?.packageName
        } else {
            val all = launchers()
            val found = all.filter { it.first.equals(name, true) }.ifEmpty { all.filter { it.first.contains(name, true) } }
            if (found.isEmpty()) return Outcome.Failed("Aplikasi $name tidak ditemukan.")
            if (found.size > 1) return Outcome.Failed("Ada beberapa aplikasi: ${found.joinToString { it.first }}. Sebutkan nama lengkapnya.")
            label = found[0].first; expected = found[0].second
            intent = context.packageManager.getLaunchIntentForPackage(found[0].second) ?: return Outcome.Failed("$label tidak bisa dibuka.")
        }
        val service = NusaAccessibilityService.instance
        try {
            (service ?: context).startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            return Outcome.Failed("$label tidak bisa dibuka.")
        }
        if (service == null) return Outcome.Unverified("Perintah membuka $label sudah dikirim.")
        repeat(10) {
            delay(300)
            if (service.activePackage == expected) return Outcome.Success("$label terbuka.")
        }
        return Outcome.Unverified("Saya tidak bisa memastikan $label terbuka.")
    }
}
