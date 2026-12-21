package com.alienbooster.claimer

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

internal object RunPrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("run_settings", Context.MODE_PRIVATE)

    enum class Compatibility(val label: String) {
        AUTO("自动适配"), GENERIC("通用模式"), HONOR("荣耀专用");

        fun usesHonor(model: String): Boolean = this == HONOR ||
            (this == AUTO && model.replace('_', '-').equals("AAP-AN00", ignoreCase = true))
    }

    fun compatibility(c: Context): Compatibility {
        val value = prefs(c).getString("compatibility", null)
        return Compatibility.entries.firstOrNull { it.name == value } ?: Compatibility.AUTO
    }

    fun setCompatibility(c: Context, selection: Compatibility) {
        prefs(c).edit().putString("compatibility", selection.name).apply()
    }

    fun honorMode(c: Context) = compatibility(c).usesHonor(Build.MODEL)

    fun keepScreenOn(c: Context) = prefs(c).getBoolean("keep_screen_on", false)

    fun setKeepScreenOn(c: Context, enabled: Boolean) {
        prefs(c).edit().putBoolean("keep_screen_on", enabled).apply()
    }

    fun installGuardDisabled(c: Context) = prefs(c).getBoolean("disable_install_guard", false)

    fun setInstallGuardDisabled(c: Context, disabled: Boolean) {
        prefs(c).edit().putBoolean("disable_install_guard", disabled).apply()
    }

    fun useAccessibility(c: Context) = prefs(c).getBoolean("use_accessibility", Build.VERSION.SDK_INT < 31)

    fun setUseAccessibility(c: Context, enabled: Boolean) {
        if (useAccessibility(c) == enabled) return
        prefs(c).edit().putBoolean("use_accessibility", enabled)
            .putLong("daily_from", System.currentTimeMillis()).apply()
    }

    fun allowMobile(c: Context) = prefs(c).getBoolean("allow_mobile", false)
    fun setAllowMobile(c: Context, allow: Boolean) {
        prefs(c).edit().putBoolean("allow_mobile", allow).apply()
    }

    fun autoStartHelper(c: Context) = prefs(c).getBoolean("auto_start_helper", false)
    fun setAutoStartHelper(c: Context, enabled: Boolean) {
        prefs(c).edit().putBoolean("auto_start_helper", enabled).apply()
    }

    fun scheduleEnabled(c: Context) = prefs(c).getBoolean("daily_enabled", false)
    fun scheduleMinute(c: Context) = prefs(c).getInt("daily_minute", 8 * 60)
    fun effectiveFrom(c: Context) = prefs(c).getLong("daily_from", 0L)

    fun setSchedule(c: Context, enabled: Boolean, minuteOfDay: Int) {
        require(minuteOfDay in 0 until 24 * 60)
        if (scheduleEnabled(c) == enabled && scheduleMinute(c) == minuteOfDay) return
        prefs(c).edit().putBoolean("daily_enabled", enabled).putInt("daily_minute", minuteOfDay)
            .putLong("daily_from", System.currentTimeMillis()).apply()
    }

    fun networkAllowed(c: Context): Boolean {
        val manager = c.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            (allowMobile(c) || (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)))
    }

    fun networkReason(c: Context) = if (allowMobile(c)) "当前网络无法联网，已暂停" else "等待可用 Wi-Fi，已暂停"
}
