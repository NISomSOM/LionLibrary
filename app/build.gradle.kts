import com.android.build.api.variant.FilterConfiguration
import java.util.Properties
import javax.inject.Inject
import org.gradle.work.ChangeType
import org.gradle.work.DisableCachingByDefault
import org.gradle.work.Incremental
import org.gradle.work.InputChanges

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val tmdbApiKey = providers.environmentVariable("LIONLIBRARY_TMDB_API_KEY")
    .map(String::trim)
    .filter(String::isNotEmpty)
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.map { contents ->
        val properties = Properties().apply { load(contents.removePrefix("\uFEFF").reader()) }
        properties.getProperty("LIONLIBRARY_TMDB_API_KEY", "").trim()
    })
    .getOrElse("")
require(tmdbApiKey.isEmpty() || tmdbApiKey.matches(Regex("[0-9a-fA-F]{32}"))) {
    "LIONLIBRARY_TMDB_API_KEY must be a TMDB v3 API key (32 hexadecimal characters)."
}

val preview = providers.gradleProperty("lionPreview").orNull == "true"
val previewAbi = if (preview) providers.gradleProperty("lionPreviewAbi").orNull else null
val releaseAbis = setOf("arm64-v8a", "x86_64")

// Use the production optimizer for tablet performance tests under the separate Preview ID.
// Leave this artifact unsigned so an existing Preview can be updated with its own local key.
val optimizedPreview = providers.gradleProperty("lionOptimizedPreview").orNull == "true"

android {
    namespace = "com.singam.lionlibrary"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.singam.lionlibrary"
        minSdk = 24
        targetSdk = 37
        versionCode = 5
        versionName = "2.1.2"

        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbApiKey\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseStore = providers.environmentVariable("LIONLIBRARY_KEYSTORE").orNull
    val releaseStorePassword = providers.environmentVariable("LIONLIBRARY_STORE_PASSWORD").orNull
    val releaseAlias = providers.environmentVariable("LIONLIBRARY_KEY_ALIAS").orNull
    val releaseKeyPassword = providers.environmentVariable("LIONLIBRARY_KEY_PASSWORD").orNull
    val canSignRelease = listOf(releaseStore, releaseStorePassword, releaseAlias, releaseKeyPassword).all { !it.isNullOrBlank() }
    signingConfigs {
        if (canSignRelease) create("publicRelease") {
            storeFile = file(releaseStore!!)
            storePassword = releaseStorePassword
            keyAlias = releaseAlias
            keyPassword = releaseKeyPassword
        }
    }
    // Keep each release small and build one universal debug APK unless Preview targets a device.
    splits.abi {
        isEnable = true
        reset()
        include("arm64-v8a", "x86_64", "armeabi-v7a", "x86")
        isUniversalApk = previewAbi == null
    }
    buildTypes {
        debug {
            if (preview) applicationIdSuffix = ".preview"
        }
        release {
            if (optimizedPreview) {
                applicationIdSuffix = ".preview"
            } else if (canSignRelease) {
                signingConfig = signingConfigs.getByName("publicRelease")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    sourceSets.getByName("androidTest").assets.directories.add("schemas")
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

androidComponents.onVariants { variant ->
    // Limit the API 33 declaration to the back opt-in, keeping minSdk checks on every component.
    variant.sources.manifests.addStaticManifestFile("src/predictiveBack/AndroidManifest.xml")

    val outputs = variant.outputs.associateBy { output ->
        output.filters.singleOrNull { it.filterType == FilterConfiguration.FilterType.ABI }?.identifier
    }
    if (variant.buildType == "release") {
        outputs.forEach { (abi, output) -> output.enabled.set(abi in releaseAbis) }
    } else {
        // An output with no ABI filter is the universal debug APK.
        val selected = requireNotNull(outputs[previewAbi]) { "Unsupported lionPreviewAbi: $previewAbi" }
        outputs.values.forEach { it.enabled.set(it == selected) }
        selected.outputFileName.set("app-debug.apk")
    }
}

kotlin {
    jvmToolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // Core
    implementation(libs.androidx.core.ktx)
    // Installs src/main/baseline-prof.txt at install/first run for faster startup and scrolling.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // DI
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    // DB
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Prefs
    implementation(libs.datastore.preferences)

    // Network
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit.kotlinx.serialization)

    // JSON
    implementation(libs.kotlinx.serialization.json)

    // Images
    implementation(libs.coil.compose)

    // Async
    implementation(libs.kotlinx.coroutines.android)

    // Storage
    implementation(libs.androidx.documentfile)

    // Playback
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.inspector)
    // The decoder sources are identical in Media3 1.11.1 and 1.11.2 (see libs/README.md).
    implementation(files("libs/media3-ffmpeg-decoder-1.11.1-1.aar"))

    // VLC Fallback
    implementation(libs.libvlc.all)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.junit.vintage)
    testImplementation(libs.assertk)
    testImplementation(libs.turbine)
    // Local loopback HTTP for skip-time provider contracts; tests never reach the internet.
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    // Compose UI tests that need no emulator run on the JVM through Robolectric (JUnit 4 runner via
    // Vintage). Room migrations, SAF, the deletion provider and native players stay instrumented.
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // Compose test idling goes through Espresso; older transitive versions fail on SDK 35+.
    testImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    // Existing JUnit 4 suites remain runnable through Vintage.
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // ScannerParityTest skips its real-layout check when this local fixture is absent.
    // A cached test result from a clean worktree must not hide that check.
    val layouts = rootProject.layout.projectDirectory.file("References/LIBRARY_FOLDER_STRUCTURES.md")
    inputs.files(layouts).withPropertyName("scannerLayouts").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.doNotCacheIf("Local scanner fixture and snapshots") { layouts.asFile.isFile }
}

val kotlinFormatter = configurations.create("kotlinFormatter")
dependencies { add(kotlinFormatter.name, libs.ktfmt) }
val kotlinSources = fileTree("src") { include("**/*.kt") }
tasks.register<JavaExec>("formatKotlin") {
    classpath = kotlinFormatter
    mainClass.set("com.facebook.ktfmt.cli.Main")
    args(listOf("--kotlinlang-style") + kotlinSources.files.sorted().map { it.absolutePath })
}

@DisableCachingByDefault(because = "The success marker tracks this checkout's ktfmt passes")
abstract class CheckKotlinFormat : DefaultTask() {
    @get:Incremental
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Classpath abstract val formatter: ConfigurableFileCollection
    @get:OutputFile abstract val marker: RegularFileProperty
    @get:Inject abstract val exec: ExecOperations

    @TaskAction
    fun check(changes: InputChanges) {
        // A clean build or changed formatter classpath supplies the entire source set.
        val paths = changes.getFileChanges(sources)
            .filter { it.changeType != ChangeType.REMOVED && it.file.isFile }
            .map { it.file.absolutePath }
            .sorted()
        if (paths.isNotEmpty()) {
            logger.info("Kotlin files to check with ktfmt: ${paths.size}")
            exec.javaexec {
                classpath = formatter
                mainClass.set("com.facebook.ktfmt.cli.Main")
                args(listOf("--kotlinlang-style", "--dry-run", "--set-exit-if-changed") + paths)
            }
        }
        marker.get().asFile.writeText("OK\n")
    }
}

tasks.register<CheckKotlinFormat>("checkKotlinFormat") {
    sources.from(kotlinSources)
    formatter.from(kotlinFormatter)
    marker.set(layout.buildDirectory.file("checks/kotlin-format.ok"))
}
