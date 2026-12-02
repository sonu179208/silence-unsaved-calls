package com.silenceunsaved

enum class CallAction {
    ALLOW,
    SILENCE
}

enum class ScreenReason {
    NOT_INCOMING,
    DISABLED,
    HIDDEN_NUMBER_SILENCED,
    HIDDEN_NUMBER_ALLOWED,
    NO_CONTACTS_PERMISSION,
    SAVED_CONTACT,
    UNSAVED_NUMBER_SILENCED
}

data class ScreeningDecision(
    val action: CallAction,
    val reason: ScreenReason
)

object CallScreeningPolicy {

    /**
     * Determines whether an incoming call should ring normally or be silenced.
     *
     * Fails safe to [CallAction.ALLOW] when the service is paused, the call is not incoming,
     * or Contacts permission has not been granted yet.
     */
    fun decide(
        isEnabled: Boolean,
        isIncoming: Boolean,
        hasContactsPermission: Boolean,
        phoneNumber: String?,
        silenceHiddenNumbers: Boolean,
        isSavedContact: (String) -> Boolean
    ): ScreeningDecision {
        if (!isIncoming) {
            return ScreeningDecision(CallAction.ALLOW, ScreenReason.NOT_INCOMING)
        }
        if (!isEnabled) {
            return ScreeningDecision(CallAction.ALLOW, ScreenReason.DISABLED)
        }

        val normalizedNumber = phoneNumber?.trim().orEmpty()
        if (normalizedNumber.isEmpty()) {
            return if (silenceHiddenNumbers) {
                ScreeningDecision(CallAction.SILENCE, ScreenReason.HIDDEN_NUMBER_SILENCED)
            } else {
                ScreeningDecision(CallAction.ALLOW, ScreenReason.HIDDEN_NUMBER_ALLOWED)
            }
        }

        if (!hasContactsPermission) {
            return ScreeningDecision(CallAction.ALLOW, ScreenReason.NO_CONTACTS_PERMISSION)
        }

        return if (isSavedContact(normalizedNumber)) {
            ScreeningDecision(CallAction.ALLOW, ScreenReason.SAVED_CONTACT)
        } else {
            ScreeningDecision(CallAction.SILENCE, ScreenReason.UNSAVED_NUMBER_SILENCED)
        }
    }
}
