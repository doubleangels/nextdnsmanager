plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.sentry)
    alias(libs.plugins.google.services)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.compose.screenshot)
}

android {
    namespace = "com.doubleangels.nextdnsmanagement"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.doubleangels.nextdnsmanagement"
        minSdk = 32
        targetSdk = 37
        versionCode = 274
        versionName = "5.5.25"
    }

    androidResources {
        localeFilters += listOf("en", "zh", "nl", "fi", "fr", "de", "in", "it", "ja", "pl", "pt", "es", "sv", "tr")
    }

    // The gms and foss flavors are removed in M9, together with Firebase (decision D5).
    flavorDimensions += "version"
    productFlavors {
        create("gms") { dimension = "version" }
        create("foss") { dimension = "version" }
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
        // Findings in the legacy app code. The rewrite replaces that code, and the
        // baseline shrinks with it. New code must be lint clean.
        baseline = file("lint-baseline.xml")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":platform"))

    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    "gmsImplementation"(libs.firebase.messaging)
    implementation(libs.okhttp)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.sentry.android)
    debugImplementation(libs.leakcanary.android)

    baselineProfile(project(":baselineprofile"))

    testImplementation(libs.junit)
    screenshotTestImplementation(libs.screenshot.validation.api)
    screenshotTestImplementation(libs.androidx.compose.ui.tooling)
}

val sentryUploadEnabled = providers.environmentVariable("SENTRY_AUTH_TOKEN").isPresent

sentry {
    authToken = providers.environmentVariable("SENTRY_AUTH_TOKEN").orNull
    includeProguardMapping = true
    autoUploadProguardMapping = sentryUploadEnabled
    uploadNativeSymbols = sentryUploadEnabled
    autoUploadNativeSymbols = sentryUploadEnabled
    includeNativeSources = sentryUploadEnabled
    includeSourceContext = sentryUploadEnabled
    ignoredBuildTypes = setOf("debug")
}

// The foss flavor ships without Firebase, so it must not process google-services.json.
tasks.configureEach {
    if (name.startsWith("processFoss") && name.endsWith("GoogleServices")) {
        enabled = false
    }
}
