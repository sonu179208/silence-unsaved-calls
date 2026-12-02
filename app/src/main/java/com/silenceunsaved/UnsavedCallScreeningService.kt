package com.silenceunsaved

import android.telecom.Call
import android.telecom.CallScreeningService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class UnsavedCallScreeningService : CallScreeningService() {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun onScreenCall(callDetails: Call.Details) {
        executor.execute {
            val prefs = AppPrefs(applicationContext)
            val isIncoming = callDetails.callDirection == Call.Details.DIRECTION_INCOMING
            val phoneNumber = callDetails.handle?.schemeSpecificPart
            val hasPermission = ContactLookupHelper.hasContactsPermission(applicationContext)

            val decision = CallScreeningPolicy.decide(
                isEnabled = prefs.isServiceEnabled,
                isIncoming = isIncoming,
                hasContactsPermission = hasPermission,
                phoneNumber = phoneNumber,
                silenceHiddenNumbers = prefs.silenceHiddenNumbers,
                isSavedContact = { number ->
                    ContactLookupHelper.isNumberSavedInContacts(applicationContext, number)
                }
            )

            val response = CallResponse.Builder()
                .setDisallowCall(false)
                .setRejectCall(false)
                .setSilenceCall(decision.action == CallAction.SILENCE)
                .build()

            respondToCall(callDetails, response)

            if (isIncoming) {
                val label = phoneNumber?.trim()?.takeIf { it.isNotEmpty() } ?: "Private / Hidden"
                prefs.recordCall(label, decision)
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
