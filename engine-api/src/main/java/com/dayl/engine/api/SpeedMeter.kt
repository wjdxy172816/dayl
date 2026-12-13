package com.dayl.engine.api

/**
 * 下载测速：滑动窗口内的字节增量，避免瞬时抖动。
 * 与服务层解耦，可纯 JVM 单测。
 */
class SpeedMeter(private val windowMs: Long = 3_000) {

    private val samples = ArrayDeque<Pair<Long, Long>>()

    fun sample(nowMs: Long, downloadedBytes: Long) {
        if (samples.isNotEmpty() && nowMs < samples.last().first) samples.clear()
        samples.addLast(nowMs to downloadedBytes)
        while (samples.size > 2 && nowMs - samples.first().first > windowMs) {
            samples.removeFirst()
        }
    }

    fun speedBps(): Long {
        if (samples.size < 2) return 0
        val first = samples.first()
        val last = samples.last()
        val elapsed = last.first - first.first
        if (elapsed <= 0) return 0
        return (((last.second - first.second) * 1000) / elapsed).coerceAtLeast(0)
    }

    fun etaSeconds(remainingBytes: Long): Long {
        val speed = speedBps()
        if (speed <= 0) return 0
        return remainingBytes.coerceAtLeast(0) / speed
    }
}