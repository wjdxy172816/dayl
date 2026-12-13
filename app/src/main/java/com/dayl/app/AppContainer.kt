package com.dayl.app

import android.content.Context
import com.dayl.core.db.DaylDatabase
import com.dayl.core.repo.DownloadRepository
import com.dayl.engine.http.HttpDownloader

class AppContainer(context: Context) {

    private val database = DaylDatabase.build(context.applicationContext)

    val repository = DownloadRepository(database.downloadDao())

    val downloader = HttpDownloader()
}