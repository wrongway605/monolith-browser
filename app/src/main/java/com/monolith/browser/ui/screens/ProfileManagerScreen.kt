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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.RegionPreset
import com.monolith.browser.data.UserAgentPreset
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.TabularMonoStyle
import com.monolith.browser.ui.theme.liquidGlass
import com.monolith.browser.ui.theme.tactilePress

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
    var editingProfile by remember { mutableStateOf<BrowserProfile?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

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
                            text = "MONOLITH",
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
                                text = "Randomized fingerprint • Auto-wipes on exit",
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Crisp ISO Region Outline Badge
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
                text = "${profile.resolvedUaPreset.label}  •  ${profile.hardwareConcurrency}C/${profile.deviceMemory}G  •  ${profile.primaryLocale}",
                style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray, fontSize = 11.sp)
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
}@OptIn(ExperimentalMaterial3Api::class)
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
    var uaPreset by remember {
        mutableStateOf(existing?.resolvedUaPreset ?: UserAgentPreset.ANDROID_CHROME)
    }
    var customUa by remember { mutableStateOf(existing?.customUserAgent ?: "") }
    var cores by remember { mutableStateOf(existing?.hardwareConcurrency ?: 8) }
    var memory by remember { mutableStateOf(existing?.deviceMemory ?: 8) }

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
                        onClick = { region = preset }
                    )
                }
            }

            Text("USER-AGENT PRESET", style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserAgentPreset.entries.forEach { preset ->
                    SelectableChip(
                        label = preset.label,
                        selected = preset == uaPreset,
                        onClick = { uaPreset = preset }
                    )
                }
            }

            if (uaPreset == UserAgentPreset.CUSTOM) {
                MonochromeField(value = customUa, onValueChange = { customUa = it }, label = "Custom User-Agent")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("CPU CORES", style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 8, 12).forEach { c ->
                            SelectableChip(label = "$c", selected = cores == c, onClick = { cores = c })
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("MEMORY (GB)", style = TabularMonoStyle.copy(color = MonolithPalette.SystemGray))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 8, 16).forEach { m ->
                            SelectableChip(label = "$m", selected = memory == m, onClick = { memory = m })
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
                        val base = existing ?: BrowserProfile.fromPreset(
                            name = name.ifBlank { "${region.displayName} Profile" },
                            categoryTag = category.ifBlank { "Work" },
                            region = region,
                            uaPreset = uaPreset,
                            notes = notes
                        )
                        onSave(
                            base.copy(
                                name = name.ifBlank { "${region.displayName} Profile" },
                                isoCode = region.isoCode,
                                categoryTag = category.ifBlank { "Work" },
                                notes = notes,
                                regionPresetName = region.name,
                                timezoneId = region.timezoneId,
                                utcOffsetMinutes = region.utcOffsetMinutes,
                                primaryLocale = region.primaryLocale,
                                acceptLanguage = region.acceptLanguage,
                                userAgentPresetName = uaPreset.name,
                                customUserAgent = customUa,
                                platform = uaPreset.platform,
                                hardwareConcurrency = cores,
                                deviceMemory = memory,
                                latitude = region.latitude,
                                longitude = region.longitude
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

@Composable
private fun MonochromeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = MonolithPalette.SystemGray, fontSize = 13.sp) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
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

