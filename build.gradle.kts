import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kmp)
    alias(libs.plugins.compiler)
    alias(libs.plugins.compose)
    alias(libs.plugins.android)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

kotlin {
    androidTarget()
    jvm("desktop")
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser { commonWebpackConfig { outputFileName = "app.js" } }
        binaries.executable()
    }
    sourceSets {
        commonMain.dependencies {
            implementation(compose.material)
            implementation(libs.ktor.core)
            implementation(libs.coroutines)
            implementation(libs.json)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        androidMain.dependencies {
            implementation(compose.ui)
            implementation(libs.activity)
            implementation(libs.ktor.cio)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.ktor.cio)
            }
        }
        val desktopTest by getting {
            dependencies { implementation(compose.desktop.uiTestJUnit4) }
        }
        wasmJsMain.dependencies { implementation(libs.ktor.js) }
    }
}
android {
    namespace = "app.lists"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig {
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    packaging.resources.excludes += setOf("META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties")
}
compose.desktop.application { mainClass = "app.lists.MainKt" }
detekt {
    source.setFrom(fileTree("src") { include("**/*.kt") })
    buildUponDefaultConfig = true
}

tasks.named<Test>("desktopTest") {
    if (!providers.gradleProperty("integration").isPresent) exclude("**/RestTest*")
}
