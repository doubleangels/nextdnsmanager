// Generates the app's baseline profile and hosts Macrobenchmark tests.
// Run with: ./gradlew :app:generateBaselineProfile (needs a device or emulator).
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.doubleangels.nextdnsmanagement.baselineprofile"
    compileSdk = 37

    defaultConfig {
        minSdk = 32
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    targetProjectPath = ":app"

    // Mirrors the app's flavors until they are removed in M9.
    flavorDimensions += "version"
    productFlavors {
        create("gms") { dimension = "version" }
        create("foss") { dimension = "version" }
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
