package com.monolith.browser.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID
import kotlin.random.Random

enum class SecurityLevel(
    val title: String,
    val subtitle: String
) {
    STANDARD(
        title = "Standard",
        subtitle = "JS enabled with full profile fingerprint spoofing."
    ),
    SAFER(
        title = "Safer",
        subtitle = "Blocks 3P cookies, disables WebRTC, strips tracking params."
    ),
    PARANOID(
        title = "Paranoid",
        subtitle = "No JavaScript, HTTPS-only, blocks remote fonts, auto-wipes."
    )
}

enum class UserAgentPreset(
    val label: String,
    val userAgent: String,
    val platform: String,
    val webGlVendor: String,
    val webGlRenderer: String
) {
    ANDROID_CHROME(
        label = "Android Chrome",
        userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36",
        platform = "Linux armv8l",
        webGlVendor = "Qualcomm",
        webGlRenderer = "Adreno (TM) 740"
    ),
    WINDOWS_CHROME(
        label = "Windows Chrome",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        platform = "Win32",
        webGlVendor = "Google Inc. (NVIDIA)",
        webGlRenderer = "ANGLE (NVIDIA, NVIDIA GeForce RTX 3060 Direct3D11 vs_5_0 ps_5_0)"
    ),
    IPHONE_SAFARI(
        label = "iPhone Safari",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1",
        platform = "iPhone",
        webGlVendor = "Apple Inc.",
        webGlRenderer = "Apple GPU"
    ),
    CUSTOM(
        label = "Custom",
        userAgent = "",
        platform = "Linux armv8l",
        webGlVendor = "Google Inc.",
        webGlRenderer = "ANGLE (Generic Renderer)"
    )
}

enum class RegionPreset(
    val displayName: String,
    val isoCode: String,
    val timezoneId: String,
    val utcOffsetMinutes: Int,
    val primaryLocale: String,
    val acceptLanguage: String,
    val latitude: Double,
    val longitude: Double
) {
    GERMANY("Germany", "DE", "Europe/Berlin", 60, "de-DE", "de-DE,de;q=0.9,en;q=0.8", 52.5200, 13.4050),
    USA("United States", "US", "America/New_York", -300, "en-US", "en-US,en;q=0.9", 40.7128, -74.0060),
    UK("United Kingdom", "UK", "Europe/London", 0, "en-GB", "en-GB,en;q=0.9", 51.5074, -0.1278),
    NETHERLANDS("Netherlands", "NL", "Europe/Amsterdam", 60, "nl-NL", "nl-NL,nl;q=0.9,en;q=0.8", 52.3676, 4.9041),
    JAPAN("Japan", "JP", "Asia/Tokyo", 540, "ja-JP", "ja-JP,ja;q=0.9,en;q=0.8", 35.6762, 139.6503),
    CUSTOM("Custom", "XX", "UTC", 0, "en-US", "en-US,en;q=0.9", 0.0, 0.0)
}

@Entity(tableName = "browser_profiles")
data class BrowserProfile(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isoCode: String,
    val categoryTag: String,
    val notes: String = "",
    val regionPresetName: String = RegionPreset.GERMANY.name,
    val timezoneId: String,
    val utcOffsetMinutes: Int,
    val primaryLocale: String,
    val acceptLanguage: String,
    val userAgentPresetName: String = UserAgentPreset.ANDROID_CHROME.name,
    val customUserAgent: String = "",
    val platform: String = UserAgentPreset.ANDROID_CHROME.platform,
    val hardwareConcurrency: Int = 8,
    val deviceMemory: Int = 8,
    val canvasSeed: Long = Random.nextLong(100_000L, 999_999_999L),
    val latitude: Double,
    val longitude: Double,
    val isBurner: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val resolvedUserAgent: String
        get() = if (userAgentPresetName == UserAgentPreset.CUSTOM.name && customUserAgent.isNotBlank()) {
            customUserAgent
        } else {
            runCatching { UserAgentPreset.valueOf(userAgentPresetName).userAgent }
                .getOrDefault(UserAgentPreset.ANDROID_CHROME.userAgent)
        }

    val resolvedUaPreset: UserAgentPreset
        get() = runCatching { UserAgentPreset.valueOf(userAgentPresetName) }
            .getOrDefault(UserAgentPreset.ANDROID_CHROME)

    companion object {
        fun fromPreset(
            name: String,
            categoryTag: String,
            region: RegionPreset,
            uaPreset: UserAgentPreset = UserAgentPreset.ANDROID_CHROME,
            notes: String = "",
            isBurner: Boolean = false
        ): BrowserProfile = BrowserProfile(
            name = name,
            isoCode = region.isoCode,
            categoryTag = categoryTag,
            notes = notes,
            regionPresetName = region.name,
            timezoneId = region.timezoneId,
            utcOffsetMinutes = region.utcOffsetMinutes,
            primaryLocale = region.primaryLocale,
            acceptLanguage = region.acceptLanguage,
            userAgentPresetName = uaPreset.name,
            platform = uaPreset.platform,
            hardwareConcurrency = listOf(4, 6, 8, 12).random(),
            deviceMemory = listOf(4, 8).random(),
            canvasSeed = Random.nextLong(100_000L, 999_999_999L),
            latitude = region.latitude,
            longitude = region.longitude,
            isBurner = isBurner
        )

        fun createRandomBurner(): BrowserProfile {
            val regions = listOf(
                RegionPreset.GERMANY,
                RegionPreset.USA,
                RegionPreset.UK,
                RegionPreset.NETHERLANDS,
                RegionPreset.JAPAN
            )
            val uas = listOf(
                UserAgentPreset.ANDROID_CHROME,
                UserAgentPreset.WINDOWS_CHROME,
                UserAgentPreset.IPHONE_SAFARI
            )
            val region = regions.random()
            val ua = uas.random()
            val shortId = UUID.randomUUID().toString().take(4).uppercase()
            return fromPreset(
                name = "Burner-$shortId",
                categoryTag = "Burner",
                region = region,
                uaPreset = ua,
                notes = "Ephemeral randomized session. Wiped immediately on exit.",
                isBurner = true
            )
        }
    }
}

@Entity(
    tableName = "profile_cookies",
    primaryKeys = ["profileId", "origin"]
)
data class ProfileCookieEntity(
    val profileId: String,
    val origin: String,
    val cookieHeader: String,
    val updatedAt: Long = System.currentTimeMillis()
)
