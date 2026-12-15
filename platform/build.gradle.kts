// Android, no UI: Keystore vault, biometrics, connectivity, preferences,
// Storage Access Framework, Private DNS control, shortcuts and widget data.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.doubleangels.nextdnsmanagement.platform"
    compileSdk = 37

    defaultConfig {
        minSdk = 32
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
    }
}

kotlin {
    explicitApi()
    compilerOptions {
        allWarningsAsErrors = true
    }
}

dependencies {
    implementation(project(":core"))

    testImplementation(libs.junit)
}
