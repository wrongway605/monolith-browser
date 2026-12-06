package com.monolith.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.StatusDot
import com.monolith.browser.ui.theme.TabularMonoStyle
import com.monolith.browser.ui.theme.dotColor
import com.monolith.browser.ui.theme.liquidGlass
import com.monolith.browser.ui.theme.tactilePress

@Composable
fun NewTabDashboard(
    profile: BrowserProfile,
    spoofedClock: String,
    securityLevel: SecurityLevel,
    onQuickLaunch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val device = profile.resolvedDevicePreset
    val batteryPct = (profile.batteryLevel * 100).toInt()
    val batteryLabel = if (profile.batteryCharging) "$batteryPct% (Charging)" else "$batteryPct%"

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 84.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Identity Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = MonolithPalette.PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "IDENTITY STATUS V2",
                        style = TabularMonoStyle.copy(
                            color = MonolithPalette.SystemGray,
                            letterSpacing = 1.2.sp
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusDot(color = securityLevel.dotColor())
                    Text(
                        text = securityLevel.title.uppercase(),
                        style = TabularMonoStyle
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = profile.name,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MonolithPalette.PureWhite
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${profile.isoCode}  •  ${profile.timezoneId}",
                        style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray)
                    )
                }
                Text(
                    text = spoofedClock,
                    style = TabularMonoStyle.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            HorizontalDivider(color = MonolithPalette.SubtleDivider)

            SpecRow("Device", "${device.label} (${device.model})")
            SpecRow("Display", "${profile.screenWidth}x${profile.screenHeight}  •  ${profile.devicePixelRatio}x")
            SpecRow("Routing", profile.proxySummary)
            SpecRow("Locale", profile.primaryLocale)
            SpecRow("Hardware", "${profile.hardwareConcurrency} Cores  •  ${profile.deviceMemory} GB")
            SpecRow("Battery", batteryLabel)
            SpecRow("Isolation", "WebRTC Off  •  Sensors Off")
            SpecRow("Seed", "0x${profile.canvasSeed.toString(16).uppercase()}")
        }

        // Quick-Launch Diagnostics & Private Search Chips
        Text(
            text = "VERIFICATION & SEARCH",
            style = TabularMonoStyle.copy(
                color = MonolithPalette.SystemGray,
                letterSpacing = 1.2.sp
            ),
            modifier = Modifier.padding(start = 4.dp)
        )

        val quickLinks = listOf(
            "DuckDuckGo" to "https://duckduckgo.com",
            "BrowserLeaks" to "https://browserleaks.com",
            "Whoer.net" to "https://whoer.net"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            quickLinks.forEach { (label, url) ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                        .tactilePress { onQuickLaunch(url) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MonolithPalette.PureWhite,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.NorthEast,
                        contentDescription = null,
                        tint = MonolithPalette.SystemGray,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MonolithPalette.SystemGray
        )
        Text(
            text = value,
            style = TabularMonoStyle
        )
    }
}
