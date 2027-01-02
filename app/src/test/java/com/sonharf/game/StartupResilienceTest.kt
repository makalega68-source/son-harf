package com.sonharf.game

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class StartupResilienceTest {
    @Test fun existingGuestOrMemberIsNeverInterruptedByAutomaticLogin() = runBlocking {
        var attempted = false
        assertTrue(startupSessionAttempt(isPlayable = { true }, restore = { attempted = true; false }))
        assertFalse(attempted)
    }

    @Test fun timedOutRestoreReturnsToExistingEntryWithoutCreatingAccount() = runBlocking {
        assertFalse(startupSessionAttempt(timeoutMillis = 30, isPlayable = { false }, restore = {
            delay(5_000)
            true
        }))
    }

    @Test fun sessionArrivingDuringFailedRestoreRemainsAvailable() = runBlocking {
        var available = false
        assertTrue(startupSessionAttempt(isPlayable = { available }, restore = {
            available = true
            throw IllegalStateException("temporary network failure")
        }))
    }

    @Test fun restoreFailureWithNoSessionReturnsFalse() = runBlocking {
        assertFalse(startupSessionAttempt(isPlayable = { false }, restore = {
            throw IllegalStateException("temporary network failure")
        }))
    }

    @Test fun outerLifecycleCancellationStillPropagates() = runBlocking {
        try {
            startupSessionAttempt(isPlayable = { false }, restore = { throw CancellationException("closed") })
            fail("lifecycle cancellation swallowed")
        } catch (_: CancellationException) { Unit }
    }
}
