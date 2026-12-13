package com.dayl.app

import android.app.Application

/**
 * 应用入口。当前用最简单的容器手工装配依赖；
 * 当模块数量增长、需要多实现注入时再引入 Hilt（KSP）。
 */
class DaylApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer()
    }
}