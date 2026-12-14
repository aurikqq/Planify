package com.aurikqq.planify

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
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
            Text(title, color = MaterialTheme.colorScheme.primary, fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (underline) TextDecoration.Underline else null, modifier = Modifier.weight(1f))
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                actions()
            }
        }
        HorizontalDivider()
    }
}
