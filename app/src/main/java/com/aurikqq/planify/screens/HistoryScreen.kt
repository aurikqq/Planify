package com.aurikqq.planify.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aurikqq.planify.PREFERENCES_NAME
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.components.PlansUnit
import com.aurikqq.planify.components.CardMotionMillis
import com.aurikqq.planify.components.CardPlacement
import com.aurikqq.planify.components.cardCollapse
import com.aurikqq.planify.components.cardExpand
import com.aurikqq.planify.viewmodels.HistoryScreenViewModel
import com.aurikqq.planify.viewmodels.HistoryScreenViewModelFactory

data class HistoryScreenUiState(
    val loaded: Boolean = false,
    val plansList: MutableList<Pair<String, String>> = mutableListOf(),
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
    val historyKeys = remember(uiState.plansList) {
        val occurrences = mutableMapOf<String, Int>()
        uiState.plansList.map { plan ->
            val count = occurrences.getOrDefault(plan.second, 0)
            occurrences[plan.second] = count + 1
            "${plan.second}#$count"
        }
    }

    val cardPlacement = remember { CardPlacement() }
    val height by animateDpAsState(if (uiState.plansList.isNotEmpty()) 24.dp else 48.dp, tween())
    LazyColumn(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
        contentPadding = PaddingValues(
            start = 8.dp, top = height, end = 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 80.dp + 32.dp
        ),
        modifier = Modifier
            .fillMaxSize()
    ) {
        if (uiState.plansList.isNotEmpty()) {
            itemsIndexed(uiState.plansList, key = { index, _ -> historyKeys[index] }) { _, plan ->
                var isCardExpanded by rememberSaveable(plan.second) { mutableStateOf(false) }
                val expansion = remember { MutableTransitionState(isCardExpanded) }
                cardPlacement.Track(expansion)
                val deg by animateFloatAsState(if (isCardExpanded) 180f else 0f, tween(CardMotionMillis))
                Card(
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier
                        .animateItem(placementSpec = cardPlacement.spec)
                        .widthIn(max = 800.dp)
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 120.dp)
                        .padding(8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = repository.historyDateLabel(plan.second),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                            )
                            IconButton(
                                onClick = {
                                    isCardExpanded = !isCardExpanded
                                    expansion.targetState = isCardExpanded
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(if (isCardExpanded) R.string.a11y_collapse else R.string.a11y_expand),
                                    modifier = Modifier
                                        .rotate(deg)
                                )
                            }
                        }
                        AnimatedVisibility(
                            visibleState = expansion,
                            enter = cardExpand,
                            exit = cardCollapse
                        ) {
                            Column {
                                plan.first.lines().forEachIndexed { index, str ->
                                    if (str.isNotBlank()) {
                                        if (str.trimStart().startsWith(uiState.plansPrefix)) {
                                            val prefix = uiState.plansPrefix
                                            val isDone = str.trimStart().startsWith("$prefix*")
                                            val cleanText = if (isDone) {
                                                str.replaceFirst("$prefix*", "").trim()
                                            } else {
                                                str.replaceFirst(prefix, "").trim()
                                            }

                                            PlansUnit(
                                                isDone = isDone,
                                                text = cleanText,
                                                onClick = { viewModel.toggleHistoryPlanCompletion(plan.second, index) }
                                            )
                                        } else {
                                            Text(
                                                text = str,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row (horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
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
                Spacer(modifier = Modifier.size(16.dp))
            }
        } else {
            item("empty") {
                Text(
                    text = stringResource(R.string.history_empty_message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.animateItem(placementSpec = cardPlacement.spec).padding(start = 16.dp)
                )
            }
        }
    }
}