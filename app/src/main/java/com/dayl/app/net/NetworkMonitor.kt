package com.dayl.app.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities

/** 默认网络可用性与 WiFi 状态监听。 */
class NetworkMonitor(context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    @Volatile
    var available: Boolean = true
        private set

    @Volatile
    var onWifi: Boolean = true
        private set

    var onLost: (() -> Unit)? = null
    var onAvailable: (() -> Unit)? = null

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val was = available
            available = true
            onWifi = cm?.getNetworkCapabilities(network)?.let {
                it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            } ?: onWifi
            if (!was) onAvailable?.invoke()
        }

        override fun onLost(network: Network) {
            available = false
            onLost?.invoke()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            val becameWifi = wifi && !onWifi
            onWifi = wifi
            if (becameWifi) onAvailable?.invoke()
        }
    }

    fun start() {
        val active = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(active)
        available = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
    }

    fun stop() {
        runCatching { cm?.unregisterNetworkCallback(callback) }
    }
}