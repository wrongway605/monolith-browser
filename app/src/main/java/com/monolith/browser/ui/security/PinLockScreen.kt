package com.monolith.browser.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PinLockScreen(
    pinLength: Int = 4,
    onPinSubmitted: (String) -> Boolean // true — доступ открыт, false — неверный код
) {
    var entered by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "MONOLITH",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 4.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Индикатор введённых цифр
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(pinLength) { index ->
                val filled = index < entered.length
                val dotColor = when {
                    isError -> Color(0xFFFF453A)
                    filled -> Color.White
                    else -> Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                        .border(1.5.dp, if (isError) Color(0xFFFF453A) else Color(0xFF555558), CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "⌫")
        )

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Spacer(modifier = Modifier.size(72.dp))
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF141416))
                                    .border(1.dp, Color(0xFF2C2C2E), CircleShape)
                                    .clickable {
                                        isError = false
                                        if (key == "⌫") {
                                            if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                        } else if (entered.length < pinLength) {
                                            entered += key
                                            if (entered.length == pinLength) {
                                                val ok = onPinSubmitted(entered)
                                                if (!ok) {
                                                    isError = true
                                                    entered = ""
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Light
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
