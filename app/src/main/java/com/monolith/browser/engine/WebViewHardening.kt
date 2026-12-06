package com.monolith.browser.engine

import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.monolith.browser.network.LocalSocksBridge
import com.monolith.browser.network.ProfileProxyConfig
import com.monolith.browser.network.ProxyMode
import com.monolith.browser.network.ProxyType
import java.util.concurrent.Executors

object WebViewHardening {
    private val proxyExecutor = Executors.newSingleThreadExecutor()
    private val socksBridge = LocalSocksBridge()

    /**
     * 1. Подключает нативный контейнер ProfileStore (Chromium 119+).
     * Возвращает true, если сработала нативная изоляция, иначе нужен фоллбек.
     */
    fun applyNativeProfile(webView: WebView, profileId: String): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            return false
        }
        val safeName = "monolith_$profileId"
        ProfileStore.getInstance().getOrCreateProfile(safeName)
        WebViewCompat.setProfile(webView, safeName)
        return true
    }

    /**
     * Удаление нативного профиля (для Burner-сессий и Panic Wipe).
     */
    fun deleteNativeProfile(profileId: String) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            ProfileStore.getInstance().deleteProfile("monolith_$profileId")
        }
    }

    /**
     * 2. Полностью скрывает заголовок X-Requested-With (имя пакета приложения).
     */
    fun stripRequestedWithHeader(webView: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(
                webView.settings,
                emptySet()
            )
        }
    }

    /**
     * 3. Применяет прокси или Tor через ProxyController без поломки TLS.
     */
    fun applyProxy(config: ProfileProxyConfig, onApplied: () -> Unit = {}) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            onApplied()
            return
        }

        val controller = ProxyController.getInstance()

        if (config.mode == ProxyMode.DIRECT) {
            socksBridge.stop()
            controller.clearProxyOverride(proxyExecutor, onApplied)
            return
        }

        val effectiveConfig = if (config.mode == ProxyMode.TOR_ORBOT) {
            ProfileProxyConfig.torOrbot()
        } else {
            config
        }

        val proxyUrl = when {
            effectiveConfig.type == ProxyType.SOCKS5 && effectiveConfig.username.isNotEmpty() -> {
                val port = socksBridge.start(effectiveConfig)
                "http://127.0.0.1:$port"
            }
            effectiveConfig.type == ProxyType.SOCKS5 -> {
                socksBridge.stop()
                "socks5://${effectiveConfig.host}:${effectiveConfig.port}"
            }
            else -> {
                socksBridge.stop()
                "http://${effectiveConfig.host}:${effectiveConfig.port}"
            }
        }

        val proxyConfig = ProxyConfig.Builder()
            .addProxyRule(proxyUrl)
            .addBypassRule("<local>")
            .build()

        controller.setProxyOverride(proxyConfig, proxyExecutor, onApplied)
    }

    fun shutdown() {
        socksBridge.stop()
    }
}
