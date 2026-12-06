package com.monolith.browser.engine

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.CookieVaultDao
import com.monolith.browser.data.ProfileCookieEntity
import com.monolith.browser.network.ProfileProxyConfig
import com.monolith.browser.network.ProxyMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class ProfileStorageIsolator(
    private val cookieVaultDao: CookieVaultDao
) {
    private val visitedOrigins = ConcurrentHashMap.newKeySet<String>()

    private fun isMultiProfileSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    fun recordVisitedOrigin(origin: String) {
        if (origin.startsWith("http://") || origin.startsWith("https://")) {
            visitedOrigins.add(origin)
        }
    }

    suspend fun switchProfile(
        outgoing: BrowserProfile?,
        incoming: BrowserProfile,
        webView: WebView?
    ) {
        if (isMultiProfileSupported()) {
            // Нативные контейнеры ProfileStore уже изолированы друг от друга:
            // сжигаем только уходящий Burner, затем применяем прокси нового профиля.
            if (outgoing != null && outgoing.isBurner) {
                burnProfileData(outgoing, webView)
            }
            visitedOrigins.clear()
            applyProxyForProfile(incoming)
            return
        }

        // Фоллбек для старых версий WebView без MULTI_PROFILE
        if (outgoing != null && !outgoing.isBurner) {
            snapshotCookies(outgoing.id)
        }
        wipeActiveSession(webView)
        applyProxyForProfile(incoming)
        if (!incoming.isBurner) {
            restoreCookies(incoming.id)
        }
    }

    suspend fun applyProxyForProfile(profile: BrowserProfile) {
        applyProxyConfig(profile.toProxyConfig())
    }

    suspend fun clearProxy() {
        applyProxyConfig(ProfileProxyConfig(mode = ProxyMode.DIRECT))
    }

    private suspend fun applyProxyConfig(config: ProfileProxyConfig) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    WebViewHardening.applyProxy(config) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
    }

    suspend fun burnProfileData(profile: BrowserProfile?, webView: WebView?) {
        wipeActiveSession(webView, profile?.id)
        if (profile != null) {
            withContext(Dispatchers.Main) {
                runCatching { WebViewHardening.deleteNativeProfile(profile.id) }
            }
            withContext(Dispatchers.IO) {
                cookieVaultDao.clearCookiesForProfile(profile.id)
            }
        }
    }

    private suspend fun snapshotCookies(profileId: String) {
        val cm = CookieManager.getInstance()
        val entities = visitedOrigins.mapNotNull { origin ->
            val raw = cm.getCookie(origin)
            if (!raw.isNullOrBlank()) {
                ProfileCookieEntity(profileId = profileId, origin = origin, cookieHeader = raw)
            } else null
        }
        if (entities.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                cookieVaultDao.upsertAll(entities)
            }
        }
    }

    private suspend fun restoreCookies(profileId: String) {
        val saved = withContext(Dispatchers.IO) {
            cookieVaultDao.getCookiesForProfile(profileId)
        }
        withContext(Dispatchers.Main) {
            val cm = CookieManager.getInstance()
            saved.forEach { entity ->
                entity.cookieHeader.split(";").forEach { cookiePair ->
                    val trimmed = cookiePair.trim()
                    if (trimmed.isNotEmpty()) {
                        cm.setCookie(entity.origin, trimmed)
                    }
                }
                visitedOrigins.add(entity.origin)
            }
            cm.flush()
        }
    }

    suspend fun wipeActiveSession(webView: WebView?, profileId: String? = null) {
        visitedOrigins.clear()
        withContext(Dispatchers.Main) {
            val nativeProfile = if (profileId != null && isMultiProfileSupported()) {
                runCatching {
                    ProfileStore.getInstance().getProfile("monolith_$profileId")
                }.getOrNull()
            } else {
                null
            }

            val cm = nativeProfile?.cookieManager ?: CookieManager.getInstance()
            suspendCancellableCoroutine { cont ->
                cm.removeAllCookies {
                    cm.flush()
                    if (cont.isActive) cont.resume(Unit)
                }
            }

            val storage = nativeProfile?.webStorage ?: WebStorage.getInstance()
            storage.deleteAllData()

            webView?.apply {
                clearCache(true)
                clearHistory()
                clearFormData()
            }
        }
    }
}
