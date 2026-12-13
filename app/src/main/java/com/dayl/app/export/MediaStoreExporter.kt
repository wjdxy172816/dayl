package com.dayl.app.export

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import java.io.File

/**
 * 下载完成后把文件放进系统下载目录，让"文件管理"里能找到。
 * Android 10+ 走 MediaStore；9 及以下走公共 Downloads 目录（需 WRITE_EXTERNAL_STORAGE）。
 * 失败时返回 null，调用方保留应用私有目录里的文件。
 */
object MediaStoreExporter {

    private const val TAG = "MediaStoreExporter"

    fun export(context: Context, source: File): String? {
        val name = source.name
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) exportQ(context, source, name, mime)
            else exportLegacy(context, source, name)
        } catch (e: Exception) {
            Log.w(TAG, "export failed", e)
            null
        }
    }

    private fun exportQ(context: Context, source: File, name: String, mime: String): String? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
        } ?: run {
            resolver.delete(uri, null, null)
            return null
        }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        source.delete()
        return uri.toString()
    }

    @Suppress("DEPRECATION")
    private fun exportLegacy(context: Context, source: File, name: String): String? {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists() && !dir.mkdirs()) return null
        val target = File(dir, name)
        source.copyTo(target, overwrite = true)
        source.delete()
        return target.absolutePath
    }
}