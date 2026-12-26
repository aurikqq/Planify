package com.aurikqq.planify.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aurikqq.planify.PREFERENCES_NAME
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.CardLines
import com.aurikqq.planify.CardSection
import com.aurikqq.planify.CardSections
import com.aurikqq.planify.longCardLines
import com.aurikqq.planify.isTablet
import com.aurikqq.planify.components.CardMotionMillis
import com.aurikqq.planify.components.CardPlacement
import com.aurikqq.planify.components.cardCollapse
import com.aurikqq.planify.components.cardExpand
import com.aurikqq.planify.viewmodels.HistoryScreenViewModel
import com.aurikqq.planify.viewmodels.HistoryScreenViewModelFactory

data class HistoryScreenUiState(
    val loaded: Boolean = false,
    val plansList: List<Pair<String, String>> = emptyList(),
    val byDate: Map<java.time.LocalDate, Pair<String, String>> = emptyMap(),
    val email: String = "",
    val isSignedIn: Boolean = false,
    val plansPrefix: String = ""
)

@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val viewModel: HistoryScreenViewModel = viewModel(
        factory = HistoryScreenViewModelFactory(
            (context.applicationContext as com.aurikqq.planify.PlanifyApp).repository
        )
    )

    val uiState by viewModel.uiState.collectAsState()
    val repository = (context.applicationContext as com.aurikqq.planify.PlanifyApp).repository
    val owner by repository.accountChanged.collectAsState()
    if (!uiState.loaded || uiState.email != owner) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }


    var pendingDelete by remember { mutableStateOf<Pair<String, String>?>(null) }
    pendingDelete?.let { plan ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.history_delete_title)) },
            text = { Text(stringResource(R.string.history_delete_confirm, repository.historyDateLabel(plan.second))) },
            confirmButton = { TextButton(onClick = {
                pendingDelete = null
                viewModel.removeFromHistory(plan.second, plan.first)
            }) { Text(stringResource(R.string.a11y_delete)) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) {
                Text(stringResource(R.string.button_cancel))
            } }
        )
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val dateLabels = remember(locale, repository) { android.util.LruCache<String, String>(64) }
    // Each storage key is unique, including migrated conflicts with a hash suffix.
    val rows = uiState.plansList
    var expanded by rememberSaveable(owner) { mutableStateOf(listOf<String>()) }
    val historyIndices = remember(rows, expanded.isEmpty()) {
        if (expanded.isEmpty()) emptyMap() else rows.indices.associateBy { rows[it].second }
    }
    val longCards = remember(uiState.plansList, expanded) {
        buildMap<Int, CardLines> {
            for (id in expanded) {
                val index = historyIndices[id] ?: continue
                longCardLines(uiState.plansList[index].first)?.let { put(index, it) }
            }
        }
    }
    val sections = remember(rows.size, longCards) {
        CardSections(rows.size, longCards.mapValues { it.value.extra })
    }
    val cardPlacement = remember { CardPlacement() }
    val height by animateDpAsState(if (uiState.plansList.isNotEmpty()) 24.dp else 48.dp, tween())
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (isTablet(context)) 2 else 1),
        contentPadding = PaddingValues(
            start = 8.dp, top = height, end = 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 80.dp + 32.dp
        ),
        modifier = Modifier
            .fillMaxSize()
    ) {
        if (uiState.plansList.isNotEmpty()) {
            items(
                count = sections.size,
                key = { slot ->
                    val index = sections.index(slot)
                    val part = slot - sections.start(index)
                    if (part == 0) rows[index].second else "history-part-$part-${rows[index].second}"
                },
                span = { slot ->
                    // Keep the virtual sections of an expanded long card in a single vertical stack.
                    GridItemSpan(if (sections.index(slot) in longCards) maxLineSpan else 1)
                }
            ) { slot ->
                val index = sections.index(slot)
                val part = slot - sections.start(index)
                val plan = uiState.plansList[index]
                val id = rows[index].second
                val isCardExpanded = id in expanded
                val last = part == (longCards[index]?.extra ?: 0)
                val expansion = remember { MutableTransitionState(isCardExpanded) }
                // Other sections of a long card can also initiate the toggle.
                if (expansion.targetState != isCardExpanded) {
                    SideEffect { expansion.targetState = isCardExpanded }
                }
                cardPlacement.Track(expansion)
                val deg by animateFloatAsState(if (isCardExpanded) 180f else 0f, tween(CardMotionMillis))
                CardSection(
                    part == 0, last, Modifier.animateItem(placementSpec = cardPlacement.spec),
                    onClickLabel = stringResource(if (isCardExpanded) R.string.a11y_collapse else R.string.a11y_expand),
                    onClick = {
                        expanded = if (id in expanded) expanded - id else expanded + id
                        expansion.targetState = id in expanded
                    }
                ) {
                    Column {
                        if (part == 0) Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = remember(id, dateLabels) {
                                    dateLabels.get(id) ?: repository.historyDateLabel(id).also { dateLabels.put(id, it) }
                                },
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.graphicsLayer { rotationZ = deg }
                                )
                            }
                        }
                        // Keep the content until the exit finishes, including a reversed transition.
                        if (isCardExpanded || expansion.currentState || !expansion.isIdle) {
                            AnimatedVisibility(
                                visibleState = expansion,
                                enter = cardExpand,
                                exit = cardCollapse
                            ) {
                                Column {
                                    val lines = longCards[index] ?: remember(plan.first) { CardLines(plan.first) }
                                    lines.Rows(part, uiState.plansPrefix) { viewModel.toggleHistoryPlanCompletion(plan.second, it) }
                                }
                            }
                        }

                        if (last) Row (horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(
                                onClick = {
                                    pendingDelete = plan
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Delete, stringResource(R.string.a11y_delete))
                            }
                        }
                    }
                }
                if (last) Spacer(modifier = Modifier.size(16.dp))
            }
        } else {
            item("empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.history_empty_message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.animateItem(placementSpec = cardPlacement.spec).padding(start = 16.dp)
                )
            }
        }
    }
}
