package com.silenceunsaved

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager

/**
 * Optional fallback receiver for devices/ROMs where [android.app.role.RoleManager.ROLE_CALL_SCREENING]
 * cannot be granted by the user. When active, it temporarily switches the ringer to silent while an
 * unsaved incoming call rings and restores the previous ringer mode when the call ends or is answered.
 */
class IncomingCallFallbackReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val appContext = context.applicationContext
        val prefs = AppPrefs(appContext)

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state == TelephonyManager.EXTRA_STATE_IDLE || state == TelephonyManager.EXTRA_STATE_OFFHOOK) {
            RingerController.restoreRingerIfMuted(appContext, prefs)
            if (state == TelephonyManager.EXTRA_STATE_IDLE) {
                prefs.ringSessionId = prefs.ringSessionId + 1
            }
            return
        }

        if (state != TelephonyManager.EXTRA_STATE_RINGING) return

        // Skip fallback handling if official CallScreeningService role is already active.
        if (RingerController.hasCallScreeningRole(appContext)) return
        if (!prefs.isServiceEnabled || !prefs.fallbackModeEnabled) return
        if (!RingerController.hasFallbackPhonePermissions(appContext) ||
            !RingerController.hasDndPolicyAccess(appContext)
        ) {
            return
        }

        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val sessionId = prefs.ringSessionId

        if (!incomingNumber.isNullOrBlank()) {
            prefs.ringSessionGotNumberId = sessionId
            evaluateAndApply(appContext, prefs, incomingNumber)
        } else if (prefs.silenceHiddenNumbers) {
            // Android 9+ often delivers an initial RINGING broadcast with null number before
            // the second broadcast with EXTRA_INCOMING_NUMBER arrives. Wait briefly before treating
            // the call as a hidden/withheld caller ID.
            val pendingResult = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val stillSameSession = prefs.ringSessionId == sessionId
                    val gotRealNumber = prefs.ringSessionGotNumberId == sessionId
                    if (stillSameSession && !gotRealNumber && prefs.savedRingerMode == AppPrefs.NO_SAVED_RINGER_MODE) {
                        evaluateAndApply(appContext, prefs, null)
                    }
                } finally {
                    pendingResult.finish()
                }
            }, HIDDEN_NUMBER_DELAY_MS)
        }
    }

    private fun evaluateAndApply(context: Context, prefs: AppPrefs, phoneNumber: String?) {
        val hasContacts = ContactLookupHelper.hasContactsPermission(context)
        val decision = CallScreeningPolicy.decide(
            isEnabled = prefs.isServiceEnabled,
            isIncoming = true,
            hasContactsPermission = hasContacts,
            phoneNumber = phoneNumber,
            silenceHiddenNumbers = prefs.silenceHiddenNumbers,
            isSavedContact = { number ->
                ContactLookupHelper.isNumberSavedInContacts(context, number)
            }
        )

        if (decision.action == CallAction.SILENCE) {
            RingerController.muteRingerIfNeeded(context, prefs)
        }
        val label = phoneNumber?.trim()?.takeIf { it.isNotEmpty() } ?: "Private / Hidden"
        prefs.recordCall(label, decision)
    }

    companion object {
        private const val HIDDEN_NUMBER_DELAY_MS = 450L
    }
}
