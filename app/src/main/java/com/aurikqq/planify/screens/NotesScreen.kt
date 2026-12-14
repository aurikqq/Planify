package com.aurikqq.planify.screens

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aurikqq.planify.PREFERENCES_NAME
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.components.AnimatedNoteActionButton
import com.aurikqq.planify.components.AnimatedButton
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.AnimatedTonalButton
import com.aurikqq.planify.components.PlansUnit
import com.aurikqq.planify.components.CardMotionMillis
import com.aurikqq.planify.components.CardPlacement
import com.aurikqq.planify.components.cardCollapse
import com.aurikqq.planify.components.cardExpand
import com.aurikqq.planify.ui.theme.PlanifyTheme
import com.aurikqq.planify.viewmodels.Note
import com.aurikqq.planify.viewmodels.NotesScreenViewModel
import com.aurikqq.planify.viewmodels.NotesScreenViewModelFactory

data class NotesScreenUiState(
    val loaded: Boolean = false,
    val notes: MutableList<Note> = mutableListOf(),
    val tempNoteTitle: String = "",
    val tempNote: String = "",
    val isAddingNote: Boolean = false,
    val isEditing: Boolean = false,
    val isSignedIn: Boolean = false,
    val email: String = "",
    val plansPrefix: String = "--",
    val isNotesButtonAtEnd: Boolean = true
)

@Composable
fun NotesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    val viewModel: NotesScreenViewModel = viewModel(
        factory = NotesScreenViewModelFactory(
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
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var pendingDelete by remember { mutableStateOf<Note?>(null) }
    pendingDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.note_delete_title)) },
            text = { Text(stringResource(R.string.note_delete_confirm, note.title)) },
            confirmButton = { TextButton(onClick = {
                pendingDelete = null
                viewModel.removeNote(note)
            }) { Text(stringResource(R.string.a11y_delete)) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) {
                Text(stringResource(R.string.button_cancel))
            } }
        )
    }

    val cardPlacement = remember { CardPlacement() }
    val height by animateDpAsState(if (uiState.notes.isNotEmpty()) 24.dp else 48.dp, tween())
    LazyColumn(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
        contentPadding = PaddingValues(
            start = 8.dp, top = height, end = 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 80.dp + 32.dp
        ),
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        if (uiState.notes.isNotEmpty()) {
            if (!uiState.isNotesButtonAtEnd) {
                addNoteSection(uiState, viewModel)
                item { Spacer(Modifier.size(16.dp)) }
            }

            items(uiState.notes, key = { it.id }) { note ->
                NoteCard(note, viewModel, uiState,
                    keyboardController, focusRequester, Modifier.animateItem(placementSpec = cardPlacement.spec),
                    cardPlacement, onDelete = { pendingDelete = note })
            }

            if (uiState.isNotesButtonAtEnd) {
                addNoteSection(uiState, viewModel)
            }
        } else {
            item("empty") {
                Column(Modifier.animateItem(placementSpec = cardPlacement.spec).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.AutoMirrored.Filled.HelpOutline,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    stringResource(R.string.notes_empty_message),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 8.dp)
                )

                Spacer(modifier = Modifier.size(24.dp))

                EmptyNoteCard(uiState, viewModel, Modifier)

                Spacer(modifier = Modifier.size(24.dp))
                }
            }
            item {
                val isEnabled = uiState.tempNote.isNotBlank() && uiState.tempNoteTitle.isNotBlank()

                AnimatedButton(
                    onClick = { viewModel.setNote() },
                    enabled = isEnabled
                ) {
                    Text(stringResource(R.string.button_set_plans))
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.addNoteSection(
    uiState: NotesScreenUiState,
    viewModel: NotesScreenViewModel
) {
    item("addNote") {
        AnimatedContent(
            targetState = uiState.isAddingNote,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) },
            label = "addNoteEditor"
        ) { adding ->
            if (!adding) {
                val isEnabled = !uiState.isEditing && !uiState.isAddingNote

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedButton(
                        onClick = { viewModel.isAddingNote(true) },
                        enabled = isEnabled
                    ) {
                        Text(stringResource(R.string.label_add_note))
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyNoteCard(uiState, viewModel, Modifier)

                    Spacer(Modifier.size(32.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceAround,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ElevatedButton(
                            onClick = { viewModel.isAddingNote(false) }
                        ) {
                            Text(stringResource(R.string.button_cancel))
                        }

                        val isSetEnabled =
                            uiState.isAddingNote && uiState.tempNote.isNotBlank() && uiState.tempNoteTitle.isNotBlank()

                        AnimatedButton(
                            onClick = {
                                viewModel.setNote()
                            },
                            enabled = isSetEnabled
                        ) {
                            Text(stringResource(R.string.button_add_plans))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: Note, viewModel: NotesScreenViewModel, uiState: NotesScreenUiState,
    keyboardController: SoftwareKeyboardController?, focusRequester: FocusRequester, modifier: Modifier,
    cardPlacement: CardPlacement,
    onDelete: () -> Unit
) {
    Box(modifier) {
        Card(
            elevation = CardDefaults.cardElevation(4.dp),
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxWidth()
                .defaultMinSize(minHeight = 120.dp)
                .padding(8.dp)
        ) {
            var isEditing by remember { mutableStateOf(false) }
            var isExpanded by rememberSaveable(note.id) { mutableStateOf(note.isExpanded) }
            val expansion = remember { MutableTransitionState(isExpanded) }
            if (!isEditing) cardPlacement.Track(expansion)
            val deg by animateFloatAsState(if (isExpanded) 180f else 0f, tween(CardMotionMillis))

            Column(modifier = Modifier.padding(16.dp)) {
                if (!isEditing) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            note.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                        )
                        IconButton(
                            onClick = {
                                isExpanded = !isExpanded
                                expansion.targetState = isExpanded
                                viewModel.setNote(note.copy(isExpanded = isExpanded))
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.KeyboardArrowDown, stringResource(if (isExpanded) R.string.a11y_collapse else R.string.a11y_expand),
                                modifier = Modifier.rotate(deg)
                            )
                        }
                    }
                    AnimatedVisibility(
                        visibleState = expansion,
                        enter = cardExpand,
                        exit = cardCollapse
                    ) {
                        Column {
                            note.text.lines().forEachIndexed { index, str ->
                                if (str.isNotBlank()) {
                                    val prefix = uiState.plansPrefix
                                    if (str.trimStart().startsWith(prefix)) {
                                        val isDone = str.trimStart().startsWith("$prefix*")
                                        val cleanText = if (isDone) {
                                            str.replaceFirst("$prefix*", "").trim()
                                        } else {
                                            str.replaceFirst(prefix, "").trim()
                                        }

                                        PlansUnit(
                                            isDone = isDone,
                                            text = cleanText,
                                            onClick = { viewModel.toggleNotePlanCompletion(note, index) }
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
                } else {
                    OutlinedTextField(
                        value = note.title,
                        onValueChange = {
                            viewModel.onNoteTitleEditingInput(note, it)
                        },
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .fillMaxWidth()
                    )

                    LaunchedEffect(Unit) {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                    OutlinedTextField(
                        value = note.text,
                        onValueChange = {
                            viewModel.onNoteTextEditingInput(note, it)
                        },
                        textStyle = LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
                Spacer(modifier = Modifier.size(16.dp))

                Row(
                    horizontalArrangement = if (isExpanded) Arrangement.SpaceBetween else Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isEditing) {
                        Row {
                            if (isExpanded) {
                                val isChangeEnabled = !uiState.isEditing && !uiState.isAddingNote
                                AnimatedNoteActionButton(
                                    onClick = {
                                        isEditing = true
                                        viewModel.isEditing(true)
                                    },
                                    enabled = isChangeEnabled
                                ) {
                                    Text(stringResource(R.string.button_change))
                                }
                            }
                        }

                        IconButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Delete, stringResource(R.string.a11y_delete))
                        }
                    } else {
                        if (isSystemInDarkTheme()) {
                            AnimatedElevatedButton(
                                onClick = {
                                    isEditing = false
                                    viewModel.setNote(note)
                                    viewModel.isEditing(false)

                                    //viewModel.updateWidget(note)
                                }
                            ) {
                                Text(stringResource(R.string.button_finish_editing))
                            }
                        }
                        else {
                            AnimatedButton(
                                onClick = {
                                    isEditing = false
                                    viewModel.setNote(note)
                                    viewModel.isEditing(false)

                                    //viewModel.updateWidget(note)
                                }
                            ) {
                                Text(stringResource(R.string.button_finish_editing))
                            }
                        }
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.size(16.dp))
}

@Composable
fun EmptyNoteCard(uiState: NotesScreenUiState, viewModel: NotesScreenViewModel, modifier: Modifier) {
// modifier cause spring animation is impossible to use outside of lazy column, I guess
    Card(
        elevation = CardDefaults.cardElevation(4.dp),
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxWidth()
            .defaultMinSize(minHeight = 120.dp)
            .animateContentSize(tween(CardMotionMillis))
            .padding(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = uiState.tempNoteTitle,
                onValueChange = { viewModel.onNoteTitleInput(it) },
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
                placeholder = { Text(stringResource(R.string.hint_note_title)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = modifier
                    .height(52.dp)
                    .defaultMinSize(minWidth = 240.dp)
            )

            Spacer(modifier = Modifier.size(16.dp))

            OutlinedTextField(
                value = uiState.tempNote,
                onValueChange = { viewModel.onNoteTextInput(it) },
                placeholder = { Text(stringResource(R.string.hint_note_text)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = modifier
                    .defaultMinSize(minHeight = 120.dp)
                    .sizeIn(maxHeight = 800.dp)
                    .fillMaxWidth()
            )
        }
    }
}

@Preview(showSystemUi = true, showBackground = true, locale = "ru")
@Composable
fun ConstantPlansPreview() {
    PlanifyTheme {
        NotesScreen()
    }
}