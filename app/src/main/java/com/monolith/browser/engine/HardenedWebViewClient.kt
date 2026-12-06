package com.monolith.browser.engine

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

class HardenedWebViewClient(
    private val profileProvider: () -> BrowserProfile,
    private val securityLevelProvider: () -> SecurityLevel,
    private val trackerBlockingProvider: () -> Boolean,
    private val isolator: ProfileStorageIsolator,
    private val onUrlChanged: (String) -> Unit,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onTrackerBlocked: () -> Unit
) : WebViewClient() {

    private val okHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val rawUrl = request.url.toString()
        val level = securityLevelProvider()

        // Enforce HTTPS-only in Paranoid mode
        if (level == SecurityLevel.PARANOID && rawUrl.startsWith("http://", ignoreCase = true)) {
            val upgraded = "https://" + rawUrl.removePrefix("http://")
            view.loadUrl(upgraded)
            return true
        }

        // Strip tracking query parameters in Safer and Paranoid modes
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
        val profile = profileProvider()

        // Block mixed/insecure HTTP in Paranoid mode
        if (level == SecurityLevel.PARANOID && scheme == "http") {
            return emptyResponse()
        }

        // Tracker & Ad domain blocking
        if (trackerBlockingProvider() && TrackingBlocker.isTrackerHost(uri.host)) {
            onTrackerBlocked()
            return emptyResponse()
        }

        // Block remote web fonts in Paranoid mode
        if (level == SecurityLevel.PARANOID &&
            TrackingBlocker.isRemoteFont(url, request.requestHeaders["Accept"])
        ) {
            return emptyResponse()
        }

        // Only proxy GET requests via OkHttp to inject spoofed HTTP headers cleanly
        if (!request.method.equals("GET", ignoreCase = true)) {
            return null
        }

        return runCatching {
            val reqBuilder = Request.Builder().url(url)
            request.requestHeaders.forEach { (k, v) ->
                if (!k.equals("User-Agent", true) && !k.equals("Accept-Language", true)) {
                    reqBuilder.header(k, v)
                }
            }
            reqBuilder.header("User-Agent", profile.resolvedUserAgent)
            reqBuilder.header("Accept-Language", profile.acceptLanguage)

            val cookie = CookieManager.getInstance().getCookie(url)
            if (!cookie.isNullOrBlank()) {
                reqBuilder.header("Cookie", cookie)
            }

            val response = okHttpClient.newCall(reqBuilder.build()).execute()
            val body = response.body ?: return null

            // Sync Set-Cookie headers back into WebView CookieManager
            val cm = CookieManager.getInstance()
            response.headers("Set-Cookie").forEach { setCookie ->
                cm.setCookie(url, setCookie)
            }

            val contentType = response.header("Content-Type") ?: "text/html; charset=utf-8"
            val mimeType = contentType.substringBefore(";").trim()
            val charset = contentType.substringAfter("charset=", "utf-8").substringBefore(";").trim()

            val responseHeaders = mutableMapOf<String, String>()
            for (i in 0 until response.headers.size) {
                responseHeaders[response.headers.name(i)] = response.headers.value(i)
            }

            WebResourceResponse(
                mimeType,
                charset,
                response.code,
                response.message.ifBlank { "OK" },
                responseHeaders,
                body.byteStream()
            )
        }.getOrNull()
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
