package dev.brutal.artinframe.domain

/**
 * RF-09: resolução adaptativa. Automático usa a largura nativa da TV com teto de 2160p;
 * modos forçados fixam o teto. A seleção de tier escolhe a maior resolução do acervo
 * abaixo do teto (RF-09: "maior resolução disponível abaixo do teto, sem erro visível").
 */
object ResolutionPolicy {
    const val TIER_720 = 1280
    const val TIER_1080 = 1920
    const val TIER_2160 = 3840
    const val CEILING = TIER_2160

    fun capPx(
        mode: ResolutionMode,
        nativeWidthPx: Int,
    ): Int =
        when (mode) {
            ResolutionMode.AUTOMATICO -> minOf(nativeWidthPx, CEILING)
            ResolutionMode.P720 -> TIER_720
            ResolutionMode.P1080 -> TIER_1080
            ResolutionMode.P2160 -> TIER_2160
        }

    /** Maior tier <= cap; se nenhum tier couber, usa o menor (720p) sem erro visível (RN-07). */
    fun selectTier(capPx: Int): Int =
        when {
            capPx >= TIER_2160 -> TIER_2160
            capPx >= TIER_1080 -> TIER_1080
            else -> TIER_720
        }

    fun selectTierFor(
        mode: ResolutionMode,
        nativeWidthPx: Int,
    ): Int = selectTier(capPx(mode, nativeWidthPx))

    /** RNF-01/RF-09: largura de decode do tier (16:9) — downsample síncrono ao teto da
     *  resolução solicitada, sem jamais exceder o teto (economia de memória/banda). */
    fun tierWidthPx(tier: Int): Int =
        when (tier) {
            TIER_2160 -> 3840
            TIER_1080 -> 1920
            else -> TIER_720
        }

    /** Altura de decode do tier (16:9). */
    fun tierHeightPx(tier: Int): Int = tierWidthPx(tier) * 9 / 16
}
