import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val whisperDir = rootProject.file(".whisper")
val whisperAar = whisperDir.resolve("sherpa-${libs.versions.sherpaOnnx.get()}.aar")
val withHubert = providers.gradleProperty("hubert").orNull == "true"
val withWhisper = !withHubert && whisperAar.isFile && providers.gradleProperty("whisperTiny").orNull != "false"

android {
    namespace = "com.pokechamp.calc"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pokechamp.calc"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "1.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        if (withHubert) testInstrumentationRunner = "com.pokechamp.calc.ui.components.HubertBenchmark"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            if (withHubert) applicationIdSuffix = ".hubert"
            isMinifyEnabled = false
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

    sourceSets.getByName("debug") {
        kotlin.directories.add(when {
            withHubert -> "src/hubert/java"
            withWhisper -> "src/whisper/java"
            else -> "src/noWhisper/java"
        })
        if (withHubert) {
            assets.directories.add(rootProject.file(".haas/phone/model").absolutePath)
            res.directories.add("src/hubert/res")
        }
        if (withWhisper) {
            assets.directories.add(whisperDir.resolve("assets").absolutePath)
            assets.directories.add("src/whisper/licenses")
        }
    }

    if (withHubert) sourceSets.getByName("androidTest") {
        kotlin.directories.add("src/hubertTest/java")
        assets.directories.add(rootProject.file(".haas/phone/samples").absolutePath)
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = false
            all {
                it.useJUnitPlatform()
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi"
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    // Core AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)

    // Compose BOM + Material 3 Expressive (1.5.0)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.graphics.shapes)

    // Lifecycle & Navigation
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Local Persistence (Room + DataStore) & Offline Master JSON
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Debug tooling
    if (withWhisper) debugImplementation(files(whisperAar))
    if (withHubert) debugImplementation(libs.ort.android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Unit Tests (supports both JUnit 4 and JUnit 5)
    testImplementation(libs.junit4)
    testImplementation(libs.junit5.jupiter)
    testRuntimeOnly(libs.junit5.vintage.engine)
    testRuntimeOnly(libs.junit5.platform.launcher)
    testImplementation(libs.kotlinx.coroutines.test)
}
