plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.compose.screenshot)
}

android {
    namespace = "com.doubleangels.nextdnsmanagement"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.doubleangels.nextdnsmanagement"
        minSdk = 33
        targetSdk = 37
        versionCode = 300
        versionName = "6.0.0"
        // Replaces the API with a fake profile directory, so UI tests need no key or network.
        testInstrumentationRunner = "com.doubleangels.nextdnsmanagement.TestRunner"
        // The Sentry project of the legacy app. A DSN only allows sending events, so it is not a secret.
        // Override with -PsentryDsn=... or SENTRY_DSN, or set it empty to build without crash reports.
        val sentryDsn = providers.gradleProperty("sentryDsn").orElse(providers.environmentVariable("SENTRY_DSN"))
            .getOrElse("https://8b52cc2148b94716a69c9a4f0c0b4513@o244019.ingest.us.sentry.io/6270764")
        buildConfigField("String", "SENTRY_DSN", "\"$sentryDsn\"")
    }

    // Compose UI tests run on a Gradle Managed Device in CI: ./gradlew :app:api34DebugAndroidTest
    testOptions {
        managedDevices {
            localDevices {
                create("api34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                }
            }
        }
    }

    androidResources {
        localeFilters += listOf("en", "zh", "nl", "fi", "fr", "de", "in", "it", "ja", "pl", "pt", "es", "sv", "tr")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    dependenciesInfo {
        includeInApk = true
        includeInBundle = true
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    buildFeatures {
        buildConfig = true
        compose = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
    }
}

kotlin {
    compilerOptions {
        // Material 3 Expressive (theme, motion, shapes, loading indicator and flexible app bars).
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":platform"))

    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.navigation.suite)
    implementation(libs.androidx.compose.material3.adaptive.layout)
    implementation(libs.androidx.compose.material3.adaptive.navigation)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.sentry.android.core)
    debugImplementation(libs.leakcanary.android)

    baselineProfile(project(":baselineprofile"))

    testImplementation(libs.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    screenshotTestImplementation(libs.screenshot.validation.api)
    screenshotTestImplementation(libs.androidx.compose.ui.tooling)
}

// Shadows can differ by a pixel between machines. A tolerance of 0.01% of the image
// absorbs that and still fails on any real change.
tasks.withType<com.android.compose.screenshot.tasks.PreviewScreenshotValidationTask>().configureEach {
    testEngineInput.threshold.set(0.0001f)
}
