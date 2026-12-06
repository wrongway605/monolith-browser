package com.monolith.browser.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.browser.data.SecurityLevel

object MonolithPalette {
    val OledBlack = Color(0xFF000000)
    val PureWhite = Color(0xFFFFFFFF)
    val SystemGray = Color(0xFF8E8E93)
    val SubtleDivider = Color(0xFF2C2C2E)
    val GlassFill = Color(0xFF1C1C1E).copy(alpha = 0.78f)
    val ElevatedGlassFill = Color(0xFF242426).copy(alpha = 0.86f)
    val SpecularTop = Color.White.copy(alpha = 0.28f)
    val SpecularBottom = Color.White.copy(alpha = 0.04f)

    // Strictly constrained 6.dp semantic indicator dots
    val DotStandard = Color(0xFF34C759) // Emerald
    val DotSafer = Color(0xFFFF9F0A)    // Amber
    val DotParanoid = Color(0xFFFF453A) // Crimson
}

object MonolithMotion {
    fun <T> fluidSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 380f
    )
}

val MonolithTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        letterSpacing = (-0.5).sp,
        color = MonolithPalette.PureWhite
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        letterSpacing = (-0.2).sp,
        color = MonolithPalette.PureWhite
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = MonolithPalette.PureWhite
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
        color = MonolithPalette.SystemGray
    )
)

val TabularMonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    fontFeatureSettings = "tnum",
    color = MonolithPalette.PureWhite
)

fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(28.dp),
    fillColor: Color = MonolithPalette.GlassFill,
    borderWidth: Dp = 1.dp
): Modifier = this
    .clip(shape)
    .background(fillColor)
    .border(
        width = borderWidth,
        brush = Brush.verticalGradient(
            colors = listOf(
                MonolithPalette.SpecularTop,
                MonolithPalette.SpecularBottom
            )
        ),
        shape = shape
    )

fun Modifier.tactilePress(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = MonolithMotion.fluidSpring(),
        label = "tactileScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color)
    )
}

fun SecurityLevel.dotColor(): Color = when (this) {
    SecurityLevel.STANDARD -> MonolithPalette.DotStandard
    SecurityLevel.SAFER -> MonolithPalette.DotSafer
    SecurityLevel.PARANOID -> MonolithPalette.DotParanoid
}
