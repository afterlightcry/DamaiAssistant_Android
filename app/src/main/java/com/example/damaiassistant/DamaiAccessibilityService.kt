package com.example.damaiassistant

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DamaiAccessibilityService : AccessibilityService() {

    companion object {
        const val PREFS = "damai_assistant_prefs"
        const val KEY_PACKAGE = "target_package"
        const val KEY_EVENT_KEYWORD = "event_keyword"
        const val KEY_TIME = "target_time_text"
        const val KEY_TIME_MILLIS = "target_time_millis"
        const val KEY_REGEX = "button_regex"
        const val KEY_ARMED = "armed"
        const val KEY_CLICKED = "clicked"
        const val KEY_STATUS = "status"
    }

    private var lastScanElapsed = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ARMED, false) || prefs.getBoolean(KEY_CLICKED, false)) return

        val targetPackage = prefs.getString(KEY_PACKAGE, "") ?: return
        val currentPackage = event.packageName?.toString() ?: return
        if (currentPackage != targetPackage) return

        val now = System.currentTimeMillis()
        val targetTime = prefs.getLong(KEY_TIME_MILLIS, 0L)
        if (targetTime <= 0L || now < targetTime) return

        // 防止页面高频事件导致过度扫描；点击仍由真实页面事件触发。
        val elapsed = SystemClock.elapsedRealtime()
        if (elapsed - lastScanElapsed < 120L) return
        lastScanElapsed = elapsed

        val patternText = prefs.getString(KEY_REGEX, "") ?: return
        val pattern = try { Regex(patternText) } catch (_: Exception) { return }

        val root = rootInActiveWindow ?: return
        try {
            // 先确认页面包含指定演出关键词，避免在大麦其他页面误触发。
            val eventKeyword = prefs.getString(KEY_EVENT_KEYWORD, "") ?: return
            val eventNodes = root.findAccessibilityNodeInfosByText(eventKeyword)
            val eventMatched = eventNodes.isNotEmpty()
            eventNodes.forEach { it.recycle() }
            if (!eventMatched) return

            val match = findClickableMatch(root, pattern)
            if (match != null) {
                // 先持久化“已点击”状态，避免重复事件导致重复触发。
                prefs.edit()
                    .putBoolean(KEY_CLICKED, true)
                    .putBoolean(KEY_ARMED, false)
                    .putString(
                        KEY_STATUS,
                        "已触发一次购票入口点击：" +
                            SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date())
                    )
                    .apply()

                val clicked = try {
                    match.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } finally {
                    match.recycle()
                }
                if (!clicked) {
                    prefs.edit()
                        .putString(KEY_STATUS, "检测到购票入口，但系统未接受点击；已停止自动重试，请人工操作")
                        .apply()
                }
            }
        } finally {
            root.recycle()
        }
    }

    private fun findClickableMatch(
        root: AccessibilityNodeInfo,
        pattern: Regex
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val matched = (text.isNotEmpty() && pattern.matches(text)) ||
                (desc.isNotEmpty() && pattern.matches(desc))

            if (matched && node.isVisibleToUser && node.isEnabled) {
                val clickable = findClickableAncestor(node)
                if (clickable != null) {
                    // 不把 root 返回给调用者；返回的节点由本方法单独复制。
                    val result = AccessibilityNodeInfo.obtain(clickable)
                    clickable.recycle()
                    node.recycle()
                    while (queue.isNotEmpty()) queue.removeFirst().recycle()
                    return result
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
            node.recycle()
        }
        return null
    }

    private fun findClickableAncestor(start: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(start)
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled && current.isVisibleToUser) {
                return current
            }
            val parent = current.parent
            current.recycle()
            current = parent
            depth++
        }
        current?.recycle()
        return null
    }

    override fun onInterrupt() {
        // Android 系统中断无障碍服务时不执行额外动作。
    }
}
