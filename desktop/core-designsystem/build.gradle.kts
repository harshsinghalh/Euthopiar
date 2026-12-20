plugins {
    alias(libs.plugins.desktop.multiplatform)
    alias(libs.plugins.desktop.serialization)
    alias(libs.plugins.desktop.compiler)
}

// Kotlin 2.5 narrows the enum after the NONE and SMOOTH_WIPE returns.
// Keep the 2.0 Android input intact and compile the same remaining branches.
val shareCaptionView by tasks.registering(Sync::class) {
    from("../../app/src/main/java/com/euthopiar/ui/player/subtitles/StyledCaptionView.kt")
    into(layout.buildDirectory.dir("generated/desktopCaption"))
    filter { line: String ->
        when (line.trim()) {
            "else -> 140", "else -> fadeIn(snap())", "import androidx.compose.animation.core.snap" -> null
            else -> line
        }
    }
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
                "com/euthopiar/ui/theme/SubtitleColors.kt",
                "com/euthopiar/ui/player/subtitles/SubtitleStyleModels.kt",
                "com/euthopiar/ui/player/subtitles/SubtitlePreset.kt",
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
            kotlin.srcDir(shareCaptionView)
            kotlin.include("com/euthopiar/ui/theme/Type.kt", "com/euthopiar/desktop/**", "StyledCaptionView.kt")
        }
    }
}
