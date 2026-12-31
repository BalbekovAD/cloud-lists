plugins {
    alias(libs.plugins.kmp)
    alias(libs.plugins.android)
    alias(libs.plugins.ksp)
}

kotlin {
    androidTarget()
    jvm("desktop")
    sourceSets {
        commonMain.dependencies {
            implementation(libs.room.runtime)
            implementation(libs.sqlite)
            implementation(libs.coroutines)
        }
        val desktopTest by getting {
            dependencies { implementation(kotlin("test")) }
        }
    }
}

android {
    namespace = "app.lists.probe"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspDesktop", libs.room.compiler)
}

ksp { arg("room.schemaLocation", file("schemas").absolutePath) }

tasks.named<Test>("desktopTest") {
    doFirst { systemProperty("probe.classpath", classpath.asPath) }
    testLogging { showStandardStreams = true }
}
