package com.dayl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.Chip
import com.dayl.app.ui.components.MiniButton
import com.dayl.app.ui.components.typeVisual
import com.dayl.app.ui.state.AppState
import com.dayl.app.ui.state.Screen
import com.dayl.app.ui.state.Tab
import com.dayl.core.ui.theme.DaylPalette
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.LinkDetector

@Composable
fun NewTaskScreen(state: AppState) {
    var link by rememberSaveable { mutableStateOf("") }
    val detected = LinkDetector.detect(link)

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Text("下载链接", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink2)
        Spacer(Modifier.height(7.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(DaylPalette.Card)
                .border(1.5.dp, DaylPalette.Line, RoundedCornerShape(11.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            if (link.isEmpty()) {
                Text("粘贴 http / https / magnet…", fontSize = 13.sp, color = DaylPalette.Mute)
            }
            BasicTextField(
                value = link,
                onValueChange = { link = it },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = DaylPalette.Ink),
                cursorBrush = SolidColor(DaylPalette.Brand),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (link.isNotBlank()) {
                when (detected) {
                    DownloadType.HTTP -> { val v = typeVisual(DownloadType.HTTP); Chip("HTTP/HTTPS 直链", v.fg, v.bg) }
                    DownloadType.TORRENT -> { val v = typeVisual(DownloadType.TORRENT); Chip("BT / 磁力", v.fg, v.bg) }
                    DownloadType.SNIFF -> { val v = typeVisual(DownloadType.SNIFF); Chip("视频流 · 走嗅探", v.fg, v.bg) }
                    null -> {
                        Chip("无法识别的链接", DaylPalette.Red, DaylPalette.RedLight)
                        Text("请检查链接格式", fontSize = 11.5.sp, color = DaylPalette.Red)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DaylPalette.Brand)
                .clickable {
                    when {
                        link.isBlank() -> state.showToast("请先粘贴下载链接")
                        detected == null -> state.showToast("无法识别的链接格式")
                        detected == DownloadType.TORRENT && !state.btReady -> state.showBtSheet = true
                        else -> {
                            val name = link.trimEnd('/').substringAfterLast('/').take(28).ifBlank { "新下载任务" }
                            state.addTask(detected, name, "计算中…")
                            state.tab = Tab.TASKS
                            state.screen = Screen.Home
                            state.showToast("已创建下载任务")
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text("开始下载", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = DaylPalette.Card)
        }

        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(1.dp).background(DaylPalette.Line))
            Text("其他方式", fontSize = 11.5.sp, color = DaylPalette.Mute)
            Box(Modifier.weight(1f).height(1.dp).background(DaylPalette.Line))
        }
        Spacer(Modifier.height(14.dp))

        WayRow(R.drawable.ic_magnet, DaylPalette.Bt, DaylPalette.BtLight, "从文件导入 .torrent") {
            state.showBtSheet = true
        }
        Spacer(Modifier.height(9.dp))
        WayRow(R.drawable.ic_eye, DaylPalette.Sniff, DaylPalette.SniffLight, "打开页面嗅探视频") {
            state.screen = Screen.Sniff
        }

        Spacer(Modifier.height(20.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(DaylPalette.AmberLight)
                .border(1.dp, androidx.compose.ui.graphics.Color(0xFFF6DFAB), RoundedCornerShape(11.dp))
                .padding(horizontal = 13.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(painterResource(R.drawable.ic_warn), contentDescription = null, modifier = Modifier.size(15.dp), tint = androidx.compose.ui.graphics.Color(0xFF7B341E))
            Text(
                "仅下载您有权获取的内容\n不破解 DRM / 不下载付费内容",
                fontSize = 11.5.sp,
                color = androidx.compose.ui.graphics.Color(0xFF7B341E),
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun WayRow(iconRes: Int, fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color, title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(DaylPalette.Card)
            .border(1.dp, DaylPalette.Line, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(17.dp), tint = fg)
        }
        Text(title, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = DaylPalette.Ink2)
        Icon(painterResource(R.drawable.ic_arrow), contentDescription = null, modifier = Modifier.size(16.dp), tint = DaylPalette.Mute)
    }
}