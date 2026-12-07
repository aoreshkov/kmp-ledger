package app.oreshkov.ledger.feature.posting.impl

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.oreshkov.ledger.feature.posting.impl.resources.Res
import app.oreshkov.ledger.feature.posting.impl.resources.posting_detail_placeholder
import org.jetbrains.compose.resources.stringResource

/**
 * Fills the detail pane of the two-pane list-detail layout while no posting is open there.
 * Without it the pane beside the list stays blank on a wide window. A single-pane window
 * never shows it.
 */
@Composable
internal fun PostingDetailPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(Res.string.posting_detail_placeholder),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
