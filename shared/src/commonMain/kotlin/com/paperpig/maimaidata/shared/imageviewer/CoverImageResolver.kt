package com.paperpig.maimaidata.shared.imageviewer

data class CoverImageSpec(
    val largeCoverUrl: String,
    val fallbackCoverUrl: String?,
    val thumbnailUrl: String?,
    val fileName: String?
)

object CoverImageResolver {
    fun formatCoverId(rawId: String?): String? =
        rawId?.trim()?.takeIf { it.isNotEmpty() }?.padStart(5, '0')

    fun resolveCoverSpec(
        rawId: String?,
        thumbnailUrl: String?,
        divingFishCoverBaseUrl: String,
        lxnsCoverBaseUrl: String
    ): CoverImageSpec {
        val paddedId = formatCoverId(rawId)
        val largeCoverUrl = "${divingFishCoverBaseUrl}$paddedId.png"
        val lxnsCoverId = paddedId?.toIntOrNull()?.rem(10000)
        val fallbackCoverUrl = lxnsCoverId?.let { "${lxnsCoverBaseUrl}$it.png" }
        return CoverImageSpec(
            largeCoverUrl = largeCoverUrl,
            fallbackCoverUrl = fallbackCoverUrl,
            thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            fileName = paddedId
        )
    }
}
