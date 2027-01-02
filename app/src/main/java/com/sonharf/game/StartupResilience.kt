package com.sonharf.game

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A slow automatic membership restore may not keep the launch splash on screen indefinitely.
 * Never sign out, delete credentials, or create a guest in this fallback. A session which has
 * already arrived stays usable; otherwise the existing entry screen handles explicit login.
 */
internal suspend fun startupSessionAttempt(
    timeoutMillis: Long = 9_000L,
    isPlayable: () -> Boolean,
    restore: suspend () -> Boolean,
): Boolean {
    if (isPlayable()) return true
    return try {
        withTimeoutOrNull(timeoutMillis) { restore() } == true || isPlayable()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        isPlayable()
    }
}
