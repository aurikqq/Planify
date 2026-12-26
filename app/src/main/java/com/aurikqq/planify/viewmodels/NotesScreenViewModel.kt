package com.aurikqq.planify.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aurikqq.planify.Repository
import com.aurikqq.planify.screens.NotesScreenUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Note(
    val id: String = "",
    val title: String = "",
    val text: String = "",
    val isExpanded: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

@Suppress("UNCHECKED_CAST")
class NotesScreenViewModelFactory(
    private val repo: Repository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NotesScreenViewModel::class.java)) {
            return NotesScreenViewModel(repo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

class NotesScreenViewModel(private val repo: Repository) : ViewModel() {
    private val _uiState = MutableStateFlow(NotesScreenUiState())
    val uiState: StateFlow<NotesScreenUiState> = _uiState.asStateFlow()


    private val edited = MutableStateFlow<Note?>(null)
    val editingNote = edited.asStateFlow()

    init {
        observeRepositoryChanges()
    }

    private fun observeRepositoryChanges() {
        viewModelScope.launch {
            repo.notesUpdatedFlow.collect {
                val owner = repo.accountChanged.value
                val needsDraft = !_uiState.value.loaded || _uiState.value.email != owner
                if (needsDraft) {
                    edited.value = null
                    _uiState.value = NotesScreenUiState()
                }
                val snapshot = withContext(Dispatchers.IO) {
                    NotesScreenUiState(
                        loaded = true, notes = repo.displayedNotes(),
                        tempNoteTitle = repo.getTempNoteTitle(), tempNote = repo.getTempNoteText(),
                        plansPrefix = repo.getPlansPrefix(), isNotesButtonAtEnd = repo.getNotesButtonPlacement(),
                        isSignedIn = repo.getIsSignedIn(), email = owner
                    )
                }
                if (owner != repo.accountChanged.value) return@collect
                _uiState.update { current ->
                    if (needsDraft) snapshot else current.copy(
                        notes = if (current.editingId != null && snapshot.notes.none { it.id == current.editingId }) {
                            // Keep the open editor reachable even if the remote record disappears.
                            (snapshot.notes + current.notes.filter { it.id == current.editingId }).toMutableList()
                        } else snapshot.notes,
                        plansPrefix = snapshot.plansPrefix, isNotesButtonAtEnd = snapshot.isNotesButtonAtEnd,
                        isSignedIn = snapshot.isSignedIn
                    )
                }
            }
        }
    }

    fun onNoteTextInput(input: String) {
        repo.setTempNoteText(input)
        _uiState.update {
            it.copy(
                tempNote = input
            )
        }
    }

    fun beginEditing(note: Note) {
        edited.value = note
        _uiState.update { it.copy(editingId = note.id) }
    }

    fun editTitle(input: String) = edited.update { it?.copy(title = input) }
    fun editText(input: String) = edited.update { it?.copy(text = input) }

    fun finishEditing() {
        val note = edited.value ?: return
        if (_uiState.value.email != repo.accountChanged.value) return
        setNote(note)
        _uiState.update { it.copy(editingId = null) }
        edited.value = null
    }

    fun onNoteTitleInput(input: String) {
        repo.setTempNoteTitle(input)
        _uiState.update {
            it.copy(
                tempNoteTitle = input
            )
        }
    }
    // TODO manage these methods, there's plenty of them and they're small - do they actually have point?

    fun isAddingNote(value: Boolean) {
        _uiState.update {
            it.copy(
                isAddingNote = value
            )
        }
        if (!value) {
            repo.setTempNoteTitle("")
            repo.setTempNoteText("")
            _uiState.update {
                it.copy(
                    tempNoteTitle = "",
                    tempNote = ""
                )
            }
        }
    }

    fun setNote(note: Note = Note()) {
        val isNew = note.id.isBlank()
        val finalNote = if (isNew) Note(
            UUID.randomUUID().toString(),
            _uiState.value.tempNoteTitle,
            _uiState.value.tempNote,
            timestamp = System.currentTimeMillis()
        ) else note

        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        if (!isNew) {
            _uiState.update { state ->
                val newNotes = state.notes.map { if (it.id == finalNote.id) finalNote else it }.toMutableList()
                state.copy(notes = newNotes)
            }
        }

        viewModelScope.launch {
            repo.saveNote(finalNote, owner)
            if (owner != repo.accountChanged.value) return@launch
            if (isNew) {
                if (_uiState.value.tempNoteTitle == finalNote.title) repo.setTempNoteTitle("")
                if (_uiState.value.tempNote == finalNote.text) repo.setTempNoteText("")
            }
            _uiState.update {
                it.copy(
                    isAddingNote = !isNew && it.isAddingNote,
                    tempNoteTitle = if (isNew && it.tempNoteTitle == finalNote.title) "" else it.tempNoteTitle,
                    tempNote = if (isNew && it.tempNote == finalNote.text) "" else it.tempNote
                )
            }
        }
    }

    fun removeNote(note: Note) {
        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        _uiState.update { state ->
            val newNotes = state.notes.filter { it.id != note.id }.toMutableList()
            state.copy(notes = newNotes)
        }
        viewModelScope.launch { repo.removeNote(note, owner) }
    }

    fun toggleNotePlanCompletion(note: Note, index: Int) {
        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        viewModelScope.launch { repo.toggleNoteLine(note.id, index, owner) }
    }

    fun isOnline() : Boolean {
        return repo.isOnline()
    }

/*
    fun updateWidget(note: Note) {
        viewModelScope.launch {
            //repo.updateTextWidgetData(TextWidgetDataTypes.NOTE, note.id)
        }
    }
*/
}