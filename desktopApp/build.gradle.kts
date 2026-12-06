import org.jetbrains.compose.desktop.application.dsl.AotMode
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose.compiler)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.compose.hot.reload)
    alias(libs.plugins.kover)
}

dependencies {
    implementation(project(":core:bootstrap"))
    implementation(project(":core:ui"))
    implementation(project(":feature:posting:impl"))
    implementation(project(":feature:settings:impl"))
    // Since Compose Multiplatform 1.13, ui brings the Skiko natives for every desktop OS
    // (skiko-awt-runtime-all) and packaging strips the foreign ones, so the deprecated
    // compose.desktop.currentOs bundle (which also dragged in Material 2) is not needed.
    implementation(libs.compose.ui)
    implementation(libs.koin.core)
    implementation(libs.koin.annotations)
    implementation(libs.kotlinx.coroutines.swing)
    testImplementation(project(":core:data"))
    testImplementation(project(":core:database"))
    testImplementation(libs.room3.runtime)
    testImplementation(libs.androidx.datastore.core)
    testImplementation(libs.androidx.datastore.preferences.core)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.koin.test)
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.koin.compose)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

// Note — no `koinCompiler { compileSafety = false }` here any more. Plugin 1.1.0's
// full-graph pass ignored the `providerOnly` flag on a DSL `single<T> { … }` whose
// lambda builds T, so DesktopUiTest's in-memory `RoomDatabase.Builder` override drew
// false KOIN-D001s for the builder's own constructor parameters. The escape hatch is
// per-Gradle-project, so silencing the test compilation silenced main too. 1.2.1
// compiles both source sets clean, so this entry point is compile-verified again.

// Pin the Java side too: without this, compileJava targets whatever JDK runs the
// Gradle daemon (IDEs may override gradle/gradle-daemon-jvm.properties with their
// own runtime), tripping KGP's JVM-target validation against jvmTarget 21.
java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

compose.desktop {
    application {
        mainClass = "app.oreshkov.ledger.MainKt"

        // The release build type (`packageReleaseDistributionForCurrentOS`, which CI and the
        // release workflow use) ships an AppCDS archive of the app's classes, so the JVM maps
        // them in instead of loading and verifying each one at start (Compose Multiplatform
        // 1.13, JEP 310). AppCdsPrebuild records the archive in a training run during
        // packaging. `main()` closes that run itself and turns any uncaught failure into a
        // failed build. AppCdsAuto, which writes the archive on first launch, is unusable here,
        // because an MSI installs under Program Files, which the app cannot write to.
        // AotPrebuild would need a JDK 25 packaging toolchain.
        // The AOT setting exists only on build types, and the release type turns ProGuard on.
        // It stays off: shrinking needs keep rules for Koin, Room, DataStore and the
        // @Serializable nav keys, which is a separate decision.
        buildTypes.release {
            proguard {
                isEnabled.set(false)
            }
            aot {
                mode = AotMode.AppCdsPrebuild
            }
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ledger"
            packageVersion = providers.gradleProperty("ledger.version.name").get()
            // The jlinked runtime holds only the plugin's defaults (java.base, java.desktop,
            // java.logging, jdk.crypto.ec). DataStore's shaded protobuf-lite needs
            // sun.misc.Unsafe from jdk.unsupported: without it, reading or writing
            // ledger.preferences_pb throws at runtime in the packaged app only (`run` uses the
            // full JDK). `suggestRuntimeModules` also lists java.instrument, which only the
            // coroutines debug agent uses under -javaagent, so it is left out.
            modules("jdk.unsupported")

            linux {
                iconFile.set(project.file("appIcons/LinuxIcon.png"))
            }
            windows {
                iconFile.set(project.file("appIcons/WindowsIcon.ico"))
            }
            macOS {
                iconFile.set(project.file("appIcons/MacosIcon.icns"))
                bundleID = "app.oreshkov.ledger.desktopApp"
            }
        }
    }
}