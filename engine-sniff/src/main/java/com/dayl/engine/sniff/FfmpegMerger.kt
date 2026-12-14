package com.dayl.engine.sniff

import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

/**
 * 用 ffmpeg 做本地合并/重封装（不联网，分片仍由 Kotlin 侧下载）。
 * - TS 分片：concat 解复用器 + -c copy
 * - fMP4：先拼接 init + m4s，再 remux 成普通 MP4
 */
object FfmpegMerger {

    private const val TAG = "FfmpegMerger"

    fun mergeTs(parts: List<File>, dir: File, output: File): Boolean {
        if (parts.isEmpty()) return false
        val list = File(dir, "concat_list.txt")
        list.writeText(parts.joinToString("") { "file '${escape(it.absolutePath)}'\n" })

        val command = "-hide_banner -y -f concat -safe 0 -i '${escape(list.absolutePath)}' " +
            "-map 0 -c copy -movflags +faststart '${escape(output.absolutePath)}'"
        return run(command, output)
    }

    /** 通用转换：m3u8 / ts / 其他容器 -> mp4（流复制，不重编码）。 */
    fun toMp4(input: File, output: File): Boolean {
        val command = "-hide_banner -y -i '${escape(input.absolutePath)}' " +
            "-map 0 -c copy -movflags +faststart '${escape(output.absolutePath)}'"
        return run(command, output)
    }

    /** DASH 双轨合并：视频 + 音频 -> mp4。 */
    fun mergePair(video: File, audio: File, output: File): Boolean {
        val command = "-hide_banner -y -i '${escape(video.absolutePath)}' -i '${escape(audio.absolutePath)}' " +
            "-map 0:v:0 -map 1:a:0 -c copy -movflags +faststart '${escape(output.absolutePath)}'"
        return run(command, output)
    }

    fun remux(input: File, output: File): Boolean {
        val command = "-hide_banner -y -i '${escape(input.absolutePath)}' " +
            "-map 0 -c copy -movflags +faststart '${escape(output.absolutePath)}'"
        return run(command, output)
    }

    private fun run(command: String, output: File): Boolean {
        return runCatching {
            val session = FFmpegKit.execute(command)
            val success = ReturnCode.isSuccess(session.returnCode) && output.exists() && output.length() > 0
            Log.d(TAG, "ffmpeg ${if (success) "ok" else "failed"}: ${session.returnCode} ${session.failStackTrace ?: ""}")
            if (!success && output.exists()) output.delete()
            success
        }.getOrElse {
            Log.w(TAG, "ffmpeg exception", it)
            false
        }
    }

    private fun escape(path: String): String = path.replace("'", "'\\''")
}