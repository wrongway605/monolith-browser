package com.monolith.browser.ui

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.DevicePreset
import com.monolith.browser.data.MonolithDatabase
import com.monolith.browser.data.RegionPreset
import com.monolith.browser.data.SecurityLevel
import com.monolith.browser.engine.ProfileStorageIsolator
import com.monolith.browser.engine.TrackingBlocker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class AppRoute {
    PROFILE_MANAGER,
    BROWSER
}

data class BrowserUiState(
    val route: AppRoute = AppRoute.PROFILE_MANAGER,
    val activeProfile: BrowserProfile? = null,
    val securityLevel: SecurityLevel = SecurityLevel.STANDARD,
    val trackerBlockerEnabled: Boolean = true,
    val flagSecureEnabled: Boolean = true,
    val googleModeEnabled: Boolean = false,
    val currentUrl: String = "",
    val urlInput: String = "",
    val isShowingNewTab: Boolean = true,
    val isLoading: Boolean = false,
    val pageProgress: Int = 0,
    val blockedTrackersCount: Int = 0,
    val isBurning: Boolean = false,
    val pillToastMessage: String? = null,
    val currentEpochSeconds: Long = System.currentTimeMillis() / 1000L
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MonolithDatabase.getInstance(application)
    private val profileDao = db.profileDao()
    val isolator = ProfileStorageIsolator(db.cookieVaultDao())

    private var webViewRef: WeakReference<WebView>? = null

    val profiles: StateFlow<List<BrowserProfile>> = profileDao.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    init {
        seedDefaultProfilesIfEmpty()
        startClockTicker()
    }

    private fun seedDefaultProfilesIfEmpty() {
        viewModelScope.launch {
            if (profileDao.count() == 0) {
                profileDao.upsert(
                    BrowserProfile.fromPreset(
                        name = "Berlin Research",
                        categoryTag = "Work",
                        region = RegionPreset.GERMANY,
                        devicePreset = DevicePreset.PIXEL_9_PRO,
                        notes = "Isolated EU mobile profile with Pixel 9 Pro hardware."
                    )
                )
                profileDao.upsert(
                    BrowserProfile.fromPreset(
                        name = "NYC Personal",
                        categoryTag = "Personal",
                        region = RegionPreset.USA,
                        devicePreset = DevicePreset.GALAXY_S24_ULTRA,
                        notes = "Galaxy S24 Ultra fingerprint on Eastern Time."
                    )
                )
                profileDao.upsert(
                    BrowserProfile.fromPreset(
                        name = "Amsterdam Audit",
                        categoryTag = "Ops",
                        region = RegionPreset.NETHERLANDS,
                        devicePreset = DevicePreset.ONEPLUS_12,
                        notes = "OnePlus 12 identity with NL locale and timezone."
                    )
                )
            }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                _uiState.update { it.copy(currentEpochSeconds = System.currentTimeMillis() / 1000L) }
                delay(1_000L)
            }
        }
    }

    fun attachWebView(webView: WebView) {
        webViewRef = WeakReference(webView)
    }

    fun detachWebView() {
        webViewRef?.clear()
        webViewRef = null
    }

    fun launchProfile(profile: BrowserProfile) {
        viewModelScope.launch {
            val previous = _uiState.value.activeProfile
            if (previous?.id != profile.id) {
                isolator.switchProfile(previous, profile, webViewRef?.get())
            } else {
                isolator.applyProxyForProfile(profile)
            }
            _uiState.update {
                it.copy(
                    route = AppRoute.BROWSER,
                    activeProfile = profile,
                    isShowingNewTab = true,
                    currentUrl = "",
                    urlInput = "",
                    blockedTrackersCount = 0
                )
            }
        }
    }

    fun launchQuickBurner() {
        val burner = BrowserProfile.createRandomBurner()
        launchProfile(burner)
    }

    fun saveProfile(profile: BrowserProfile) {
        viewModelScope.launch {
            profileDao.upsert(profile)
            if (_uiState.value.activeProfile?.id == profile.id) {
                isolator.applyProxyForProfile(profile)
                _uiState.update { it.copy(activeProfile = profile) }
            }
        }
    }

    fun deleteProfile(profile: BrowserProfile) {
        viewModelScope.launch {
            val isActive = _uiState.value.activeProfile?.id == profile.id
            isolator.burnProfileData(profile, if (isActive) webViewRef?.get() else null)
            if (isActive) {
                isolator.clearProxy()
            }
            profileDao.delete(profile)
            if (isActive) {
                _uiState.update { it.copy(activeProfile = null, route = AppRoute.PROFILE_MANAGER) }
            }
        }
    }

    fun openProfileManager() {
        viewModelScope.launch {
            val active = _uiState.value.activeProfile
            if (active != null && (active.isBurner || _uiState.value.securityLevel == SecurityLevel.PARANOID)) {
                isolator.burnProfileData(active, webViewRef?.get())
                isolator.clearProxy()
            }
            _uiState.update { it.copy(route = AppRoute.PROFILE_MANAGER) }
        }
    }

    fun setSecurityLevel(level: SecurityLevel) {
        _uiState.update { it.copy(securityLevel = level) }
        if (!_uiState.value.isShowingNewTab && _uiState.value.currentUrl.isNotBlank()) {
            webViewRef?.get()?.reload()
        }
    }

    fun toggleTrackerBlocker() {
        _uiState.update { it.copy(trackerBlockerEnabled = !it.trackerBlockerEnabled) }
    }

    fun toggleFlagSecure() {
        _uiState.update { it.copy(flagSecureEnabled = !it.flagSecureEnabled) }
    }

    fun toggleGoogleMode() {
        _uiState.update { it.copy(googleModeEnabled = !it.googleModeEnabled) }
    }

    fun updateUrlInput(text: String) {
        _uiState.update { it.copy(urlInput = text) }
    }

    fun navigateTo(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        val resolved = when {
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${android.net.Uri.encode(trimmed)}"
        }

        val finalUrl = when (_uiState.value.securityLevel) {
            SecurityLevel.PARANOID -> TrackingBlocker.stripTrackingParameters(
                resolved.replaceFirst("http://", "https://", ignoreCase = true)
            )
            SecurityLevel.SAFER -> TrackingBlocker.stripTrackingParameters(resolved)
            SecurityLevel.STANDARD -> resolved
        }

        _uiState.update {
            it.copy(
                isShowingNewTab = false,
                currentUrl = finalUrl,
                urlInput = finalUrl
            )
        }
        webViewRef?.get()?.loadUrl(finalUrl)
    }

    fun onWebViewUrlChanged(url: String) {
        _uiState.update { it.copy(currentUrl = url, urlInput = url) }
    }

    fun onWebViewLoadingChanged(loading: Boolean) {
        _uiState.update { it.copy(isLoading = loading) }
    }

    fun onWebViewProgressChanged(progress: Int) {
        _uiState.update { it.copy(pageProgress = progress) }
    }

    fun incrementBlockedTrackers() {
        _uiState.update { it.copy(blockedTrackersCount = it.blockedTrackersCount + 1) }
    }

    fun burnActiveSession() {
        if (_uiState.value.isBurning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBurning = true) }
            delay(380L)
            val active = _uiState.value.activeProfile
            isolator.burnProfileData(active, webViewRef?.get())
            webViewRef?.get()?.loadUrl("about:blank")

            val nextProfile = if (active?.isBurner == true) {
                BrowserProfile.createRandomBurner()
            } else {
                active
            }

            if (nextProfile != null) {
                isolator.applyProxyForProfile(nextProfile)
            } else {
                isolator.clearProxy()
            }

            _uiState.update {
                it.copy(
                    activeProfile = nextProfile,
                    isShowingNewTab = true,
                    currentUrl = "",
                    urlInput = "",
                    blockedTrackersCount = 0,
                    isBurning = false,
                    pillToastMessage = "Session Cleared"
                )
            }
            delay(2_200L)
            _uiState.update { it.copy(pillToastMessage = null) }
        }
    }

    fun formatSpoofedTime(timezoneId: String): String {
        return runCatching {
            val zone = ZoneId.of(timezoneId)
            ZonedDateTime.now(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
        }.getOrDefault("--:--")
    }

    fun formatSpoofedClockWithSeconds(timezoneId: String): String {
        return runCatching {
            val zone = ZoneId.of(timezoneId)
            ZonedDateTime.now(zone).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        }.getOrDefault("--:--:--")
    }
}
