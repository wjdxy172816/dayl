package com.dayl.app

import android.app.Application

class DaylApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Thread { com.dayl.app.export.MediaStoreExporter.cleanupPending(this) }.start()
    }
}