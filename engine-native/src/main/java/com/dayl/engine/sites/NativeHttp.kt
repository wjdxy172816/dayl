package com.dayl.engine.sites

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

object NativeHttp {

    fun client(
        proxyHost: String? = null,
        proxyPort: Int = 0,
        userAgent: String = NativeConfig.CHROME_UA,
        http1Only: Boolean = false
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .apply {
                if (http1Only) protocols(listOf(Protocol.HTTP_1_1))
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .cookieJar(WebViewCookieJar)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", userAgent)
                        .build()
                )
            }
        if (!proxyHost.isNullOrBlank() && proxyPort > 0) {
            builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort)))
        }
        return builder.build()
    }
}

/** 内存 CookieJar，并与 WebView 的 CookieManager 双向同步（B 站登录态）。 */
object WebViewCookieJar : CookieJar {

    private val cookies = mutableListOf<Cookie>()

    override fun saveFromResponse(url: HttpUrl, list: List<Cookie>) {
        synchronized(cookies) {
            list.forEach { cookie ->
                cookies.removeAll {
                    it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path
                }
                cookies.add(cookie)
            }
        }
        runCatching {
            list.forEach { CookieManager.getInstance().setCookie(url.toString(), it.toString()) }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val stored = synchronized(cookies) { cookies.filter { it.matches(url) } }
        if (stored.isNotEmpty()) return stored

        val header = runCatching { CookieManager.getInstance().getCookie(url.toString()) }.getOrNull()
            ?: return emptyList()
        return header.split(';').mapNotNull { part ->
            val name = part.substringBefore('=', "").trim()
            val value = part.substringAfter('=', "").trim()
            if (name.isEmpty() || value.isEmpty()) null
            else runCatching {
                Cookie.Builder().name(name).value(value).domain(url.host).path("/").build()
            }.getOrNull()
        }
    }

    fun cookieHeader(url: String): String =
        runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
}