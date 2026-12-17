plugins {
    alias(libs.plugins.desktop.multiplatform)
    alias(libs.plugins.desktop.serialization)
    alias(libs.plugins.desktop.compiler)
}

kotlin {
    jvm("desktop")
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir("../../app/src/main/java")
            kotlin.include(
                "com/euthopiar/ui/theme/Color.kt",
                "com/euthopiar/ui/theme/Dimens.kt",
                "com/euthopiar/ui/theme/Shape.kt",
                "com/euthopiar/ui/icons/LucideIcons.kt",
                "com/euthopiar/ui/components/CardScale.kt",
                "com/euthopiar/data/preferences/CardScaleMode.kt",
                "com/euthopiar/desktop/**",
            )
            dependencies {
                api(libs.desktop.json)
                api(libs.desktop.material)
            }
        }
        val desktopMain by getting {
            kotlin.srcDir("../../app/src/main/java")
            kotlin.include("com/euthopiar/ui/theme/Type.kt", "com/euthopiar/desktop/**")
        }
    }
}
