package com.dayl.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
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
        requestLegacyStoragePermission()
        handleIncomingLink(intent)

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            themeMode?.let { mode ->
                val darkTheme = mode.resolvesToDark(isSystemInDarkTheme())
                var imagePreviewVisible by remember { mutableStateOf(false) }
                val lightSystemBars = darkTheme || imagePreviewVisible
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !lightSystemBars
                        isAppearanceLightNavigationBars = !lightSystemBars
                    }
                }
                DaylTheme(themeMode = mode) {
                    DaylApp(
                        viewModel = viewModel,
                        onImagePreviewVisibilityChange = { imagePreviewVisible = it }
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!viewModel.settings.value.backgroundResume) {
            viewModel.pauseAllActive()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingLink(intent)
    }

    /** 支持从浏览器/其他应用用 VIEW intent 直接发起下载。 */
    private fun handleIncomingLink(intent: Intent?) {
        val data = intent?.data ?: return
        val value = data.toString()
        if (data.scheme == "file" && value.endsWith(".torrent", ignoreCase = true)) {
            val path = data.path ?: return
            viewModel.createTorrentTask(path, path.substringAfterLast('/').removeSuffix(".torrent"))
            return
        }
        if (value.startsWith("http", ignoreCase = true) || value.startsWith("magnet:", ignoreCase = true)) {
            viewModel.createTask(value)
        }
    }

    @Suppress("DEPRECATION")
    private fun requestLegacyStoragePermission() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQUEST_STORAGE)
        }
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
        const val REQUEST_STORAGE = 101
    }
}
