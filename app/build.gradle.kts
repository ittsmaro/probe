import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("app.cash.paparazzi")
}

// The Shotstack key never lives in the source tree: it comes from the environment or from
// probe.properties, which is git-ignored. probe.properties.example shows the shape.
val localProperties = Properties().apply {
    val file = rootProject.file("probe.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val shotstackKey: String = (
    System.getenv("SHOTSTACK_API_KEY")
        ?: localProperties.getProperty("shotstack.api.key")
        ?: ""
    ).trim()

android {
    namespace = "maro.probe"
    compileSdk = 34

    defaultConfig {
        applicationId = "maro.probe"
        minSdk = 29
        targetSdk = 34
        versionCode = 10
        versionName = "1.3.6"
        buildConfigField("String", "SHOTSTACK_KEY", "\"$shotstackKey\"")
    }

    signingConfigs {
        val ksPath = System.getenv("PROBE_KEYSTORE")
        if (ksPath != null && File(ksPath).exists()) {
            create("release") {
                storeFile = File(ksPath)
                storePassword = System.getenv("PROBE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PROBE_KEY_ALIAS") ?: "probe"
                keyPassword = System.getenv("PROBE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}") }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    // No runtime libraries: framework views, framework org.json, framework keystore.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    // Robolectric starts the real activity on the JVM: the crash this catches is the one that stops
    // the app before any screen is drawn.
    testImplementation("org.robolectric:robolectric:4.11.1")
    testImplementation("androidx.test:core:1.5.0")
}
