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
        /**
         * RF-17 (rodada 92): retângulo externo do conjunto emoldurado (banda + passepartout
         * + obra). Fora da adaptação é igual a [screen]; ligado, o conjunto segue a
         * proporção da obra, centralizado, e o espaço fora dele é preto absoluto.
         */
        val assembly: RenderBox,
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
            assembly = screen,
        )
    }

    /**
     * RF-17 (rodada 92, pedido do usuário): layout adaptado — o conjunto emoldurado
     * (banda + passepartout + obra) segue a proporção da obra, centralizado na tela e
     * escalado para caber inteiro nela; o espaço de sobra (preto absoluto na renderização)
     * fica fora de [Layout.assembly]. A abertura resulta na proporção exata da obra (sem
     * corte, sem distorção — RF-05); com a proporção da obra igual à da tela, o conjunto
     * ocupa a tela inteira.
     *
     * Resolução em espaço de design (altura 1080; largura = 1080 × AR da tela) e conversão
     * para pixels de tela por [scaleFor] — bandas e passepartout mantêm a espessura de
     * design aprovada (BAND_PX/MATTE_*) em qualquer resolução.
     */
    fun computeAdapted(
        screenWidthPx: Int,
        screenHeightPx: Int,
        spec: RenderSpec,
        aspectRatio: Double,
    ): Layout {
        val scale = scaleFor(screenHeightPx)
        val designW = DESIGN_HEIGHT_PX * (screenWidthPx.toFloat() / screenHeightPx.toFloat())
        val band = if (spec.frameStyle == FrameStyle.SEM_MOLDURA) 0f else BAND_PX
        val matte = if (spec.matteActive) mattePx(spec.matteWidth) else 0f
        val border = band + matte
        val ar = aspectRatio.toFloat().coerceAtLeast(0.01f)
        val availW = (designW - 2f * border).coerceAtLeast(1f)
        val availH = (DESIGN_HEIGHT_PX - 2f * border).coerceAtLeast(1f)
        // A abertura (proporção da obra) é limitada pela altura e pela largura disponíveis.
        val openingH = minOf(availH, availW / ar)
        val openingW = openingH * ar
        val assemblyW = (openingW + 2f * border) * scale
        val assemblyH = (openingH + 2f * border) * scale
        val ax = (screenWidthPx - assemblyW) / 2f
        val ay = (screenHeightPx - assemblyH) / 2f
        val assembly = RenderBox(ax, ay, assemblyW, assemblyH)
        val bandPx = band * scale
        val mattePxv = matte * scale
        val display =
            RenderBox(
                ax + bandPx,
                ay + bandPx,
                assemblyW - 2f * bandPx,
                assemblyH - 2f * bandPx,
            )
        val opening =
            RenderBox(
                display.x + mattePxv,
                display.y + mattePxv,
                display.width - 2f * mattePxv,
                display.height - 2f * mattePxv,
            )
        return Layout(
            screen = RenderBox(0f, 0f, screenWidthPx.toFloat(), screenHeightPx.toFloat()),
            bandPx = bandPx,
            mattePx = mattePxv,
            display = display,
            opening = opening,
            hasFrame = spec.frameStyle != FrameStyle.SEM_MOLDURA,
            matteActive = spec.matteActive,
            assembly = assembly,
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
