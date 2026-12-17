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
                api(project(":core-addons"))
            }
        }
        val desktopMain by getting {
            kotlin.srcDir("../../app/src/main/java")
            kotlin.include(
                "com/euthopiar/data/cache/SmartCachePolicy.kt",
                "com/euthopiar/desktop/**",
            )
        }
    }
}
