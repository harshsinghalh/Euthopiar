package com.euthopiar.data.preferences

enum class CardScaleMode(
    val id: String,
    val label: String,
    val description: String,
    val verticalFactor: Float,
    val horizontalFactor: Float
) {
    FLAGSHIP("flagship", "Large (Default)", "1.74x Vertical, 1.38x Horizontal cards", 1.74f, 1.38f),
    BALANCED("balanced", "Balanced", "1.5x Vertical, 1.25x Horizontal cards", 1.5f, 1.25f),
    COMPACT("compact", "Compact (Original)", "1.0x Vertical, 1.0x Horizontal cards", 1.0f, 1.0f);

    companion object {
        fun fromId(id: String?): CardScaleMode = entries.firstOrNull { it.id == id } ?: FLAGSHIP
    }
}
