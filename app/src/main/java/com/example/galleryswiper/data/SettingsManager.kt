package com.example.galleryswiper.data

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "gallery_swiper_settings"
        private const val KEY_RETENTION_DAYS = "retention_days"
        private const val KEY_SORT_ORDER = "sort_order"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_DEBUG_MODE = "debug_mode"
        private const val KEY_CROP_MODE = "crop_mode"
        const val DEFAULT_RETENTION_DAYS = 90
    }

    var retentionDays: Int
        get() = prefs.getInt(KEY_RETENTION_DAYS, DEFAULT_RETENTION_DAYS)
        set(value) {
            prefs.edit().putInt(KEY_RETENTION_DAYS, value).apply()
        }

    val retentionPeriodMs: Long
        get() = retentionDays * 24L * 60 * 60 * 1000

    var sortOrder: String
        get() = prefs.getString(KEY_SORT_ORDER, "random") ?: "random"
        set(value) {
            prefs.edit().putString(KEY_SORT_ORDER, value).apply()
        }

    var appLanguage: String
        get() = prefs.getString(KEY_LANGUAGE, "en") ?: "en"
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, value).apply()
        }

    var isDebugMode: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DEBUG_MODE, value).commit()
        }

    var isCropMode: Boolean
        get() = prefs.getBoolean(KEY_CROP_MODE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_CROP_MODE, value).apply()
        }
}
