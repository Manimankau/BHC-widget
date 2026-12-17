package com.bhc.displayboard

import android.content.Context

object BhcPrefs {
    private const val PREF_NAME = "bhc_display_prefs"
    private const val KEY_PINNED_COURTS = "pinned_courts"
    private const val KEY_LIVE_MODE = "live_mode_enabled"

    fun getPinnedCourtsRaw(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PINNED_COURTS, "")
            .orEmpty()
    }

    fun setPinnedCourtsRaw(context: Context, value: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PINNED_COURTS, value.trim())
            .apply()
    }

    fun getPinnedCourtSet(context: Context): Set<String> {
        return getPinnedCourtsRaw(context)
            .split(",", " ", ";")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    fun isLiveModeEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIVE_MODE, false)
    }

    fun setLiveModeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIVE_MODE, enabled)
            .apply()
    }
}
