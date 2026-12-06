package com.monolith.browser.network

enum class ProxyMode {
    DIRECT,
    CUSTOM_PROXY,
    TOR_ORBOT
}

enum class ProxyType {
    SOCKS5,
    HTTP
}

data class ProfileProxyConfig(
    val mode: ProxyMode = ProxyMode.DIRECT,
    val type: ProxyType = ProxyType.SOCKS5,
    val host: String = "",
    val port: Int = 1080,
    val username: String = "",
    val password: String = "",
    val torBridge: String = ""
) {
    val hasCustomTorBridge: Boolean
        get() = torBridge.isNotBlank()

    companion object {
        fun torOrbot(bridge: String = "") = ProfileProxyConfig(
            mode = ProxyMode.TOR_ORBOT,
            type = ProxyType.SOCKS5,
            host = "127.0.0.1",
            port = 9050,
            torBridge = bridge.trim()
        )
    }
}
