package com.xamse.nuge.phone

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.xamse.nuge.NugeApp
import com.xamse.nuge.core.ResponseParser
import com.xamse.nuge.core.ResponseType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wuxuu akhriyaa daaqadda USSD. Habka otomaatiga ah oo keliya ayuu PIN-ka
 * geliyaa oo badhamada riixaa. PIN-ka lama akhriyo, lamana qoro log.
 */
class UssdReaderService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    private var last = ""
    private var lastAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = phoneRoot() ?: return
        val texts = ArrayList<String>()
        val buttons = ArrayList<AccessibilityNodeInfo>()
        var input: AccessibilityNodeInfo? = null

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            if (node.isEditable || node.isPassword) {
                input = node
                return
            }
            if (node.className?.contains("Button") == true) buttons.add(node)
            else node.text?.toString()?.takeIf { it.isNotBlank() }?.let(texts::add)
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)

        val text = texts.joinToString(" ")
        if (text.isBlank()) return
        val app = application as NugeApp
        val field = input
        if (field != null && ResponseParser.parse(text).type == ResponseType.UNKNOWN) {
            val pin = app.auto.pinFor(text) ?: return
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, pin)
            }
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            // PIN-ka "la geliyay" waxaa loo tiriyaa kaliya marka Send la riixo;
            // haddii kale event xiga ayaa dib u isku dayaya (ha istaagin).
            if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) &&
                positive(buttons)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
            ) {
                app.auto.pinDone()
            }
            return
        }

        // Daaqad OK/Cancel ah oo transaction-kan ka hadlaysa: OK riix (hal mar).
        if (field == null && app.auto.confirmFor(text)) {
            app.scope.launch { app.repository.captured(text) }
            positive(buttons)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return
        }

        // Isla daaqad dhowr event ayay dirtaa; 1.5 ilbiriqsi gudahood mar keliya.
        val now = SystemClock.elapsedRealtime()
        if (text == last && now - lastAt < 1_500) return
        last = text
        lastAt = now
        app.scope.launch {
            val final = app.repository.captured(text)
            if (final && app.auto.state.value != null) {
                // Xir daaqadda natiijada si number-ka xiga loo gudbo.
                withContext(Dispatchers.Main) {
                    dismiss(buttons, field != null)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
            }
        }
    }

    /** Daaqadda USSD (com.android.phone), xitaa marka keyboard-ku furan yahay. */
    private fun phoneRoot(): AccessibilityNodeInfo? {
        fun ok(n: AccessibilityNodeInfo?) =
            n?.packageName?.toString().let { it == "com.android.phone" || it == "com.android.server.telecom" }
        rootInActiveWindow?.takeIf(::ok)?.let { return it }
        return windows.asSequence().mapNotNull { it.root }.firstOrNull(::ok)
    }

    private fun positive(buttons: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? =
        buttons.firstOrNull { it.viewIdResourceName == "android:id/button1" }
            ?: buttons.firstOrNull { it.text?.toString()?.trim()?.lowercase() in listOf("send", "reply", "dir", "u dir", "ok", "yes", "haa", "confirm", "xaqiiji") }

    private fun dismiss(buttons: List<AccessibilityNodeInfo>, hasInput: Boolean): AccessibilityNodeInfo? =
        if (hasInput) buttons.firstOrNull {
            it.viewIdResourceName == "android:id/button2" || it.text?.toString()?.trim()?.lowercase() == "cancel"
        } else positive(buttons) ?: buttons.singleOrNull()

    override fun onInterrupt() = Unit

    companion object {
        @Volatile private var instance: UssdReaderService? = null

        /** Daaqad USSD oo hadhay (natiijo aan la aqoonsan): Back riix si code-ka xiga u shaqeeyo. */
        fun dismissLeftover() {
            val service = instance ?: return
            if (service.phoneRoot() != null) service.performGlobalAction(GLOBAL_ACTION_BACK)
        }

        fun enabled(context: Context): Boolean {
            val me = ComponentName(context, UssdReaderService::class.java)
            val list = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
