package com.silenceunsaved

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.core.content.ContextCompat

object RingerController {

    fun hasCallScreeningRole(context: Context): Boolean {
        val manager = context.getSystemService(RoleManager::class.java) ?: return false
        return manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    fun hasFallbackPhonePermissions(context: Context): Boolean {
        val phoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val callLog = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        return phoneState && callLog
    }

    fun hasDndPolicyAccess(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun muteRingerIfNeeded(context: Context, prefs: AppPrefs) {
        if (!hasDndPolicyAccess(context)) return
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return
        try {
            val currentMode = audioManager.ringerMode
            if (prefs.savedRingerMode == AppPrefs.NO_SAVED_RINGER_MODE) {
                prefs.savedRingerMode = currentMode
            }
            if (currentMode != AudioManager.RINGER_MODE_SILENT) {
                audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            }
        } catch (_: SecurityException) {
            // DND access revoked mid-call; fail safe without crashing.
        }
    }

    fun restoreRingerIfMuted(context: Context, prefs: AppPrefs) {
        val previousMode = prefs.savedRingerMode
        if (previousMode == AppPrefs.NO_SAVED_RINGER_MODE) return
        prefs.savedRingerMode = AppPrefs.NO_SAVED_RINGER_MODE
        if (!hasDndPolicyAccess(context)) return
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return
        try {
            if (audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT &&
                previousMode != AudioManager.RINGER_MODE_SILENT
            ) {
                audioManager.ringerMode = previousMode
            }
        } catch (_: SecurityException) {
            // Ignore if DND access was revoked.
        }
    }
}
