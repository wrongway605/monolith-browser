package com.monolith.browser.engine

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import java.io.ByteArrayInputStream

class HardenedWebViewClient(
    private val profileProvider: () -> BrowserProfile,
    private val securityLevelProvider: () -> SecurityLevel,
    private val trackerBlockingProvider: () -> Boolean,
    private val isolator: ProfileStorageIsolator,
    private val onUrlChanged: (String) -> Unit,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onTrackerBlocked: () -> Unit
) : WebViewClient() {

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    override fun onReceivedHttpAuthRequest(
        view: WebView?,
        handler: HttpAuthHandler?,
        host: String?,
        realm: String?
    ) {
        val profile = profileProvider()
        if (profile.hasValidProxy && profile.proxyUsername.isNotBlank()) {
            handler?.proceed(profile.proxyUsername, profile.proxyPassword)
        } else {
            super.onReceivedHttpAuthRequest(view, handler, host, realm)
        }
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val rawUrl = request.url.toString()
        val level = securityLevelProvider()

        if (level == SecurityLevel.PARANOID && rawUrl.startsWith("http://", ignoreCase = true)) {
            view.loadUrl("https://" + rawUrl.removePrefix("http://"))
            return true
        }

        if (level == SecurityLevel.SAFER || level == SecurityLevel.PARANOID) {
            val cleaned = TrackingBlocker.stripTrackingParameters(rawUrl)
            if (cleaned != rawUrl) {
                view.loadUrl(cleaned)
                return true
            }
        }
        return false
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val uri = request.url
        val url = uri.toString()
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null

        val level = securityLevelProvider()

        if (level == SecurityLevel.PARANOID && scheme == "http") {
            return emptyResponse()
        }

        if (trackerBlockingProvider() && TrackingBlocker.isTrackerHost(uri.host)) {
            onTrackerBlocked()
            return emptyResponse()
        }

        if (level == SecurityLevel.PARANOID &&
            TrackingBlocker.isRemoteFont(url, request.requestHeaders["Accept"])
        ) {
            return emptyResponse()
        }

        // Возвращаем null, чтобы WebView выполнял запрос нативно через BoringSSL (настоящий TLS JA3/JA4)
        return null
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onLoadingChanged(true)
        if (!url.isNullOrBlank()) {
            onUrlChanged(url)
            val uri = Uri.parse(url)
            if (uri.scheme != null && uri.host != null) {
                isolator.recordVisitedOrigin("${uri.scheme}://${uri.host}")
            }
        }
        val level = securityLevelProvider()
        if (level != SecurityLevel.PARANOID) {
            val script = FingerprintScriptBuilder.build(profileProvider(), level)
            view.evaluateJavascript(script, null)
        }
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        onLoadingChanged(false)
        if (!url.isNullOrBlank()) {
            onUrlChanged(url)
        }
    }
}
