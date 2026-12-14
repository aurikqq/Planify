package com.aurikqq.planify

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScreenTopBar(title: String, underline: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val titleColor = MaterialTheme.colorScheme.primary
            Box(Modifier.weight(1f)) {
                Text(
                    title,
                    color = titleColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = if (underline) Modifier.screenTitleUnderline(titleColor) else Modifier
                )
            }
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                actions()
            }
        }
        HorizontalDivider()
    }
}

internal fun Modifier.screenTitleUnderline(color: Color): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset(0f, size.height + 4.dp.toPx()),
        size = Size(size.width, 3.dp.toPx()),
        cornerRadius = CornerRadius(50f, 50f)
    )
}
