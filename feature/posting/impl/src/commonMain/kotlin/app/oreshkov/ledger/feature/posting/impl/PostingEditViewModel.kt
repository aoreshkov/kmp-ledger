package app.oreshkov.ledger.feature.posting.impl

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import app.oreshkov.ledger.core.common.result.runCatchingCancellable
import app.oreshkov.ledger.core.domain.GetPostingUseCase
import app.oreshkov.ledger.core.domain.SavePostingUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Provided

sealed interface PostingEditUiState {
    data object Loading : PostingEditUiState
    data object Error : PostingEditUiState
    data object NotFound : PostingEditUiState

    /**
     * The form around the narrative. The text itself is not here: it lives in
     * [PostingEditViewModel.narrative], a `TextFieldState` the field edits directly, so the
     * checks that depend on it take the current text.
     */
    data class Editing(
        val isEditMode: Boolean = false,
        val narrativeTouched: Boolean = false,
        val saveError: Boolean = false,
        val isSaving: Boolean = false,
        /** The posting was persisted; the screen leaves as soon as it sees this. */
        val isSaved: Boolean = false,
    ) : PostingEditUiState {
        fun isValid(narrative: CharSequence): Boolean = narrative.isNotBlank()
        fun showsNarrativeError(narrative: CharSequence): Boolean = narrativeTouched && narrative.isBlank()
    }
}

@OptIn(SavedStateHandleSaveableApi::class)
@KoinViewModel
class PostingEditViewModel(
    @Provided private val getPostingUseCase: GetPostingUseCase,
    @Provided private val savePostingUseCase: SavePostingUseCase,
    @InjectedParam private val postingId: String?,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /**
     * The draft, edited in place by the text field. Held here rather than remembered in the
     * screen so the ViewModel stays the one owner of the form (save reads it at tap time), and
     * saved through [savedStateHandle] so an unsaved draft survives process death, which
     * the ViewModel itself does not.
     */
    val narrative: TextFieldState =
        savedStateHandle.saveable(KEY_NARRATIVE, saver = TextFieldState.Saver) { TextFieldState() }

    /**
     * Whether [narrative] already holds the posting's text, or a draft made from it. Saved with
     * the draft: after process death an edit screen keeps the user's text instead of reloading
     * the stored one, while a screen that died before its first load still loads it.
     */
    private var seeded: Boolean
        get() = savedStateHandle[KEY_SEEDED] ?: (postingId == null)
        set(value) { savedStateHandle[KEY_SEEDED] = value }

    /** The last text this ViewModel set itself; any other text came from the user. */
    private var programmaticText: String = narrative.text.toString()

    private val _uiState = MutableStateFlow(
        if (postingId != null) PostingEditUiState.Loading
        else PostingEditUiState.Editing(narrativeTouched = savedStateHandle[KEY_TOUCHED] ?: false)
    )
    val uiState: StateFlow<PostingEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            snapshotFlow { narrative.text.toString() }.collect { text ->
                if (text != programmaticText) markTouched()
            }
        }
        loadPosting()
    }

    fun retry() {
        loadPosting()
    }

    private fun loadPosting() {
        if (postingId == null) return
        _uiState.value = PostingEditUiState.Loading
        viewModelScope.launch {
            // One-shot snapshot to seed the form. Using first() lets the underlying
            // Room flow complete so the coroutine ends — retry() can no longer stack
            // additional, never-completing collectors on top of each other.
            _uiState.value = runCatchingCancellable { getPostingUseCase(postingId).first() }.fold(
                onSuccess = { posting ->
                    if (posting != null) {
                        if (!seeded) {
                            programmaticText = posting.narrative
                            // Qualified: projects generated from this one may give the field and
                            // the parameter the same name.
                            this@PostingEditViewModel.narrative.setTextAndPlaceCursorAtEnd(posting.narrative)
                            seeded = true
                        }
                        PostingEditUiState.Editing(
                            isEditMode = true,
                            narrativeTouched = savedStateHandle[KEY_TOUCHED] ?: false,
                        )
                    } else {
                        PostingEditUiState.NotFound
                    }
                },
                onFailure = { PostingEditUiState.Error }
            )
        }
    }

    fun savePosting() {
        // Read once: the field is read-only while saving, but the write must persist exactly
        // the text that was checked.
        val text = narrative.text.toString()
        val previous = _uiState.getAndUpdate { state ->
            if (state !is PostingEditUiState.Editing || state.isSaving) state
            else state.copy(narrativeTouched = true, saveError = false, isSaving = state.isValid(text))
        }
        if (previous is PostingEditUiState.Editing) savedStateHandle[KEY_TOUCHED] = true
        // Re-entry guard: a second tap while a save is in flight must not start another
        // write (in create mode that inserts a duplicate row and navigates back twice).
        if (previous !is PostingEditUiState.Editing || previous.isSaving || !previous.isValid(text)) return

        viewModelScope.launch {
            savePostingUseCase(
                id = postingId,
                narrative = text
            ).onSuccess {
                // State, not a one-off event: a screen that is not composed right now
                // (rotation, section switch) still sees it on return and leaves.
                // isSaving stays true: the screen is navigating away, so Save stays disabled.
                updateEditing { it.copy(isSaved = true) }
            }.onFailure {
                updateEditing { it.copy(saveError = true, isSaving = false) }
            }
        }
    }

    /** Consumes the save error once its snackbar has been shown, so it is not shown again. */
    fun onSaveErrorShown() = updateEditing { it.copy(saveError = false) }

    private fun markTouched() {
        savedStateHandle[KEY_TOUCHED] = true
        updateEditing { if (it.narrativeTouched) it else it.copy(narrativeTouched = true) }
    }

    private fun updateEditing(block: (PostingEditUiState.Editing) -> PostingEditUiState.Editing) {
        _uiState.update { if (it is PostingEditUiState.Editing) block(it) else it }
    }
}

// Top-level rather than in a private companion, whose consts still compile to public static
// fields on the ViewModel class and so would surface in the public API dump.
private const val KEY_NARRATIVE = "narrative"
private const val KEY_SEEDED = "narrativeSeeded"
private const val KEY_TOUCHED = "narrativeTouched"
