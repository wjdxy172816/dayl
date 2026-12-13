package com.dayl.app.ui

import androidx.compose.runtime.Composable
import com.dayl.app.ui.screens.SniffScreen

@Composable
fun SniffRoute(
    onDownload: (url: String, headersJson: String) -> Unit,
    onMessage: (String) -> Unit
) {
    SniffScreen(onDownload = onDownload, onMessage = onMessage)
}