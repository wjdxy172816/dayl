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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.state.AppState
import com.dayl.app.ui.state.Screen
import com.dayl.app.ui.state.Tab
import com.dayl.core.ui.theme.DaylPalette
import com.dayl.engine.api.DownloadType

@Composable
fun SniffScreen(state: AppState) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(DaylPalette.Card)
                .border(1.dp, DaylPalette.Line, RoundedCornerShape(13.dp))
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF7F9FC))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(painterResource(R.drawable.ic_shield), contentDescription = null, modifier = Modifier.size(14.dp), tint = DaylPalette.Sub)
                Text(
                    "https://example-course.com/lesson/03",
                    modifier = Modifier.weight(1f),
                    fontSize = 11.5.sp,
                    color = DaylPalette.Sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("嗅探到 2 个视频", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = DaylPalette.Ink)
                Text("  仅点播 · 有权内容", fontSize = 11.sp, color = DaylPalette.Sub)
            }

            VideoItem(
                name = "数据结构 · 第03讲.mp4",
                meta = "1080P · 486 MB · m3u8",
                onDownload = {
                    state.addTask(DownloadType.SNIFF, "数据结构 · 第03讲.mp4", "486 MB")
                    state.tab = Tab.TASKS
                    state.screen = Screen.Home
                    state.showToast("已添加到下载任务")
                }
            )
            VideoItem(
                name = "算法导论 · 公开课.flv",
                meta = "720P · 212 MB · m3u8",
                onDownload = {
                    state.addTask(DownloadType.SNIFF, "算法导论 · 公开课.flv", "212 MB")
                    state.tab = Tab.TASKS
                    state.screen = Screen.Home
                    state.showToast("已添加到下载任务")
                }
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(DaylPalette.BrandLight)
                .border(1.dp, Color(0xFFCFE0F4), RoundedCornerShape(11.dp))
                .padding(horizontal = 13.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(painterResource(R.drawable.ic_info), contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF2A4365))
            Text(
                "仅处理您有合法访问权限的点播内容。加密流、直播流与付费内容不支持。",
                fontSize = 11.5.sp,
                color = Color(0xFF2A4365),
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun VideoItem(name: String, meta: String, onDownload: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier
                .width(62.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2C7A7B), Color(0xFF1A202C)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, fontSize = 11.sp, color = DaylPalette.Sub)
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, DaylPalette.Sniff, RoundedCornerShape(8.dp))
                .clickable(onClick = onDownload)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text("下载", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Sniff)
        }
    }
}