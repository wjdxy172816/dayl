package com.dayl.app.export

import android.content.ContentResolver
import android.content.ContentUris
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

    /** 种子任务通常是目录（多文件），按原目录结构导出到 Download/<torrent>/ 下。 */
    fun exportDirectory(context: Context, dir: File, rootName: String = dir.name): String? {
        if (!dir.isDirectory) return null
        val safeRoot = sanitizeSegment(rootName)
        var exported = 0
        dir.walkTopDown().filter { it.isFile }.forEach { file ->
            val parent = file.relativeTo(dir).parentFile?.path?.replace('\\', '/') ?: ""
            val relativeDir = parent.removePrefix(rootName).trimStart('/')
            // 拒绝路径穿越、空名和非法字符
            if (!isSafeRelative(relativeDir) || !isSafeSegment(file.name)) {
                Log.w(TAG, "skip unsafe entry: $relativeDir/${file.name}")
                return@forEach
            }
            if (exportFile(context, file, safeRoot, relativeDir) != null) exported++
        }
        return if (exported > 0) "${Environment.DIRECTORY_DOWNLOADS}/$safeRoot" else null
    }

    /** 清理本应用残留的 IS_PENDING 条目（进程被杀后常见）。 */
    fun cleanupPending(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val resolver = context.contentResolver
            val ids = mutableListOf<Long>()
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.IS_PENDING} = 1",
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) ids.add(cursor.getLong(0))
            }
            ids.forEach { id ->
                resolver.delete(
                    ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id),
                    null,
                    null
                )
            }
            if (ids.isNotEmpty()) Log.d(TAG, "cleanupPending removed ${ids.size}")
        }.onFailure { Log.w(TAG, "cleanupPending failed", it) }
    }

    private fun sanitizeSegment(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().ifBlank { "download" }

    private fun isSafeSegment(name: String): Boolean {
        if (name.isBlank() || name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\')) return false
        return name.none { it.code < 0x20 }
    }

    private fun isSafeRelative(path: String): Boolean {
        if (path.startsWith("/")) return false
        if (path.isEmpty()) return true
        return path.split('/').all { isSafeSegment(it) }
    }

    private fun exportFile(context: Context, source: File, rootName: String, relativeDir: String): String? {
        val parts = listOf(Environment.DIRECTORY_DOWNLOADS, rootName, relativeDir)
            .filter { it.isNotBlank() }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val targetDir = File(Environment.getExternalStoragePublicDirectory(parts.first()), parts.drop(1).joinToString("/"))
            targetDir.mkdirs()
            source.copyTo(File(targetDir, source.name), overwrite = true)
            source.delete()
            return targetDir.absolutePath
        }

        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(source.name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
        return writeQ(context, source, source.name, mime, parts.joinToString("/"))
    }

    /**
     * 写入 MediaStore：同名同目录已存在时复用并覆盖，避免系统自动生成 (1)(2)(3)。
     */
    private fun writeQ(context: Context, source: File, name: String, mime: String, relativePath: String): String? {
        val resolver = context.contentResolver
        val normalizedPath = if (relativePath.endsWith("/")) relativePath else "$relativePath/"

        val existing = findExisting(resolver, name, normalizedPath)
        if (existing != null) {
            resolver.openOutputStream(existing)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: return null
            source.delete()
            return existing.toString()
        }

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, normalizedPath)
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

    private fun findExisting(resolver: ContentResolver, name: String, relativePath: String): android.net.Uri? =
        try {
            val cursor = resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
                "${MediaStore.Downloads.RELATIVE_PATH} = ? AND (${MediaStore.Downloads.DISPLAY_NAME} = ? OR ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?)",
                arrayOf(relativePath, name, "$name (%"),
                null
            )
            cursor?.use { c ->
                val suffix = Regex("^${Regex.escape(name)} \\(\\d+\\)$")
                var fallback: Long? = null
                while (c.moveToNext()) {
                    val display = c.getString(1) ?: continue
                    if (display == name) {
                        Log.d(TAG, "findExisting exact name=$name path=$relativePath")
                        return ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0))
                    }
                    if (suffix.matches(display) && fallback == null) {
                        fallback = c.getLong(0)
                    }
                }
                fallback?.let {
                    Log.d(TAG, "findExisting reuse $name path=$relativePath")
                    return ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, it)
                }
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "findExisting failed name=$name path=$relativePath", e)
            null
        }
    private fun exportQ(context: Context, source: File, name: String, mime: String): String? =
        writeQ(context, source, name, mime, Environment.DIRECTORY_DOWNLOADS)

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