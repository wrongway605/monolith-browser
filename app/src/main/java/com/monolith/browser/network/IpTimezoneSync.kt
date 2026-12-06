package com.monolith.browser.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

data class IpSyncResult(
    val ip: String,
    val timezoneId: String,
    val countryCode: String,
    val suggestedLocale: String
)

object IpTimezoneSync {

    private val countryToLocale = mapOf(
        "US" to "en-US",
        "GB" to "en-GB",
        "DE" to "de-DE",
        "NL" to "nl-NL",
        "FR" to "fr-FR",
        "RU" to "ru-RU",
        "KZ" to "ru-KZ",
        "TR" to "tr-TR",
        "JP" to "ja-JP",
        "SG" to "en-SG",
        "FI" to "fi-FI",
        "SE" to "sv-SE",
        "CH" to "de-CH"
    )

    suspend fun fetchForProfile(
        proxyConfig: ProfileProxyConfig,
        localBridgePort: Int = -1
    ): Result<IpSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val clientBuilder = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)

            when (proxyConfig.mode) {
                ProxyMode.TOR_ORBOT -> {
                    clientBuilder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", 9050)))
                }
                ProxyMode.CUSTOM_PROXY -> {
                    if (proxyConfig.type == ProxyType.SOCKS5 && localBridgePort > 0) {
                        clientBuilder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localBridgePort)))
                    } else {
                        val type = if (proxyConfig.type == ProxyType.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
                        clientBuilder.proxy(Proxy(type, InetSocketAddress(proxyConfig.host, proxyConfig.port)))
                    }
                }
                ProxyMode.DIRECT -> Unit
            }

            val client = clientBuilder.build()
            val request = Request.Builder()
                .url("https://ipwho.is/")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body?.string() ?: error("Empty response")
                val json = JSONObject(body)
                if (!json.optBoolean("success", false)) {
                    error(json.optString("message", "GeoIP lookup failed"))
                }

                val ip = json.optString("ip", "")
                val countryCode = json.optString("country_code", "US")
                val tzObj = json.optJSONObject("timezone")
                val timezoneId = tzObj?.optString("id", "UTC") ?: "UTC"
                val locale = countryToLocale[countryCode] ?: "en-US"

                IpSyncResult(
                    ip = ip,
                    timezoneId = timezoneId,
                    countryCode = countryCode,
                    suggestedLocale = locale
                )
            }
        }
    }
}
