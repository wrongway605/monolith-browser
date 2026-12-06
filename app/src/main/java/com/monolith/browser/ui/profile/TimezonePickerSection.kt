package com.monolith.browser.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.network.IpTimezoneSync
import com.monolith.browser.network.ProfileProxyConfig
import kotlinx.coroutines.launch
import java.util.TimeZone

data class TimezoneOption(
    val id: String,
    val label: String
)

private val COMMON_TIMEZONES = listOf(
    "UTC",
    "Europe/London",
    "Europe/Berlin",
    "Europe/Amsterdam",
    "Europe/Paris",
    "Europe/Zurich",
    "Europe/Stockholm",
    "Europe/Helsinki",
    "Europe/Moscow",
    "Europe/Istanbul",
    "America/New_York",
    "America/Chicago",
    "America/Los_Angeles",
    "America/Toronto",
    "Asia/Almaty",
    "Asia/Dubai",
    "Asia/Singapore",
    "Asia/Tokyo",
    "Australia/Sydney"
)

private fun formatTimezoneOption(id: String): TimezoneOption {
    val tz = TimeZone.getTimeZone(id)
    val offsetMs = tz.getOffset(System.currentTimeMillis())
    val hours = offsetMs / 3600000
    val minutes = Math.abs((offsetMs / 60000) % 60)
    val sign = if (hours >= 0) "+" else "-"
    val formattedOffset = if (minutes == 0) {
        "UTC$sign${Math.abs(hours)}"
    } else {
        "UTC$sign${Math.abs(hours)}:${minutes.toString().padStart(2, '0')}"
    }
    return TimezoneOption(id = id, label = "$id ($formattedOffset)")
}

@Composable
fun TimezonePickerSection(
    selectedTimezone: String,
    proxyConfig: ProfileProxyConfig,
    localBridgePort: Int = -1,
    onTimezoneAndLocaleSelected: (timezoneId: String, locale: String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var isExpanded by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncStatus by remember { mutableStateOf<String?>(null) }

    val allOptions = remember {
        (COMMON_TIMEZONES + TimeZone.getAvailableIDs().filter { it.contains("/") })
            .distinct()
            .map(::formatTimezoneOption)
    }

    val filteredOptions = remember(searchQuery, allOptions) {
        if (searchQuery.isBlank()) allOptions.take(25)
        else allOptions.filter { it.label.contains(searchQuery, ignoreCase = true) }.take(30)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF121214))
            .border(1.dp, Color(0xFF28282C), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Timezone",
                    color = Color(0xFF8E8E93),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatTimezoneOption(selectedTimezone).label,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { isExpanded = !isExpanded },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isExpanded) "Hide" else "Select",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }

                Button(
                    enabled = !isSyncing,
                    onClick = {
                        scope.launch {
                            isSyncing = true
                            syncStatus = null
                            val result = IpTimezoneSync.fetchForProfile(proxyConfig, localBridgePort)
                            result.onSuccess { info ->
                                onTimezoneAndLocaleSelected(info.timezoneId, info.suggestedLocale)
                                syncStatus = "Synced: ${info.ip} (${info.countryCode})"
                            }.onFailure { err ->
                                syncStatus = "Sync failed: ${err.message ?: "network error"}"
                            }
                            isSyncing = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isSyncing) "..." else "Sync IP",
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        syncStatus?.let { msg ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = msg, color = Color(0xFFA1A1A6), fontSize = 11.sp)
        }

        if (isExpanded) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search timezone (e.g. Berlin, UTC)", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
            ) {
                items(filteredOptions) { option ->
                    val isSelected = option.id == selectedTimezone
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0xFF26262A) else Color.Transparent)
                            .clickable {
                                onTimezoneAndLocaleSelected(option.id, null)
                                isExpanded = false
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = option.label,
                            color = if (isSelected) Color.White else Color(0xFFD1D1D6),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
