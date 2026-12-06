package com.monolith.browser.engine

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.ProxyProtocol
import com.monolith.browser.data.SecurityLevel
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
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

    @Volatile private var cachedProxyKey: String? = null
    @Volatile private var cachedOkHttpClient: OkHttpClient? = null

    private fun getOkHttpClient(profile: BrowserProfile): OkHttpClient {
        val key = buildString {
            append(profile.hasValidProxy).append('|')
            append(profile.proxyProtocolName).append('|')
            append(profile.proxyHost.trim()).append('|')
            append(profile.proxyPort).append('|')
            append(profile.proxyUsername).append('|')
            append(profile.proxyPassword)
        }
        val existing = cachedOkHttpClient
        if (existing != null && cachedProxyKey == key) {
            return existing
        }

        return synchronized(this) {
            if (cachedOkHttpClient != null && cachedProxyKey == key) {
                return@synchronized cachedOkHttpClient!!
            }

            val builder = OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)

            if (profile.hasValidProxy) {
                val host = profile.proxyHost.trim()
                val port = profile.proxyPort
                val proxyType = when (profile.resolvedProxyProtocol) {
                    ProxyProtocol.SOCKS5 -> Proxy.Type.SOCKS
                    ProxyProtocol.HTTP -> Proxy.Type.HTTP
                }
                builder.proxy(Proxy(proxyType, InetSocketAddress(host, port)))

                val hasAuth = profile.proxyUsername.isNotBlank()
                if (hasAuth && profile.resolvedProxyProtocol == ProxyProtocol.HTTP) {
                    builder.proxyAuthenticator { _, response ->
                        if (response.request.header("Proxy-Authorization") != null) {
                            null
                        } else {
                            val credential = Credentials.basic(profile.proxyUsername, profile.proxyPassword)
                            response.request.newBuilder()
                                .header("Proxy-Authorization", credential)
                                .build()
                        }
                    }
                } else if (hasAuth && profile.resolvedProxyProtocol == ProxyProtocol.SOCKS5) {
                    val user = profile.proxyUsername
                    val pass = profile.proxyPassword.toCharArray()
                    Authenticator.setDefault(object : Authenticator() {
                        override fun getPasswordAuthentication(): PasswordAuthentication? {
                            return if (requestingHost.equals(host, ignoreCase = true) && requestingPort == port) {
                                PasswordAuthentication(user, pass)
                            } else {
                                null
                            }
                        }
                    })
                }
            } else {
                Authenticator.setDefault(null)
            }

            builder.build().also {
                cachedProxyKey = key
                cachedOkHttpClient = it
            }
        }
    }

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
        val profile = profileProvider()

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

        // Proxy GET requests through OkHttp to enforce consistent User-Agent & Sec-CH-UA headers
        if (!request.method.equals("GET", ignoreCase = true)) {
            return null
        }

        return runCatching {
            val device = profile.resolvedDevicePreset
            val reqBuilder = Request.Builder().url(url)

            request.requestHeaders.forEach { (k, v) ->
                val lower = k.lowercase()
                val shouldStrip = lower == "user-agent" ||
                    lower == "accept-language" ||
                    lower.startsWith("sec-ch-ua")
                if (!shouldStrip) {
                    reqBuilder.header(k, v)
                }
            }

            reqBuilder.header("User-Agent", profile.resolvedUserAgent)
            reqBuilder.header("Accept-Language", profile.acceptLanguage)
            reqBuilder.header("Sec-CH-UA", device.secChUa)
            reqBuilder.header("Sec-CH-UA-Mobile", "?1")
            reqBuilder.header("Sec-CH-UA-Platform", "\"Android\"")
            reqBuilder.header("Sec-CH-UA-Platform-Version", "\"${device.platformVersion}\"")
            reqBuilder.header("Sec-CH-UA-Model", "\"${device.model}\"")
            reqBuilder.header("Sec-CH-UA-Full-Version-List", device.secChUaFullVersionList)

            val cookie = CookieManager.getInstance().getCookie(url)
            if (!cookie.isNullOrBlank()) {
                reqBuilder.header("Cookie", cookie)
            }

            val response = getOkHttpClient(profile).newCall(reqBuilder.build()).execute()
            val body = response.body ?: return null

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
