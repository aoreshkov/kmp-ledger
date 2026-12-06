package app.oreshkov.ledger.feature.posting.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.oreshkov.ledger.core.compose.resources.Res as CoreRes
import app.oreshkov.ledger.core.compose.resources.back_content_description
import app.oreshkov.ledger.feature.posting.impl.resources.Res
import app.oreshkov.ledger.feature.posting.impl.resources.posting_details_retry
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_error_load_failed
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_error_narrative_required
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_error_not_found
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_error_save_failed
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_go_back
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_field_narrative
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_save
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_title_add
import app.oreshkov.ledger.feature.posting.impl.resources.posting_edit_title_edit
import org.jetbrains.compose.resources.stringResource

@Composable
fun PostingEditScreen(
    onNavigateBack: () -> Unit,
    viewModel: PostingEditViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorMessage = stringResource(Res.string.posting_edit_error_save_failed)

    val saveError = (uiState as? PostingEditUiState.Editing)?.saveError == true
    // The error lives in UI state, so a re-entered composition (rotation, section switch)
    // would show it again; consume it only after the snackbar has actually been shown.
    LaunchedEffect(saveError) {
        if (saveError) {
            snackbarHostState.showSnackbar(errorMessage)
            viewModel.onSaveErrorShown()
        }
    }

    val isSaved = (uiState as? PostingEditUiState.Editing)?.isSaved == true
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)
    // No acknowledgement back to the ViewModel: navigating back pops this entry and clears
    // its ViewModel, so the flag cannot trigger a second navigation.
    LaunchedEffect(isSaved) {
        if (isSaved) currentOnNavigateBack()
    }

    PostingEditContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        narrative = viewModel.narrative,
        onSaveClick = viewModel::savePosting,
        onRetry = viewModel::retry,
    )
}

/**
 * Makes Tab and Shift+Tab leave a multi-line text field. Left alone, such a field types the
 * tab character instead, so with a hardware keyboard the focus can never move on to the rest
 * of the screen, and here the stray whitespace also trips the "narrative is required" error.
 */
@Composable
private fun Modifier.moveFocusOnTab(): Modifier {
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Tab) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            focusManager.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        }
        // Key up is swallowed as well, so the field never sees half of the key press.
        true
    }
}

@Composable
internal fun PostingEditContent(
    uiState: PostingEditUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    narrative: TextFieldState,
    onSaveClick: () -> Unit,
    onRetry: () -> Unit,
) {
    val isEditMode = (uiState as? PostingEditUiState.Editing)?.isEditMode == true
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditMode) stringResource(Res.string.posting_edit_title_edit)
                        else stringResource(Res.string.posting_edit_title_add),
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(CoreRes.string.back_content_description))
                    }
                },
                actions = {
                    if (uiState is PostingEditUiState.Editing) {
                        TextButton(
                            onClick = onSaveClick,
                            enabled = uiState.isValid(narrative.text) && !uiState.isSaving
                        ) {
                            Text(stringResource(Res.string.posting_edit_save))
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is PostingEditUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("loading"))
            }

            is PostingEditUiState.Error -> Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(Res.string.posting_edit_error_load_failed))
                    Button(onClick = onRetry) {
                        Text(stringResource(Res.string.posting_details_retry))
                    }
                }
            }

            is PostingEditUiState.NotFound -> Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(Res.string.posting_edit_error_not_found))
                    Button(onClick = onNavigateBack) {
                        Text(stringResource(Res.string.posting_edit_go_back))
                    }
                }
            }

            is PostingEditUiState.Editing -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Read as snapshot state, so the error follows the text as it is typed
                // without the ViewModel re-emitting its UI state on every keystroke.
                val narrativeError = uiState.showsNarrativeError(narrative.text)
                OutlinedTextField(
                    state = narrative,
                    // The save persists the text as it was at tap time, then navigates
                    // away; edits made meanwhile would be silently dropped.
                    readOnly = uiState.isSaving,
                    label = { Text(stringResource(Res.string.posting_edit_field_narrative)) },
                    isError = narrativeError,
                    supportingText = if (narrativeError) {
                        { Text(stringResource(Res.string.posting_edit_error_narrative_required)) }
                    } else null,
                    lineLimits = TextFieldLineLimits.MultiLine(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .moveFocusOnTab()
                )
            }
        }
    }
}