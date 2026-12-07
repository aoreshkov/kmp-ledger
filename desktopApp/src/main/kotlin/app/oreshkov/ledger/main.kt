package app.oreshkov.ledger

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.v2.Window
import androidx.compose.ui.window.v2.WindowBoundsProvider
import androidx.compose.ui.window.v2.WindowPositionProvider
import androidx.compose.ui.window.v2.WindowSizeProvider
import androidx.compose.ui.window.v2.rememberWindowState
import app.oreshkov.ledger.core.bootstrap.di.BootstrapModule
import app.oreshkov.ledger.core.ui.App
import app.oreshkov.ledger.feature.posting.impl.di.postingNavigationModule
import app.oreshkov.ledger.feature.settings.impl.di.settingsNavigationModule
import org.koin.core.annotation.KoinApplication
import kotlinx.coroutines.delay
import org.koin.plugin.module.dsl.startKoin
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.seconds

@KoinApplication(modules = [BootstrapModule::class])
class LedgerApp

// Window API v2 (Compose Multiplatform 1.12.0). Experimental, and its KDoc notes the package
// may move to androidx.compose.ui.window before stabilization — expect an import change, not a
// rewrite. It is used here because `minSize` is typed in Dp: the v1 form had to reach through
// to AWT (`window.minimumSize = Dimension(350, 600)`), whose device pixels do not scale with
// display density, so the floor was half the intended physical size at 200% while the Dp-typed
// initial size scaled correctly.
//
// A deep link can be passed as the first argument (`Ledger ledger://postings/42`). It applies to
// this launch only: registering the scheme with the OS, so that a link opens the app, is a
// packaging step per platform and is not done here.
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    // Compose Multiplatform 1.13: render each frame in step with an interactive resize, so
    // dragging a window edge no longer shows stretched or blank content. Skiko reads these
    // before the first window is created; each one applies only on its own OS (Direct3D on
    // Windows, Metal on macOS). JetBrains plans to make this the default. It requires the
    // Compose content to fill the whole window, which App() does.
    System.setProperty("skiko.rendering.windows.direct3DSynchronousLiveResize", "true")
    System.setProperty("skiko.rendering.macos.metalSynchronousLiveResize", "true")

    if (isAotTrainingRun) {
        // The training run is the packaged app, on its jlinked runtime, launched by the build:
        // the one automated launch of what users install. Make any uncaught failure fail the
        // packaging task (it asserts a zero exit). Without this, a broken runtime image (as when
        // jdk.unsupported was missing and DataStore could not load) would only be logged.
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            System.err.println("AOT training run failed on thread ${thread.name}:")
            error.printStackTrace()
            exitProcess(1)
        }
    }

    startKoin<LedgerApp> {
        modules(postingNavigationModule, settingsNavigationModule)
    }
    application {
        var pendingDeepLink by remember { mutableStateOf(args.firstOrNull()) }

        Window(
            onCloseRequest = ::exitApplication,
            title = "Ledger",
            state = rememberWindowState(
                initialBoundsProvider = WindowBoundsProvider(
                    sizeProvider = WindowSizeProvider.Fixed(DpSize(800.dp, 600.dp)),
                    // The v1 default cascades new windows from the last position, which on a
                    // multi-monitor setup lands wherever the previous window was. Centred in the
                    // available bounds (taskbar excluded), as `CenteredOnScreen` did before 1.13.
                    positionProvider = WindowPositionProvider.AlignedToScreenAvailableBounds(
                        alignment = Alignment.Center,
                    ),
                ),
            ),
            minSize = DpSize(350.dp, 600.dp),
        ) {
            App(
                deepLink = pendingDeepLink,
                onDeepLinkConsumed = { pendingDeepLink = null },
            )
            if (isAotTrainingRun) {
                LaunchedEffect(Unit) {
                    withFrameNanos { } // the first frame is on screen
                    // The startup reads (the postings from Room, the theme from DataStore) are
                    // asynchronous and signal nothing here, so give them a moment: their classes
                    // join the archive, and a failure in them reaches the handler above.
                    delay(AOT_TRAINING_SETTLE)
                    exitApplication()
                }
            }
        }
    }
}

/**
 * Set by the Compose Gradle plugin when it launches the packaged app to record the AppCDS
 * archive (`AotMode.AppCdsPrebuild` in `build.gradle.kts`). The run must close itself.
 */
private val isAotTrainingRun = System.getProperty("compose.aot.training-run") == "true"

private val AOT_TRAINING_SETTLE = 3.seconds
