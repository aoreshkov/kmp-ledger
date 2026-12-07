package app.oreshkov.ledger.core.bootstrap.di

import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import app.oreshkov.ledger.core.navigation.DeepLinkResolver
import app.oreshkov.ledger.feature.posting.impl.PostingDetailsViewModel
import app.oreshkov.ledger.feature.posting.impl.PostingEditViewModel
import co.touchlab.kermit.Logger
import co.touchlab.kermit.LoggerConfig
import org.koin.core.annotation.KoinExperimentalAPI
import kotlin.test.Test
import org.koin.test.verify.verify
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.definition

class KoinModuleVerificationTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun bootstrapModuleGraphIsComplete() {
        BootstrapModule().module().verify(
            extraTypes = listOf(NavKey::class),
            injections = injectedParameters(
                definition<PostingDetailsViewModel>(String::class),
                // SavedStateHandle comes from the ViewModel's creation extras, not the graph.
                definition<PostingEditViewModel>(String::class, SavedStateHandle::class),
                definition<Logger>(LoggerConfig::class),
                // Built by BootstrapModule.deepLinkResolver() from the features' matcher lists,
                // not resolved from the graph.
                definition<DeepLinkResolver>(List::class),
            )
        )
    }
}