package com.aurikqq.planify.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextLayoutResult

@Composable
fun PlansUnit(isDone: Boolean, text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val color by animateColorAsState(
        if (isDone) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.onSurface,
        label = "color"
    )
    val strikethrough by animateFloatAsState(if (isDone) 1f else 0f, label = "strikethrough")

    var textLayout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isDone, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(vertical = 3.dp)
    ) {
        Checkbox(
            checked = isDone,
            enabled = enabled,
            onCheckedChange = null
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            onTextLayout = { textLayout = it },
            color = color,
            modifier = Modifier.drawWithContent {
                drawContent()

                if (strikethrough > 0f) {
                    textLayout?.let { layout ->
                        for (line in 0 until layout.lineCount) {
                            val left = layout.getLineLeft(line)
                            val right = layout.getLineRight(line)
                            val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f + 1.dp.toPx()
                            drawLine(
                                color = color,
                                start = Offset(left, y),
                                end = Offset(left + (right - left) * strikethrough, y),
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }
                    }
                }
            }
        )
    }
}

/** Keep source indices even when blank rows are omitted. */
@Composable
internal fun PlanRow(line: String, prefix: String, enabled: Boolean = true, onToggle: () -> Unit) {
    if (line.isBlank()) return
    val trimmed = line.trimStart()
    if (trimmed.startsWith(prefix)) {
        val done = trimmed.startsWith("$prefix*")
        val clean = trimmed.removePrefix(if (done) "$prefix*" else prefix).trim()
        val indentation = line.take(line.length - trimmed.length)
        PlansUnit(done, indentation + clean, onToggle, enabled)
    } else {
        Text(line, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    }
}
