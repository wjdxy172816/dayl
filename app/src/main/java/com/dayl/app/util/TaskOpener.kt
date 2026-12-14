package com.dayl.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

enum class OpenResult { OPENED, DIRECTORY, MISSING }

object TaskOpener {

    fun open(context: Context, path: String?): OpenResult {
        if (path.isNullOrBlank()) return OpenResult.MISSING

        if (path.startsWith("content://")) {
            val uri = Uri.parse(path)
            val mime = context.contentResolver.getType(uri) ?: "*/*"
            return launch(context, Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime))
        }

        val file = resolve(path)
        if (!file.exists()) return OpenResult.MISSING
        if (file.isDirectory) {
            openDirectory(context, file)
            return OpenResult.DIRECTORY
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeOf(file.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return launch(context, intent)
    }

    /** 尽量解析出真实绝对路径（content:// 查 MediaStore 的 relative_path + display_name）。 */
    fun absolutePath(context: Context, path: String?): String {
        if (path.isNullOrBlank()) return ""
        if (path.startsWith("content://")) {
            val resolved = runCatching {
                context.contentResolver.query(
                    Uri.parse(path),
                    arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME),
                    null, null, null
                )?.use {
                    if (it.moveToFirst()) {
                        val relative = it.getString(0) ?: ""
                        val name = it.getString(1) ?: ""
                        "/storage/emulated/0/$relative$name"
                    } else null
                }
            }.getOrNull()
            return resolved ?: path
        }
        return resolve(path).absolutePath
    }

    fun displayPath(path: String?): String {
        if (path.isNullOrBlank()) return ""
        if (path.startsWith("content://")) return path
        return resolve(path).absolutePath
    }

    private fun openDirectory(context: Context, dir: File) {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
        val absolute = dir.absolutePath
        if (!absolute.startsWith(downloads)) return

        val relative = absolute.removePrefix(downloads).trimStart('/')
        val documentId = "primary:Download" + if (relative.isEmpty()) "" else "/$relative"
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", documentId)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "vnd.android.document/directory")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun resolve(path: String): File {
        if (path.startsWith("file://")) return File(Uri.parse(path).path ?: path)
        if (path.startsWith("Download/")) {
            return File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), path.removePrefix("Download/"))
        }
        return File(path)
    }

    private fun launch(context: Context, intent: Intent): OpenResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            OpenResult.OPENED
        }.getOrElse { OpenResult.MISSING }
    }

    private fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "pdf" -> "application/pdf"
        "apk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        "srt" -> "application/x-subrip"
        else -> "*/*"
    }
}