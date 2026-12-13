package com.dayl.app.ui

import androidx.compose.runtime.Composable

/**
 * 轻量版没有嗅探页面：入口隐藏，此占位不会被渲染。
 */
@Composable
fun SniffRoute(
    onDownload: (url: String, headersJson: String) -> Unit,
    onMessage: (String) -> Unit
) = Unit