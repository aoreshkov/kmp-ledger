---
paths:
  - "gradle/**"
  - "gradle.properties"
  - "build-logic/**"
  - "**/*.gradle.kts"
---

# Deliberate build pins

Material3, Material3 Adaptive and JetBrains Navigation 3 (`androidx-material3`, `androidx-adaptive`, `androidx-navigation3-ui` in `gradle/libs.versions.toml`) are pinned to the exact coordinates the pinned Compose Multiplatform release declares itself aligned to, prerelease or not. Since CM 1.13.0, Material3 is stable and carries the CM number (`1.13.0`; its POM pins every `org.jetbrains.compose.*` dependency at exactly that version), and `navigation3-ui` is stable (`1.2.0`). Adaptive (`1.4.0-alpha01`) is the one prerelease on purpose: it is not debt to pay down, and moving it to the older stable `1.3.0` would run bytecode built against Compose 1.10 on an untested Compose — the skew class that once failed every Material3 UI test at scene dispose. `androidx-navigation3-runtime` (Jetpack) follows the "Based on Jetpack" column of the Navigation3 row, so lint's "newer version available" for it is expected. Re-check the alignment table in the Compose Multiplatform release notes on every CM bump.

CM 1.13 requires **compileSdk 37.1**. The minor level is its own catalog key (`android-sdk-compile-minor`), passed through `compileSdk { version = release(37) { minorApiLevel = 1 } }` in the `ledger.kotlin.multiplatform` convention plugin and in `androidApp`; with the `-minor` key present, the `android.sdk.compile` accessor is a group, so typesafe access needs `.asProvider()`. AGP 9.3.3 accepts it: `help --warning-mode all` and `:androidApp:assembleDebug` raise no unsupported-compileSdk warning, and the project syncs in IntelliJ IDEA 2026.3 and Android Studio. `targetSdk` has no minor level and stays `37`.

AGP is pinned to the version the bundled IntelliJ IDEA plugin supports (the reason is commented in `gradle/libs.versions.toml`): IDEA 2026.3 accepts up to AGP 9.3, so the pin is the newest 9.3.x patch. Dependabot must not move it. Its ignore list carries both the Maven form (`com.android.tools.build:gradle`) and the plugin-ID form (`com.android.application`), because it reports Gradle plugins by bare plugin ID. With only the `:*` forms, a group update moved AGP to 9.5.1 and Kotlin to 2.4.21. `./gradlew help --warning-mode all` reports configuration-phase deprecations — *"Using a Project object as a dependency notation … will fail with an error in Gradle 10"* — all attributed to `com.android.internal.*` and none to this repo's own build scripts, so there is nothing here to fix. It is a constraint instead: **do not move to Gradle 10 while AGP is held at the IDEA ceiling.** When IDEA raises its ceiling and AGP is bumped, re-run that command and confirm none remain before evaluating Gradle 10.
