package com.dayl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.DaylToggle
import com.dayl.app.ui.components.GroupCard
import com.dayl.app.ui.components.SettingRow
import com.dayl.app.ui.state.AppState
import com.dayl.app.ui.state.Scene
import com.dayl.core.ui.theme.DaylPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(state: AppState) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        GroupCard {
            SettingRow(R.drawable.ic_down, title = "同时下载任务数", trailing = {
                Text("${state.maxConcurrent} 个", fontSize = 11.5.sp, color = DaylPalette.Sub)
            })
            Divider()
            SettingRow(R.drawable.ic_wifi, title = "仅在 WiFi 下载", trailing = {
                DaylToggle(state.wifiOnly) {
                    state.wifiOnly = it
                    state.showToast(if (it) "已开启：仅 WiFi 下载" else "已关闭：仅 WiFi 下载")
                }
            })
            Divider()
            SettingRow(R.drawable.ic_refresh, title = "后台续传", trailing = {
                DaylToggle(state.backgroundResume) {
                    state.backgroundResume = it
                    state.showToast(if (it) "已开启：后台续传" else "已关闭：后台续传")
                }
            })
        }

        Spacer(Modifier.height(14.dp))

        GroupCard {
            SettingRow(R.drawable.ic_file, DaylPalette.Green, DaylPalette.GreenLight, "用户协议", onClick = {
                state.showToast("用户协议：仅下载您有权下载的内容")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_shield, DaylPalette.Green, DaylPalette.GreenLight, "隐私政策", onClick = {
                state.showToast("隐私政策：最小必要权限")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_warn, DaylPalette.Red, DaylPalette.RedLight, "侵权举报", onClick = {
                state.showToast("侵权举报入口已打开")
            }) { Arrow() }
        }

        Spacer(Modifier.height(14.dp))

        GroupCard {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
                Text("演示场景（临时）", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink2)
                Text("用于验收六种状态，M1 接入真实任务后移除", fontSize = 11.sp, color = DaylPalette.Sub)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Scene.entries.forEach { scene ->
                        val selected = state.scene == scene
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) DaylPalette.BrandLight else DaylPalette.Card)
                                .border(1.dp, if (selected) DaylPalette.Brand else DaylPalette.Line, RoundedCornerShape(9.dp))
                                .clickable {
                                    state.applyScene(scene)
                                    state.showToast("场景：${scene.label}")
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                scene.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) DaylPalette.Brand else DaylPalette.Ink2
                            )
                        }
                    }
                }
            }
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
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 53.dp)
            .height(1.dp)
            .background(DaylPalette.Line2)
    )
}

@Composable
private fun Arrow() {
    Icon(painterResource(R.drawable.ic_arrow), contentDescription = null, modifier = Modifier.size(16.dp), tint = DaylPalette.Mute)
}