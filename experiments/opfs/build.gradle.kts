plugins { kotlin("multiplatform") version "2.2.21" }

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser { commonWebpackConfig { outputFileName = "probe.js" } }
        binaries.executable()
    }
    sourceSets.wasmJsMain.dependencies {
        implementation("org.jetbrains.kotlinx:kotlinx-browser:0.3.1")
        implementation("app.cash.sqldelight:web-worker-driver:2.2.1")
    }
}
