plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/**
 * V2 shows the same bundled wallpapers as V1. They live in V1's `app` module; rather than a second
 * 7 MB copy in git (or moving them, which would change V1), this copies `wp_*` and `wpt_*` into a
 * generated resource folder at build time.
 */
abstract class SyncV1Wallpapers : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun sync() {
        val out = outputDir.get().asFile.resolve("drawable-nodpi")
        out.deleteRecursively()
        out.mkdirs()
        source.get().asFile
            .listFiles { file -> file.name.matches(Regex("wpt?_[a-z0-9_]+\\.webp")) }
            .orEmpty()
            .forEach { it.copyTo(out.resolve(it.name)) }
    }
}

val syncV1Wallpapers = tasks.register<SyncV1Wallpapers>("syncV1Wallpapers") {
    source.set(rootProject.layout.projectDirectory.dir("app/src/main/res/drawable-nodpi"))
}

android {
    namespace = "com.hundredwidgets.v2"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Its own app ID, so V2 installs next to V1 ("100Widgets") on the same phone.
        applicationId = "com.hundredwidgets.v2"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "2.0.0-m1"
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
        // Release speed, debug key: judge V2's smoothness here, as with V1.
        create("staging") {
            initWith(getByName("release"))
            applicationIdSuffix = ".staging"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    // The widget lab (src/lab): one screen hosting every motion widget at real sizes, for
    // testing them all without filling a home screen. Debug and Staging only, never release.
    sourceSets {
        listOf("debug", "staging").forEach { type ->
            getByName(type) {
                kotlin.srcDir("src/lab/kotlin")
                manifest.srcFile("src/lab/AndroidManifest.xml")
            }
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
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(syncV1Wallpapers, SyncV1Wallpapers::outputDir)
    }
}

dependencies {
    // Shared with V1: plain models, settings (clock format, refresh) and favourites.
    implementation(project(":core:model"))
    implementation(project(":core:data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    // Home-screen widgets (same versions as V1's widget modules).
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
