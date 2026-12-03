plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.hundredwidgets.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Placeholder: the application ID is permanent once published (README §20).
        applicationId = "com.hundredwidgets.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // Release-speed build you can install next to debug, to judge smoothness on a phone
        // (debug Compose builds are much slower). Signed with the debug key; never uploaded.
        create("staging") {
            initWith(getByName("release"))
            applicationIdSuffix = ".staging"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        // Robolectric needs the app's resources (fonts, images) to draw screenshots.
        unitTests.isIncludeAndroidResources = true
    }
}

roborazzi {
    // `./gradlew recordRoborazziDebug` writes one PNG per screen, light and dark, here.
    outputDir.set(layout.projectDirectory.dir("screenshots"))
}

// Screenshot tests start Robolectric (slow, ~1 GB RAM), so a plain `test` skips them; only the
// Roborazzi tasks (record/compare/verify) run them.
tasks.withType<Test>().configureEach {
    val roborazziRun = gradle.startParameter.taskNames.any { "Roborazzi" in it }
    if (!roborazziRun) exclude("**/screenshots/**")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":widget:designs"))
    implementation(project(":widget:engine"))
    implementation(project(":widget:data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
