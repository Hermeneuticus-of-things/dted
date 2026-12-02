package com.dted.android

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Serviciu de accesibilitate D&TED: scrie textul dictat direct în câmpul
 * de text activ din orice aplicație (WhatsApp, Gmail, Docs, browser etc.).
 * Nu scrie NICIODATĂ în câmpuri de parolă sau PIN (node.isPassword).
 */
class DtedAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Focusul curent se citește la cerere în commitText().
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun commitText(text: String): Boolean {
        if (text.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (!focused.isEditable || focused.isPassword) {
            return false
        }
        val existing = focused.text?.toString().orEmpty()
        val separator = if (existing.isNotEmpty() && !existing.last().isWhitespace() && !text.startsWith("\n")) " " else ""
        val updated = existing + separator + text
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    companion object {
        @Volatile
        var instance: DtedAccessibilityService? = null
            private set
    }
}
