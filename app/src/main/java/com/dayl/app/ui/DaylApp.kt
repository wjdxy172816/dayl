package com.dayl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dayl.app.AppContainer

private enum class Tab(val label: String, val glyph: String) {
    TASKS("任务", "↓"),
    NEW("新建", "+"),
    SETTINGS("设置", "≡")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaylApp(container: AppContainer) {
    var tab by rememberSaveable { mutableStateOf(Tab.TASKS) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("极速Download") }) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Text(item.glyph) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (tab) {
                Tab.TASKS -> StatusScreen(
                    title = "任务列表",
                    lines = listOf(
                        "M1 在这里渲染下载任务卡片",
                        "六态：等待 / 下载中 / 暂停 / 校验 / 完成 / 失败",
                        "已注册引擎：${container.engines.all.joinToString { it.type.name }}"
                    )
                )

                Tab.NEW -> StatusScreen(
                    title = "新建任务",
                    lines = listOf(
                        "直链：http / https",
                        "种子：magnet: 或 .torrent",
                        "网页：m3u8 / mpd 嗅探"
                    )
                )

                Tab.SETTINGS -> StatusScreen(
                    title = "设置",
                    lines = listOf(
                        "并发数 / 限速",
                        "代理：HTTP / SOCKS5",
                        "存储目录与校验策略"
                    )
                )
            }
        }
    }
}

@Composable
private fun StatusScreen(title: String, lines: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        lines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
        Card {
            Column(Modifier.padding(16.dp)) {
                Text("骨架状态", fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(4.dp))
                Text(
                    text = "Gradle + AGP 9.5.3 + Compose 已就绪",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}