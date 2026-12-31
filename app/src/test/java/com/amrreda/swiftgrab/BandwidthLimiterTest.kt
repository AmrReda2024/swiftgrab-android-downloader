package com.amrreda.swiftgrab

import com.amrreda.swiftgrab.engine.BandwidthLimiter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class BandwidthLimiterTest {

    @Test
    fun unlimitedThrottle_completesImmediately() = runBlocking {
        val limiter = BandwidthLimiter(0L)
        val start = System.currentTimeMillis()
        repeat(10) { limiter.throttle(64 * 1024) }
        val elapsed = System.currentTimeMillis() - start
        assertTrue("Expected near-instant execution, took ${elapsed}ms", elapsed < 200L)
    }

    @Test
    fun limitedThrottle_pacesBytes() = runBlocking {
        // 100 KB/s; requesting 3 chunks of 20 KB should pace ~400ms on wall clock
        val limiter = BandwidthLimiter(100_000L)
        val start = System.currentTimeMillis()
        repeat(3) { limiter.throttle(20_000) }
        val elapsed = System.currentTimeMillis() - start
        assertTrue("Expected rate limiting delay >= 250ms, got ${elapsed}ms", elapsed >= 250L)
    }
}
