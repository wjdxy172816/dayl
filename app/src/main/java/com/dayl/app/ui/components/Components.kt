package com.dayl.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.model.TaskUi
import com.dayl.app.ui.ErrorGuide
import com.dayl.core.ui.theme.DaylPalette
import com.dayl.core.ui.theme.NumTextStyle
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus

data class TypeVisual(val icon: Int, val label: String, val fg: Color, val bg: Color)

fun typeVisual(type: DownloadType): TypeVisual = when (type) {
    DownloadType.HTTP -> TypeVisual(R.drawable.ic_link, "直链", DaylPalette.Brand, DaylPalette.BrandLight)
    DownloadType.TORRENT -> TypeVisual(R.drawable.ic_magnet, "BT/磁力", DaylPalette.Bt, DaylPalette.BtLight)
    DownloadType.SNIFF -> TypeVisual(R.drawable.ic_play, "视频嗅探", DaylPalette.Sniff, DaylPalette.SniffLight)
    DownloadType.NATIVE -> TypeVisual(R.drawable.ic_eye, "站点解析", DaylPalette.Sniff, DaylPalette.SniffLight)
}

data class StatusVisual(val label: String, val fg: Color, val bg: Color)

fun statusVisual(status: TaskStatus): StatusVisual = when (status) {
    TaskStatus.WAITING -> StatusVisual("等待", DaylPalette.Sub, Color(0xFFEEF1F5))
    TaskStatus.WAITING_NETWORK -> StatusVisual("等待网络", DaylPalette.Sub, Color(0xFFEEF1F5))
    TaskStatus.PARSING -> StatusVisual("解析中", DaylPalette.Brand, DaylPalette.BrandLight)
    TaskStatus.DOWNLOADING -> StatusVisual("下载中", DaylPalette.Brand, DaylPalette.BrandLight)
    TaskStatus.PAUSED -> StatusVisual("已暂停", DaylPalette.Amber, DaylPalette.AmberLight)
    TaskStatus.VERIFYING -> StatusVisual("校验中", DaylPalette.Bt, DaylPalette.BtLight)
    TaskStatus.COMPLETED -> StatusVisual("已完成", DaylPalette.Green, DaylPalette.GreenLight)
    TaskStatus.FAILED -> StatusVisual("失败", DaylPalette.Red, DaylPalette.RedLight)
}

fun barTint(status: TaskStatus): Color = when (status) {
    TaskStatus.PARSING, TaskStatus.DOWNLOADING -> DaylPalette.Brand
    TaskStatus.VERIFYING -> DaylPalette.Bt
    TaskStatus.FAILED -> DaylPalette.Red
    else -> DaylPalette.GreenBright
}

@Composable
fun ProgressBar(
    progress: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val fraction by animateFloatAsState(
        targetValue = (progress.coerceIn(0, 100) / 100f),
        label = "progress"
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(DaylPalette.Track)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(tint)
        )
    }
}

@Composable
fun Chip(text: String, fg: Color, bg: Color, fontSize: Int = 10) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(text, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
fun StatusChip(status: TaskStatus) {
    val visual = statusVisual(status)
    Chip(visual.label, visual.fg, visual.bg)
}

@Composable
fun MiniButton(
    text: String,
    iconRes: Int? = null,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentColor = when {
        !enabled -> DaylPalette.Mute
        primary -> Color.White
        else -> DaylPalette.Ink2
    }
    Row(
        modifier
            .heightIn(min = 28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) DaylPalette.Brand else DaylPalette.Card)
            .border(1.dp, if (primary) DaylPalette.Brand else DaylPalette.Line, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (iconRes != null) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(13.dp), tint = contentColor)
        }
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = contentColor)
    }
}

private fun TaskUi.metaText(): String = when (status) {
    TaskStatus.PARSING -> "正在解析站点地址…"
    TaskStatus.DOWNLOADING -> when {
        sizeUnknown -> "已下载 $downloadedLabel · $speedLabel"
        speedLabel.isBlank() -> "已下载 $downloadedLabel / $sizeLabel"
        else -> "$speedLabel · 剩余 $etaLabel"
    }
    TaskStatus.VERIFYING -> "正在合并 / 写入下载目录…"
    TaskStatus.COMPLETED -> "✓ 已存至下载目录"
    TaskStatus.FAILED -> errorMessage() + " · 点击重试"
    TaskStatus.PAUSED -> "已暂停 · 已下载 $downloadedLabel"
    TaskStatus.WAITING -> "排队中"
    TaskStatus.WAITING_NETWORK -> "等待 WiFi 网络 · 点击继续"
    else -> "等待网络"
}

private fun TaskUi.errorMessage(): String = ErrorGuide.of(errorLabel).title
private fun TaskUi.metaColor(): Color = when (status) {
    TaskStatus.COMPLETED -> DaylPalette.Green
    TaskStatus.FAILED -> DaylPalette.Red
    else -> DaylPalette.Sub
}

@Composable
fun TaskCard(
    task: TaskUi,
    onOpen: () -> Unit,
    onOpenFile: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onOpenFiles: (() -> Unit)? = null
) {
    val type = typeVisual(task.type)
    val status = statusVisual(task.status)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DaylPalette.Card)
            .border(1.dp, DaylPalette.Line, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(type.bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(type.icon), contentDescription = null, modifier = Modifier.size(16.dp), tint = type.fg)
            }
            Text(
                task.name,
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("${task.progress}%", style = NumTextStyle, color = DaylPalette.Ink2)
        }

        Spacer(Modifier.height(7.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                task.metaText(),
                modifier = Modifier.weight(1f),
                fontSize = 11.5.sp,
                color = task.metaColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            StatusChip(task.status)
        }

        Spacer(Modifier.height(8.dp))
        ProgressBar(task.progress, barTint(task.status))
        if (onOpenFiles != null) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenFiles() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("共 ${task.torrentFiles.size} 个文件", fontSize = 11.sp, color = DaylPalette.Sub)
                Spacer(Modifier.weight(1f))
                Text("查看每个文件 ›", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Brand)
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(type.label, status.fg, status.bg)
            Spacer(Modifier.weight(1f))
            when (task.status) {
                TaskStatus.PARSING, TaskStatus.DOWNLOADING -> MiniButton("暂停", R.drawable.ic_pause, onClick = onToggle)
                TaskStatus.PAUSED, TaskStatus.WAITING, TaskStatus.FAILED, TaskStatus.WAITING_NETWORK ->
                    MiniButton("继续", R.drawable.ic_play, primary = true, onClick = onToggle)
                TaskStatus.VERIFYING -> MiniButton("校验中", R.drawable.ic_check, enabled = false) {}
                else -> MiniButton("打开", R.drawable.ic_eye) { onOpenFile() }
            }
            MiniButton("", R.drawable.ic_trash, danger = true, onClick = onDelete)
        }
    }
}

data class TaskEntryAction(
    val iconRes: Int,
    val label: String,
    val fg: Color,
    val bg: Color,
    val onClick: () -> Unit
)

@Composable
fun TaskEntryGroup(actions: List<TaskEntryAction>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DaylPalette.Card)
            .border(1.dp, DaylPalette.Line, RoundedCornerShape(12.dp))
    ) {
        actions.forEach { action ->
            Column(
                Modifier
                    .weight(1f)
                    .clickable(onClick = action.onClick)
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(action.bg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(action.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = action.fg
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    action.label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = DaylPalette.Ink2,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

enum class BannerKind { WARN, INFO, ERROR }

@Composable
fun BannerBox(kind: BannerKind, text: String, onClose: () -> Unit) {
    val (bg, line, fg, icon) = when (kind) {
        BannerKind.WARN -> listOf(DaylPalette.AmberLight, Color(0xFFF6DFAB), Color(0xFF7B341E), R.drawable.ic_wifi)
        BannerKind.INFO -> listOf(DaylPalette.BrandLight, Color(0xFFCFE0F4), Color(0xFF2A4365), R.drawable.ic_info)
        BannerKind.ERROR -> listOf(DaylPalette.RedLight, Color(0xFFFED7D7), Color(0xFF9B2C2C), R.drawable.ic_warn)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(bg as Color)
            .border(1.dp, line as Color, RoundedCornerShape(11.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(painterResource(icon as Int), contentDescription = null, modifier = Modifier.size(16.dp), tint = fg as Color)
        Text(text, Modifier.weight(1f), fontSize = 12.2.sp, color = fg, lineHeight = 19.sp)
        Text("×", Modifier.clickable(onClick = onClose), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = 0.6f))
    }
}

@Composable
fun EmptyState(iconRes: Int, title: String, lines: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp, vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(DaylPalette.Card)
                .border(1.dp, DaylPalette.Line, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(36.dp), tint = DaylPalette.Mute)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink2)
        Spacer(Modifier.height(6.dp))
        Text(lines, fontSize = 12.5.sp, color = DaylPalette.Sub, lineHeight = 21.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            MiniButton(actionText, R.drawable.ic_plus, primary = true, onClick = onAction)
        }
    }
}

@Composable
fun SectionHeader(title: String, count: Int? = null) {
    Row(
        Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Sub)
        if (count != null) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE8ECF2))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
            ) {
                Text("$count", fontSize = 10.5.sp, color = DaylPalette.Sub)
            }
        }
    }
}

@Composable
fun DaylToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val offset by animateDpAsState(if (checked) 17.dp else 0.dp, label = "toggle")
    val bg by animateColorAsState(if (checked) DaylPalette.GreenBright else Color(0xFFCBD5E0), label = "toggleBg")
    Box(
        Modifier
            .width(40.dp)
            .height(23.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable { onChange(!checked) }
            .padding(2.dp)
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .size(19.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun SettingRow(
    iconRes: Int,
    iconFg: Color = DaylPalette.Brand,
    iconBg: Color = DaylPalette.BrandLight,
    title: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(16.dp), tint = iconFg)
        }
        Text(title, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink2)
        trailing()
    }
}

@Composable
fun GroupCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(DaylPalette.Card)
            .border(1.dp, DaylPalette.Line, RoundedCornerShape(13.dp))
    ) { content() }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, Modifier.width(96.dp), fontSize = 12.5.sp, color = DaylPalette.Sub)
        Text(value, Modifier.weight(1f), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = DaylPalette.Ink2)
    }
}
