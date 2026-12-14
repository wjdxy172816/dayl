package com.dayl.app

import android.content.Context
import com.dayl.core.db.DaylDatabase
import com.dayl.core.repo.DownloadRepository
import com.dayl.core.settings.SettingsRepository
import com.dayl.engine.http.HttpDownloader

class AppContainer(context: Context) {

    private val database = DaylDatabase.build(context.applicationContext)

    val repository = DownloadRepository(database.downloadDao(), database.eventDao())

    val settings = SettingsRepository(context.applicationContext)

    /** 无代理的默认客户端；带代理的实例在服务里按设置构建。 */
    val downloader = HttpDownloader()


}