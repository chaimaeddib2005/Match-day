plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.serialization)
}

kotlin {
    androidTarget()
    jvm("desktop")
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "ComposeApp"; isStatic = true }
    }
    sourceSets {
        val desktopMain by getting
        commonMain.dependencies {
            implementation(compose.runtime); implementation(compose.foundation)
            implementation(compose.material3); implementation(compose.materialIconsExtended)
            implementation(libs.ktor.client.core); implementation(libs.ktor.client.content); implementation(libs.ktor.json)
            implementation(libs.koin.core); implementation(libs.koin.compose)
            implementation(libs.coroutines); implementation(libs.serialization.json); implementation(libs.datetime)
            implementation(libs.lifecycle.vm); implementation(libs.mp.settings)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation("androidx.activity:activity-compose:1.10.1")
        }
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs); implementation(libs.coroutines.swing)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
        commonTest.dependencies {
            implementation(kotlin("test")); implementation(libs.ktor.client.mock); implementation(libs.coroutines.test)
        }
    }
}

android {
    namespace = "com.matchday"
    compileSdk = 35
    defaultConfig { applicationId = "com.matchday"; minSdk = 24; targetSdk = 35; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

compose.desktop { application { mainClass = "com.matchday.MainKt" } }
