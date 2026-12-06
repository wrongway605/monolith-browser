package com.monolith.browser.engine

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.CookieVaultDao
import com.monolith.browser.data.ProfileCookieEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import kotlin.coroutines.resume

class ProfileStorageIsolator(
    private val cookieVaultDao: CookieVaultDao
) {
    private val visitedOrigins = ConcurrentHashMap.newKeySet<String>()
    private val directExecutor = Executor { command -> command.run() }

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
        // 1. Snapshot outgoing cookies if persistent
        if (outgoing != null && !outgoing.isBurner) {
            snapshotCookies(outgoing.id)
        }

        // 2. Wipe active WebView storage, cookies, and caches
        wipeActiveSession(webView)

        // 3. Apply or clear WebView-level proxy routing before restoring session
        applyProxyForProfile(incoming)

        // 4. Restore incoming profile's isolated cookies if persistent
        if (!incoming.isBurner) {
            restoreCookies(incoming.id)
        }
    }

    suspend fun applyProxyForProfile(profile: BrowserProfile) {
        withContext(Dispatchers.Main) {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                return@withContext
            }
            val controller = ProxyController.getInstance()
            if (profile.hasValidProxy) {
                val proxyRule = "${profile.resolvedProxyProtocol.scheme}://${profile.proxyHost.trim()}:${profile.proxyPort}"
                val proxyConfig = runCatching {
                    ProxyConfig.Builder()
                        .addProxyRule(proxyRule)
                        .build()
                }.getOrNull() ?: return@withContext

                suspendCancellableCoroutine { cont ->
                    runCatching {
                        controller.setProxyOverride(proxyConfig, directExecutor) {
                            if (cont.isActive) cont.resume(Unit)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            } else {
                clearProxyOnMain(controller)
            }
        }
    }

    suspend fun clearProxy() {
        withContext(Dispatchers.Main) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                clearProxyOnMain(ProxyController.getInstance())
            }
        }
    }

    private suspend fun clearProxyOnMain(controller: ProxyController) {
        suspendCancellableCoroutine { cont ->
            runCatching {
                controller.clearProxyOverride(directExecutor) {
                    if (cont.isActive) cont.resume(Unit)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    suspend fun burnProfileData(profile: BrowserProfile?, webView: WebView?) {
        wipeActiveSession(webView)
        if (profile != null) {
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

    suspend fun wipeActiveSession(webView: WebView?) {
        visitedOrigins.clear()
        withContext(Dispatchers.Main) {
            val cm = CookieManager.getInstance()
            suspendCancellableCoroutine { cont ->
                cm.removeAllCookies {
                    cm.flush()
                    if (cont.isActive) cont.resume(Unit)
                }
            }
            WebStorage.getInstance().deleteAllData()
            webView?.apply {
                clearCache(true)
                clearHistory()
                clearFormData()
            }
        }
    }
}
