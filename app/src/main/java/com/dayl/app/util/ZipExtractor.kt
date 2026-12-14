package com.dayl.app.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.util.zip.ZipInputStream

/**
 * 把下载目录里的 zip 解压到 Download/<zip 名>/ 下。
 * - content:// 走 ContentResolver；file:// 或普通路径走 File。
 * - Android 10+ 逐条目写入 MediaStore，9 及以下写公共下载目录。
 * - 拒绝 "../" 路径穿越（zip slip）。
 */
object ZipExtractor {

    private const val TAG = "ZipExtractor"

    data class Result(val files: Int, val target: String)

    fun extract(context: Context, path: String?, onStatus: (String) -> Unit = {}): Result? {
        if (path.isNullOrBlank()) return null
        val displayName = displayName(context, path) ?: "archive.zip"
        val folder = displayName.removeSuffix(".zip").removeSuffix(".ZIP").ifBlank { "archive" }

        onStatus("正在解压…")
        return runCatching {
            openInput(context, path)?.use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    var count = 0
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = entry.name.replace('\\', '/')
                        if (name.isBlank() || name.startsWith("/") || name.split('/').any { it == ".." }) {
                            zip.closeEntry()
                            continue
                        }
                        if (entry.isDirectory) {
                            zip.closeEntry()
                            continue
                        }
                        writeEntry(context, folder, name, zip)
                        count++
                        zip.closeEntry()
                    }
                    Result(count, "Download/$folder")
                }
            } ?: throw IllegalStateException("无法打开压缩包")
        }.onFailure {
            Log.w(TAG, "extract failed", it)
        }.getOrNull()
    }

    private fun writeEntry(context: Context, folder: String, entryName: String, zip: ZipInputStream) {
        val relativeDir = entryName.substringBeforeLast('/', "")
        val fileName = entryName.substringAfterLast('/')
        if (fileName.isBlank()) return

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val base = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                if (relativeDir.isEmpty()) folder else "$folder/$relativeDir"
            )
            base.mkdirs()
            File(base, fileName).outputStream().use { zip.copyTo(it) }
            return
        }

        val relativePath = listOf(Environment.DIRECTORY_DOWNLOADS, folder, relativeDir)
            .filter { it.isNotBlank() }
            .joinToString("/")
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeOf(fileName))
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { output -> zip.copyTo(output) }
            ?: run {
                resolver.delete(uri, null, null)
                return
            }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }

    private fun openInput(context: Context, path: String) = runCatching {
        if (path.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(path))
        } else {
            val file = if (path.startsWith("Download/")) {
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), path.removePrefix("Download/"))
            } else {
                File(path)
            }
            file.inputStream()
        }
    }.getOrNull()

    private fun displayName(context: Context, path: String): String? =
        if (path.startsWith("content://")) {
            runCatching {
                context.contentResolver.query(Uri.parse(path), arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
        } else {
            File(path).name
        }

    private fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        "json" -> "application/json"
        "html", "htm" -> "text/html"
        else -> "application/octet-stream"
    }
}