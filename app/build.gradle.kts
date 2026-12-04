plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.caspion.tomato"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.caspion.tomato"
        minSdk = 26
        targetSdk = 37
        versionCode = 27
        versionName = "canary v1.26"
    }

    signingConfigs {
        // 沿用同一把金鑰，這樣可以覆蓋安裝舊版而不必卸載（資料不會掉）
        create("release") {
            storeFile = rootProject.file(".signing/tomato.jks")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES")
        }
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui:1.13.0")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc04")
}
