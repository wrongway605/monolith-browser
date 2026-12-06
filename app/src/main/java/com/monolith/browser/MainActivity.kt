package com.monolith.browser

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.browser.engine.ServiceWorkerBlocker
import com.monolith.browser.engine.WebViewHardening
import com.monolith.browser.security.PinSecurityManager
import com.monolith.browser.security.PinVerifyResult
import com.monolith.browser.ui.AppRoute
import com.monolith.browser.ui.BrowserViewModel
import com.monolith.browser.ui.screens.BrowserScreen
import com.monolith.browser.ui.screens.ProfileManagerScreen
import com.monolith.browser.ui.security.PinLockScreen
import com.monolith.browser.ui.theme.MonolithMotion
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.MonolithTypography

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ServiceWorkerBlocker.init()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            var isUnlocked by remember {
                mutableStateOf(!PinSecurityManager.isPinEnabled(this))
            }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = MonolithPalette.OledBlack,
                    surface = MonolithPalette.OledBlack,
                    primary = MonolithPalette.PureWhite,
                    onPrimary = MonolithPalette.OledBlack,
                    onBackground = MonolithPalette.PureWhite,
                    onSurface = MonolithPalette.PureWhite
                ),
                typography = MonolithTypography
            ) {
                if (!isUnlocked) {
                    PinLockScreen(
                        onPinSubmitted = { pin ->
                            when (PinSecurityManager.verifyPin(this, pin)) {
                                PinVerifyResult.UNLOCKED,
                                PinVerifyResult.PANIC_WIPED -> {
                                    isUnlocked = true
                                    true
                                }
                                PinVerifyResult.INVALID -> false
                            }
                        }
                    )
                } else {
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                    val profiles by viewModel.profiles.collectAsStateWithLifecycle()

                    // Dynamically toggle FLAG_SECURE to block screenshots & Recent Apps preview
                    LaunchedEffect(uiState.flagSecureEnabled) {
                        if (uiState.flagSecureEnabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }

                    AnimatedContent(
                        targetState = uiState.route,
                        transitionSpec = {
                            fadeIn(MonolithMotion.fluidSpring()) togetherWith fadeOut(MonolithMotion.fluidSpring())
                        },
                        label = "rootNavigation"
                    ) { route ->
                        when (route) {
                            AppRoute.PROFILE_MANAGER -> {
                                ProfileManagerScreen(
                                    profiles = profiles,
                                    activeProfileId = uiState.activeProfile?.id,
                                    formatClock = { tz ->
                                        // Trigger recomposition from ticking epoch state
                                        uiState.currentEpochSeconds
                                        viewModel.formatSpoofedClockWithSeconds(tz)
                                    },
                                    onLaunchProfile = viewModel::launchProfile,
                                    onQuickBurner = viewModel::launchQuickBurner,
                                    onSaveProfile = viewModel::saveProfile,
                                    onDeleteProfile = viewModel::deleteProfile
                                )
                            }

                            AppRoute.BROWSER -> {
                                val active = uiState.activeProfile
                                if (active != null) {
                                    BrowserScreen(
                                        uiState = uiState,
                                        profile = active,
                                        viewModel = viewModel
                                    )
                                } else {
                                    viewModel.openProfileManager()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        WebViewHardening.shutdown()
        super.onDestroy()
    }
}
