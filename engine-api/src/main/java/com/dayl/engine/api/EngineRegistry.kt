package com.dayl.engine.api

/** 按 URI 路由到具体引擎。M2/M3 接入时只增加注册项，不改调用方。 */
class EngineRegistry(private val engines: List<DownloadEngine>) {

    val all: List<DownloadEngine> get() = engines

    fun engineFor(uri: String): DownloadEngine? = engines.firstOrNull { it.supports(uri) }

    fun byType(type: DownloadType): DownloadEngine? = engines.firstOrNull { it.type == type }
}