package app.oreshkov.ledger.feature.posting.impl

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.lifecycle.SavedStateHandle
import app.oreshkov.ledger.core.domain.GetPostingUseCase
import app.oreshkov.ledger.core.domain.SavePostingUseCase
import app.oreshkov.ledger.core.test.FakePostingRepository
import app.oreshkov.ledger.core.test.PlatformComposeUiTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class PostingEditScreenTest : PlatformComposeUiTest() {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun validationErrors_areShown_whenFieldsAreBlankAndTouched() = runComposeUiTest {
        val uiState = PostingEditUiState.Editing(
            narrativeTouched = true
        )

        setContent {
            PostingEditContent(
                uiState = uiState,
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }

        onNodeWithText("Narrative is required").performScrollTo().assertIsDisplayed()
        onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun narrativeError_notShown_whenUntouched() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Narrative is required").assertDoesNotExist()
    }

    @Test
    fun saveButton_isDisabled_whenNarrativeBlank() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun saveButton_isEnabled_whenNarrativePresent() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState("Groceries"),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun saveButton_isDisabled_whileSaving() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(isSaving = true),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState("Groceries"),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun narrativeField_isReadOnly_whileSaving() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(isSaving = true),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState("Groceries"),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Groceries").assert(SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, false))
    }

    @Test
    fun narrativeField_isEditable_whenNotSaving() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState("Groceries"),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Groceries").assert(SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, true))
    }

    @Test
    fun errorState_showsErrorMessage() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Error,
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Failed to load posting details.").assertIsDisplayed()
    }

    @Test
    fun addMode_showsAddTitle() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(isEditMode = false),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Add Posting").assertIsDisplayed()
    }

    @Test
    fun editMode_showsEditTitleAndPopulatesFields() = runComposeUiTest {
        val uiState = PostingEditUiState.Editing(
            isEditMode = true
        )
        setContent {
            PostingEditContent(
                uiState = uiState,
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState("Groceries"),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Edit Posting").assertIsDisplayed()
        onNodeWithText("Groceries").assertIsDisplayed()
    }

    @Test
    fun typingInTheField_editsTheState() = runComposeUiTest {
        val narrative = TextFieldState()
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = narrative,
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Narrative").performTextInput("Groceries")
        assertEquals("Groceries", narrative.text.toString())
    }

    @Test
    fun clearingTheField_showsTheError_onceTouched() = runComposeUiTest {
        // The error is read from the text as snapshot state, so it follows typing without a
        // new UI state from the ViewModel.
        val narrative = TextFieldState("Groceries")
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Editing(narrativeTouched = true),
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = narrative,
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Narrative is required").assertDoesNotExist()
        onNodeWithText("Save").assertIsEnabled()

        onNodeWithText("Groceries").performTextClearance()

        onNodeWithText("Narrative is required").performScrollTo().assertIsDisplayed()
        onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun clickingSave_triggersOnSaveClick() = runComposeUiTest {
        var saveClicked = false
        val uiState = PostingEditUiState.Editing()
        setContent {
            PostingEditContent(
                uiState = uiState,
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState("Groceries"),
                onSaveClick = { saveClicked = true },
                onRetry = {}
            )
        }
        onNodeWithText("Save").performClick()
        assertTrue(saveClicked)
    }

    @Test
    fun notFoundState_showsNotFoundMessageAndGoBackButton() = runComposeUiTest {
        var backClicked = false
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.NotFound,
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = { backClicked = true },
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithText("Posting not found.").assertIsDisplayed()
        onNodeWithText("Go back").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun saveError_showsSnackbar() = runComposeUiTest {
        val repo = FakePostingRepository()
        val getPostingUseCase = GetPostingUseCase(repo)
        val savePostingUseCase = SavePostingUseCase(repo)
        val viewModel = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        
        setContent {
             PostingEditScreen(
                onNavigateBack = {},
                viewModel = viewModel
            )
        }

        // Simulate save error
        repo.failNextWrite = true
        onNodeWithText("Narrative").performTextInput("Groceries")
        onNodeWithText("Save").performClick()

        // Snackbar should appear (wait for the async LaunchedEffect to surface it).
        waitUntilExactlyOneExists(hasText("Failed to save. Please try again."))
        onNodeWithText("Failed to save. Please try again.").assertIsDisplayed()
    }

    @Test
    fun saveError_isNotReshown_afterReenteringComposition() = runComposeUiTest {
        // Leaving and re-entering composition stands in for a rotation or a section
        // switch: the ViewModel (and its UI state) outlives the screen's composition.
        val repo = FakePostingRepository().apply { failNextWrite = true }
        val viewModel = PostingEditViewModel(GetPostingUseCase(repo), SavePostingUseCase(repo), null, SavedStateHandle())
        var showScreen by mutableStateOf(true)
        setContent {
            if (showScreen) PostingEditScreen(onNavigateBack = {}, viewModel = viewModel)
        }
        onNodeWithText("Narrative").performTextInput("Groceries")
        onNodeWithText("Save").performClick()
        waitUntilExactlyOneExists(hasText("Failed to save. Please try again."))
        mainClock.advanceTimeBy(SNACKBAR_TIMEOUT_MILLIS)
        onNodeWithText("Failed to save. Please try again.").assertDoesNotExist()

        showScreen = false
        waitForIdle()
        showScreen = true
        waitForIdle()

        onNodeWithText("Failed to save. Please try again.").assertDoesNotExist()
    }

    @Test
    fun save_navigatesBackExactlyOnce() = runComposeUiTest {
        // The callback here does not pop, so the screen stays composed with isSaved set:
        // that must not keep re-triggering navigation.
        val repo = FakePostingRepository()
        val viewModel = PostingEditViewModel(GetPostingUseCase(repo), SavePostingUseCase(repo), null, SavedStateHandle())
        var navigations = 0
        setContent {
            PostingEditScreen(onNavigateBack = { navigations++ }, viewModel = viewModel)
        }

        onNodeWithText("Narrative").performTextInput("Groceries")
        onNodeWithText("Save").performClick()
        waitUntil { navigations > 0 }
        waitForIdle()

        assertEquals(1, navigations)
    }

    @Test
    fun saveCompletedWhileScreenAway_navigatesBackOnReturn() = runComposeUiTest {
        // The save finishes while no composition is observing (rotation, section switch).
        // A one-off event could be lost in that window; UI state is still there on return.
        val repo = FakePostingRepository()
        val writeGate = CompletableDeferred<Unit>()
        repo.writeGate = writeGate
        val viewModel = PostingEditViewModel(GetPostingUseCase(repo), SavePostingUseCase(repo), null, SavedStateHandle())
        var showScreen by mutableStateOf(true)
        var navigations = 0
        setContent {
            if (showScreen) PostingEditScreen(onNavigateBack = { navigations++ }, viewModel = viewModel)
        }
        onNodeWithText("Narrative").performTextInput("Groceries")
        onNodeWithText("Save").performClick()

        showScreen = false
        waitForIdle()
        writeGate.complete(Unit)
        waitUntil { (viewModel.uiState.value as PostingEditUiState.Editing).isSaved }
        assertEquals(0, navigations)

        showScreen = true
        waitForIdle()

        assertEquals(1, navigations)
    }

    @Test
    fun loadingState_showsProgressIndicator() = runComposeUiTest {
        setContent {
            PostingEditContent(
                uiState = PostingEditUiState.Loading,
                snackbarHostState = SnackbarHostState(),
                onNavigateBack = {},
                narrative = TextFieldState(),
                onSaveClick = {},
                onRetry = {}
            )
        }
        onNodeWithTag("loading").assertIsDisplayed()
    }

    private companion object {
        /** Past SnackbarDuration.Short (4 s) plus its exit animation. */
        const val SNACKBAR_TIMEOUT_MILLIS = 6_000L
    }
}