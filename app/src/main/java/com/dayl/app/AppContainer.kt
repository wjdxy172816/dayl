package com.dayl.app

import com.dayl.engine.api.EngineRegistry
import com.dayl.engine.http.HttpDownloadEngine

/**
 * 依赖装配点。M1 接入数据库、设置存储、调度器时在这里扩展。
 */
class AppContainer {

    val engines: EngineRegistry = EngineRegistry(
        listOf(
            HttpDownloadEngine()
        )
    )
}