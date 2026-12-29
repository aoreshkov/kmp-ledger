package app.oreshkov.ledger.feature.posting.impl

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import app.oreshkov.ledger.core.domain.GetPostingUseCase
import app.oreshkov.ledger.core.domain.SavePostingUseCase
import app.oreshkov.ledger.core.test.FakePostingRepository
import app.oreshkov.ledger.core.test.PlatformComposeUiTest
import app.oreshkov.ledger.core.test.newPosting
import app.oreshkov.ledger.core.test.posting
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Extends [PlatformComposeUiTest] only for its Robolectric runner on the Android host: the
 * process-death tests save the draft through a real `Bundle`, which the plain host stubs out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PostingEditViewModelTest : PlatformComposeUiTest() {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val repo = FakePostingRepository()
    private val getPostingUseCase = GetPostingUseCase(repo)
    private val savePostingUseCase = SavePostingUseCase(repo)

    @BeforeTest fun setUp()    { Dispatchers.setMain(testDispatcher) }
    @AfterTest  fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun initialState_isEditingInCreateMode() = runTest {
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        val state = vm.uiState.value
        assertIs<PostingEditUiState.Editing>(state)
        assertFalse(state.isEditMode)
    }

    @Test
    fun initialState_inEditMode_withMissingPosting_settlesOnNotFound() = runTest {
        // In edit mode the VM seeds Loading, then loadPosting() runs eagerly under the
        // UnconfinedTestDispatcher: the empty repo emits null synchronously, so by the time
        // the constructor returns the state has deterministically settled on NotFound.
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())
        assertIs<PostingEditUiState.NotFound>(vm.uiState.value)
    }

    @Test
    fun uiState_isEditingAfterLoadingSuccessfully() = runTest {
        repo.seed(posting())
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())

        val state = vm.uiState.first { it is PostingEditUiState.Editing } as PostingEditUiState.Editing
        assertTrue(state.isEditMode)
        assertEquals("Groceries", vm.narrative.text.toString())
    }

    @Test
    fun uiState_isNotFoundWhenLoadingMissingPosting() = runTest {
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "non-existent", SavedStateHandle())
        
        val state = vm.uiState.first { it !is PostingEditUiState.Loading }
        assertIs<PostingEditUiState.NotFound>(state)
    }

    @Test
    fun typing_updatesTheDraft_andMarksItTouched() = runTest {
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        vm.type("New Narrative")
        
        val state = vm.uiState.value as PostingEditUiState.Editing
        assertEquals("New Narrative", vm.narrative.text.toString())
        assertTrue(state.narrativeTouched)
    }

    @Test
    fun savePosting_onSuccess_marksSaved() = runTest {
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        vm.type("Groceries")

        vm.savePosting()

        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.isSaved)
        assertEquals(listOf(newPosting(narrative = "Groceries")), repo.insertedPostings)
        assertEquals(listOf("Groceries"), repo.getAllPostings().first().map { it.narrative })
    }

    @Test
    fun savePosting_inEditMode_updatesExistingPostingInPlace() = runTest {
        // Guards the VM passing its postingId through: dropping it would insert a
        // second row instead of updating the edited one.
        repo.seed(posting(id = "1", narrative = "Groceries"))
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())
        vm.uiState.first { it is PostingEditUiState.Editing }
        vm.type("Rent")

        vm.savePosting()

        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(posting(id = "1", narrative = "Rent")), repo.getAllPostings().first())
        assertTrue(repo.insertedPostings.isEmpty())
        assertTrue(vm.isSaved)
    }

    @Test
    fun savePosting_whileSaveInFlight_isIgnored() = runTest {
        // Hold the first write open so the second tap lands while it is still in flight.
        val writeGate = CompletableDeferred<Unit>()
        repo.writeGate = writeGate
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        vm.type("Groceries")

        vm.savePosting()
        assertTrue((vm.uiState.value as PostingEditUiState.Editing).isSaving)
        vm.savePosting()
        writeGate.complete(Unit)

        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repo.getAllPostings().first().size)
        assertTrue(vm.isSaved)
        // Success keeps isSaving: the screen is leaving and Save must stay disabled.
        assertTrue((vm.uiState.value as PostingEditUiState.Editing).isSaving)
    }

    @Test
    fun savePosting_inEditMode_whileSaveInFlight_isIgnored() = runTest {
        // An update cannot duplicate a row, so count writes instead: a second update
        // re-stamps the row and would be pushed again by anything that tracks changes.
        repo.seed(posting(id = "1", narrative = "Groceries"))
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())
        vm.uiState.first { it is PostingEditUiState.Editing }
        val writeGate = CompletableDeferred<Unit>()
        repo.writeGate = writeGate
        vm.type("Rent")

        vm.savePosting()
        vm.savePosting()
        writeGate.complete(Unit)

        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(posting(id = "1", narrative = "Rent")), repo.updatedPostings)
        assertTrue(vm.isSaved)
    }

    @Test
    fun savePosting_afterFailure_canBeRetried() = runTest {
        // The guard must release on failure in practice, not just flip the flag.
        repo.failNextWrite = true
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        vm.type("Groceries")
        vm.savePosting()
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue((vm.uiState.value as PostingEditUiState.Editing).saveError)

        vm.savePosting()

        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(newPosting(narrative = "Groceries")), repo.insertedPostings)
        assertTrue(vm.isSaved)
        assertFalse((vm.uiState.value as PostingEditUiState.Editing).saveError)
    }

    @Test
    fun savePosting_withInvalidInput_isNoOp() = runTest {
        // Blank narrative is invalid: savePosting() must early-return without saving.
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())

        vm.savePosting()

        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(vm.isSaved)
        val state = vm.uiState.value as PostingEditUiState.Editing
        assertFalse(state.isValid(vm.narrative.text))
        assertTrue(state.showsNarrativeError(vm.narrative.text))
    }

    @Test
    fun savePosting_whenNotEditing_isNoOp() = runTest {
        // Defensive guard: when the screen isn't in Editing (here NotFound), savePosting()
        // must leave the state untouched and return before launching a write.
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "non-existent", SavedStateHandle())
        vm.uiState.first { it is PostingEditUiState.NotFound }

        vm.savePosting()

        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(vm.isSaved)
        assertIs<PostingEditUiState.NotFound>(vm.uiState.value)
    }

    @Test
    fun loadFailure_setsErrorState() = runTest {
        // Direct cover of the runCatching{}.fold(onFailure) branch in loadPosting().
        repo.shouldThrowOnGetById = true
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())

        val state = vm.uiState.first { it !is PostingEditUiState.Loading }
        assertIs<PostingEditUiState.Error>(state)
    }

    @Test
    fun savePosting_setsSaveErrorOnFailure() = runTest {
        repo.failNextWrite = true
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        vm.type("Groceries")
        vm.savePosting()

        testDispatcher.scheduler.advanceUntilIdle()
        val state = vm.uiState.value as PostingEditUiState.Editing
        assertTrue(state.saveError)
        assertFalse(vm.isSaved)
        // The guard must release on failure, or the user could never retry the save.
        assertFalse(state.isSaving)
    }

    @Test
    fun onSaveErrorShown_clearsSaveError_andKeepsTheDraft() = runTest {
        repo.failNextWrite = true
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, SavedStateHandle())
        vm.type("Groceries")
        vm.savePosting()
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue((vm.uiState.value as PostingEditUiState.Editing).saveError)

        vm.onSaveErrorShown()

        val state = vm.uiState.value as PostingEditUiState.Editing
        assertFalse(state.saveError)
        assertEquals("Groceries", vm.narrative.text.toString())
    }

    @Test
    fun retry_reloadsAfterError() = runTest {
        repo.shouldThrowOnGetById = true
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())
        vm.uiState.first { it is PostingEditUiState.Error }

        repo.shouldThrowOnGetById = false
        repo.seed(posting())
        vm.retry()

        val state = vm.uiState.first { it is PostingEditUiState.Editing }
        assertIs<PostingEditUiState.Editing>(state)
        assertEquals("Groceries", vm.narrative.text.toString())
    }

    @Test
    fun loadingThePosting_doesNotMarkTheDraftTouched() = runTest {
        // Seeding the field from the database is not a user edit, so it must not arm the
        // "narrative is required" error.
        repo.seed(posting())
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", SavedStateHandle())
        Snapshot.sendApplyNotifications()

        val state = vm.uiState.first { it is PostingEditUiState.Editing } as PostingEditUiState.Editing
        assertFalse(state.narrativeTouched)
    }

    @Test
    fun createDraft_survivesProcessDeath() = runTest {
        val handle = SavedStateHandle()
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, handle)
        vm.type("Half-written")

        val restored = PostingEditViewModel(getPostingUseCase, savePostingUseCase, null, handle.afterProcessDeath())

        assertEquals("Half-written", restored.narrative.text.toString())
        assertTrue((restored.uiState.value as PostingEditUiState.Editing).narrativeTouched)
    }

    @Test
    fun editDraft_survivesProcessDeath_insteadOfReloadingTheStoredText() = runTest {
        repo.seed(posting(id = "1", narrative = "Groceries"))
        val handle = SavedStateHandle()
        val vm = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", handle)
        vm.uiState.first { it is PostingEditUiState.Editing }
        vm.type("Groceries and rent")

        val restored = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", handle.afterProcessDeath())

        val state = restored.uiState.first { it is PostingEditUiState.Editing } as PostingEditUiState.Editing
        assertTrue(state.isEditMode)
        assertEquals("Groceries and rent", restored.narrative.text.toString())
    }

    @Test
    fun editScreen_killedBeforeItsFirstLoad_stillLoadsTheStoredText() = runTest {
        // The empty field saved while Loading is not a draft: the restored screen must load.
        repo.shouldThrowOnGetById = true
        val handle = SavedStateHandle()
        PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", handle)
            .uiState.first { it is PostingEditUiState.Error }
        repo.shouldThrowOnGetById = false
        repo.seed(posting(id = "1", narrative = "Groceries"))

        val restored = PostingEditViewModel(getPostingUseCase, savePostingUseCase, "1", handle.afterProcessDeath())

        restored.uiState.first { it is PostingEditUiState.Editing }
        assertEquals("Groceries", restored.narrative.text.toString())
    }
}

private val PostingEditViewModel.isSaved: Boolean
    get() = (uiState.value as? PostingEditUiState.Editing)?.isSaved == true

/**
 * Types into the draft as the field would. Outside a composition nothing sends the global
 * snapshot's apply notifications, so do it here, or the ViewModel's snapshotFlow never sees
 * the edit.
 */
private fun PostingEditViewModel.type(text: String) {
    // Qualified: a generated project may name the field "text", like the parameter.
    this.narrative.setTextAndPlaceCursorAtEnd(text)
    Snapshot.sendApplyNotifications()
}

/**
 * What the platform hands a ViewModel recreated after process death: a new handle built from
 * the old one's saved state, providers included (that is where `saveable` keeps the draft).
 * Both calls are library-group API, used here because they are exactly that round trip.
 */
@Suppress("RestrictedApi")
private fun SavedStateHandle.afterProcessDeath(): SavedStateHandle =
    SavedStateHandle.createHandle(savedStateProvider().saveState(), null)
