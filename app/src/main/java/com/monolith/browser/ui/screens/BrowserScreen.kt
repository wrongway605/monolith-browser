package com.monolith.browser.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import com.monolith.browser.engine.FingerprintScriptBuilder
import com.monolith.browser.engine.HardenedWebViewClient
import com.monolith.browser.engine.ServiceWorkerBlocker
import com.monolith.browser.engine.WebViewHardening
import com.monolith.browser.ui.BrowserUiState
import com.monolith.browser.ui.BrowserViewModel
import com.monolith.browser.ui.components.DynamicTopPill
import com.monolith.browser.ui.components.FloatingGlassDock
import com.monolith.browser.ui.components.NewTabDashboard
import com.monolith.browser.ui.components.SecurityLevelSheet
import com.monolith.browser.ui.theme.MonolithMotion
import com.monolith.browser.ui.theme.MonolithPalette

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    profile: BrowserProfile,
    viewModel: BrowserViewModel
) {
    val context = LocalContext.current
    var showSecuritySheet by remember { mutableStateOf(false) }

    val latestProfile by rememberUpdatedState(profile)
    val latestSecurity by rememberUpdatedState(uiState.securityLevel)
    val latestTrackerBlock by rememberUpdatedState(uiState.trackerBlockerEnabled)

    var docStartScriptHandler by remember { mutableStateOf<ScriptHandler?>(null) }
    var lastGoogleMode by remember { mutableStateOf(uiState.googleModeEnabled) }

    // Пересоздаём WebView при смене профиля, чтобы привязать отдельный контейнер ProfileStore
    val webView = remember(context, profile.id) {
        WebView(context).apply {
            runCatching { WebViewHardening.applyNativeProfile(this, profile.id) }
            WebViewHardening.stripRequestedWithHeader(this)

            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)

            webViewClient = HardenedWebViewClient(
                profileProvider = { latestProfile },
                securityLevelProvider = { latestSecurity },
                trackerBlockingProvider = { latestTrackerBlock },
                isolator = viewModel.isolator,
                onUrlChanged = viewModel::onWebViewUrlChanged,
                onLoadingChanged = viewModel::onWebViewLoadingChanged,
                onTrackerBlocked = viewModel::incrementBlockedTrackers
            )

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    viewModel.onWebViewProgressChanged(newProgress)
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    // Grant only so JS spoofed coordinates return; deny in Paranoid mode
                    val allow = latestSecurity != SecurityLevel.PARANOID
                    callback?.invoke(origin, allow, false)
                }
            }
        }
    }

    // Properly attach and destroy WebView with Composition lifecycle
    DisposableEffect(webView) {
        viewModel.attachWebView(webView)
        onDispose {
            docStartScriptHandler?.remove()
            viewModel.detachWebView()
            webView.stopLoading()
            webView.webChromeClient = null
            webView.destroy()
        }
    }

    // Apply profile settings, proxy/Tor, ServiceWorker block, and Document-Start JS spoofing reactively
    LaunchedEffect(profile, uiState.securityLevel, uiState.googleModeEnabled) {
        val level = uiState.securityLevel
        val googleMode = uiState.googleModeEnabled

        ServiceWorkerBlocker.setBlockingEnabled(!googleMode)
        WebViewHardening.applyProxy(profile.toProxyConfig())

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(level != SecurityLevel.PARANOID || googleMode)
        cm.setAcceptThirdPartyCookies(webView, level == SecurityLevel.STANDARD || googleMode)

        val cleanGoogleUa = runCatching {
            WebSettings.getDefaultUserAgent(context)
                .replace("; wv)", ")")
                .replace(Regex("Version/\\d+\\.\\d+\\s+"), "")
        }.getOrDefault(profile.resolvedUserAgent)

        webView.settings.apply {
            userAgentString = if (googleMode) cleanGoogleUa else profile.resolvedUserAgent
            javaScriptEnabled = level != SecurityLevel.PARANOID || googleMode
            domStorageEnabled = level != SecurityLevel.PARANOID || googleMode
            databaseEnabled = level != SecurityLevel.PARANOID || googleMode
            setGeolocationEnabled(level != SecurityLevel.PARANOID && !googleMode)
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = if (profile.isBurner || (level == SecurityLevel.PARANOID && !googleMode)) {
                WebSettings.LOAD_NO_CACHE
            } else {
                WebSettings.LOAD_DEFAULT
            }
        }

        // Register document-start fingerprint script if supported by WebView
        docStartScriptHandler?.remove()
        docStartScriptHandler = null
        if (level != SecurityLevel.PARANOID &&
            !googleMode &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            val script = FingerprintScriptBuilder.build(profile, level, googleMode)
            if (script.isNotBlank()) {
                docStartScriptHandler = WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    script,
                    setOf("*")
                )
            }
        }

        if (lastGoogleMode != googleMode) {
            lastGoogleMode = googleMode
            if (!uiState.isShowingNewTab && uiState.currentUrl.isNotBlank()) {
                webView.reload()
            }
        }
    }

    BackHandler {
        if (!uiState.isShowingNewTab && webView.canGoBack()) {
            webView.goBack()
        } else {
            viewModel.openProfileManager()
        }
    }

    // Smooth Burn Session blur-out and dissolve animation
    val burnBlur by animateDpAsState(
        targetValue = if (uiState.isBurning) 24.dp else 0.dp,
        animationSpec = MonolithMotion.fluidSpring(),
        label = "burnBlur"
    )
    val burnAlpha by animateFloatAsState(
        targetValue = if (uiState.isBurning) 0f else 1f,
        animationSpec = MonolithMotion.fluidSpring(),
        label = "burnAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithPalette.OledBlack)
            .imePadding()
    ) {
        // Content Layer (WebView or New Tab Identity Dashboard)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(burnBlur)
                .alpha(burnAlpha)
        ) {
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize()
            )

            if (uiState.isShowingNewTab) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MonolithPalette.OledBlack)
                ) {
                    NewTabDashboard(
                        profile = profile,
                        spoofedClock = viewModel.formatSpoofedClockWithSeconds(profile.timezoneId),
                        securityLevel = uiState.securityLevel,
                        onQuickLaunch = viewModel::navigateTo
                    )
                }
            }
        }

        // Subtle Monochrome Progress Bar
        if (uiState.isLoading && !uiState.isShowingNewTab) {
            LinearProgressIndicator(
                progress = { uiState.pageProgress / 100f },
                color = MonolithPalette.PureWhite,
                trackColor = MonolithPalette.OledBlack,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .align(Alignment.TopCenter)
            )
        }

        // Floating Top Dynamic Pill
        DynamicTopPill(
            profile = profile,
            spoofedTime = viewModel.formatSpoofedTime(profile.timezoneId),
            securityLevel = uiState.securityLevel,
            toastMessage = uiState.pillToastMessage,
            onSelectSecurityLevel = viewModel::setSecurityLevel,
            onOpenProfileManager = viewModel::openProfileManager,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        )

        // Detached Floating Bottom Glass Dock
        FloatingGlassDock(
            urlInput = uiState.urlInput,
            securityLevel = uiState.securityLevel,
            isLoading = uiState.isLoading,
            onUrlChange = viewModel::updateUrlInput,
            onSubmitUrl = { viewModel.navigateTo(uiState.urlInput) },
            onReload = { webView.reload() },
            onOpenSecuritySheet = { showSecuritySheet = true },
            onBurnSession = viewModel::burnActiveSession,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }

    if (showSecuritySheet) {
        SecurityLevelSheet(
            currentLevel = uiState.securityLevel,
            trackerBlockerEnabled = uiState.trackerBlockerEnabled,
            flagSecureEnabled = uiState.flagSecureEnabled,
            googleModeEnabled = uiState.googleModeEnabled,
            blockedCount = uiState.blockedTrackersCount,
            onSelectLevel = viewModel::setSecurityLevel,
            onToggleTrackerBlocker = viewModel::toggleTrackerBlocker,
            onToggleFlagSecure = viewModel::toggleFlagSecure,
            onToggleGoogleMode = viewModel::toggleGoogleMode,
            onDismiss = { showSecuritySheet = false }
        )
    }
}
