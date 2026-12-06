import com.android.build.api.dsl.ManagedVirtualDevice
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose.compiler)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.core)
    implementation(libs.koin.annotations)
    implementation(libs.koin.android)
    implementation(project(":core:bootstrap"))
    implementation(project(":core:ui"))
    implementation(project(":feature:posting:impl"))
    implementation(project(":feature:settings:impl"))

    // No local unit tests here: androidApp's only tests are instrumented (src/androidTest).
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.compose.ui.test.junit4)
    // Nothing here calls Espresso directly; this only lifts the 3.5.0 that
    // compose ui-test-junit4 brings, which cannot construct its event injector
    // on API 37. See the version-catalog comment.
    androidTestImplementation(libs.androidx.test.espresso.core)
    // The test storage service the Compose failure capture writes to (see defaultConfig).
    androidTestUtil(libs.androidx.test.services)
}

android {
    namespace = "app.oreshkov.ledger"
    compileSdk {
        version = release(libs.versions.android.sdk.compile.asProvider().get().toInt()) {
            minorApiLevel = libs.versions.android.sdk.compile.minor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "app.oreshkov.ledger"
        minSdk = libs.versions.android.sdk.min.get().toInt()
        targetSdk = libs.versions.android.sdk.target.get().toInt()
        versionCode = providers.gradleProperty("ledger.version.code").get().toInt()
        versionName = providers.gradleProperty("ledger.version.name").get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Compose 1.13 test failure capture: when a Compose test fails, save a screenshot and
        // a dump of the semantics tree next to the failure. They are written to the androidx
        // test storage service, which the managed-device run pulls into the build outputs
        // (uploaded by build.yml). Android only: Compose Multiplatform's desktop and iOS
        // test runners ignore the setting (CMP-10711).
        testInstrumentationRunnerArguments["androidx.compose.ui.test.failure.isScreenshotCaptureEnabled"] = "true"
        testInstrumentationRunnerArguments["androidx.compose.ui.test.failure.isUiHierarchyCaptureEnabled"] = "true"
        testInstrumentationRunnerArguments["useTestStorageService"] = "true"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    val releaseKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull

    signingConfigs {
        // Created only when CI provides keystore credentials via env vars.
        if (releaseKeystorePath != null) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signed when keystore credentials are present (CI release);
            // local/dev release builds remain unsigned.
            signingConfig = signingConfigs.findByName("release")
        }
    }
    testOptions {
        managedDevices {
            localDevices {
                create("aospAtd30") {
                    device = "Pixel 2"
                    apiLevel = 30
                    systemImageSource = "aosp-atd"
                }
                // ATD images stop at API 30, so the target-SDK behaviour changes
                // (edge-to-edge enforcement; the API 37 orientation/resizability
                // changes, which have no opt-out) are unobservable there. AOSP
                // ("default") images stop at API 36, so this one has to come from
                // google_apis; 16 KB pages are forced because that is the only
                // variant published from API 37.1 on, and it matches the hardware
                // the app actually ships to.
                create("google37") {
                    device = "Pixel 9"
                    apiLevel = 37
                    systemImageSource = "google"
                    pageAlignment = ManagedVirtualDevice.PageAlignment.FORCE_16KB_PAGES
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

}
