package com.dayl.engine.api

import kotlinx.coroutines.delay

/** 简单令牌桶：按字节限速。0 表示不限速。 */
class RateLimiter(private val bytesPerSecond: Long) {

    private var nextAvailableNanos = System.nanoTime()

    suspend fun acquire(bytes: Int) {
        if (bytesPerSecond <= 0 || bytes <= 0) return
        val waitNanos = synchronized(this) {
            val now = System.nanoTime()
            val start = maxOf(now, nextAvailableNanos)
            nextAvailableNanos = start + bytes * 1_000_000_000L / bytesPerSecond
            (start - now).coerceAtLeast(0)
        }
        if (waitNanos > 0) {
            delay(waitNanos / 1_000_000 + 1)
        }
    }
}