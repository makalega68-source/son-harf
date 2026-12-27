package com.sonharf.game

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleReturnPolicyTest {
    @Test fun stableSignedTestUsesDeviceCredentialsAndLiteKeepsItsBrowser() {
        val known = "faa0dd15d803efc43541af3efed2d5e9ffb9b10fb138d83f36fa1acccfa073ef"
        val policy = GoogleReturnPolicy
        assertFalse(policy.browserFirst("release", null))
        assertFalse(policy.browserFirst("releaseCheck", known))
        assertTrue(policy.browserFirst("releaseCheck", null))
        assertTrue(policy.browserFirst("releaseCheck", "fb83c8914fb0f4ef322d31dd0bc734c79e01935e1235846d132fdb84b933b6da"))
        assertTrue(policy.browserFirst("debug", known))
    }

    @Test fun providerErrorsNeverEchoExternalDetails() {
        val policy = GoogleReturnPolicy
        org.junit.Assert.assertEquals("google_provider_configuration", policy.providerProblem(
            "server_error", "unexpected_failure", "Unable+to+exchange+external+code:+example"))
        org.junit.Assert.assertEquals("google_provider_configuration", policy.providerProblem("invalid_client", null, null))
        org.junit.Assert.assertEquals("google_provider_unavailable", policy.providerProblem("server_error", null, null))
        org.junit.Assert.assertEquals("google_return_error", policy.providerProblem("unknown", null, "do not display"))
    }

    @Test fun cancelAndGuestConflictsStaySeparate() {
        val policy = GoogleReturnPolicy
        org.junit.Assert.assertNull(policy.providerProblem(null, null, null))
        org.junit.Assert.assertEquals("google_canceled", policy.providerProblem("access_denied", null, null))
        org.junit.Assert.assertEquals("identity_already_exists", policy.providerProblem(
            "server_error", "identity_already_exists", null))
        org.junit.Assert.assertEquals("manual_linking_disabled", policy.providerProblem(
            "server_error", "manual_linking_disabled", null))
    }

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
