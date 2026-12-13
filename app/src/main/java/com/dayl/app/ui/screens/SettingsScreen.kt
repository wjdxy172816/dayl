package com.dayl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.DaylToggle
import com.dayl.app.ui.components.GroupCard
import com.dayl.app.ui.components.SettingRow
import com.dayl.core.ui.theme.DaylPalette

@Composable
fun SettingsScreen(
    wifiOnly: Boolean,
    backgroundResume: Boolean,
    onWifiChange: (Boolean) -> Unit,
    onResumeChange: (Boolean) -> Unit,
    onMessage: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        GroupCard {
            SettingRow(R.drawable.ic_down, title = "同时下载任务数", trailing = {
                Text("3 个", fontSize = 11.5.sp, color = DaylPalette.Sub)
            })
            Divider()
            SettingRow(R.drawable.ic_wifi, title = "仅在 WiFi 下载", trailing = {
                DaylToggle(wifiOnly) {
                    onWifiChange(it)
                    onMessage(if (it) "已开启：仅 WiFi 下载" else "已关闭：仅 WiFi 下载")
                }
            })
            Divider()
            SettingRow(R.drawable.ic_refresh, title = "后台续传", trailing = {
                DaylToggle(backgroundResume) {
                    onResumeChange(it)
                    onMessage(if (it) "已开启：后台续传" else "已关闭：后台续传")
                }
            })
        }

        Spacer(Modifier.height(14.dp))

        GroupCard {
            SettingRow(R.drawable.ic_file, DaylPalette.Green, DaylPalette.GreenLight, "用户协议", onClick = {
                onMessage("用户协议：仅下载您有权下载的内容")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_shield, DaylPalette.Green, DaylPalette.GreenLight, "隐私政策", onClick = {
                onMessage("隐私政策：最小必要权限")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_warn, DaylPalette.Red, DaylPalette.RedLight, "侵权举报", onClick = {
                onMessage("侵权举报入口已打开")
            }) { Arrow() }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "极速Download v1.0 · 下载管理器",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 11.sp,
            color = DaylPalette.Mute,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun Divider() {
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 53.dp)
            .height(1.dp)
            .background(DaylPalette.Line2)
    )
}

@Composable
private fun Arrow() {
    androidx.compose.material3.Icon(
        painterResource(R.drawable.ic_arrow),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = DaylPalette.Mute
    )
}