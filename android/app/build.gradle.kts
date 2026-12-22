import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Firebase (crash reports and push) is optional: the two plugins are applied only
// when a google-services.json sits next to this file. Without it the app builds
// and runs with crash reporting and push switched off (see Push.isAvailable).
val hasFirebase = file("google-services.json").exists()
if (hasFirebase) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

// Release signing comes from a local, gitignored key.properties (see
// android/key.properties.example). CI decodes its own copy from a masked
// secret into this exact path before building — the key itself never enters
// the repo. Without it, a release build falls back to the debug key so local
// `assembleRelease` still works, but that output must never ship to a store.
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("key.properties")
val hasReleaseSigning = keystorePropertiesFile.exists()
if (hasReleaseSigning) {
    keystoreProperties.load(keystorePropertiesFile.inputStream())
}

android {
    namespace = "uz.yangialifbo.keyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "uz.yangialifbo.keyboard"
        minSdk = 24
        targetSdk = 36
        // CI derives this from its own build counter; a repeated code is
        // rejected by both stores, so it is never bumped by hand for a
        // real release.
        versionCode = 15
        versionName = "1.2.0"
        resourceConfigurations += listOf("uz", "ru", "en")
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            // Crash collection is off in debug builds (read by the manifest).
            manifestPlaceholders["crashlyticsEnabled"] = "false"
            // No mapping file to upload: debug builds are not minified.
            pluginManager.withPlugin("com.google.firebase.crashlytics") {
                configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                    mappingFileUploadEnabled = false
                }
            }
        }
        release {
            manifestPlaceholders["crashlyticsEnabled"] = "true"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
    }

    // The emoji list is one file shared with iOS, generated into <repo>/emoji by tools/emoji.
    sourceSets.getByName("main").assets.srcDir(rootProject.file("../emoji"))
}

// The voice typing library is built by tools/voice/build_tinyasr_android.sh and is not in git. A release
// build without it would ship a keyboard that silently has no voice, so it stops here instead.
val checkVoiceLibs by tasks.registering {
    val abis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
    val dir = layout.projectDirectory.dir("src/main/jniLibs")
    inputs.files(abis.map { dir.file("$it/libyangivoice.so") }).optional()
    doLast {
        val missing = abis.filter { !dir.file("$it/libyangivoice.so").asFile.isFile }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "libyangivoice.so is missing for: ${missing.joinToString()}. " +
                    "Run tools/voice/build_tinyasr_android.sh /path/to/tinyasr first (see tools/voice/README.md).",
            )
        }
    }
}
tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" || it.name == "packageReleaseBundle" }
    .configureEach { dependsOn(checkVoiceLibs) }

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    // The voice model's download runs in a worker, so it goes on when the screen is closed.
    implementation("androidx.work:work-runtime:2.9.1")

    // Crash reports and push only; inert unless google-services.json is present. No Analytics artifact is added, and the
    // google-services.json has no analytics service, so none is initialised.
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")

    // android.jar only stubs org.json; unit tests need the real thing.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
