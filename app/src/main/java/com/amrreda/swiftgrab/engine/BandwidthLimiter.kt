package com.amrreda.swiftgrab.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe coroutine token-bucket limiter shared across all active downloads and segments.
 * Setting limitBytesPerSec <= 0 disables throttling with zero overhead.
 */
class BandwidthLimiter(initialLimitBytesPerSec: Long = 0L) {
    private val limitPerSec = AtomicLong(initialLimitBytesPerSec.coerceAtLeast(0L))
    private val mutex = Mutex()
    private var nextAvailableNanos = 0L

    fun setLimitBytesPerSec(bytesPerSec: Long) {
        limitPerSec.set(bytesPerSec.coerceAtLeast(0L))
    }

    fun getLimitBytesPerSec(): Long = limitPerSec.get()

    suspend fun throttle(bytesCount: Int) {
        if (bytesCount <= 0) return
        val rate = limitPerSec.get()
        if (rate <= 0L) return

        val waitNanos = mutex.withLock {
            val now = System.nanoTime()
            val base = maxOf(now, nextAvailableNanos)
            val neededNanos = (bytesCount.toDouble() * 1_000_000_000.0 / rate.toDouble()).toLong()
            nextAvailableNanos = base + neededNanos
            // Avoid accumulating stale debt larger than 1 second
            val maxAhead = now + 1_000_000_000L
            if (nextAvailableNanos > maxAhead) {
                nextAvailableNanos = maxAhead
            }
            (base - now).coerceAtLeast(0L)
        }

        if (waitNanos > 500_000L) {
            delay(waitNanos / 1_000_000L)
        }
    }
}
