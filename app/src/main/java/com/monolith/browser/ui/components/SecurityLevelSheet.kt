package com.monolith.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.data.SecurityLevel
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.StatusDot
import com.monolith.browser.ui.theme.TabularMonoStyle
import com.monolith.browser.ui.theme.dotColor
import com.monolith.browser.ui.theme.tactilePress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityLevelSheet(
    currentLevel: SecurityLevel,
    trackerBlockerEnabled: Boolean,
    flagSecureEnabled: Boolean,
    googleModeEnabled: Boolean,
    blockedCount: Int,
    onSelectLevel: (SecurityLevel) -> Unit,
    onToggleTrackerBlocker: () -> Unit,
    onToggleFlagSecure: () -> Unit,
    onToggleGoogleMode: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MonolithPalette.OledBlack,
        contentColor = MonolithPalette.PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Security Shield",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MonolithPalette.PureWhite
                )
                Text(
                    text = "$blockedCount BLOCKED",
                    style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray)
                )
            }

            SecurityLevel.entries.forEach { level ->
                val selected = level == currentLevel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) MonolithPalette.PureWhite
                            else MonolithPalette.GlassFill
                        )
                        .border(
                            1.dp,
                            if (selected) MonolithPalette.PureWhite else MonolithPalette.SubtleDivider,
                            RoundedCornerShape(20.dp)
                        )
                        .tactilePress { onSelectLevel(level) }
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(color = level.dotColor())
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = level.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) MonolithPalette.OledBlack else MonolithPalette.PureWhite
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = level.subtitle,
                        fontSize = 13.sp,
                        color = if (selected) MonolithPalette.OledBlack.copy(alpha = 0.72f)
                        else MonolithPalette.SystemGray
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = MonolithPalette.SubtleDivider)

            SettingSwitchRow(
                title = "Network Tracker Blocker",
                subtitle = "Drop ad and telemetry domains at interception layer",
                checked = trackerBlockerEnabled,
                onCheckedChange = { onToggleTrackerBlocker() }
            )

            SettingSwitchRow(
                title = "Screen Capture Lock (FLAG_SECURE)",
                subtitle = "Block screenshots and hide Recent Apps preview",
                checked = flagSecureEnabled,
                onCheckedChange = { onToggleFlagSecure() }
            )

            SettingSwitchRow(
                title = "Google Sign-In Mode",
                subtitle = "Pause JS anti-detect hooks & use clean Chrome UA for Google login",
                checked = googleModeEnabled,
                onCheckedChange = { onToggleGoogleMode() }
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MonolithPalette.PureWhite
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MonolithPalette.SystemGray
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MonolithPalette.OledBlack,
                checkedTrackColor = MonolithPalette.PureWhite,
                uncheckedThumbColor = MonolithPalette.SystemGray,
                uncheckedTrackColor = MonolithPalette.SubtleDivider
            )
        )
    }
}
