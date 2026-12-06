package com.monolith.browser.engine

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.CookieVaultDao
import com.monolith.browser.data.ProfileCookieEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class ProfileStorageIsolator(
    private val cookieVaultDao: CookieVaultDao
) {
    private val visitedOrigins = ConcurrentHashMap.newKeySet<String>()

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
        // 1. Persist outgoing profile's cookies if not a burner
        if (outgoing != null && !outgoing.isBurner) {
            snapshotCookies(outgoing.id)
        }

        // 2. Wipe active WebView storage & cookies completely
        wipeActiveSession(webView)

        // 3. Restore incoming profile's isolated cookies if not a burner
        if (!incoming.isBurner) {
            restoreCookies(incoming.id)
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
