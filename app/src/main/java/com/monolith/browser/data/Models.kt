package com.monolith.browser.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.monolith.browser.network.ProfileProxyConfig
import com.monolith.browser.network.ProxyMode
import com.monolith.browser.network.ProxyType
import java.util.UUID
import kotlin.random.Random

enum class SecurityLevel(
    val title: String,
    val subtitle: String
) {
    STANDARD(
        title = "Standard",
        subtitle = "JS enabled, deep hardware spoofing & strict WebRTC block."
    ),
    SAFER(
        title = "Safer",
        subtitle = "Blocks 3P cookies, ServiceWorkers, tracking params & WebRTC."
    ),
    PARANOID(
        title = "Paranoid",
        subtitle = "No JavaScript, HTTPS-only, blocks remote fonts & SW, auto-wipes."
    )
}

enum class ProxyProtocol(
    val label: String,
    val scheme: String
) {
    SOCKS5("SOCKS5", "socks5"),
    HTTP("HTTP", "http"),
    TOR("Tor (Orbot)", "socks5")
}

/**
 * Internally consistent Android mobile hardware presets.
 * Chrome 110+ UA Reduction sends "Android 10; K" in the User-Agent string
 * while reporting exact model & OS version via Sec-CH-UA Client Hints.
 */
enum class DevicePreset(
    val label: String,
    val model: String,
    val androidVersion: String,
    val platformVersion: String,
    val chromeMajorVersion: String,
    val chromeFullVersion: String,
    val userAgent: String,
    val secChUa: String,
    val secChUaFullVersionList: String,
    val platform: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val devicePixelRatio: Float,
    val hardwareConcurrency: Int,
    val deviceMemory: Int,
    val webGlVendor: String,
    val webGlRenderer: String
) {
    PIXEL_9_PRO(
        label = "Pixel 9 Pro",
        model = "Pixel 9 Pro",
        androidVersion = "15",
        platformVersion = "15.0.0",
        chromeMajorVersion = "131",
        chromeFullVersion = "131.0.6778.135",
        userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36",
        secChUa = "\"Google Chrome\";v=\"131\", \"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\"",
        secChUaFullVersionList = "\"Google Chrome\";v=\"131.0.6778.135\", \"Chromium\";v=\"131.0.6778.135\", \"Not_A Brand\";v=\"24.0.0.0\"",
        platform = "Linux armv8l",
        screenWidth = 412,
        screenHeight = 915,
        devicePixelRatio = 3.0f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        webGlVendor = "ARM",
        webGlRenderer = "Mali-G715"
    ),
    GALAXY_S24_ULTRA(
        label = "Galaxy S24 Ultra",
        model = "SM-S928B",
        androidVersion = "14",
        platformVersion = "14.0.0",
        chromeMajorVersion = "131",
        chromeFullVersion = "131.0.6778.135",
        userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36",
        secChUa = "\"Google Chrome\";v=\"131\", \"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\"",
        secChUaFullVersionList = "\"Google Chrome\";v=\"131.0.6778.135\", \"Chromium\";v=\"131.0.6778.135\", \"Not_A Brand\";v=\"24.0.0.0\"",
        platform = "Linux armv8l",
        screenWidth = 412,
        screenHeight = 890,
        devicePixelRatio = 3.5f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        webGlVendor = "Qualcomm",
        webGlRenderer = "Adreno (TM) 750"
    ),
    ONEPLUS_12(
        label = "OnePlus 12",
        model = "CPH2581",
        androidVersion = "14",
        platformVersion = "14.0.0",
        chromeMajorVersion = "131",
        chromeFullVersion = "131.0.6778.135",
        userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36",
        secChUa = "\"Google Chrome\";v=\"131\", \"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\"",
        secChUaFullVersionList = "\"Google Chrome\";v=\"131.0.6778.135\", \"Chromium\";v=\"131.0.6778.135\", \"Not_A Brand\";v=\"24.0.0.0\"",
        platform = "Linux armv8l",
        screenWidth = 412,
        screenHeight = 919,
        devicePixelRatio = 3.5f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        webGlVendor = "Qualcomm",
        webGlRenderer = "Adreno (TM) 750"
    ),
    NOTHING_PHONE_2A(
        label = "Nothing Phone 2a",
        model = "A142",
        androidVersion = "14",
        platformVersion = "14.0.0",
        chromeMajorVersion = "131",
        chromeFullVersion = "131.0.6778.135",
        userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36",
        secChUa = "\"Google Chrome\";v=\"131\", \"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\"",
        secChUaFullVersionList = "\"Google Chrome\";v=\"131.0.6778.135\", \"Chromium\";v=\"131.0.6778.135\", \"Not_A Brand\";v=\"24.0.0.0\"",
        platform = "Linux armv8l",
        screenWidth = 412,
        screenHeight = 915,
        devicePixelRatio = 2.625f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        webGlVendor = "ARM",
        webGlRenderer = "Mali-G610 MC4"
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
    val devicePresetName: String = DevicePreset.PIXEL_9_PRO.name,
    val customUserAgent: String = "",
    val platform: String = DevicePreset.PIXEL_9_PRO.platform,
    val screenWidth: Int = DevicePreset.PIXEL_9_PRO.screenWidth,
    val screenHeight: Int = DevicePreset.PIXEL_9_PRO.screenHeight,
    val devicePixelRatio: Float = DevicePreset.PIXEL_9_PRO.devicePixelRatio,
    val hardwareConcurrency: Int = DevicePreset.PIXEL_9_PRO.hardwareConcurrency,
    val deviceMemory: Int = DevicePreset.PIXEL_9_PRO.deviceMemory,
    val canvasSeed: Long = Random.nextLong(100_000L, 999_999_999L),
    val batteryLevel: Float = Random.nextInt(38, 97) / 100f,
    val batteryCharging: Boolean = Random.nextBoolean(),
    val latitude: Double,
    val longitude: Double,
    val proxyEnabled: Boolean = false,
    val proxyProtocolName: String = ProxyProtocol.SOCKS5.name,
    val proxyHost: String = "",
    val proxyPort: Int = 1080,
    val proxyUsername: String = "",
    val proxyPassword: String = "",
    val torBridge: String = "",
    val isBurner: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val resolvedDevicePreset: DevicePreset
        get() = runCatching { DevicePreset.valueOf(devicePresetName) }
            .getOrDefault(DevicePreset.PIXEL_9_PRO)

    val resolvedUserAgent: String
        get() = customUserAgent.ifBlank { resolvedDevicePreset.userAgent }

    val resolvedProxyProtocol: ProxyProtocol
        get() = runCatching { ProxyProtocol.valueOf(proxyProtocolName) }
            .getOrDefault(ProxyProtocol.SOCKS5)

    val hasCustomTorBridge: Boolean
        get() = torBridge.isNotBlank()

    val hasValidProxy: Boolean
        get() = proxyEnabled && (
            resolvedProxyProtocol == ProxyProtocol.TOR ||
                (proxyHost.isNotBlank() && proxyPort in 1..65535)
            )

    val proxySummary: String
        get() = when {
            !proxyEnabled -> "Direct / System"
            resolvedProxyProtocol == ProxyProtocol.TOR && hasCustomTorBridge ->
                "Tor Bridge + Orbot (127.0.0.1:9050)"
            resolvedProxyProtocol == ProxyProtocol.TOR -> "Tor (Orbot 127.0.0.1:9050)"
            hasValidProxy -> "${resolvedProxyProtocol.label} ${proxyHost.trim()}:$proxyPort"
            else -> "Direct / System"
        }

    fun toProxyConfig(): ProfileProxyConfig = when {
        !proxyEnabled -> ProfileProxyConfig(mode = ProxyMode.DIRECT)
        resolvedProxyProtocol == ProxyProtocol.TOR -> ProfileProxyConfig.torOrbot()
        hasValidProxy -> ProfileProxyConfig(
            mode = ProxyMode.CUSTOM_PROXY,
            type = if (resolvedProxyProtocol == ProxyProtocol.SOCKS5) ProxyType.SOCKS5 else ProxyType.HTTP,
            host = proxyHost.trim(),
            port = proxyPort,
            username = proxyUsername,
            password = proxyPassword
        )
        else -> ProfileProxyConfig(mode = ProxyMode.DIRECT)
    }

    companion object {
        fun extractHostPortFromBridge(bridgeLine: String): Pair<String, Int>? {
            val cleaned = bridgeLine.trim()
            if (cleaned.isEmpty()) return null
            val tokens = cleaned.split(Regex("\\s+"))
            for (token in tokens) {
                val hostPort = token.substringAfter("@", token)
                val match = Regex("^([0-9]{1,3}(?:\\.[0-9]{1,3}){3}|\\[[^\]]+\\]|[A-Za-z0-9.-]+):([0-9]{1,5})$")
                    .matchEntire(hostPort)
                if (match != null) {
                    val host = match.groupValues[1].removeSurrounding("[", "]")
                    val port = match.groupValues[2].toIntOrNull()
                    if (host.isNotBlank() && port != null && port in 1..65535) {
                        return host to port
                    }
                }
            }
            return null
        }

        fun fromPreset(
            name: String,
            categoryTag: String,
            region: RegionPreset,
            devicePreset: DevicePreset = DevicePreset.PIXEL_9_PRO,
            notes: String = "",
            torBridge: String = "",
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
            devicePresetName = devicePreset.name,
            platform = devicePreset.platform,
            screenWidth = devicePreset.screenWidth,
            screenHeight = devicePreset.screenHeight,
            devicePixelRatio = devicePreset.devicePixelRatio,
            hardwareConcurrency = devicePreset.hardwareConcurrency,
            deviceMemory = devicePreset.deviceMemory,
            canvasSeed = Random.nextLong(100_000L, 999_999_999L),
            batteryLevel = Random.nextInt(38, 97) / 100f,
            batteryCharging = Random.nextBoolean(),
            latitude = region.latitude,
            longitude = region.longitude,
            torBridge = torBridge,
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
            val region = regions.random()
            val device = DevicePreset.entries.random()
            val shortId = UUID.randomUUID().toString().take(4).uppercase()
            return fromPreset(
                name = "Burner-$shortId",
                categoryTag = "Burner",
                region = region,
                devicePreset = device,
                notes = "Ephemeral randomized mobile identity. Auto-wiped on exit.",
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
