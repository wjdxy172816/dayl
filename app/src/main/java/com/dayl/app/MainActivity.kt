package com.dayl.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.dayl.app.ui.AppViewModel
import com.dayl.app.ui.DaylApp
import com.dayl.core.ui.theme.DaylTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: AppViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermission()

        viewModel = ViewModelProvider(this)[AppViewModel::class.java]
        handleIncomingLink(intent)

        setContent {
            DaylTheme {
                DaylApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingLink(intent)
    }

    /** 支持从浏览器/其他应用用 VIEW intent 直接发起下载。 */
    private fun handleIncomingLink(intent: Intent?) {
        val uri = intent?.data?.toString()?.takeIf { it.startsWith("http") } ?: return
        viewModel.createTask(uri)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 100
    }
}