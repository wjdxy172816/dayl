package com.dayl.engine.api

/**
 * 任务状态机。迁移只能由领域层/调度层发起，UI 与引擎不得直接改状态字段。
 *
 * WAITING -> DOWNLOADING -> VERIFYING -> COMPLETED
 *                      \-> PAUSED -> DOWNLOADING
 * WAITING -> WAITING_NETWORK（WiFi-only / 代理不可用）-> WAITING
 * 任意状态 -> FAILED（重试耗尽或不可恢复错误）
 */
enum class TaskStatus {
    WAITING,
    WAITING_NETWORK,
    PARSING,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    COMPLETED,
    FAILED
}