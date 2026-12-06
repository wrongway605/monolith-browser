package com.monolith.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.DevicePreset
import com.monolith.browser.data.ProxyProtocol
import com.monolith.browser.data.RegionPreset
import com.monolith.browser.network.ProfileProxyConfig
import com.monolith.browser.network.ProxyMode
import com.monolith.browser.network.ProxyType
import com.monolith.browser.security.PinSecurityManager
import com.monolith.browser.ui.profile.TimezonePickerSection
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.StatusDot
import com.monolith.browser.ui.theme.TabularMonoStyle
import com.monolith.browser.ui.theme.liquidGlass
import com.monolith.browser.ui.theme.tactilePress
import java.util.TimeZone

@Composable
fun ProfileManagerScreen(
    profiles: List<BrowserProfile>,
    activeProfileId: String?,
    formatClock: (String) -> String,
    onLaunchProfile: (BrowserProfile) -> Unit,
    onQuickBurner: () -> Unit,
    onSaveProfile: (BrowserProfile) -> Unit,
    onDeleteProfile: (BrowserProfile) -> Unit
) {
    val context = LocalContext.current
    var editingProfile by remember { mutableStateOf<BrowserProfile?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showPinSheet by remember { mutableStateOf(false) }
    var pinEnabled by remember { mutableStateOf(PinSecurityManager.isPinEnabled(context)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithPalette.OledBlack)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MONOLITH V2",
                            style = TabularMonoStyle.copy(
                                color = MonolithPalette.SystemGray,
                                letterSpacing = 2.sp
                            )
                        )
                        Text(
                            text = "Isolated Profiles",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MonolithPalette.PureWhite
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MonolithPalette.GlassFill)
                                .border(
                                    1.dp,
                                    if (pinEnabled) MonolithPalette.PureWhite else MonolithPalette.SubtleDivider,
                                    CircleShape
                                )
                                .tactilePress { showPinSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (pinEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "PIN & Panic Wipe",
                                tint = if (pinEnabled) MonolithPalette.PureWhite else MonolithPalette.SystemGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MonolithPalette.PureWhite)
                                .tactilePress { showCreateSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New Profile",
                                tint = MonolithPalette.OledBlack
                            )
                        }
                    }
                }
            }

            // Quick Burner Session Primary Button
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MonolithPalette.PureWhite)
                        .tactilePress(onClick = onQuickBurner)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MonolithPalette.OledBlack,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Quick Burner Session",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MonolithPalette.OledBlack
                            )
                            Text(
                                text = "Randomized mobile identity • Auto-wipes on exit",
                                fontSize = 12.sp,
                                color = MonolithPalette.OledBlack.copy(alpha = 0.65f)
                            )
                        }
                    }
                    Text(
                        text = "GO",
                        style = TabularMonoStyle.copy(
                            color = MonolithPalette.OledBlack,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Apple Wallet Style Profile Cards
            items(profiles, key = { it.id }) { profile ->
                WalletProfileCard(
                    profile = profile,
                    isActive = profile.id == activeProfileId,
                    liveClock = formatClock(profile.timezoneId),
                    onClick = { onLaunchProfile(profile) },
                    onEdit = { editingProfile = profile },
                    onDelete = { onDeleteProfile(profile) }
                )
            }
        }
    }

    if (showCreateSheet || editingProfile != null) {
        ProfileEditorSheet(
            existing = editingProfile,
            onDismiss = {
                showCreateSheet = false
                editingProfile = null
            },
            onSave = { saved ->
                onSaveProfile(saved)
                showCreateSheet = false
                editingProfile = null
            }
        )
    }

    if (showPinSheet) {
        PinSecuritySheet(
            pinCurrentlyEnabled = pinEnabled,
            onDismiss = { showPinSheet = false },
            onSavePins = { mainPin, panicPin ->
                PinSecurityManager.setPins(context, mainPin, panicPin)
                pinEnabled = true
                showPinSheet = false
            },
            onDisablePin = {
                PinSecurityManager.disablePin(context)
                pinEnabled = false
                showPinSheet = false
            }
        )
    }
}

@Composable
private fun WalletProfileCard(
    profile: BrowserProfile,
    isActive: Boolean,
    liveClock: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val device = profile.resolvedDevicePreset

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(26.dp))
            .tactilePress(onClick = onClick)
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MonolithPalette.PureWhite.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = profile.isoCode,
                        style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MonolithPalette.OledBlack.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = profile.categoryTag.uppercase(),
                        style = TabularMonoStyle.copy(
                            color = MonolithPalette.SystemGray,
                            fontSize = 11.sp
                        )
                    )
                }

                if (profile.hasValidProxy) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MonolithPalette.OledBlack.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        StatusDot(color = MonolithPalette.DotStandard)
                        Text(
                            text = if (profile.resolvedProxyProtocol == ProxyProtocol.TOR && profile.hasCustomTorBridge) {
                                "Bridge"
                            } else {
                                profile.resolvedProxyProtocol.label
                            },
                            style = TabularMonoStyle.copy(fontSize = 10.sp)
                        )
                    }
                }
            }

            Text(
                text = liveClock,
                style = TabularMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = profile.name,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MonolithPalette.PureWhite
                )
                if (isActive) {
                    Text(
                        text = "ACTIVE",
                        style = TabularMonoStyle.copy(
                            color = MonolithPalette.DotStandard,
                            fontSize = 10.sp
                        )
                    )
                }
            }
            if (profile.notes.isNotBlank()) {
                Text(
                    text = profile.notes,
                    fontSize = 13.sp,
                    color = MonolithPalette.SystemGray
                )
            }
        }

        HorizontalDivider(color = MonolithPalette.SubtleDivider)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${device.label}  •  ${profile.primaryLocale}  •  ${profile.proxySummary}",
                style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray, fontSize = 11.sp),
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit Profile",
                    tint = MonolithPalette.SystemGray,
                    modifier = Modifier
                        .size(18.dp)
                        .tactilePress(onClick = onEdit)
                )
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete Profile",
                    tint = MonolithPalette.SystemGray,
                    modifier = Modifier
                        .size(18.dp)
                        .tactilePress(onClick = onDelete)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditorSheet(
    existing: BrowserProfile?,
    onDismiss: () -> Unit,
    onSave: (BrowserProfile) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.categoryTag ?: "Work") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var region by remember {
        mutableStateOf(
            existing?.let { runCatching { RegionPreset.valueOf(it.regionPresetName) }.getOrNull() }
                ?: RegionPreset.GERMANY
        )
    }
    var timezoneId by remember { mutableStateOf(existing?.timezoneId ?: region.timezoneId) }
    var primaryLocale by remember { mutableStateOf(existing?.primaryLocale ?: region.primaryLocale) }
    var acceptLanguage by remember { mutableStateOf(existing?.acceptLanguage ?: region.acceptLanguage) }
    var devicePreset by remember {
        mutableStateOf(existing?.resolvedDevicePreset ?: DevicePreset.PIXEL_9_PRO)
    }
    var proxyEnabled by remember { mutableStateOf(existing?.proxyEnabled ?: false) }
    var proxyProtocol by remember {
        mutableStateOf(existing?.resolvedProxyProtocol ?: ProxyProtocol.SOCKS5)
    }
    var proxyHost by remember { mutableStateOf(existing?.proxyHost ?: "") }
    var proxyPortText by remember { mutableStateOf((existing?.proxyPort ?: 1080).toString()) }
    var proxyUsername by remember { mutableStateOf(existing?.proxyUsername ?: "") }
    var proxyPassword by remember { mutableStateOf(existing?.proxyPassword ?: "") }
    var torBridge by remember { mutableStateOf(existing?.torBridge ?: "") }
    var bridgeHint by remember { mutableStateOf<String?>(null) }

    val parsedPortPreview = proxyPortText.trim().toIntOrNull()?.coerceIn(1, 65535) ?: 1080
    val liveProxyConfig = when {
        !proxyEnabled -> ProfileProxyConfig(mode = ProxyMode.DIRECT)
        proxyProtocol == ProxyProtocol.TOR -> ProfileProxyConfig.torOrbot()
        proxyHost.isNotBlank() -> ProfileProxyConfig(
            mode = ProxyMode.CUSTOM_PROXY,
            type = if (proxyProtocol == ProxyProtocol.SOCKS5) ProxyType.SOCKS5 else ProxyType.HTTP,
            host = proxyHost.trim(),
            port = parsedPortPreview,
            username = proxyUsername.trim(),
            password = proxyPassword
        )
        else -> ProfileProxyConfig(mode = ProxyMode.DIRECT)
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "New Isolated Profile" else "Edit Profile",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MonolithPalette.PureWhite
            )

            MonochromeField(value = name, onValueChange = { name = it }, label = "Profile Name")
            MonochromeField(value = category, onValueChange = { category = it }, label = "Category Tag (Work, Personal, Ops)")
            MonochromeField(value = notes, onValueChange = { notes = it }, label = "Notes")

            Text("REGION PRESET", style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RegionPreset.entries.forEach { preset ->
                    SelectableChip(
                        label = "${preset.isoCode}  ${preset.displayName}",
                        selected = preset == region,
                        onClick = {
                            region = preset
                            timezoneId = preset.timezoneId
                            primaryLocale = preset.primaryLocale
                            acceptLanguage = preset.acceptLanguage
                        }
                    )
                }
            }

            // Manual Timezone Picker + Sync with IP
            TimezonePickerSection(
                selectedTimezone = timezoneId,
                proxyConfig = liveProxyConfig,
                onTimezoneAndLocaleSelected = { newTz, syncedLocale ->
                    timezoneId = newTz
                    if (!syncedLocale.isNullOrBlank()) {
                        primaryLocale = syncedLocale
                        val shortLang = syncedLocale.substringBefore("-")
                        acceptLanguage = "$syncedLocale,$shortLang;q=0.9,en;q=0.8"
                    }
                }
            )

            Text("MOBILE DEVICE PRESET (COHERENT HARDWARE)", style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DevicePreset.entries.forEach { preset ->
                    SelectableChip(
                        label = preset.label,
                        selected = preset == devicePreset,
                        onClick = { devicePreset = preset }
                    )
                }
            }

            // Readout of matched hardware parameters for the selected device preset
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Model: ${devicePreset.model}  •  Android ${devicePreset.androidVersion}  •  Chrome ${devicePreset.chromeMajorVersion}",
                    style = TabularMonoStyle.copy(fontSize = 11.sp)
                )
                Text(
                    text = "Screen: ${devicePreset.screenWidth}x${devicePreset.screenHeight} (${devicePreset.devicePixelRatio}x)  •  ${devicePreset.hardwareConcurrency}C/${devicePreset.deviceMemory}G",
                    style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray, fontSize = 11.sp)
                )
                Text(
                    text = "GPU: ${devicePreset.webGlVendor} / ${devicePreset.webGlRenderer}  •  Locale: $primaryLocale",
                    style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray, fontSize = 11.sp)
                )
            }

            HorizontalDivider(color = MonolithPalette.SubtleDivider)

            // Per-Profile Proxy / Tor Routing Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Dedicated Profile Proxy / Tor",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MonolithPalette.PureWhite
                    )
                    Text(
                        text = "Route via SOCKS5, HTTP, or local Tor (Orbot)",
                        fontSize = 12.sp,
                        color = MonolithPalette.SystemGray
                    )
                }
                Switch(
                    checked = proxyEnabled,
                    onCheckedChange = { proxyEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MonolithPalette.OledBlack,
                        checkedTrackColor = MonolithPalette.PureWhite,
                        uncheckedThumbColor = MonolithPalette.SystemGray,
                        uncheckedTrackColor = MonolithPalette.SubtleDivider
                    )
                )
            }

            if (proxyEnabled) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProxyProtocol.entries.forEach { proto ->
                        SelectableChip(
                            label = proto.label,
                            selected = proto == proxyProtocol,
                            onClick = { proxyProtocol = proto }
                        )
                    }
                }

                if (proxyProtocol == ProxyProtocol.TOR) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Tor via Orbot (SOCKS5 127.0.0.1:9050)",
                            style = TabularMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Configure your bridge in Orbot or paste a bridge line below to save with this profile.",
                            fontSize = 12.sp,
                            color = MonolithPalette.SystemGray
                        )
                        MonochromeField(
                            value = torBridge,
                            onValueChange = {
                                torBridge = it
                                bridgeHint = null
                            },
                            label = "Custom Tor Bridge (obfs4 / snowflake / webtunnel)"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bridgeHint ?: if (torBridge.isNotBlank()) "Bridge saved in profile" else "Optional bridge string",
                                style = TabularMonoStyle.copy(
                                    color = MonolithPalette.SystemGray,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MonolithPalette.GlassFill)
                                    .border(1.dp, MonolithPalette.SubtleDivider, RoundedCornerShape(12.dp))
                                    .tactilePress {
                                        val extracted = BrowserProfile.extractHostPortFromBridge(torBridge)
                                        if (extracted != null) {
                                            proxyHost = extracted.first
                                            proxyPortText = extracted.second.toString()
                                            proxyProtocol = ProxyProtocol.SOCKS5
                                            bridgeHint = "Filled SOCKS5 ${extracted.first}:${extracted.second}"
                                        } else {
                                            bridgeHint = "No host:port found; kept for Orbot bridge"
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Use as SOCKS5",
                                    style = TabularMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(2f)) {
                            MonochromeField(
                                value = proxyHost,
                                onValueChange = { proxyHost = it },
                                label = "Proxy Host / IP"
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MonochromeField(
                                value = proxyPortText,
                                onValueChange = { input -> proxyPortText = input.filter { it.isDigit() }.take(5) },
                                label = "Port",
                                keyboardType = KeyboardType.Number
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            MonochromeField(
                                value = proxyUsername,
                                onValueChange = { proxyUsername = it },
                                label = "Username (Optional)"
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MonochromeField(
                                value = proxyPassword,
                                onValueChange = { proxyPassword = it },
                                label = "Password",
                                isPassword = true
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MonolithPalette.PureWhite)
                    .tactilePress {
                        val isTor = proxyProtocol == ProxyProtocol.TOR
                        val finalHost = if (isTor) "127.0.0.1" else proxyHost.trim()
                        val finalPort = if (isTor) 9050 else parsedPortPreview
                        val computedOffset = TimeZone.getTimeZone(timezoneId)
                            .getOffset(System.currentTimeMillis()) / 60000

                        val base = existing ?: BrowserProfile.fromPreset(
                            name = name.ifBlank { "${region.displayName} Profile" },
                            categoryTag = category.ifBlank { "Work" },
                            region = region,
                            devicePreset = devicePreset,
                            notes = notes,
                            torBridge = torBridge.trim()
                        )
                        onSave(
                            base.copy(
                                name = name.ifBlank { "${region.displayName} Profile" },
                                isoCode = region.isoCode,
                                categoryTag = category.ifBlank { "Work" },
                                notes = notes,
                                regionPresetName = region.name,
                                timezoneId = timezoneId,
                                utcOffsetMinutes = computedOffset,
                                primaryLocale = primaryLocale,
                                acceptLanguage = acceptLanguage,
                                devicePresetName = devicePreset.name,
                                platform = devicePreset.platform,
                                screenWidth = devicePreset.screenWidth,
                                screenHeight = devicePreset.screenHeight,
                                devicePixelRatio = devicePreset.devicePixelRatio,
                                hardwareConcurrency = devicePreset.hardwareConcurrency,
                                deviceMemory = devicePreset.deviceMemory,
                                latitude = region.latitude,
                                longitude = region.longitude,
                                proxyEnabled = proxyEnabled,
                                proxyProtocolName = proxyProtocol.name,
                                proxyHost = finalHost,
                                proxyPort = finalPort,
                                proxyUsername = if (isTor) "" else proxyUsername.trim(),
                                proxyPassword = if (isTor) "" else proxyPassword,
                                torBridge = torBridge.trim()
                            )
                        )
                    }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Save Profile",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MonolithPalette.OledBlack
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinSecuritySheet(
    pinCurrentlyEnabled: Boolean,
    onDismiss: () -> Unit,
    onSavePins: (mainPin: String, panicPin: String?) -> Unit,
    onDisablePin: () -> Unit
) {
    var mainPin by remember { mutableStateOf("") }
    var panicPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "App Lock & Panic Wipe",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MonolithPalette.PureWhite
            )
            Text(
                text = "Set a 4-digit unlock PIN. Optional Panic PIN silently wipes all encrypted profiles, cookies, and Keystore keys on entry.",
                fontSize = 12.sp,
                color = MonolithPalette.SystemGray
            )

            MonochromeField(
                value = mainPin,
                onValueChange = {
                    errorText = null
                    mainPin = it.filter { ch -> ch.isDigit() }.take(4)
                },
                label = "Main PIN (4 digits)",
                keyboardType = KeyboardType.NumberPassword,
                isPassword = true
            )

            MonochromeField(
                value = panicPin,
                onValueChange = {
                    errorText = null
                    panicPin = it.filter { ch -> ch.isDigit() }.take(4)
                },
                label = "Panic Wipe PIN (Optional, 4 digits)",
                keyboardType = KeyboardType.NumberPassword,
                isPassword = true
            )

            errorText?.let { err ->
                Text(
                    text = err,
                    color = Color(0xFFFF453A),
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MonolithPalette.PureWhite)
                    .tactilePress {
                        when {
                            mainPin.length != 4 -> {
                                errorText = "Main PIN must be exactly 4 digits."
                            }
                            panicPin.isNotEmpty() && panicPin.length != 4 -> {
                                errorText = "Panic PIN must be 4 digits or left empty."
                            }
                            panicPin == mainPin -> {
                                errorText = "Panic PIN must be different from Main PIN."
                            }
                            else -> {
                                onSavePins(mainPin, panicPin.ifBlank { null })
                            }
                        }
                    }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (pinCurrentlyEnabled) "Update PINs" else "Enable PIN Lock",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MonolithPalette.OledBlack
                )
            }

            if (pinCurrentlyEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0xFFFF453A), RoundedCornerShape(22.dp))
                        .tactilePress(onClick = onDisablePin)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Disable PIN Lock",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFF453A)
                    )
                }
            }
        }
    }
}

@Composable
private fun MonochromeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = MonolithPalette.SystemGray, fontSize = 13.sp) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MonolithPalette.PureWhite,
            unfocusedTextColor = MonolithPalette.PureWhite,
            focusedBorderColor = MonolithPalette.PureWhite,
            unfocusedBorderColor = MonolithPalette.SubtleDivider,
            cursorColor = MonolithPalette.PureWhite
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MonolithPalette.PureWhite else MonolithPalette.GlassFill)
            .border(
                1.dp,
                if (selected) MonolithPalette.PureWhite else MonolithPalette.SubtleDivider,
                RoundedCornerShape(16.dp)
            )
            .tactilePress(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MonolithPalette.OledBlack else MonolithPalette.PureWhite
        )
    }
}
