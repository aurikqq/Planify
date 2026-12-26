package com.aurikqq.planify

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.aurikqq.planify.components.PlanRow

/** Store only cards with extra rows. Ordinary cards still occupy one lazy item. */
internal class CardSections(count: Int, extra: Map<Int, Int>) {
    private val indices = extra.keys.sorted().toIntArray()
    private val ends = LongArray(indices.size)
    val size: Int

    init {
        var offset = 0L
        for (i in indices.indices) {
            offset += extra.getValue(indices[i])
            ends[i] = indices[i] + offset
        }
        size = (count.toLong() + offset).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun start(index: Int): Int {
        val pos = indices.binarySearch(index)
        val prev = (if (pos < 0) pos.inv() else pos) - 1
        val extra = if (prev < 0) 0 else ends[prev] - indices[prev]
        return (index.toLong() + extra).coerceAtMost(Int.MAX_VALUE - 1L).toInt()
    }

    fun index(slot: Int): Int {
        val pos = ends.binarySearch(slot.toLong())
        if (pos >= 0) return indices[pos]
        val next = pos.inv()
        val offset = if (next == 0) 0 else (ends[next - 1] - indices[next - 1]).toInt()
        return if (next == indices.size) slot - offset else minOf(slot - offset, indices[next])
    }
}

internal class CardLines(text: String) {
    private val lines = text.lines()
    private val visible = lines.indices.filter { lines[it].isNotBlank() }
    val extra = if (visible.size > 64) (visible.size - 1) / 8 else 0

    @Composable
    fun Rows(part: Int, prefix: String, plainWhenEmpty: Boolean = false, onToggle: (Int) -> Unit) {
        val first = part * 8
        val end = if (extra == 0) visible.size else minOf(first + 8, visible.size)
        for (row in first until end) {
            val source = visible[row]
            if (plainWhenEmpty && prefix.isEmpty()) {
                androidx.compose.material3.Text(lines[source], color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            } else PlanRow(lines[source], prefix) { onToggle(source) }
        }
    }
}

/** Clip just the seams, so adjacent lazy items share one outline and one shadow. */
@Composable
internal fun CardSection(
    first: Boolean, last: Boolean, modifier: Modifier = Modifier,
    summary: Boolean = false,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val inset = if (summary) 0.dp else 8.dp
    val horizontal = if (summary) 12.dp else 16.dp
    val vertical = if (summary) 8.dp else 16.dp
    val corners = MaterialTheme.shapes.medium
    val square = RoundedCornerShape(0.dp)
    val shape = if (first && last) corners else corners.copy(
        topStart = if (first) corners.topStart else square.topStart,
        topEnd = if (first) corners.topEnd else square.topEnd,
        bottomStart = if (last) corners.bottomStart else square.bottomStart,
        bottomEnd = if (last) corners.bottomEnd else square.bottomEnd
    )
    Card(
        shape = shape,
        elevation = CardDefaults.cardElevation(if (summary) 2.dp else 4.dp),
        modifier = modifier.then(if (summary) Modifier else Modifier.widthIn(max = 800.dp))
            .fillMaxWidth()
            .then(if (!summary && first && last) Modifier.defaultMinSize(minHeight = 120.dp) else Modifier)
            .padding(inset, if (first) inset else 0.dp, inset, if (last) inset else 0.dp)
            .then(if (first && last) Modifier else Modifier.drawWithContent {
                val margin = 12.dp.toPx()
                clipRect(-margin, if (first) -margin else 0f, size.width + margin,
                    size.height + if (last) margin else 0f) { this@drawWithContent.drawContent() }
            })
    ) {
        val click = if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier
        Column(
            click.fillMaxWidth().padding(horizontal, if (first) vertical else 0.dp, horizontal, if (last) vertical else 0.dp),
            content = content
        )
    }
}

// Do not split or allocate lists for short or collapsed cards during lazy-list indexing.
internal fun longCardLines(text: String): CardLines? {
    if (text.length < 129) return null
    var breaks = 0
    for (c in text) {
        if ((c == '\n' || c == '\r') && ++breaks == 64) return CardLines(text).takeIf { it.extra > 0 }
    }
    return null
}
