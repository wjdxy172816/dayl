package com.dayl.engine.api

/** 重试策略：分片级重试，指数退避，尊重 Retry-After。 */
data class RetryPolicy(
    val maxAttempts: Int = 3,
    val baseDelayMs: Long = 600,
    val maxDelayMs: Long = 10_000
) {
    fun shouldRetry(attempt: Int): Boolean = attempt < maxAttempts

    fun delayFor(attempt: Int, retryAfterSeconds: Long? = null): Long {
        if (retryAfterSeconds != null && retryAfterSeconds > 0) {
            return (retryAfterSeconds * 1000).coerceAtMost(maxDelayMs)
        }
        val exp = baseDelayMs * (1L shl (attempt - 1).coerceIn(0, 5))
        return exp.coerceAtMost(maxDelayMs)
    }
}

/** 下载任务的统一策略入口；后续限速/优先级都在这里扩展。 */
data class TaskPolicy(
    val retry: RetryPolicy = RetryPolicy(),
    val maxSegments: Int = 4,
    val maxConnectionsPerHost: Int = 4,
    val rateLimitBytesPerSec: Long = 0
) {
    companion object {
        val Default = TaskPolicy()
    }
}