package com.monolith.browser.engine

import android.net.Uri

object TrackingBlocker {

    private val blockedHosts = setOf(
        "doubleclick.net",
        "google-analytics.com",
        "googletagmanager.com",
        "googlesyndication.com",
        "googleadservices.com",
        "connect.facebook.net",
        "facebook.com/tr",
        "analytics.tiktok.com",
        "ads.twitter.com",
        "mc.yandex.ru",
        "hotjar.com",
        "mixpanel.com",
        "segment.io",
        "amplitude.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "scorecardresearch.com",
        "quantserve.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com"
    )

    private val trackingParams = setOf(
        "fbclid", "yclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid",
        "igshid", "si", "ref_src", "_hsenc", "_hsmi"
    )

    private val fontExtensions = setOf(".woff", ".woff2", ".ttf", ".otf", ".eot")

    fun isTrackerHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val normalized = host.lowercase()
        return blockedHosts.any { blocked ->
            normalized == blocked || normalized.endsWith(".$blocked")
        }
    }

    fun isRemoteFont(url: String, acceptHeader: String?): Boolean {
        val lowerPath = Uri.parse(url).path?.lowercase().orEmpty()
        if (fontExtensions.any { lowerPath.endsWith(it) }) return true
        return acceptHeader?.contains("font/", ignoreCase = true) == true
    }

    fun stripTrackingParameters(rawUrl: String): String {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return rawUrl
        val queryNames = uri.queryParameterNames
        if (queryNames.isEmpty()) return rawUrl

        val hasTracking = queryNames.any { name ->
            val lower = name.lowercase()
            lower.startsWith("utm_") || lower in trackingParams
        }
        if (!hasTracking) return rawUrl

        val builder = uri.buildUpon().clearQuery()
        for (name in queryNames) {
            val lower = name.lowercase()
            if (!lower.startsWith("utm_") && lower !in trackingParams) {
                uri.getQueryParameters(name).forEach { value ->
                    builder.appendQueryParameter(name, value)
                }
            }
        }
        return builder.build().toString()
    }
}
