package com.silenceunsaved

import org.junit.Assert.assertEquals
import org.junit.Test

class CallScreeningPolicyTest {

    @Test
    fun `silences incoming unsaved number when enabled and permission granted`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = true,
            isIncoming = true,
            hasContactsPermission = true,
            phoneNumber = "+919876543210",
            silenceHiddenNumbers = true,
            isSavedContact = { false }
        )

        assertEquals(CallAction.SILENCE, decision.action)
        assertEquals(ScreenReason.UNSAVED_NUMBER_SILENCED, decision.reason)
    }

    @Test
    fun `allows incoming saved contact normally`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = true,
            isIncoming = true,
            hasContactsPermission = true,
            phoneNumber = "+919876543210",
            silenceHiddenNumbers = true,
            isSavedContact = { number -> number == "+919876543210" }
        )

        assertEquals(CallAction.ALLOW, decision.action)
        assertEquals(ScreenReason.SAVED_CONTACT, decision.reason)
    }

    @Test
    fun `allows all calls when master switch is disabled`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = false,
            isIncoming = true,
            hasContactsPermission = true,
            phoneNumber = "1234567890",
            silenceHiddenNumbers = true,
            isSavedContact = { false }
        )

        assertEquals(CallAction.ALLOW, decision.action)
        assertEquals(ScreenReason.DISABLED, decision.reason)
    }

    @Test
    fun `allows outgoing calls regardless of contact status`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = true,
            isIncoming = false,
            hasContactsPermission = true,
            phoneNumber = "1234567890",
            silenceHiddenNumbers = true,
            isSavedContact = { false }
        )

        assertEquals(CallAction.ALLOW, decision.action)
        assertEquals(ScreenReason.NOT_INCOMING, decision.reason)
    }

    @Test
    fun `fails safe to allow when contacts permission is missing`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = true,
            isIncoming = true,
            hasContactsPermission = false,
            phoneNumber = "+919876543210",
            silenceHiddenNumbers = true,
            isSavedContact = { false }
        )

        assertEquals(CallAction.ALLOW, decision.action)
        assertEquals(ScreenReason.NO_CONTACTS_PERMISSION, decision.reason)
    }

    @Test
    fun `silences hidden or blank caller ID when silenceHiddenNumbers is enabled`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = true,
            isIncoming = true,
            hasContactsPermission = true,
            phoneNumber = "   ",
            silenceHiddenNumbers = true,
            isSavedContact = { false }
        )

        assertEquals(CallAction.SILENCE, decision.action)
        assertEquals(ScreenReason.HIDDEN_NUMBER_SILENCED, decision.reason)
    }

    @Test
    fun `allows hidden or null caller ID when silenceHiddenNumbers is disabled`() {
        val decision = CallScreeningPolicy.decide(
            isEnabled = true,
            isIncoming = true,
            hasContactsPermission = true,
            phoneNumber = null,
            silenceHiddenNumbers = false,
            isSavedContact = { false }
        )

        assertEquals(CallAction.ALLOW, decision.action)
        assertEquals(ScreenReason.HIDDEN_NUMBER_ALLOWED, decision.reason)
    }
}
