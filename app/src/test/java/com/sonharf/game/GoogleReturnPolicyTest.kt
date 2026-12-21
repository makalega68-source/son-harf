package com.sonharf.game

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleReturnPolicyTest {
    @Test fun acceptsOnlyARecentAttempt() {
        assertTrue(GoogleReturnPolicy.fresh(100, 101))
        assertFalse(GoogleReturnPolicy.fresh(0, 100))
        assertFalse(GoogleReturnPolicy.fresh(100, 99))
        assertFalse(GoogleReturnPolicy.fresh(100, 600_101))
    }

    @Test fun signInRequiresAConfirmedGoogleIdentityAndNoOtherSession() {
        val login = GoogleReturnPolicy
        assertTrue(login.accepts(null, null, "player", "demo@example.org", true))
        assertFalse(login.accepts(null, null, "", "demo@example.org", true))
        assertFalse(login.accepts(null, null, "player", "demo@example.org", false))
        assertFalse(login.accepts(null, null, "player", "", true))
        assertFalse(login.accepts(null, "guest", "player", "demo@example.org", true))
    }

    @Test fun linkingKeepsTheSameGuestEvenAfterLeavingTheApp() {
        val login = GoogleReturnPolicy
        assertTrue(login.accepts("guest", "guest", "guest", "demo@example.org", true))
        assertFalse(login.accepts("guest", null, "guest", "demo@example.org", true))
        assertFalse(login.accepts("guest", "guest", "other", "demo@example.org", true))
        assertFalse(login.accepts("guest", "other", "guest", "demo@example.org", true))
    }
}
