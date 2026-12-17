plugins {
    alias(libs.plugins.desktop.multiplatform)
    alias(libs.plugins.desktop.serialization)
}

kotlin {
    jvm("desktop")
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir("../../core/src/main/java")
            kotlin.include(
                "com/euthopiar/core/addons/AddonManifestParser.kt",
                "com/euthopiar/core/addons/AddonMetaParser.kt",
                "com/euthopiar/core/addons/AddonModels.kt",
                "com/euthopiar/core/addons/AddonTransportUrls.kt",
                "com/euthopiar/core/addons/HomeCatalogDefinitions.kt",
                "com/euthopiar/core/addons/HomeCatalogParser.kt",
                "com/euthopiar/desktop/**",
            )
            dependencies {
                api(libs.desktop.json)
                api(project(":core-model"))
                api(project(":core-network"))
            }
        }
        val desktopMain by getting {
            kotlin.srcDir("../../core/src/main/java")
            kotlin.include(
                "com/euthopiar/core/p2p/P2pModels.kt",
                "com/euthopiar/core/streams/StreamModels.kt",
                "com/euthopiar/core/streams/StreamParser.kt",
                "com/euthopiar/core/streams/AudioLanguageDiscovery.kt",
                "com/euthopiar/desktop/**",
            )
        }
    }
}
