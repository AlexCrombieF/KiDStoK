package com.kidstok.ui

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import com.kidstok.service.SwipeMonitorService

/**
 * Helpers to check whether our AccessibilityService is enabled. Android exposes
 * this only via the Settings.Secure ENABLED_ACCESSIBILITY_SERVICES string, so we
 * parse it (there's no direct "is my service running" API).
 */
object AccessibilityUtils {

    fun isServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, SwipeMonitorService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            val component = splitter.next()
            if (component.equals(expected, ignoreCase = true)) return true
        }
        return false
    }
}
