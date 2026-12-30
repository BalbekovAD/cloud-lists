pluginManagement {
    repositories {
        mavenCentral()
        google { content { includeGroupByRegex("com\\.android.*|androidx.*|com\\.google.*") } }
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google { content { includeGroupByRegex("com\\.android.*|androidx.*|com\\.google.*") } }
    }
}
rootProject.name = "storage-check"
