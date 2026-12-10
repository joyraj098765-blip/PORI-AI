package com.poriai.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Intent
import android.provider.Settings
import android.os.Build

/**
 * User-enabled screen assistance. Android keeps this service disabled until the
 * user explicitly enables PORI in Accessibility settings.
 */
class PoriAgentAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun readCurrentScreenSummary(maxItems: Int = 35): String {
        val root = rootInActiveWindow
            ?: return "বর্তমান স্ক্রিন পড়া যাচ্ছে না। PORI Accessibility Service চালু আছে কি না দেখো।"
        val items = mutableListOf<String>()
        collectNodes(root, items, maxItems.coerceIn(1, 80))
        return buildString {
            append("বর্তমান অ্যাপ: ").append(root.packageName ?: "অজানা")
            append("\nস্ক্রিনের উপাদানসমূহ:\n")
            if (items.isEmpty()) append("পড়ার মতো কোনো টেক্সট বা কন্ট্রোল পাওয়া যায়নি।")
            else append(items.joinToString("\n"))
        }.take(12000)
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, out: MutableList<String>, limit: Int) {
        if (node == null || out.size >= limit) return
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        // Never forward password contents or text typed into editable fields.
        val label = when {
            node.isPassword -> null
            node.isEditable -> node.contentDescription?.toString()?.trim()
            else -> (node.text ?: node.contentDescription)?.toString()?.trim()
        }
        val role = when {
            node.isEditable -> "Input"
            node.isClickable -> "Clickable"
            else -> "Text"
        }
        if (!label.isNullOrEmpty() && !bounds.isEmpty) {
            out.add("- [$role @ (${bounds.centerX()},${bounds.centerY()})]: ${label.take(300)}")
        }
        for (index in 0 until node.childCount) {
            if (out.size >= limit) break
            collectNodes(node.getChild(index), out, limit)
        }
    }

    fun clickAt(x: Float, y: Float): Boolean {
        if (!x.isFinite() || !y.isFinite() || x < 0f || y < 0f ||
            x >= resources.displayMetrics.widthPixels || y >= resources.displayMetrics.heightPixels
        ) return false
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 90))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun scrollScreen(down: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels / 2f
        val startY = if (down) metrics.heightPixels * 0.76f else metrics.heightPixels * 0.24f
        val endY = if (down) metrics.heightPixels * 0.25f else metrics.heightPixels * 0.75f
        val path = Path().apply { moveTo(x, startY); lineTo(x, endY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 280))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        var instance: PoriAgentAccessibilityService? = null
            private set

        fun accessibilitySettingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }
}
