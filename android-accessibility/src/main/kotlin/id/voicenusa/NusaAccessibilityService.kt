package id.voicenusa

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView

data class ScreenElement(val label: String, val node: AccessibilityNodeInfo, val bounds: Rect)

class NusaAccessibilityService : AccessibilityService() {
    companion object {
        var instance: NusaAccessibilityService? = null
            private set
        var onMic: () -> Unit = {}
        var onStop: () -> Unit = {}
    }

    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var mic: View? = null
    private var numbers: View? = null

    override fun onServiceConnected() {
        instance = this
        val button = TextView(this).apply {
            text = "🎤"; textSize = 26f; gravity = Gravity.CENTER; setBackgroundColor(Color.argb(210, 8, 40, 56))
            contentDescription = "Mikrofon Voice Nusa. Tekan lama untuk stop darurat."
            setOnClickListener { onMic() }
            setOnLongClickListener { onStop(); true }
        }
        val size = (56 * resources.displayMetrics.density).toInt()
        wm.addView(button, params(size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL })
        mic = button
    }

    private fun params(w: Int, h: Int, flags: Int) =
        WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT)

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { if (event?.packageName?.toString() != packageName) hideNumbers() }
    override fun onInterrupt() {}

    override fun onDestroy() {
        hideNumbers(); mic?.let { wm.removeView(it) }; mic = null; instance = null
        super.onDestroy()
    }

    private fun walk(node: AccessibilityNodeInfo?, visit: (AccessibilityNodeInfo) -> Unit, depth: Int = 0) {
        if (node == null || depth > 60) return
        visit(node)
        for (i in 0 until node.childCount) walk(node.getChild(i), visit, depth + 1)
    }

    private fun own(n: AccessibilityNodeInfo): String =
        if (n.isPassword) "" else (n.contentDescription ?: n.text)?.toString()?.trim().orEmpty()

    fun labelOf(node: AccessibilityNodeInfo): String {
        own(node).takeIf { it.isNotEmpty() }?.let { return it }
        val parts = mutableListOf<String>()
        walk(node, { child -> own(child).takeIf { it.isNotEmpty() }?.let(parts::add) })
        return parts.distinct().joinToString(" ").take(80)
    }

    fun elements(): List<ScreenElement> {
        val out = mutableListOf<ScreenElement>()
        walk(rootInActiveWindow, { n ->
            if (n.isVisibleToUser && n.isEnabled && (n.isClickable || n.isEditable)) {
                val r = Rect(); n.getBoundsInScreen(r)
                out += ScreenElement(labelOf(n), n, r)
            }
        })
        return out
    }

    fun visibleTexts(): List<String> {
        val out = mutableListOf<String>()
        walk(rootInActiveWindow, { n -> if (n.isVisibleToUser) own(n).takeIf { it.isNotEmpty() }?.let(out::add) })
        return out.distinct()
    }

    val activePackage: String get() = rootInActiveWindow?.packageName?.toString().orEmpty()

    /** Stabil: untuk memastikan tombol yang dikonfirmasi masih di layar yang sama. */
    fun targetKey() = activePackage + elements().joinToString("|") { "${it.label}@${it.bounds.flattenToString()}" }.hashCode()

    /** Peka: untuk melihat apakah aksi mengubah sesuatu. */
    fun contentKey() = targetKey() + visibleTexts().hashCode()

    fun scroll(action: AccessibilityNodeInfo.AccessibilityAction): Boolean {
        var done = false
        walk(rootInActiveWindow, { n ->
            if (!done && n.isVisibleToUser && action in n.actionList) done = n.performAction(action.id)
        })
        return done
    }

    fun focusedInput(): AccessibilityNodeInfo? = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }

    fun showNumbers(items: List<ScreenElement>) {
        hideNumbers()
        val layer = FrameLayout(this)
        items.forEachIndexed { i, e ->
            val badge = TextView(this).apply { text = "${i + 1}"; setTextColor(Color.BLACK); setBackgroundColor(Color.CYAN); setPadding(8, 2, 8, 2) }
            layer.addView(badge, FrameLayout.LayoutParams(-2, -2).apply { leftMargin = e.bounds.left.coerceAtLeast(0); topMargin = e.bounds.top.coerceAtLeast(0) })
        }
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        wm.addView(layer, params(-1, -1, flags))
        numbers = layer
    }

    fun hideNumbers() { numbers?.let { wm.removeView(it) }; numbers = null }
}
