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
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Instrumented tests run on a Gradle Managed Device in CI, which has KVM:
    // ./gradlew :platform:api34DebugAndroidTest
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
    api(project(":core"))

    testImplementation(libs.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
