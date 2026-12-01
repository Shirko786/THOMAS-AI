package com.thomas.translator

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScreenTextService : AccessibilityService() {

    companion object {
        var instance: ScreenTextService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    fun findTextAtPoint(x: Int, y: Int): String? {
        val rootNode = rootInActiveWindow ?: return null
        return searchNodeAt(rootNode, x, y)
    }

    private fun searchNodeAt(node: AccessibilityNodeInfo?, x: Int, y: Int): String? {
        if (node == null) return null
        val rect = Rect()
        node.getBoundsInScreen(rect)

        if (rect.contains(x, y)) {
            for (i in 0 until node.childCount) {
                val childResult = searchNodeAt(node.getChild(i), x, y)
                if (!childResult.isNullOrBlank()) return childResult
            }
            val text = node.text?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }
}
