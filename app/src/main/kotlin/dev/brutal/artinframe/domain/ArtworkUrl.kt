package dev.brutal.artinframe.domain

/**
 * RF-09: selection of the image URL per resolution tier. The largest tier at or below the
 * ceiling is chosen; if a higher tier is missing, falls back to the next lower one (RF-09:
 * "the highest available resolution below the ceiling, with no visible error").
 */
fun Artwork.imageUrlFor(capPx: Int): String? {
    val tier = ResolutionPolicy.selectTier(capPx)
    return when (tier) {
        ResolutionPolicy.TIER_2160 -> images.p2160 ?: images.p1080 ?: images.p720
        ResolutionPolicy.TIER_1080 -> images.p1080 ?: images.p720
        else -> images.p720
    }
}
