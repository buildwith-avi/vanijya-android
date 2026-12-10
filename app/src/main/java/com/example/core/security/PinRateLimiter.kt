package com.example.core.security

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent exponential-backoff rate limiter for 6-digit PIN attempts (Lock Screen, Switch User,
 * and Change PIN). State is persisted in SharedPreferences so restarting the app cannot bypass
 * active cooldown timers.
 *
 * Schedule:
 * - Failed attempts 1..3: 0s cooldown (immediate retry)
 * - Failed attempt 4: 15s cooldown
 * - Failed attempt 5: 30s cooldown
 * - Failed attempt 6: 60s (1 min) cooldown
 * - Failed attempt 7: 300s (5 min) cooldown
 * - Failed attempt 8+: 900s (15 min) cooldown
 */
data class PinRateLimitStatus(
    val failedAttempts: Int,
    val lockedUntilMs: Long,
    val remainingCooldownMs: Long
) {
    val isLockedOut: Boolean get() = remainingCooldownMs > 0L

    fun formattedRemaining(): String {
        val totalSec = ((remainingCooldownMs + 999L) / 1000L).coerceAtLeast(1L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return if (mins > 0L) {
            "%d:%02d".format(mins, secs)
        } else {
            "${secs}s"
        }
    }
}

class PinRateLimiter(
    private val prefs: SharedPreferences,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context, clockMs: () -> Long = { System.currentTimeMillis() }) : this(
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        clockMs = clockMs
    )

    fun currentStatus(): PinRateLimitStatus {
        val now = clockMs()
        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0).coerceAtLeast(0)
        val lockedUntil = prefs.getLong(KEY_LOCKED_UNTIL_MS, 0L)
        val remaining = (lockedUntil - now).coerceAtLeast(0L)
        return PinRateLimitStatus(
            failedAttempts = attempts,
            lockedUntilMs = lockedUntil,
            remainingCooldownMs = remaining
        )
    }

    fun recordFailedAttempt(): PinRateLimitStatus {
        val now = clockMs()
        val nextAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0).coerceAtLeast(0) + 1
        val cooldownMs = cooldownForAttempt(nextAttempts)
        val lockedUntil = if (cooldownMs > 0L) now + cooldownMs else 0L
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, nextAttempts)
            .putLong(KEY_LOCKED_UNTIL_MS, lockedUntil)
            .apply()
        return PinRateLimitStatus(
            failedAttempts = nextAttempts,
            lockedUntilMs = lockedUntil,
            remainingCooldownMs = cooldownMs
        )
    }

    fun recordSuccess() {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKED_UNTIL_MS, 0L)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "vanijya_pin_rate_limit"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKED_UNTIL_MS = "locked_until_ms"

        fun cooldownForAttempt(failedAttemptCount: Int): Long = when {
            failedAttemptCount <= 3 -> 0L
            failedAttemptCount == 4 -> 15_000L
            failedAttemptCount == 5 -> 30_000L
            failedAttemptCount == 6 -> 60_000L
            failedAttemptCount == 7 -> 300_000L
            else -> 900_000L
        }
    }
}
