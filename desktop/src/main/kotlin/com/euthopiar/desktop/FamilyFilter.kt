package com.euthopiar.desktop

import com.euthopiar.core.addons.ManagedAddon
import com.euthopiar.core.model.MediaDetail
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType

/** Only use explicit content classifications. IMDb and Rotten Tomatoes scores
 * never provide evidence that a title is appropriate for a child. */
object FamilyFilter {
    private val accepted = setOf("G", "PG", "U", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G", "0", "0+", "6", "6+")
    private val excluded = setOf("adult", "erotica", "erotic", "horror", "porn", "pornography", "xxx")
    private fun safe(rating: String?, genres: List<String>, type: MediaType) =
        type != MediaType.LIVE_TV && rating?.trim()?.uppercase() in accepted &&
            genres.none { it.trim().lowercase() in excluded }

    fun accepts(item: MediaItem) = safe(item.contentRating, item.genres, item.type)
    fun accepts(item: MediaItem, detail: MediaDetail) = accepts(item) && item.id == detail.id &&
        safe(detail.contentRating ?: item.contentRating, detail.genres, detail.type)
    fun accepts(addon: ManagedAddon) = addon.manifest?.behaviorHints?.adult == false
}
