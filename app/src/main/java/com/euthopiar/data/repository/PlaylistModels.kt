package com.euthopiar.data.repository

import kotlinx.serialization.Serializable

@Serializable
data class PlaylistItem(
    val mediaId: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val isTvSeries: Boolean = false,
    val year: Int? = null,
    val durationMinutes: Int? = null,
    val provider: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val episodeData: String? = null
) {
    val uniqueKey: String
        get() = when {
            episodeData != null -> "${mediaId}_${episodeData}"
            seasonNumber != null && episodeNumber != null -> "${mediaId}_s${seasonNumber}e${episodeNumber}"
            else -> mediaId
        }
}

@Serializable
data class Playlist(
    val id: String,
    val title: String,
    val items: List<PlaylistItem> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L,
    val isSystem: Boolean = false,
    val isDeleted: Boolean = false,
    val clientUpdatedAtMs: Long = System.currentTimeMillis()
)
