package app.oreshkov.ledger.feature.posting.impl.validation

import app.oreshkov.ledger.feature.posting.impl.PostingEditUiState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PostingValidationTest {

    private val editing = PostingEditUiState.Editing()

    @Test
    fun editingState_isValid_whenNarrativeIsNotBlank() {
        assertTrue(editing.isValid("Groceries"))
    }

    @Test
    fun editingState_isInvalid_whenNarrativeIsBlank() {
        assertFalse(editing.isValid(""))
    }

    @Test
    fun editingState_isInvalid_whenNarrativeIsOnlyWhitespace() {
        assertFalse(editing.isValid("   "))
    }

    @Test
    fun narrativeError_isShown_onlyWhenTouchedAndBlank() {
        val untouched = PostingEditUiState.Editing(narrativeTouched = false)
        assertFalse(untouched.showsNarrativeError(""))

        val touched = PostingEditUiState.Editing(narrativeTouched = true)
        assertTrue(touched.showsNarrativeError(""))
        assertFalse(touched.showsNarrativeError("Groceries"))
    }
}
