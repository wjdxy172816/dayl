package com.dayl.app.net

import com.dayl.core.settings.ProxySettings
import com.dayl.core.settings.ProxyType
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

object HttpClients {

    fun build(proxy: ProxySettings): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        if (proxy.usable) {
            val type = if (proxy.type == ProxyType.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
            builder.proxy(Proxy(type, InetSocketAddress(proxy.host, proxy.port)))
            if (proxy.type == ProxyType.HTTP && proxy.username.isNotBlank()) {
                builder.proxyAuthenticator { _, response ->
                    response.request.newBuilder()
                        .header("Proxy-Authorization", Credentials.basic(proxy.username, proxy.password))
                        .build()
                }
            }
        }
        return builder.build()
    }
}