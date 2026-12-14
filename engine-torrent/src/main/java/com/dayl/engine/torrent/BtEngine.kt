package com.dayl.engine.torrent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import java.io.File

/**
 * BitTorrent 引擎封装（libtorrent4j）。
 *
 * 对外只暴露 [Download]，避免 App 层直接依赖 libtorrent 类型。
 * - 磁力：fetchMagnet 取元数据（阻塞，放 IO），再 download。
 * - .torrent：调用方下载字节后交给 [open] 解码。
 * - 暂停/继续由 TorrentHandle 控制。
 */
class BtEngine {

    private var session: SessionManager? = null

    private fun session(): SessionManager =
        session ?: SessionManager().also { manager ->
            runCatching {
                val settings = manager.settings()
                settings.listenInterfaces("0.0.0.0:6881,[::]:6881")
                settings.connectionsLimit(200)
                settings.setEnableDht(true)
                settings.setEnableLsd(true)
                val upnp = org.libtorrent4j.swig.settings_pack.bool_types.enable_upnp.swigValue()
                val natpmp = org.libtorrent4j.swig.settings_pack.bool_types.enable_natpmp.swigValue()
                settings.setBoolean(upnp, true)
                settings.setBoolean(natpmp, true)
                manager.applySettings(settings)
            }
            manager.start()
            session = manager
        }

    suspend fun open(uri: String, torrentBytes: ByteArray?, saveDir: File): Download? =
        withContext(Dispatchers.IO) {
            saveDir.mkdirs()
            val decoded: TorrentInfo? = if (uri.startsWith("magnet:", ignoreCase = true)) {
                val data = runCatching { session().fetchMagnet(withTrackers(uri), MAGNET_TIMEOUT_SECONDS, saveDir) }.getOrNull()
                if (data == null || data.isEmpty()) null else runCatching { TorrentInfo.bdecode(data) }.getOrNull()
            } else {
                torrentBytes?.let { bytes -> runCatching { TorrentInfo.bdecode(bytes) }.getOrNull() }
            }
            val info = decoded ?: return@withContext null

            if (session().find(info.infoHash()) == null) {
                session().download(info, saveDir)
            }
            val handle = session().find(info.infoHash()) ?: return@withContext null
            handle.resume()
            Download(info, handle)
        }

    inner class Download(private val info: TorrentInfo, private val handle: TorrentHandle) {
        val name: String get() = info.name()
        val totalBytes: Long get() = info.totalSize()

        fun doneBytes(): Long = handle.status().totalWantedDone()

        /** 当前选中文件的总字节数；与 doneBytes 同口径，用于进度。 */
        fun wantedBytes(): Long = handle.status().totalWanted()
        fun speedBps(): Long = handle.status().downloadRate().toLong()
        fun fileProgress(): LongArray = runCatching { handle.fileProgress() }.getOrDefault(LongArray(0))
        fun isFinished(): Boolean = handle.status().let { it.isFinished || it.isSeeding }

        fun files(): List<Pair<String, Long>> {
            val storage = info.files()
            return (0 until storage.numFiles()).map { storage.fileName(it) to storage.fileSize(it) }
        }

        /** selected 为空表示全选；否则未选中的文件优先级置 IGNORE。 */
        fun applySelection(selected: Set<Int>) {
            val count = info.files().numFiles()
            if (count <= 0) return
            if (selected.isEmpty()) return
            val priorities = Array(count) { index ->
                if (index in selected) Priority.DEFAULT else Priority.IGNORE
            }
            runCatching { handle.prioritizeFiles(priorities) }
        }

        fun pause() = runCatching { handle.pause() }
        fun resume() = runCatching { handle.resume() }
        fun cancel() = runCatching { session?.remove(handle) }
    }

    /** 磁力若不自带 tracker，补几个公共 tracker，避免纯 DHT 长时间拿不到元数据。 */
    private fun withTrackers(magnet: String): String {
        if (magnet.contains("&tr=")) return magnet
        return magnet + TRACKERS
    }

    /**
     * 会话代理。type：0=不用，2=SOCKS5，3=HTTP，4=HTTP(带认证)，5=SOCKS5(带认证)。
     * 注意：libtorrent 的 UDP tracker/DHT 不走代理。
     */
    fun setProxy(type: Int, host: String, port: Int, username: String, password: String) {
        runCatching {
            val manager = session()
            val settings = manager.settings()
            settings.setInteger(
                org.libtorrent4j.swig.settings_pack.int_types.proxy_type.swigValue(), type
            )
            if (type != 0) {
                settings.setString(
                    org.libtorrent4j.swig.settings_pack.string_types.proxy_hostname.swigValue(), host
                )
                settings.setInteger(
                    org.libtorrent4j.swig.settings_pack.int_types.proxy_port.swigValue(), port
                )
                settings.setString(
                    org.libtorrent4j.swig.settings_pack.string_types.proxy_username.swigValue(), username
                )
                settings.setString(
                    org.libtorrent4j.swig.settings_pack.string_types.proxy_password.swigValue(), password
                )
            }
            manager.applySettings(settings)
        }
    }

    /** 下载/上传限速，单位 KB/s；0 表示不限。 */
    fun setRateLimit(downloadKb: Int, uploadKb: Int) {
        runCatching {
            session().downloadRateLimit(downloadKb.coerceAtLeast(0))
            session().uploadRateLimit(uploadKb.coerceAtLeast(0))
        }
    }

    fun shutdown() {
        runCatching { session?.stop() }
        session = null
    }

    private companion object {
        const val MAGNET_TIMEOUT_SECONDS = 90
        const val TRACKERS =
            "&tr=udp%3A%2F%2Ftracker.opentrackr.org%3A1337%2Fannounce" +
                "&tr=udp%3A%2F%2Fopen.demonii.com%3A1337%2Fannounce" +
                "&tr=udp%3A%2F%2Ftracker.openbittorrent.com%3A6969%2Fannounce" +
                "&tr=udp%3A%2F%2Fexodus.desync.com%3A6969%2Fannounce"
    }
}