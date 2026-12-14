package com.dayl.app.export

import android.content.Context
import android.os.Build
import com.dayl.app.BuildConfig
import com.dayl.core.db.TaskEventEntity
import com.dayl.core.settings.AppSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 导出诊断文本：版本/设备/设置摘要 + 最近任务事件（不含密码）。 */
object DiagnosticsExporter {

    fun export(context: Context, settings: AppSettings, events: List<TaskEventEntity>): String? {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val body = buildString {
            appendLine("dayl diagnostics")
            appendLine("generated: ${formatter.format(Date())}")
            appendLine("version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine(
                "settings: wifiOnly=${settings.wifiOnly} backgroundResume=${settings.backgroundResume} " +
                    "maxConcurrent=${settings.maxConcurrent} downloadLimitKb=${settings.downloadLimitKb} " +
                    "proxy=${settings.proxy.enabled}/${settings.proxy.type}/${settings.proxy.host}:${settings.proxy.port}"
            )
            appendLine("events: ${events.size}")
            events.forEach { event ->
                appendLine(
                    "${formatter.format(Date(event.createdAt))} | ${event.kind} | task=${event.taskId} " +
                        "| ${event.taskName.take(60)} | ${event.code ?: ""} | ${event.message?.take(120) ?: ""}"
                )
            }
        }
        return runCatching {
            val file = File(context.cacheDir, "dayl-diagnostics-${System.currentTimeMillis()}.txt")
            file.writeText(body)
            MediaStoreExporter.export(context, file) ?: file.absolutePath
        }.getOrNull()
    }
}