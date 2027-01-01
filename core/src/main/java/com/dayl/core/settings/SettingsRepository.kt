package com.dayl.core.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "dayl_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsStore.data.map { prefs ->
        AppSettings(
            wifiOnly = prefs[KEY_WIFI_ONLY] ?: true,
            backgroundResume = prefs[KEY_BACKGROUND_RESUME] ?: true,
            maxConcurrent = (prefs[KEY_MAX_CONCURRENT] ?: 3).coerceIn(1, 5),
            downloadLimitKb = (prefs[KEY_DOWNLOAD_LIMIT] ?: 0).coerceAtLeast(0),
            themeMode = ThemeMode.fromStored(prefs[KEY_THEME_MODE]),
            proxy = ProxySettings(
                enabled = prefs[KEY_PROXY_ENABLED] ?: false,
                type = runCatching { ProxyType.valueOf(prefs[KEY_PROXY_TYPE] ?: ProxyType.HTTP.name) }
                    .getOrDefault(ProxyType.HTTP),
                host = prefs[KEY_PROXY_HOST] ?: "",
                port = prefs[KEY_PROXY_PORT] ?: 0,
                username = prefs[KEY_PROXY_USER] ?: "",
                password = prefs[KEY_PROXY_PASS] ?: ""
            )
        )
    }

    suspend fun setWifiOnly(value: Boolean) = context.settingsStore.edit { it[KEY_WIFI_ONLY] = value }

    suspend fun setBackgroundResume(value: Boolean) =
        context.settingsStore.edit { it[KEY_BACKGROUND_RESUME] = value }

    suspend fun setMaxConcurrent(value: Int) =
        context.settingsStore.edit { it[KEY_MAX_CONCURRENT] = value.coerceIn(1, 5) }

    suspend fun setDownloadLimitKb(value: Int) =
        context.settingsStore.edit { it[KEY_DOWNLOAD_LIMIT] = value.coerceAtLeast(0) }

    suspend fun setThemeMode(value: ThemeMode) =
        context.settingsStore.edit { it[KEY_THEME_MODE] = value.name }

    suspend fun setProxy(proxy: ProxySettings) = context.settingsStore.edit { prefs ->
        prefs[KEY_PROXY_ENABLED] = proxy.enabled
        prefs[KEY_PROXY_TYPE] = proxy.type.name
        prefs[KEY_PROXY_HOST] = proxy.host
        prefs[KEY_PROXY_PORT] = proxy.port
        prefs[KEY_PROXY_USER] = proxy.username
        prefs[KEY_PROXY_PASS] = proxy.password
    }

    private companion object {
        val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val KEY_BACKGROUND_RESUME = booleanPreferencesKey("background_resume")
        val KEY_MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val KEY_DOWNLOAD_LIMIT = intPreferencesKey("download_limit_kb")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
        val KEY_PROXY_TYPE = stringPreferencesKey("proxy_type")
        val KEY_PROXY_HOST = stringPreferencesKey("proxy_host")
        val KEY_PROXY_PORT = intPreferencesKey("proxy_port")
        val KEY_PROXY_USER = stringPreferencesKey("proxy_username")
        val KEY_PROXY_PASS = stringPreferencesKey("proxy_password")
    }
}
