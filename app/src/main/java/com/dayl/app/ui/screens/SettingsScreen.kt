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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.DaylToggle
import com.dayl.app.ui.components.GroupCard
import com.dayl.app.ui.components.SettingRow
import com.dayl.core.settings.AppSettings
import com.dayl.core.settings.ProxySettings
import com.dayl.core.settings.ProxyType
import com.dayl.core.settings.ThemeMode
import com.dayl.core.ui.theme.LocalDaylColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onWifiChange: (Boolean) -> Unit,
    onResumeChange: (Boolean) -> Unit,
    onMaxConcurrent: (Int) -> Unit,
    onSaveProxy: (ProxySettings) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDownloadLimit: (Int) -> Unit,
    onExportDiagnostics: () -> Unit,
    onMessage: (String) -> Unit
) {
    var showConcurrency by remember { mutableStateOf(false) }
    var showProxy by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showLimit by remember { mutableStateOf(false) }
    val colors = LocalDaylColors.current

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        GroupCard {
            SettingRow(R.drawable.ic_down, title = "同时下载任务数", onClick = { showConcurrency = true }, trailing = {
                Text("${settings.maxConcurrent} 个", fontSize = 11.5.sp, color = colors.Sub)
            })
            Divider()
            Divider()
            SettingRow(R.drawable.ic_down, title = "下载限速", onClick = { showLimit = true }, trailing = {
                Text(limitLabel(settings.downloadLimitKb), fontSize = 11.5.sp, color = colors.Sub)
            })
            SettingRow(R.drawable.ic_wifi, title = "仅在 WiFi 下载", trailing = {
                DaylToggle(settings.wifiOnly) {
                    onWifiChange(it)
                    onMessage(if (it) "已开启：仅 WiFi 下载" else "已关闭：仅 WiFi 下载")
                }
            })
            Divider()
            SettingRow(R.drawable.ic_refresh, title = "后台续传", trailing = {
                DaylToggle(settings.backgroundResume) {
                    onResumeChange(it)
                    onMessage(if (it) "已开启：后台续传" else "已关闭：后台续传")
                }
            })
        }

        Spacer(Modifier.height(14.dp))

        GroupCard {
            SettingRow(R.drawable.ic_link, title = "代理", onClick = { showProxy = true }, trailing = {
                Text(proxySummary(settings.proxy), fontSize = 11.5.sp, color = colors.Sub)
            })
            Divider()
            SettingRow(R.drawable.ic_appearance, title = "外观", onClick = { showTheme = true }, trailing = {
                Text(themeModeLabel(settings.themeMode), fontSize = 11.5.sp, color = colors.Sub)
            })
        }

        Spacer(Modifier.height(14.dp))

        GroupCard {
            SettingRow(R.drawable.ic_file, colors.Green, colors.GreenLight, "用户协议", onClick = {
                onMessage("用户协议：仅下载您有权下载的内容")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_shield, colors.Green, colors.GreenLight, "隐私政策", onClick = {
                onMessage("隐私政策：最小必要权限")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_warn, colors.Red, colors.RedLight, "侵权举报", onClick = {
                onMessage("侵权举报入口已打开")
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_file, colors.Green, colors.GreenLight, "开源许可", onClick = {
                showLicenses = true
            }) { Arrow() }
            Divider()
            SettingRow(R.drawable.ic_file, colors.Green, colors.GreenLight, "导出诊断", onClick = {
                onExportDiagnostics()
            }) { Arrow() }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "极速Download v1.0 · 下载管理器",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 11.sp,
            color = colors.Mute,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    if (showConcurrency) {
        AlertDialog(
            onDismissRequest = { showConcurrency = false },
            title = { Text("同时下载任务数") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..5).forEach { value ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (settings.maxConcurrent == value) colors.BrandLight else colors.Control)
                                .border(1.dp, if (settings.maxConcurrent == value) colors.Brand else colors.Line, RoundedCornerShape(9.dp))
                                .clickable {
                                    onMaxConcurrent(value)
                                    showConcurrency = false
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("$value", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.Ink2)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showConcurrency = false }) { Text("关闭") } }
        )
    }

    if (showLimit) {
        AlertDialog(
            onDismissRequest = { showLimit = false },
            title = { Text("下载限速") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 1024, 2048, 5120, 10240).forEach { value ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (settings.downloadLimitKb == value) colors.BrandLight else colors.Control)
                                .border(
                                    1.dp,
                                    if (settings.downloadLimitKb == value) colors.Brand else colors.Line,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    onDownloadLimit(value)
                                    showLimit = false
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(limitLabel(value), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.Ink2)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLimit = false }) { Text("关闭") } }
        )
    }

    if (showProxy) {
        ProxyDialog(
            initial = settings.proxy,
            onDismiss = { showProxy = false },
            onSave = {
                onSaveProxy(it)
                showProxy = false
            }
        )
    }

    if (showTheme) {
        ThemeModeDialog(
            selected = settings.themeMode,
            onDismiss = { showTheme = false },
            onSelect = {
                onThemeModeChange(it)
                showTheme = false
            }
        )
    }

    if (showLicenses) {
        val context = LocalContext.current
        val licenseText = remember {
            runCatching {
                context.assets.open("third_party_licenses.txt").bufferedReader().use { it.readText() }
            }.getOrDefault("许可文件缺失")
        }
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("开源许可") },
            text = {
                Box(
                    Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(licenseText, fontSize = 9.5.sp, lineHeight = 13.sp, color = colors.Sub)
                }
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("关闭") } }
        )
    }
}

@Composable
private fun ThemeModeDialog(
    selected: ThemeMode,
    onDismiss: () -> Unit,
    onSelect: (ThemeMode) -> Unit
) {
    val colors = LocalDaylColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("外观") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { item ->
                    val isSelected = selected == item
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) colors.BrandLight else colors.Control)
                            .border(1.dp, if (isSelected) colors.Brand else colors.Line, RoundedCornerShape(9.dp))
                            .clickable { onSelect(item) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            themeModeLabel(item),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) colors.Brand else colors.Ink2
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun ProxyDialog(initial: ProxySettings, onDismiss: () -> Unit, onSave: (ProxySettings) -> Unit) {
    val colors = LocalDaylColors.current
    var enabled by remember { mutableStateOf(initial.enabled) }
    var type by remember { mutableStateOf(initial.type) }
    var host by remember { mutableStateOf(initial.host) }
    var port by remember { mutableStateOf(if (initial.port > 0) initial.port.toString() else "") }
    var user by remember { mutableStateOf(initial.username) }
    var pass by remember { mutableStateOf(initial.password) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("代理设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("启用代理", Modifier.weight(1f), fontSize = 13.sp)
                    DaylToggle(enabled) { enabled = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyType.entries.forEach { item ->
                        val selected = type == item
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) colors.BrandLight else colors.Control)
                                .border(1.dp, if (selected) colors.Brand else colors.Line, RoundedCornerShape(9.dp))
                                .clickable { type = item }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(item.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) colors.Brand else colors.Ink2)
                        }
                    }
                }
                Field("主机", host) { host = it }
                Field("端口", port) { port = it.filter(Char::isDigit) }
                Field("用户名（可选）", user) { user = it }
                Field("密码（可选）", pass) { pass = it }
                Text(
                    "WebView 走系统代理，App 内代理只作用于下载请求。",
                    fontSize = 11.sp,
                    color = colors.Sub
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    ProxySettings(
                        enabled = enabled,
                        type = type,
                        host = host.trim(),
                        port = port.toIntOrNull() ?: 0,
                        username = user,
                        password = pass
                    )
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    val colors = LocalDaylColors.current
    Column {
        Text(label, fontSize = 11.5.sp, color = colors.Sub)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(colors.Control)
                .border(1.dp, colors.Line, RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 13.sp, color = colors.Ink),
                cursorBrush = SolidColor(colors.Brand),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun proxySummary(proxy: ProxySettings): String = when {
    !proxy.enabled -> "未启用"
    !proxy.usable -> "配置不完整"
    else -> "${proxy.type.name.lowercase()}://${proxy.host}:${proxy.port}"
}

@Composable
private fun Divider() {
    val colors = LocalDaylColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 53.dp)
            .height(1.dp)
            .background(colors.Line2)
    )
}

@Composable
private fun Arrow() {
    val colors = LocalDaylColors.current
    Icon(
        painterResource(R.drawable.ic_arrow),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = colors.Mute
    )
}

internal fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "日间"
    ThemeMode.DARK -> "夜间"
}

private fun limitLabel(kb: Int): String = when {
    kb <= 0 -> "不限"
    kb % 1024 == 0 -> "${kb / 1024} MB/s"
    else -> "$kb KB/s"
}
