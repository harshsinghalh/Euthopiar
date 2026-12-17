plugins {
    alias(libs.plugins.desktop.multiplatform)
    alias(libs.plugins.desktop.serialization)
}

kotlin {
    jvm("desktop")
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir("../../app/src/main/java")
            kotlin.srcDir("../../core/src/main/java")
            kotlin.include(
                "com/euthopiar/core/model/MediaModels.kt",
                "com/euthopiar/core/model/MatchHints.kt",
                "com/euthopiar/core/model/ContentRegionPreset.kt",
                "com/euthopiar/data/profile/ProfileType.kt",
                "com/euthopiar/desktop/**",
            )
            dependencies {
                api(libs.desktop.json)
                api(libs.desktop.runtime)
            }
        }
        val desktopMain by getting {
        }
    }
}
