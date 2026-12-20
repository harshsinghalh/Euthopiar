package com.euthopiar.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.compositionLocalOf

// Keep the two platform-independent values from Android's Motion.kt.
val LocalReduceMotion = compositionLocalOf { false }

object Motion {
    val EaseOutQuint = CubicBezierEasing(0.23f, 1.0f, 0.32f, 1.0f)
}
