package id.voicenusa

import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay

class TextController {
    suspend fun type(text: String): Outcome = write(text, append = true)
    suspend fun clear(): Outcome = write("", append = false)

    private suspend fun write(text: String, append: Boolean): Outcome {
        val node = NusaAccessibilityService.instance?.focusedInput() ?: return Outcome.Failed("Ketuk kolom teks dulu.")
        if (node.isPassword) return Outcome.Failed("Saya tidak mengisi kolom kata sandi.")
        val old = if (node.isShowingHintText) "" else node.text?.toString().orEmpty()
        val value = if (append && old.isNotEmpty()) "$old $text" else text
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value) }
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return Outcome.Failed("Kolom ini menolak pengetikan.")
        delay(400)
        node.refresh()
        val now = if (node.isShowingHintText) "" else node.text?.toString().orEmpty()
        return if (now == value) Outcome.Success(if (append) "Teks diketik." else "Teks dihapus.")
        else Outcome.Unverified("Isi kolom tidak sama dengan yang diharapkan.")
    }
}
