plugins {
    alias(libs.plugins.desktop.multiplatform)
    alias(libs.plugins.desktop.serialization)
}

kotlin {
    jvm("desktop")
    sourceSets {
        val commonMain by getting {
            dependencies {
                api(libs.desktop.json)
                api(project(":core-model"))
                api(project(":core-storage"))
                api(project(":core-network"))
            }
        }
        val desktopMain by getting {
            kotlin.srcDir("../../app/src/main/java")
            kotlin.srcDir("../../core/src/main/java")
            kotlin.include(
                "com/euthopiar/core/sync/*/*.kt",
                "com/euthopiar/core/debrid/*.kt",
                "com/euthopiar/data/sync/TrackerReconciliationPolicy.kt",
                "com/euthopiar/data/sync/SyncCoordinator.kt",
                "com/euthopiar/download/DownloadItem.kt",
                "com/euthopiar/data/repository/PlaylistModels.kt",
                "com/euthopiar/desktop/**",
            )
        }
    }
}
