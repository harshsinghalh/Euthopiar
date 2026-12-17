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
                api(libs.desktop.coroutines)
                api(libs.okhttp)
            }
        }
        val desktopMain by getting {
            kotlin.srcDir("../../app/src/main/java")
            kotlin.srcDir("../../core/src/main/java")
            kotlin.include(
                "com/euthopiar/core/network/StreamTransport.kt",
                "com/euthopiar/data/tv/TvCompanionProtocol.kt",
                "com/euthopiar/desktop/**",
            )
        }
    }
}
