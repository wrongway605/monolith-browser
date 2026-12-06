package com.monolith.browser.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import com.monolith.browser.data.SecurityLevel
import com.monolith.browser.ui.theme.MonolithMotion
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.StatusDot
import com.monolith.browser.ui.theme.TabularMonoStyle
import com.monolith.browser.ui.theme.dotColor
import com.monolith.browser.ui.theme.liquidGlass
import com.monolith.browser.ui.theme.tactilePress

@Composable
fun DynamicTopPill(
    profile: BrowserProfile,
    spoofedTime: String,
    securityLevel: SecurityLevel,
    toastMessage: String?,
    onSelectSecurityLevel: (SecurityLevel) -> Unit,
    onOpenProfileManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .animateContentSize(animationSpec = MonolithMotion.fluidSpring())
            .liquidGlass(
                shape = RoundedCornerShape(28.dp),
                fillColor = MonolithPalette.ElevatedGlassFill
            )
            .tactilePress {
                if (toastMessage == null) expanded = !expanded
            }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AnimatedContent(targetState = toastMessage, label = "pillToast") { toast ->
            if (toast != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MonolithPalette.PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = toast,
                        color = MonolithPalette.PureWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusDot(color = securityLevel.dotColor())
                        Text(
                            text = profile.isoCode,
                            style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(text = "•", color = MonolithPalette.SystemGray, fontSize = 12.sp)
                        Text(
                            text = profile.categoryTag,
                            color = MonolithPalette.PureWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(text = "•", color = MonolithPalette.SystemGray, fontSize = 12.sp)
                        Text(
                            text = spoofedTime,
                            style = TabularMonoStyle
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(12.dp)
                                .background(MonolithPalette.SubtleDivider)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Security Shield",
                            tint = MonolithPalette.PureWhite,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    if (expanded) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MonolithPalette.SubtleDivider)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SecurityLevel.entries.forEach { level ->
                                val selected = level == securityLevel
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (selected) MonolithPalette.PureWhite
                                            else MonolithPalette.OledBlack.copy(alpha = 0.5f)
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) MonolithPalette.PureWhite else MonolithPalette.SubtleDivider,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .tactilePress { onSelectSecurityLevel(level) }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    StatusDot(color = level.dotColor())
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = level.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MonolithPalette.OledBlack else MonolithPalette.PureWhite
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MonolithPalette.OledBlack.copy(alpha = 0.6f))
                                .tactilePress {
                                    expanded = false
                                    onOpenProfileManager()
                                }
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MonolithPalette.PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Switch Isolated Profile",
                                color = MonolithPalette.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
