package com.assist.volumeassistoverlay

import android.content.Context
import android.content.SharedPreferences

enum class IconSize(val dpValue: Int) {
    SMALL(56),
    NORMAL(72),
    LARGE(88)
}

class AppPreferences private constructor(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isOverlayRunning: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_RUNNING, value).apply()

    var iconSize: IconSize
        get() = when (prefs.getString(KEY_ICON_SIZE, IconSize.NORMAL.name)) {
            IconSize.SMALL.name -> IconSize.SMALL
            IconSize.LARGE.name -> IconSize.LARGE
            else -> IconSize.NORMAL
        }
        set(value) = prefs.edit().putString(KEY_ICON_SIZE, value.name).apply()

    var autoHideEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_HIDE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_HIDE, value).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATION, value).apply()

    var showOnBootEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ON_BOOT, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_ON_BOOT, value).apply()

    var lastIconX: Int
        get() = prefs.getInt(KEY_LAST_ICON_X, -1)
        set(value) = prefs.edit().putInt(KEY_LAST_ICON_X, value).apply()

    var lastIconY: Int
        get() = prefs.getInt(KEY_LAST_ICON_Y, -1)
        set(value) = prefs.edit().putInt(KEY_LAST_ICON_Y, value).apply()

    companion object {
        private const val PREFS_NAME = "volume_assist_prefs"
        private const val KEY_OVERLAY_RUNNING = "overlay_running"
        private const val KEY_ICON_SIZE = "icon_size"
        private const val KEY_AUTO_HIDE = "auto_hide"
        private const val KEY_VIBRATION = "vibration"
        private const val KEY_SHOW_ON_BOOT = "show_on_boot"
        private const val KEY_LAST_ICON_X = "last_icon_x"
        private const val KEY_LAST_ICON_Y = "last_icon_y"

        fun get(context: Context): AppPreferences = AppPreferences(context.applicationContext)
    }
}
