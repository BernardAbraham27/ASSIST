package com.assist.volumeassistoverlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = AppPreferences.get(context)
            if (prefs.showOnBootEnabled && Settings.canDrawOverlays(context)) {
                FloatingVolumeService.startService(context)
            }
        }
    }
}
