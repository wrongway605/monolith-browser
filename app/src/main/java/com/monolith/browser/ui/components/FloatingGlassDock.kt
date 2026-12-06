package com.monolith.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.data.SecurityLevel
import com.monolith.browser.ui.theme.MonolithPalette
import com.monolith.browser.ui.theme.StatusDot
import com.monolith.browser.ui.theme.dotColor
import com.monolith.browser.ui.theme.liquidGlass
import com.monolith.browser.ui.theme.tactilePress

@Composable
fun FloatingGlassDock(
    urlInput: String,
    securityLevel: SecurityLevel,
    isLoading: Boolean,
    onUrlChange: (String) -> Unit,
    onSubmitUrl: () -> Unit,
    onReload: () -> Unit,
    onOpenSecuritySheet: () -> Unit,
    onBurnSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .liquidGlass(shape = RoundedCornerShape(30.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Security Shield Trigger
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MonolithPalette.OledBlack.copy(alpha = 0.55f))
                .tactilePress(onClick = onOpenSecuritySheet),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Tor Security Level",
                tint = MonolithPalette.PureWhite,
                modifier = Modifier.size(18.dp)
            )
            StatusDot(
                color = securityLevel.dotColor(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
            )
        }

        // Minimalist URL Bar
        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MonolithPalette.OledBlack.copy(alpha = 0.6f))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isLoading) Icons.Rounded.Refresh else Icons.Rounded.Lock,
                contentDescription = null,
                tint = MonolithPalette.SystemGray,
                modifier = Modifier
                    .size(14.dp)
                    .tactilePress(onClick = onReload)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (urlInput.isEmpty()) {
                    Text(
                        text = "Search or enter address",
                        color = MonolithPalette.SystemGray,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    singleLine = true,
                    cursorBrush = SolidColor(MonolithPalette.PureWhite),
                    textStyle = TextStyle(
                        color = MonolithPalette.PureWhite,
                        fontSize = 14.sp
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            focusManager.clearFocus()
                            onSubmitUrl()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Burn Session Action
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MonolithPalette.OledBlack.copy(alpha = 0.55f))
                .tactilePress(onClick = onBurnSession),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = "Burn Session",
                tint = MonolithPalette.PureWhite,
                modifier = Modifier.size(19.dp)
            )
            StatusDot(
                color = MonolithPalette.DotParanoid,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
            )
        }
    }
}
