package com.euthopiar.data.cache

import com.euthopiar.core.p2p.P2pCacheSize

private const val MB = 1024L * 1024L
internal const val LOW_STORAGE_FREE_THRESHOLD_BYTES = 512L * MB
private const val LOW_STORAGE_BUDGET_CAP_BYTES = 150L * MB

enum class CacheCategory {
    IMAGES,
    VIDEO_BUFFERS,
    P2P_TORRENT,
    METADATA_AND_TEMP
}

data class CacheBreakdown(
    val imagesBytes: Long = 0L,
    val videoBuffersBytes: Long = 0L,
    val p2pBytes: Long = 0L,
    val metadataAndTempBytes: Long = 0L
) {
    val totalBytes: Long
        get() = imagesBytes + videoBuffersBytes + p2pBytes + metadataAndTempBytes

    fun bytesFor(category: CacheCategory): Long = when (category) {
        CacheCategory.IMAGES -> imagesBytes
        CacheCategory.VIDEO_BUFFERS -> videoBuffersBytes
        CacheCategory.P2P_TORRENT -> p2pBytes
        CacheCategory.METADATA_AND_TEMP -> metadataAndTempBytes
    }
}

data class SubsystemCacheCaps(
    val imagesCapBytes: Long,
    val videoCapBytes: Long,
    val httpCapBytes: Long,
    val p2pCapSize: P2pCacheSize
)

data class CacheCleanupReport(
    val reclaimedBytes: Long,
    val remainingBytes: Long,
    val deletedFilesCount: Int,
    val lowStorageTriggered: Boolean
)

object SmartCachePolicy {

    fun computeSubsystemCaps(
        maxCacheLimitMb: Int,
        p2pEnabled: Boolean = true
    ): SubsystemCacheCaps {
        val clampedMb = maxCacheLimitMb.coerceIn(250, 2048)
        val totalBytes = clampedMb.toLong() * MB
        val imagesCapBytes = (totalBytes * 0.40).toLong().coerceIn(80L * MB, 350L * MB)
        val videoCapBytes = (totalBytes * 0.30).toLong().coerceIn(64L * MB, 350L * MB)
        val httpCapBytes = if (clampedMb <= 250) 25L * MB else 50L * MB
        val p2pCapSize = when {
            !p2pEnabled -> P2pCacheSize.NONE
            clampedMb <= 250 -> P2pCacheSize.NONE
            clampedMb <= 500 -> P2pCacheSize.MB_512
            clampedMb <= 1024 -> P2pCacheSize.GB_1
            else -> P2pCacheSize.GB_2
        }
        return SubsystemCacheCaps(
            imagesCapBytes = imagesCapBytes,
            videoCapBytes = videoCapBytes,
            httpCapBytes = httpCapBytes,
            p2pCapSize = p2pCapSize
        )
    }

    fun effectiveBudgetBytes(
        maxCacheLimitMb: Int,
        freeDiskBytes: Long
    ): Pair<Long, Boolean> {
        val clampedMb = maxCacheLimitMb.coerceIn(250, 2048)
        val normalBudget = clampedMb.toLong() * MB
        return if (freeDiskBytes in 1L until LOW_STORAGE_FREE_THRESHOLD_BYTES) {
            minOf(normalBudget / 2L, LOW_STORAGE_BUDGET_CAP_BYTES) to true
        } else {
            normalBudget to false
        }
    }
}
