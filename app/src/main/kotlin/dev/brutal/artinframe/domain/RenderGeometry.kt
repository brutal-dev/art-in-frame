package dev.brutal.artinframe.domain

/** Caixa axis-aligned em pixels de tela (geometria pura — sem tipos Android). */
data class RenderBox(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width
    val bottom: Float get() = y + height
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
}

/**
 * Layout efetivo da composição do dream (RF-05…07).
 *
 * Modelo de composição (docs/02-ux-ui.md §2): a obra ocupa 100% da tela por baixo dos
 * overlays; a banda da moldura (56 px de design — R64, antes 36) e o passepartout ficam na
 * borda da tela; a abertura é a região visível da obra. A geometria escala pela altura da
 * tela (design 1080p), então as proporções do protótipo valem em 720p/1080p/2160p.
 */
object RenderGeometry {
    /** Referência de design (canvas do protótipo 1920×1080). */
    const val DESIGN_HEIGHT_PX = 1080f

    /** RF-05: banda da moldura na borda da tela. R64: 36→56 px de design — o usuário
     *  relatou a moldura fina demais ("dificulta a visualização dos detalhes"); banda
     *  mais espessa dá destaque ao material e espaço para o detalhe da textura. */
    const val BAND_PX = 56f

    /** R68: seção transversal (px de fonte) do trilho barroco — os strips e o medalhão de
     *  canto são gerados a esta seção (molde, sem a linha branca de fundo); o render
     *  desenha o medalhão a band/CROSS para que as fases das bandas e do canto coincidam
     *  na junção. */
    const val BARROQUE_CROSS_PX = 210f

    /** R71: comprimento do strip barroco de fonte (4 períodos × 330 px) — o render deriva a
     *  escala do medalhão da escala INTEIRA do tile (strip_px→tileW) para a fase coincidir. */
    const val BARROQUE_STRIP_PX = 1320f

    /** RF-06: largura do passepartout por nível (decisão do usuário, 2026-12-23). */
    const val MATTE_FINA_PX = 32f
    const val MATTE_MEDIA_PX = 56f
    const val MATTE_GROSSA_PX = 80f

    fun mattePx(level: MatteWidthLevel): Float =
        when (level) {
            MatteWidthLevel.FINA -> MATTE_FINA_PX
            MatteWidthLevel.MEDIA -> MATTE_MEDIA_PX
            MatteWidthLevel.GROSSA -> MATTE_GROSSA_PX
        }

    fun scaleFor(screenHeightPx: Int): Float = screenHeightPx / DESIGN_HEIGHT_PX

    data class Layout(
        val screen: RenderBox,
        /** 0 em [FrameStyle.SEM_MOLDURA]. */
        val bandPx: Float,
        /** Região interna à banda da moldura (ou a tela inteira sem moldura). */
        val display: RenderBox,
        /** 0 quando o passepartout está inativo (RF-14 v1.5: crop ignora o matte). */
        val mattePx: Float,
        /** Região visível da obra. */
        val opening: RenderBox,
        val hasFrame: Boolean,
        val matteActive: Boolean,
    )

    fun compute(
        screenWidthPx: Int,
        screenHeightPx: Int,
        spec: RenderSpec,
    ): Layout {
        val scale = scaleFor(screenHeightPx)
        val band = if (spec.frameStyle == FrameStyle.SEM_MOLDURA) 0f else BAND_PX * scale
        val matte = if (spec.matteActive) mattePx(spec.matteWidth) * scale else 0f
        val screen = RenderBox(0f, 0f, screenWidthPx.toFloat(), screenHeightPx.toFloat())
        val display = RenderBox(band, band, screen.width - 2f * band, screen.height - 2f * band)
        val opening =
            RenderBox(
                display.x + matte,
                display.y + matte,
                display.width - 2f * matte,
                display.height - 2f * matte,
            )
        return Layout(
            screen = screen,
            bandPx = band,
            display = display,
            mattePx = matte,
            opening = opening,
            hasFrame = spec.frameStyle != FrameStyle.SEM_MOLDURA,
            matteActive = spec.matteActive,
        )
    }

    /**
     * RF-07: colocação da obra na abertura preservando a proporção da obra (RF-05: sem
     * distorção): CROP = cover (crop inteligente centrado, sem barras pretas); AJUSTAR =
     * contain (obra inteira; o passepartout preenche o excedente).
     */
    fun placeArtwork(
        opening: RenderBox,
        aspectRatio: Double,
        fillMode: FillMode,
    ): RenderBox {
        val ar = aspectRatio.toFloat()
        val widthByHeight = opening.height * ar
        val w =
            if (fillMode == FillMode.PREENCHER_TELA_CROP) {
                maxOf(opening.width, widthByHeight)
            } else {
                minOf(opening.width, widthByHeight)
            }
        val h = w / ar
        return RenderBox(opening.centerX - w / 2f, opening.centerY - h / 2f, w, h)
    }
}
