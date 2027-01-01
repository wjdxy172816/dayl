package com.dayl.core.settings

enum class ProxyType { HTTP, SOCKS5 }

data class ProxySettings(
    val enabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = ""
) {
    val usable: Boolean get() = enabled && host.isNotBlank() && port in 1..65535
}

data class AppSettings(
    val wifiOnly: Boolean = true,
    val backgroundResume: Boolean = true,
    val maxConcurrent: Int = 3,
    val downloadLimitKb: Int = 0,
    val proxy: ProxySettings = ProxySettings(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)
