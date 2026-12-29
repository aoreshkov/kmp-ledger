# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed
- Releases: `SHA256SUMS` lists plain filenames, so `sha256sum -c` works in the download folder. Up to 1.12.0 it listed the build's directory paths, and the check failed for every installer although the checksums were correct. The README shows how to check those releases.

## [1.12.0] - 2026-12-28

### Added
- On a wide window, the pane beside the posting list now says "Select a posting to view it, or add a new one." until a posting or the add screen opens there. Before, that pane stayed blank and the list looked like it had stopped resizing. Narrow windows still show one pane and are unchanged. The text is translated into Bulgarian.

### Changed
- Upgraded Compose Multiplatform to 1.13.0 (from 1.12.2), together with the coordinates the 1.13.0 release declares itself aligned to. Material3, including the Adaptive Navigation Suite, moves to 1.13.0 (from 1.12.0-alpha03): it is now stable and carries the Compose Multiplatform version number. JetBrains `navigation3-ui` moves to 1.2.0 stable (from 1.2.0-rc01, source-identical). Material3 Adaptive moves to 1.4.0-alpha01 (from 1.3.0), the one prerelease in the set, with no behaviour change on the list-detail path this app uses. Compose Hot Reload moves to 1.3.0 (from 1.2.0), which adds error recovery. Jetpack `navigation3-runtime` stays on 1.2.0. Every `org.jetbrains.compose` core artifact resolves to a single 1.13.0.
  - The Android `compileSdk` is now 37.1, which Compose 1.13 requires. `targetSdk` stays 37.
  - Desktop: the window still opens centred in the screen area the taskbar leaves free. `WindowPositionProvider.CenteredOnScreen` was removed from the experimental v2 window API, and `AlignedToScreenAvailableBounds(Alignment.Center)` replaces it.
  - Desktop: the deprecated `compose.desktop.currentOs` dependency is gone. Compose UI now ships the Skia natives for every desktop OS, and packaging strips the ones a distributable does not need. This also takes the unused Material 2 library off the desktop classpath.
  - User-visible effects: tapping a posting row or a theme row plays the Android system click sound, desktop distributables no longer bundle the JRE's fonts, so they are smaller, and Compose resources fix an ANR and a main-thread deadlock when strings load.
- Desktop: resizing the window by dragging an edge redraws in step with the drag on Windows and macOS, instead of briefly showing stretched or blank content. This uses the synchronous live-resize mode added in Compose Multiplatform 1.13.
- Desktop: the packaged app starts faster. Distributables now include an AppCDS archive of the app's classes (`AotMode.AppCdsPrebuild`, new in Compose Multiplatform 1.13), so the JVM maps the classes in instead of loading and verifying each one. On a Windows test machine with a warm OS cache, the window appeared in about 0.7 s instead of about 1.0 s. The archive makes the MSI about 19 MB larger (90 MB, up from 71 MB). Packaging uses the release build type, `packageReleaseDistributionForCurrentOS`, with ProGuard left off, and its output moves to `desktopApp/build/compose/binaries/main-release/`.
- CI and releases: building the archive launches the packaged app, on the trimmed runtime that users install, and any uncaught failure in that launch fails the job on all three desktop OSes. The missing `jdk.unsupported` module (fixed below) would have failed CI this way. Linux runs the launch under `xvfb-run`.
- CI: a failing Compose test on the Android managed devices now leaves a screenshot of the screen at the moment of failure and a dump of the view and semantics tree, uploaded with the instrumented-test reports. This uses the failure capture added in Compose 1.13, turned on through two instrumentation runner arguments, and the AndroidX test storage service (`androidx.test.services:test-services` 1.6.0, `androidTestUtil`). It has no effect on the desktop and iOS tests, whose Compose Multiplatform runners do not support it yet.
- Upgraded AGP to 9.4.1 (from 9.3.3), AndroidX Activity to 1.13.1 (from 1.13.0), KSP to 2.3.16 (from 2.3.14), the Koin compiler plugin to 1.2.4 (from 1.2.3), Kermit to 2.2.1 (from 2.2.0), Logback to 1.6.10 (from 1.6.8) and the Gradle wrapper to 9.9.4 (from 9.9.2).
- AGP 9.4 needs a newer IDE: Android Studio Quail 4 (2026.1.4) or IntelliJ IDEA 2026.3.2, up from Quail 2 and IDEA 2026.3. IDEA 2026.3.2 imports AGP up to 9.4, so the pin stays below the latest AGP.
- CI: bumped `actions/dependency-review-action` to v5.0.1, `softprops/action-gh-release` to v3.1.0, `ossf/scorecard-action` to v2.6.0, `github/codeql-action` to v4.39.7 and `gradle/actions` to a newer v6 release.

### Fixed
- Android: a posting being added or edited keeps its unsaved text when the system kills the app in the background. Before, the restored screen came back empty when adding, and showed the stored text again when editing. The narrative field now uses the state-based `TextFieldState`, which Compose 1.13 recommends over the value-based text field it is deprecating. `PostingEditViewModel` holds that state and saves it through `SavedStateHandle`, and the restored edit screen keeps the draft instead of reloading the posting.
- The packaged desktop app (MSI, DMG, DEB) no longer fails to read or save the theme setting. Its trimmed Java runtime lacked the `jdk.unsupported` module, which DataStore's protobuf needs, so loading or writing `ledger.preferences_pb` threw `Lite gencode … uses sun.misc.Unsafe which is not available`. `./gradlew :desktopApp:run` was unaffected because it uses the full JDK.
- `DesktopUiTest.deepLinkToAnUnknownPosting_showsNotFound_andGoBackReachesTheList` waits for the not-found message. The message depends on a Room query that the Compose test clock does not track, so the assertion could run while the screen still showed its loading state.
- `DeepLinkTest.linkWhileRunning_isDeliveredToTheSameActivity` waits for the settings screen instead of asserting at once. `startActivity` only queues the intent, so the assertion could run before `onNewIntent` delivered the link and fail on the emulator.

## [1.11.0] - 2026-11-20

### Added
- Deep links on the app's own scheme, built on the Navigation 3 1.2.0 deep-link API: `ledger://postings`, `ledger://postings/new`, `ledger://postings/{id}`, `ledger://postings/{id}/edit` and `ledger://settings`.
  - Each feature declares its links in its `api` module (`postingDeepLinks`, `settingsDeepLinks`), each with the synthetic back stack it opens on. `BootstrapModule` combines them into a `DeepLinkResolver` (`core:navigation`).
  - `Navigator.goToDeepLink(backStack)` maps a link onto the per-section back stacks. The first key names the section, that section's stack becomes the link's stack, and every other section keeps its own. Entries the section already shares with the link keep their state, and a link to what is already on show changes nothing.
  - `App()` takes `deepLink` and `onDeepLinkConsumed`. The platform holds the pending link as state and `App()` acknowledges it once handled, whether or not anything claimed it.
  - Android: a `VIEW` intent filter for the `ledger` scheme. `MainActivity` is now `singleTop`, so a link opened while the app is running reaches `onNewIntent` instead of stacking a second copy of the app. The launch intent is not re-applied after rotation, process-death restore, or a relaunch from Recents.
  - Desktop: `main` reads the link from its first argument. iOS: `CFBundleURLTypes` plus `.onOpenURL`, calling the new exported `openDeepLink(url:)`. The iOS path compiles but has not been run on a device or simulator.
- A Bulgarian translation of every UI string (`composeResources/values-bg` in `core:compose`, `feature:posting:impl` and `feature:settings:impl`). On Android 13 and later the app also appears under the system's per-app language setting (`res/xml/locales_config.xml`).
- `checkStringResourceParity`, a task the `ledger.kotlin.multiplatform` convention plugin adds to every module's `check`. It fails when a locale's Compose string resources are missing a key the default `values/` declares, or declare one it does not. Compose resources otherwise fall back to the default language silently.
- Right-to-left layout tests for all four screens, each with a left-to-right control, and a render of the list and settings screens under the Bulgarian locale.
- Accessibility semantics: every screen title and the settings "Theme" header is a heading, so screen readers can jump between them, and `LabeledField` merges its label and value into one node, announced as one item.
- Keyboard tests on desktop (`DesktopUiTest`): Tab and Shift+Tab move out of the narrative field, Enter activates a focused button, Space selects a focused theme row.

### Changed
- Upgraded Kotlin to 2.4.21 (from 2.4.20), AGP to 9.3.3 (from 9.1.1), AndroidX DataStore to 1.3.0 (from 1.2.1), kotlinx.serialization to 1.13.0 (from 1.11.0), the Koin compiler plugin to 1.2.3 (from 1.2.1), Logback to 1.6.8 (from 1.6.5), KSP to 2.3.14 (from 2.3.12), Robolectric to 4.18.1 (from 4.17) and the Gradle wrapper to 9.9.2 (from 9.8.0). The Compose-aligned pins are unchanged.
- AGP 9.3 needs a newer IDE: Android Studio Quail 2 (2026.1.2) or IntelliJ IDEA 2026.3, up from Panda 3 and IDEA 2026.2. IDEA 2026.3 imports AGP up to 9.3, so the pin stays below the latest AGP (9.5.1).
- The `checkStringResourceParity` registration uses `tasks.register<T>(name)` instead of the `by tasks.registering(...)` delegate, which Gradle 9.6 deprecated.
- CI: bumped `actions/setup-java` to v6.3.0 and `gradle/actions/setup-gradle` to v6.4.1.
- Dependabot now also leaves Material3 Adaptive (`org.jetbrains.compose.material3.adaptive`) and Navigation 3 (`org.jetbrains.androidx.navigation3`, `androidx.navigation3`) alone. Like Material3, they are pinned to the coordinates the Compose Multiplatform release declares itself aligned to and move by hand with it.

### Fixed
- With a hardware keyboard, Tab inside the posting editor's narrative field typed a tab character and kept the focus there, so nothing else on the screen could be reached by keyboard and the whitespace failed validation. Tab and Shift+Tab now move the focus.
- The README contradicted the code in several places and now matches it:
  - Both repository interfaces are declared in `core:domain`. The README placed `PostingRepository` in `core:data`.
  - The `Navigator` and navigation-module samples show the 1.10.0 behaviour: screens call `goBack(from = route)`, `goTo` is single-top, and re-selecting a section emits on `reselections` instead of resetting its stack.
  - The Koin samples match the source (`DomainModule` includes nothing, use cases take `@Provided` parameters), and the text no longer claims Koin annotations lack multibinding. The DSL there is a deliberate choice.
  - The coverage floors are the enforced ones (95% line / 70% branch / 95% instruction aggregate), and every module with its own floor is listed.
  - The migration warning describes what the build does: a schema version bump drops and recreates the database.
  - The tech-stack table lists the current DataStore and Logback versions, and Swift Export as Alpha. The stability note names the two pre-release pins that remain (Navigation 3 UI and Material3).
  - The prerequisites name the IDE versions that can open the project: Android Studio Quail 2 (2026.1.2) or IntelliJ IDEA 2026.3, as AGP 9.3 requires (see Changed).
- `.github/dependabot.yml` set `cooldown.semver-major-days` on the `github-actions` entry. Dependabot supports the `semver-*-days` cooldown options for Gradle but not for GitHub Actions, so GitHub reported the whole file as invalid. That entry now sets `default-days` alone, and action major updates wait 3 days instead of 7.
- Dependabot's ignore list did not hold AGP and Kotlin. It names Gradle plugins by bare plugin ID (`com.android.application`, `org.jetbrains.kotlin.multiplatform`), which the `<group>:*` entries did not match, so a group update raised AGP to 9.5.1, past what IntelliJ IDEA imports. Each plugin is now listed in both forms.

### Security
- Robolectric's transitive Guava is outside GHSA-xxph-c9ww-hj94: Robolectric 4.18.1 requests 33.7.2-jre, the first fixed release, so the explicit Guava constraint in `core:test` is gone. It is a test-only dependency.

## [1.10.0] - 2026-10-22

### Added
- `Navigator.reselections` (`core:navigation`), a `SharedFlow<NavKey>` of section roots re-selected in the navigation bar. The posting list collects it through a new required `scrollToTopRequests: Flow<Unit>` parameter on `PostingListScreen` and scrolls to its top. The signal is meant only for the screen composed at that moment, so it is dropped when nothing collects it. `core:navigation` now exposes `kotlinx-coroutines-core` as `api`.
- `Navigator.goBack(from: NavKey)`, which pops only while `from` is the top entry. Every screen now passes its own route, so a second back request finds another entry on top and does nothing. System back (`NavDisplay.onBack`) keeps the unkeyed `goBack()`.
- `FakePostingRepository.writeGate` (`core:test`), an opt-in `CompletableDeferred<Unit>` that every write suspends on, so a test can hold a write in flight. `core:test` now exposes `kotlinx-coroutines-core` as `api`.
- `PostingEditUiState.Editing` gains `isSaving` and `isSaved`, and `PostingDetailsUiState.Success` gains `deleteError` and `isDeleted`. Acknowledgement calls `PostingEditViewModel.onSaveErrorShown()`, `PostingDetailsViewModel.onDeleteErrorShown()` and `SettingsViewModel.onSaveErrorShown()` consume an error once its snackbar has shown.

### Changed
- Re-selecting the current section in the navigation bar no longer resets its back stack to the root. It emits on `Navigator.reselections` instead, as in the Navigation 3 multiple-back-stacks recipe. Before this, a double tap on another section switched to it and then discarded the stack the switch had just restored, unsaved edits included.
- `Navigator.goTo` is single-top: it does nothing while the destination is already the top entry.
- ViewModel one-off outcomes are UI state rather than `Channel` events. Save and delete results that complete while the screen is not composed (rotation, section switch) are no longer lost, and the screen acts on them when it returns.
- Upgraded Compose Multiplatform to 1.12.2 (from 1.12.1), together with the coordinates the 1.12.2 release declares itself aligned to. Material3 Adaptive moves to 1.3.0 stable (from 1.3.0-rc01, source-identical), JetBrains `navigation3-ui` to 1.2.0-rc01 (from 1.1.2), and Jetpack `navigation3-runtime` to 1.2.0 (from 1.1.7), which `navigation3-ui` 1.2.0-rc01 requires. Material3 stays on 1.12.0-alpha03, which that table also names. Every `org.jetbrains.compose` core artifact resolves to a single 1.12.2. Compose 1.12.2 fixes flicker when an animated shadow is non-rectangular (as on a pressed floating action button) and an iOS crash when a dialog takes focus from a text field. Navigation 3 1.2.0 fixes a crash on rapid multi-entry back, makes predictive back started during a forward transition follow the gesture, and makes the iOS push/pop slide mirror under right-to-left layouts. No code change was needed. Navigation 3's new `NavEntry.contentKey` format cannot collide for this app's routes, and `NavDisplay` still calls `onBack` once per popped entry. `NavKeySerializer` is still absent from `navigation3-runtime` 1.2.0, so the `PolymorphicSerializer(NavKey::class)` stand-in stays.
- The binary-compatibility validator ignores the Compose compiler's `ComposableSingletons$<File>Kt` holders through an explicit `ignoredClasses` list in the root `build.gradle.kts`. Their lambda keys re-hash whenever a nearby call changes, so they failed `jvmApiCheck` with no real API change. A new holder shows up in the next JVM dump diff and goes on that list.
- CI: upgraded `ossf/scorecard-action` to 2.5.0 and `github/codeql-action/upload-sarif` to 4.38.3, and re-pinned `actions/upload-artifact` v7, `actions/download-artifact` v8 and `mikepenz/action-junit-report` v6 to their latest commits.

### Fixed
- Tapping Save twice in the posting editor could start a second write. In create mode that inserted a duplicate posting and navigated back twice. A save already in flight now ignores further taps, Save stays disabled until the save fails or the screen leaves, and the narrative field is read-only during the save so no edit is silently dropped.
- Repeat taps on a posting card or on the add or edit button could stack duplicate entries, and the user then had to press back twice. Those handlers now use `dropUnlessResumed`, and `goTo` is single-top. The two-pane list-detail layout never transitions, so only the single-top `goTo` catches it there.
- A double tap on a screen's back button, or a tap racing a save or delete that navigates away by itself, could pop the screen underneath as well.
- Deleting a posting no longer briefly shows "not found" while the details screen leaves, and a second delete request after a successful delete no longer issues another write.
- The delete confirmation dialog on the posting details screen now survives activity recreation (rotation).
- Save and delete error snackbars no longer reappear when their screen is composed again.

### Removed
- `PostingEditViewModel.navigationEvent` and `PostingDetailsViewModel.deletedEvent` / `deleteFailedEvent`. The new UI-state fields above replace them.
- `getPlatformLogWriters()` (`core:common`) is now `internal`. It was only ever used inside the module.

## [1.9.1] - 2026-10-05

### Changed
- Upgraded Compose Multiplatform to 1.12.1 (from 1.12.0). Material3 Adaptive moves to 1.3.0-rc01 (from 1.3.0-beta02) and JetBrains `navigation3-ui` to 1.1.2 (from 1.1.1), because those are the coordinates the 1.12.1 release declares itself aligned to. Material3 stays on 1.12.0-alpha03 and `navigation3-runtime` on 1.1.7, which that table also names. Every `org.jetbrains.compose` artifact resolves to a single 1.12.1.
- Lifted the KSP pin: upgraded to 2.3.12 (from 2.3.10), and dropped the pin comment and its `#noinspection`. 2.3.12 ships the upstream fix for the implicit KSP → Android-KMP lint task dependency that made 2.3.11 unusable here. The three-task graph that failed on 2.3.11 with 16 validation problems (`kspAndroidHostTest` plus the two `androidHostTest` lint tasks in `core:database`) now reports none.
- Upgraded Kover to 0.9.11 (from 0.9.9). This skips 0.9.10, whose test-task change 0.9.11 reverts.
- Upgraded Logback to 1.6.5 (from 1.6.3), which fixes CVE-2026-104721 in `MDCBasedDiscriminator`. The project configures no MDC discriminator, so the flaw was not reachable here, but `logback-classic` ships on the desktop runtime classpath. Upgraded SLF4J to 2.0.20 (from 2.0.19) and `slf4j-android` to 2.0.20-0 (from 2.0.17-0), so the Android binding no longer lags the API it binds.
- Upgraded Kotlin to 2.4.20 (from 2.4.0). This brings the build back toward the officially tested matrix: Kotlin 2.4.0 is tested only up to AGP 9.1.0 and Gradle 9.5.0, while 2.4.20 covers AGP up to 9.3.1, which includes the pinned 9.1.1. The project was confirmed to build in IntelliJ IDEA 2026.2 on this exact Kotlin/AGP/Gradle set. The klib and JVM API dumps are unchanged, and Compose stability inference is unaffected. AGP stays at 9.1.1, IDEA's current ceiling. The Kotlin pin comment now records that Kotlin moves by hand after an IDE sync check, rather than being held at the IDE ceiling, and Dependabot still leaves it alone.
- Upgraded the Gradle wrapper to 9.8.0 (from 9.7.1) through the `wrapper` task, so the distribution checksum, `gradle-wrapper.jar` and `gradlew.bat` (which gains 9.8.0's safety-net preamble) move together.
- Bumped pinned GitHub Actions: `gradle/actions/wrapper-validation` and `gradle/actions/dependency-submission` (v6, newer commit), `github/codeql-action/upload-sarif` v4.38.2.

## [1.9.0] - 2026-09-18

### Added
- `LabeledField` (`core:compose`) takes a `modifier: Modifier = Modifier` parameter, placed before `style` per the Compose API guidelines. Callers passing `style` positionally must switch to a named argument.
- `compose_stability.conf` at the repo root, wired into every Compose module through `stabilityConfigurationFiles` in the `ledger.kotlin.multiplatform.koin.compose` convention plugin. It declares `app.oreshkov.ledger.core.model.**` and `kotlin.collections.List<*>` stable, so composables taking domain models and UI states holding `List<Posting>` can skip instead of being compared by instance identity.
- A `google37` Gradle managed device (Pixel 9, API 37, Google APIs image, forced 16 KB pages) in `androidApp`, run in CI as its own instrumented-test step after `aospAtd30`, so target-SDK 37 behaviour changes are exercised on a real image. The instrumented job's timeout went from 45 to 60 minutes.
- The release workflow now ships the build-provenance attestation bundle as a release asset (`SHA256SUMS.intoto.jsonl`), staged before the release is created so it survives immutable releases.
- `:desktopApp` joins the aggregate Kover report, so `DesktopUiTest` — which boots the real `App()` over a real Room database, DataStore, Koin graph and `NavDisplay` — is credited for the library code it exercises. Its entry points (`MainKt`, `LedgerApp`) are excluded.

### Changed
- The selected top-level section now survives process death, not just configuration change. Each section's back stack was already restored through `rememberNavBackStack`, so a cold relaunch returned a fully-restored *start* section with the user's chosen tab silently reset; the selection is now held in `rememberSerializable` against the same injected `SavedStateConfiguration` the back stacks use. Navigation 3's official multiple-back-stacks recipe reaches for a `NavKeySerializer` for this, which is published in no released `navigation3-runtime` — not 1.1.7, not 1.2.0-beta01 — but it is unnecessary here: the app already registers every `NavKey` polymorphically, so `PolymorphicSerializer(NavKey::class)` is the equivalent. A restored key is deliberately re-checked against the live section list and falls back to the start route, because `rememberSerializable` does not validate restored values against its inputs and `Navigator` resolves a section's stack with `getValue`.
- Only Android actually restores this: desktop has no process death, and on iOS the path is unexercised.
- `core:datastore` and `desktopApp` now depend on `androidx.datastore:datastore-core` and `androidx.datastore:datastore-preferences-core` instead of the `datastore` / `datastore-preferences` umbrella artifacts — the coordinates the official DataStore-in-KMP guide prints for `commonMain`. The `datastore` declaration was redundant to begin with: `datastore-preferences` api-depends on it, on the common source set as well as on JVM, so removing it changed nothing in the resolved graph. What the umbrella artifacts add over the `-core` pair is Android-only glue this project never referenced — `DataStoreFile`, `SharedPreferencesMigration`, and the `by preferencesDataStore(...)` singleton delegates, none of which are callable from `commonMain`. `PreferenceDataStoreFactory.createWithPath` and okio's `Path` both live in `datastore-preferences-core`, so no source changed, and the JNI `libdatastore_shared_counter.so` stays on the graph through `datastore-core`, so the APK's ABI set is unchanged. Still on DataStore 1.2.1, which remains the latest stable.
- Upgraded Robolectric to 4.17 (from 4.16.1), which adds the API 37 shadows the project has needed since `compileSdk` went to 37. The `@Config(sdk = [36])` pin on `PlatformComposeUiTest` is gone, so the Android host tests now run on the SDK the app actually compiles against. Two things had to move with it. API 37's `ApplicationSharedMemory` drives Robolectric's `FileDescriptorInterceptor` into `jdk.internal.access`, which JDK 17+ encapsulates, so the `ledger.kotlin.multiplatform` convention plugin adds the `--add-opens` set from Robolectric's getting-started guide to the `*AndroidHostTest` tasks. And the espresso-core 3.7.0 pin — added in 1.8.0 for exactly the `InputManager.getInstance()` breakage API 37 causes — only ever applied to `androidApp`'s instrumented classpath; the host-test classpath still resolved the 3.5.0 that Compose `ui-test-junit4` declares. `core:test` now carries that as an `androidMainApi` constraint, so every consumer's unit-test classpath gets it.
- Dropped the BouncyCastle `bcprov` constraint and its version-catalog entries. It existed only to keep Robolectric 4.16.1 off the bcprov 1.81 that GHSA-574f-3g2m-x479 covers; 4.17 resolves bcprov through the 1.85 BOM, and no current advisory names 1.85.
- Upgraded the Koin compiler plugin to 1.2.1 (from 1.1.0) and removed `koinCompiler { compileSafety = false }` from `desktopApp`. 1.1.0's full-graph pass ignored the `providerOnly` flag on a DSL `single<T> { … }` whose lambda builds T, so `DesktopUiTest`'s in-memory `RoomDatabase.Builder` override drew false `KOIN-D001`s for the builder's own constructor parameters — and because the flag is per-Gradle-project, disabling it for the test compilation disabled it for main. Both source sets compile clean under 1.2.1, so `desktopApp` is a compile-verified entry point again alongside `androidApp`.
- Upgraded Room to 3.0.3 (from 3.0.2), which fixes an `IllegalMonitorStateException` regression in `@Transaction` wrapper DAO functions and a bad database/connection state after a coroutine is cancelled mid-transaction; `androidx.sqlite` to 2.7.1 (from 2.7.0); and Kermit to 2.2.0 (from 2.1.0).
- Everything else in `gradle/libs.versions.toml` was re-checked and is already at its latest stable: Compose Multiplatform 1.12.0, Compose Hot Reload 1.2.0, Koin 4.2.2, coroutines and kotlinx.serialization 1.11.0, Kover 0.9.9, binary-compatibility-validator 0.18.2, DataStore 1.2.1, Navigation 3 1.1.7, activity-compose 1.13.0, Lifecycle 2.11.0, SLF4J 2.0.19, Logback 1.6.3, espresso 3.7.0, androidx.test ext-junit 1.3.0. Kotlin, AGP and KSP stay on their documented pins, and Material3 1.12.0-alpha03 / Adaptive 1.3.0-beta02 stay on the coordinates Compose Multiplatform 1.12.0 aligns to.
- Upgraded the Gradle wrapper to 9.7.1 (from 9.6.1).
- KSP is pinned to 2.3.10 (from 2.3.9) with a scoped `#noinspection`: 2.3.11 breaks AGP lint dependency validation.
- Kover now excludes Room's KSP output (`*_Impl*`, `*DatabaseConstructor`) from both the aggregate and per-module reports, and the aggregate floors were raised onto the new actuals: line 88 → 95, branch 60 → 70, instruction 84 → 95. `core:database` gained its own 90% line floor.
- Removed opt-ins that are no longer needed: `ExperimentalMaterial3Api` on the posting and settings screens, `ExperimentalMaterial3AdaptiveNavigationSuiteApi` in `App()`, and `ExperimentalUuidApi` on `randomUuidString()`.
- Renamed the Swift export warning suppression property to `kotlin.swift-export.experimental.nowarn`, the name Kotlin 2.4.0 reads.
- `build-logic` repositories are content-filtered to match the root settings: `google()` now serves only `androidx`, `com.android` and `com.google` groups.
- CI: bumped `actions/setup-java` to v6, `gradle/actions/setup-gradle`, and `github/codeql-action/upload-sarif` to v4.38.0; Dependabot now also scans the repo's own `.github/actions/gradle-setup` composite action; and the Windows desktop legs of the build and release workflows use the Gradle cache again.

### Fixed
- `DataStoreSettingsRepository` now recovers from DataStore's own `IOException` as well as okio's. On Android/JVM both alias `java.io.IOException`, but on native they are disjoint hierarchies, so a `CorruptionException` rethrown by `ReplaceFileCorruptionHandler` (when its replacement write also fails) escaped the fallback on iOS instead of emitting empty preferences.
- Android backup and data-extraction rules now give every `<exclude>` an explicit `path="."`, the form the backup-rules schema requires to exclude a whole domain.
- The opt-in Compose compiler report switch (`-Pledger.composeCompilerReports=true`) now produces readable reports on Windows. It was never inert: Kotlin 2.4.0 builds the default module name as `"$group:$archivesName"` (`Ledger.feature.posting:impl`), and the Compose compiler derives its report filenames from that name without sanitizing the colon, so NTFS filed each report as an *alternate data stream* on a 0-byte file named after the module. The Kotlin compiler received this sanitization for `.kotlin_module` filenames (KT-82216); the Compose plugin's report writer has not, as of 2.4.10. The convention plugin now hands the compiler a colon-free but still unique module name while — and only while — the report property is set, so `-classes.txt`, `-composables.txt`, `-composables.csv` and `-module.json` appear under their documented names. Ordinary builds are unaffected and keep the module name KGP chose.
- `.mcp.json` now launches the `:desktopApp:hotMcpServer` endpoint through the Gradle wrapper JAR (`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain`) instead of `./gradlew`. MCP clients spawn the command without a shell, so the extensionless POSIX `gradlew` script could not be executed on Windows and the server failed to start; the wrapper JAR is the same entry point the scripts themselves exec and works unchanged on all three host platforms, needing only `java` on `PATH`. Windows contributors no longer have to register a `gradlew.bat` server locally, as 1.8.0 required.

## [1.8.0] - 2026-09-05

### Added
- Compose Hot Reload (1.2.0, the version bundled with Compose Multiplatform 1.12.0) is wired into `:desktopApp`. `./gradlew :desktopApp:hotRun` applies composable edits to the running window without a restart. `compose.reload.jbr.autoProvisioningEnabled=true` lets the plugin download and cache a JetBrains Runtime under `<GRADLE_USER_HOME>/chr/jbr` for the hot-run JVM only — JBR ships the enhanced class redefinition hot reload needs — so compilation keeps using the daemon JDK from `gradle/gradle-daemon-jvm.properties` and no toolchain resolver plugin is required.
- `:desktopApp:hotMcpServer`, an MCP endpoint from the same plugin that lets a coding agent reload, screenshot, read the semantic tree, and drive the running app. A repository-level `.mcp.json` wires it up for MCP clients that read that file; it invokes `./gradlew`, so on Windows register the server with the `gradlew.bat` form locally instead.

### Changed
- The desktop window moved to the Window API v2 (`androidx.compose.ui.window.v2`) introduced in Compose Multiplatform 1.12.0: initial bounds come from a `WindowBoundsProvider` with `WindowSizeProvider.Fixed(DpSize(800.dp, 600.dp))` and `WindowPositionProvider.CenteredOnScreen`, and the minimum size is the Dp-typed `minSize` parameter. The API is experimental and its KDoc notes the package may move to `androidx.compose.ui.window` before stabilization — expect an import change, not a rewrite.
- Upgraded Compose Multiplatform to 1.12.0 (from 1.11.1), and with it Material3 and the Material3 Adaptive Navigation Suite to 1.12.0-alpha03 (from 1.11.0-alpha07). The alpha coordinate is deliberate: it is the exact version Compose Multiplatform 1.12.0 declares itself aligned to, so moving it to a "stable" number would de-align the stack.
- Upgraded Room to 3.0.2 (from 3.0.1), Navigation 3 runtime to 1.1.7 (from 1.1.6), binary-compatibility-validator to 0.18.2 (from 0.18.1), and SLF4J to 2.0.19 (from 2.0.18).
- The AGP (9.1.1) and Kotlin (2.4.0) pins are now documented and suppressed where they were being flagged as stale. Both are held at what the bundled IntelliJ IDEA plugin supports — bumping either breaks project import in the IDE — so the version catalog carries per-line `#noinspection` comments for the currency inspections and Dependabot ignores the matching artifacts. The suppressions are scoped to those two lines; every other dependency is still checked.
- The Koin convention plugin sets `aiAssist = false`. The flag emits a vendor call-to-action pointing at Kotzilla MCP during compilation, not a diagnostic.
- `core:ui`'s `AppTest` now assembles its Koin graph from an annotated `@Module` plus a `@KoinApplication` entry point instead of a `module { }` lambda passed straight to `koinConfiguration`. The lambda form made the module set dynamically computed, which downgrades the entry point to runtime-only checking (KOIN-W003); only the `navigation<TestKey>` screen entry stays DSL, the same split the feature `*NavigationModule`s use.
- Removed dead local unit test configuration from `androidApp`. The module has no `src/test` sources — its only tests are instrumented — so the unused Robolectric, JUnit, `koin-test`, `core:database`, and `androidx.test:core` test dependencies are gone, along with `unitTests.isIncludeAndroidResources` and the BouncyCastle constraint that existed solely to keep Robolectric off the vulnerable bcprov 1.81. `androidx.test:core` left the version catalog with it.
- Bumped pinned GitHub Actions: `mikepenz/action-junit-report` v6, `softprops/action-gh-release` v3.0.3, and `github/codeql-action/upload-sarif` v4.37.9.
- Refreshed the README and `CLAUDE.md` tech-stack tables to match `gradle/libs.versions.toml`, recorded why Material3 is pinned to an alpha, and documented the hot-reload workflow in the README and `CONTRIBUTING.md`.

### Fixed
- The desktop window's minimum size now scales with display density. It was previously applied through AWT (`window.minimumSize = Dimension(350, 600)`) in device pixels, which do not scale, so on a 200%-scaled display the floor was half the intended physical size while the Dp-typed initial size scaled correctly. It is now `minSize = DpSize(350.dp, 600.dp)`.
- New desktop windows open centred on the screen. The v1 default cascades from the last window position, which on a multi-monitor setup landed the window wherever the previous one had been.

## [1.7.0] - 2026-08-18

### Added
- Postings now carry data-layer sync metadata: `updatedAt` (client write time in epoch milliseconds), `isDeleted` (soft-delete tombstone), and `pendingSync` (changed locally, not yet replicated). The columns exist on `PostingEntity` only — the domain `Posting` is still id + narrative, and the mappers deliberately drop them — and `OfflineFirstPostingRepository` stamps `updatedAt` and `pendingSync` on every insert and update from an injected `kotlin.time.Clock` (`Clock.System` in production, a fixed clock in tests).
- `PostingDao` gained replication-facing queries that the app itself never calls: `getPendingSync()`, `getByIds()`, `upsert()`, `clearPendingSyncIfUnchanged()`, and `hardDeleteById()`. They exist so a replication layer can be added on top of this DAO without reopening the entity or the schema, and they are covered by tests so the last-write-wins contract lives in one place. Two details worth knowing: `upsert()` uses `@Insert(onConflict = REPLACE)` rather than `@Upsert` so it also runs on older SQLite builds such as Robolectric's, and `clearPendingSyncIfUnchanged()` clears the pending flag only while `updatedAt` still matches the value that was read for the push, so an edit made mid-push is replicated next time instead of being lost.
- `LocalAccountAction` in `core:navigation` — an app-bar slot for an account/profile action, consumed by the posting list's `TopAppBar`. The default renders nothing, so screens, previews, and tests that do not provide it simply show no action. It is a `staticCompositionLocalOf`, which does not track reads: that is only cheap while providers supply a capture-free lambda (the compiler lifts it to a stable singleton), and its KDoc says so.
- Added `.gitattributes` so line endings are pinned by the repository rather than by each contributor's `core.autocrlf`. Text files normalize to LF on commit. The binary-compatibility-validator dumps (`*.api`) are additionally pinned to LF in the working tree: `./gradlew apiDump` writes LF on every platform, so a Windows checkout (CRLF) left every dump reported as modified after each run even though the ABI was unchanged. `gradlew` is pinned to LF so it runs under Git Bash and WSL; `gradlew.bat` is marked `-text` to stay byte-identical to the file `gradle wrapper` generates; image and archive assets are marked binary.

### Changed
- **The local database schema changed and there is no migration — an existing install must have its app data cleared, or the app reinstalled.** The three columns above were folded into **schema version 1** rather than shipping as version 2 with a migration: this project is a template, and a project generated from it must start at version 1 rather than inherit this repository's release history. Room compares the stored identity hash before any migration logic runs, so an install from 1.6.1–1.6.5 fails to open the database with "Room cannot verify the data integrity…" rather than losing data silently. `fallbackToDestructiveMigration(dropAllTables = true)` does not cover this — it only fires on a version change. `core/database/schemas/…/1.json` was regenerated accordingly and its `identityHash` differs from the previous 1.6.x releases.
- Deleting a posting is now a soft delete: the row is tombstoned (`isDeleted`, `pendingSync`, and `updatedAt` stamped) instead of being removed, and both DAO reads filter tombstones out, so the UI behaves exactly as before. Tombstones are retained — nothing purges them — which is harmless at this project's scale; `hardDeleteById()` removes a row outright for a replication layer that has confirmed the deletion.
- The README now states plainly that this is a showcase project, to be used as a template and a reference for new projects rather than as an app to keep data in, and that the local schema may change between releases without a migration path.
- Upgraded Navigation 3 runtime to 1.1.6 (from 1.1.5), Logback to 1.6.3 (from 1.6.1), and the constraint-only BouncyCastle pin to 1.85.2 (from 1.85) — the latter exists solely to keep Robolectric off the vulnerable 1.81 and is not a runtime dependency.
- Bumped pinned GitHub Actions: `dorny/paths-filter` v4, `gradle/actions/wrapper-validation` and `gradle/actions/dependency-submission` v6, `actions/attest` v4.2.2, `github/codeql-action/upload-sarif` v4.37.6.
- Refreshed the README and `CLAUDE.md` tech-stack tables to match `gradle/libs.versions.toml` (Navigation 3 runtime 1.1.6, Logback 1.6.3).

### Removed
- `PostingDao.deleteById`, replaced by `softDeleteById` (tombstones the row so the deletion can propagate to a replica) and `hardDeleteById` (drops the row outright, tombstone included). `OfflineFirstPostingRepository.deletePosting` now calls `softDeleteById`; no caller outside the data layer used the removed method.

## [1.6.5] - 2026-08-07

### Changed
- Pinned `packageOfResClass` in every module that generates a Compose `Res` class. Six modules were taking the derived `{group}.{module}.generated.resources` default which — with no `group` set — resolves from `rootProject.name`, so renaming the root project would have silently repackaged every module's resource accessors at once. Each now pins `app.oreshkov.ledger.<module path>.resources`, the convention `core:compose` already followed. Four of the six (`core:bootstrap`, `core:navigation`, `core:ui`, `iosExport`) have no `composeResources/` directory but still generate an empty `Res`, because the `koin.compose` convention plugin adds an explicit `compose.components.resources` dependency and `generateResClass = auto` generates on that basis. The Kover excludes moved with them to `app.oreshkov.ledger.*.resources.*`; the previous `*.generated.resources.*` pattern would have stopped matching and quietly readmitted the generated classes into coverage.
- Upgraded the Koin compiler to 1.1.0. This release removes per-module validation entirely: the full dependency graph is now verified once at each `@KoinApplication` entry point (`androidApp`, `desktopApp`, `iosExport`) instead of module by module. Library modules are still covered — every one of them is part of the `BootstrapModule` closure the entry points assemble — but a wiring error now surfaces when building an app module rather than the library that introduced it. The runtime `verify()` tests in `core:bootstrap` and the feature `*:impl` modules are unchanged and remain the per-module check.
- Set `logSeverity = "info"` in the `ledger.kotlin.multiplatform.koin` convention plugin. Koin 1.1.0 discloses "compile-safety validation skipped — no Koin entry point in this compilation" at warning level from every library compilation, which on this project is every module across five targets; it is informational, not a diagnostic, so it is demoted to info. Real `KOIN-D***`/`KOIN-W***` diagnostics keep their own severity.
- Corrected the `compileSafety = false` justification for `desktopApp`. It was attributed to 1.0.2's cross-module false positive, which 1.1.0 does fix; the real cause is that the full-graph pass does not honour the `providerOnly` flag the plugin sets on a DSL `single<T> { … }` whose lambda builds `T`, so it walks `T`'s constructor and reports those parameters missing — here, `DesktopUiTest`'s in-memory `RoomDatabase.Builder` override. Main source compiles clean either way. `androidApp` validates the identical `BootstrapModule` closure with compile safety on, so only the JVM platform `actual`s rely on the runtime check.
- Upgraded Navigation 3 runtime to 1.1.5 (from 1.1.4).
- Upgraded Room to 3.0.1 (from 3.0.0).
- Upgraded Logback to 1.6.1 (from 1.6.0).
- Refreshed the README and `CLAUDE.md` tech-stack tables to match `gradle/libs.versions.toml` (Room 3.0.1, Navigation 3 runtime 1.1.5, Logback 1.6.1).

## [1.6.4] - 2026-07-28

### Changed
- Upgraded Logback to 1.6.0 (from 1.5.38). The 1.6.x line targets the SLF4J 2.0.18 baseline the project already pins and drops long-deprecated variables, methods, and classes — none of which the Desktop `logback.xml` uses.
- Bumped pinned GitHub Actions: `actions/checkout` v7.0.1, `ossf/scorecard-action` v2.4.4, `github/codeql-action/upload-sarif` v4.37.3.
- Refreshed the README and `CLAUDE.md` tech-stack tables to match `gradle/libs.versions.toml` (Kover 0.9.9, Lifecycle 2.11.0, Room 3.0.0, Navigation 3 1.1.4/1.1.1, Logback 1.6.0).

## [1.6.3] - 2026-07-24

### Changed
- Pinned the Android Gradle Plugin to 9.1.1 (from 9.2.1) to stay within the current IntelliJ IDEA Android plugin ceiling.
- Upgraded the Koin compiler to 1.0.2.
- Upgraded Kover to 0.9.9.
- Upgraded AndroidX Lifecycle to 2.11.0 (from 2.11.0-rc01).
- Upgraded Logback to 1.5.38.
- Bumped the BouncyCastle `bcprov` constraint to 1.85.
- Excluded the Koin compiler's `org.koin.plugin.hints` synthetics from binary-compatibility-validator tracking (compiler-owned, re-shape on every Koin/Kotlin bump).
- Set `compileSafety = false` for `desktopApp` to work around Koin compiler 1.0.2's over-strict A3 aggregator check (false KOIN-D001 across the multi-module + expect/actual `@Module` graph); per-module A2 validation and the runtime `verify()` tests still enforce the graph. Revert once koin-compiler 1.1.0 ships the fix.

## [1.6.2] - 2026-07-18

### Fixed
- Pinned `desktopApp` Java source/target compatibility to 21 so the module builds even when the Gradle daemon runs on a newer JDK (e.g. an IDE overriding the daemon JVM pin with its own runtime), instead of failing Kotlin's JVM-target validation with `compileJava` targeting the daemon JDK.

## [1.6.1] - 2026-07-18

### Fixed
- Committed the generated Gradle daemon JVM pin (`gradle/gradle-daemon-jvm.properties`, JDK 21) so consumers building from source get the correct toolchain automatically, instead of relying on a gitignored, locally-generated file.

## [1.6.0] - 2026-07-18

### Added
- Added GitHub Sponsors funding (`.github/FUNDING.yml`) plus a Sponsor badge and Sponsors section in the README.
- Added a "Generate This Project" README section cross-linking the KMP Project Wizard IntelliJ plugin.
- Added an explicit Gradle wrapper-validation step to the build workflow for the OpenSSF Scorecard Binary-Artifacts exemption.
- Added a `workflow_dispatch` trigger to the Scorecard workflow.
- Added Dependabot supply-chain cooldowns (3 days default, 7 for majors) and grouped Gradle minor/patch updates, ignoring Compose `material3` artifacts to stay aligned with Compose Multiplatform.

### Changed
- Upgraded AndroidX Lifecycle to 2.11.0-rc01.
- Enabled parallel IDE sync (`org.gradle.tooling.parallel=true`, Gradle 9.4+).
- Bumped pinned GitHub Actions: `actions/attest` v4.2.0, `softprops/action-gh-release` v3.0.2, `codeql-action/upload-sarif` v4.37.1.
- Extended `.gitignore` to cover `docs/`, `.env`, and `Secrets.xcconfig`.

## [1.5.0] - 2026-07-04

### Added
- Added an OpenSSF Scorecard CI workflow and a README badge.
- Added a `CONTRIBUTING` guide and a Contributor Covenant 2.1 code of conduct.

### Changed
- Upgraded Room and SQLite from `-rc01` to 3.0.0 / 2.7.0 stable.
- Upgraded the Navigation 3 runtime to 1.1.4.
- Enabled R8 minification and resource shrinking for the Android release build.
- Enabled Kotlin `extraWarnings` in the base multiplatform convention plugin.
- Enforced `FAIL_ON_PROJECT_REPOS` repository mode and pinned the Gradle wrapper distribution SHA-256.
- Constrained BouncyCastle `bcprov` to 1.84 to clear the robolectric-transitive GHSA-574f-3g2m-x479 alert.
- Gated the Android release CI job to the `release` environment.
- Hardened the dependency-review and dependency-submission workflows, excluding build-tooling and Swift-export worker deps from the submitted dependency graph.
- Split the README screenshots into Android and Desktop groups.

## [1.4.0] - 2026-06-30

### Added
- Added a Settings feature (`feature:settings:api` + `:impl`) with a theme-mode picker (System / Light / Dark).
- Added the `core:datastore` module, persisting settings via DataStore Preferences (`ledger.preferences_pb`), with per-platform path actuals and corruption/IO recovery.
- Added `SettingsRepository` (declared in `core:domain`) plus `GetThemeModeUseCase` and `SetThemeModeUseCase`.
- Added the `ThemeMode` model in `core:model`.
- Added adaptive top-level navigation: a `NavigationSuiteScaffold` shell that aggregates each feature's `TopLevelDestination` via DI.
- Added `FakeSettingsRepository` in `core:test`.
- Added a `dependency-submission` CI workflow.

### Changed
- Reworked `Navigator` to hold one back stack per section with exit-through-home back handling.
- Drove the theme from the stored preference in `App()` via `LedgerTheme(themeMode)`.
- Build CI now runs `./gradlew check` (tests + lint) instead of `allTests`.
- Read Android signing secrets via the Gradle provider API for config-cache correctness.
- Updated the Desktop CI matrix (`macos-latest` → `macos-26`) and disabled the Windows desktop Gradle cache.
- Added `androidx-datastore` 1.2.1 and `material3-adaptive-navigation-suite` to the version catalog.
- Resolved the Room `schemaDirectory` via the Gradle `layout` API.

### Removed
- Dropped the unused `room3-sqlite-wrapper` dependency and the redundant `kotlin.swift-export.experimental.nowarn` property.

## [1.3.0] - 2026-06-27

### Added
- Added `runCatchingCancellable`, a cancellation-safe `Result` wrapper in `core:common` that rethrows `CancellationException`.
- Added delete-failure feedback on the posting details screen via a `deleteFailedEvent` snackbar and the `posting_details_delete_failed` string.
- Added a per-module Kover coverage rule for `feature:posting:impl` (line 90 / branch 60).
- Added a `common-test` version-catalog bundle for shared test dependencies.

### Changed
- Migrated use cases and `PostingEditViewModel` from stdlib `runCatching` to `runCatchingCancellable` for cancellation safety.
- Raised the Android and Desktop JVM/Java target from 17 to 21.
- Memoized the Navigation decorator and scene-strategy lists in `App.kt` to avoid per-recomposition reallocation.
- Switched the database to `fallbackToDestructiveMigration(dropAllTables = true)` to make the pre-release migration posture explicit.
- Read the project version via `providers.gradleProperty(...)` instead of `project.property(...)` in build scripts.
- Enabled Gradle parallel builds (`org.gradle.parallel=true`).
- Upgraded Logback to 1.5.37.
- Upgraded the Gradle wrapper to 9.6.1.
- Set `persist-credentials: false` on all CI checkouts and switched provenance to `actions/attest` v4.1.1.

### Fixed
- Fixed the Android Room builder to use `applicationContext`, avoiding a potential Activity/Context leak.
- Corrected `room3-sqlite-wrapper` to reference the `androidx-room` version instead of the wrong `androidx-sqlite` ref.

## [1.2.0] - 2026-06-21

### Added
- Added an injectable `AppDispatchers` seam (`DefaultAppDispatchers`) and `DispatcherModule` so coroutine dispatchers are provided via Koin.
- Added Kover code coverage with aggregate floors (line/branch/instruction) and per-module rules, enforced in CI via `koverVerify`.
- Added a signed Android release build configuration that activates when CI supplies keystore credentials via environment variables.
- Added a Gradle managed virtual device (`aospAtd30`) and an instrumented-test CI job.
- Added an opt-in Compose compiler stability/skippability report (`-Pledger.composeCompilerReports=true`).
- Added build provenance attestation, SHA-256 checksums, and a tag-versus-`gradle.properties` version verification job to the release workflow.
- Added a dependency-review workflow, Dependabot config, CODEOWNERS, security policy, and issue/PR templates.
- Added path-filtering plus JUnit and coverage reporting to the build CI workflow.

### Changed
- Moved repository database work off the main thread using `withContext`/`flowOn` on the injected IO dispatcher in `OfflineFirstPostingRepository`.
- Replaced `derivedStateOf` wrappers in posting screens with direct state reads and added test tags for UI testing.
- Removed manual `koinViewModel` keys from navigation entries, relying on the navigation back-stack ViewModel store decorator instead.
- Pinned GitHub Actions to commit SHAs and added concurrency, timeouts, and least-privilege permissions across workflows.
- Upgraded Room and SQLite to 3.0.0-rc01 / 2.7.0-rc01.
- Upgraded Navigation 3 runtime to 1.1.3.
- Upgraded the Gradle wrapper to 9.6.0.

### Fixed
- Fixed the posting edit screen seeding its form with a never-completing flow collector; it now takes a one-shot snapshot via `first()` so retries no longer stack collectors.
- Fixed the release workflow changelog extraction to anchor section headers to the start of the line.

## [1.1.1] - 2026-06-17

### Added
- Enabled iOS Kotlin tests in CI.
- Added `derivedStateOf` optimizations to UI components.

### Changed
- Upgraded Kotlin to 2.4.0.
- Upgraded Compose Multiplatform to 1.11.1.
- Upgraded Room and SQLite to 3.0.0-alpha06 / 2.7.0-alpha06.
- Upgraded Koin to 4.2.2.
- Upgraded Lifecycle to 2.11.0-beta02.
- Upgraded Adaptive libraries to 1.3.0-beta02.

### Fixed
- Fixed `KoinModuleVerificationTest` incorrectly declaring `postingId` as `Long`.
- Corrected `CHANGELOG.md` placeholder links.
- Fixed `junit` dependency leak in `core:test` affecting iOS targets.

## [1.1.0] - 2026-06-02

### Added
- Integrated **Kermit** for Kotlin Multiplatform logging across all platforms (Android, iOS, Desktop).
- Added SLF4J and Logback support for Desktop logging.
- Integrated logging into the DI graph via Koin.
- Standardized release process with GitHub Actions.
- Centralized versioning in `gradle.properties`.

### Changed
- Updated GitHub Actions to latest versions (v6/v7/v8) for improved CI reliability.
- Refactored `AppModule` to include `LoggingModule`.

## [1.0.0] - 2026-06-01

### Added
- Initial release of KMP Ledger.
- Core ledger functionality with Room database.
- Android, iOS, and Desktop (JVM) support.
- Clean Architecture implementation.
- Modular feature structure.

[Unreleased]: https://github.com/aoreshkov/kmp-ledger/compare/v1.12.0...HEAD
[1.12.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.11.0...v1.12.0
[1.11.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.10.0...v1.11.0
[1.10.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.9.1...v1.10.0
[1.9.1]: https://github.com/aoreshkov/kmp-ledger/compare/v1.9.0...v1.9.1
[1.9.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.8.0...v1.9.0
[1.8.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.7.0...v1.8.0
[1.7.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.6.5...v1.7.0
[1.6.5]: https://github.com/aoreshkov/kmp-ledger/compare/v1.6.4...v1.6.5
[1.6.4]: https://github.com/aoreshkov/kmp-ledger/compare/v1.6.3...v1.6.4
[1.6.3]: https://github.com/aoreshkov/kmp-ledger/compare/v1.6.2...v1.6.3
[1.6.2]: https://github.com/aoreshkov/kmp-ledger/compare/v1.6.1...v1.6.2
[1.6.1]: https://github.com/aoreshkov/kmp-ledger/compare/v1.6.0...v1.6.1
[1.6.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.5.0...v1.6.0
[1.5.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.4.0...v1.5.0
[1.4.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.3.0...v1.4.0
[1.3.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.2.0...v1.3.0
[1.2.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.1.1...v1.2.0
[1.1.1]: https://github.com/aoreshkov/kmp-ledger/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/aoreshkov/kmp-ledger/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/aoreshkov/kmp-ledger/releases/tag/v1.0.0
