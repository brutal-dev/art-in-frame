package dev.brutal.artinframe.domain

/**
 * RF-05…08: especificação efetiva de renderização do screensaver (moldura, passepartout,
 * preenchimento e preset). Objeto de domínio puro (sem imports Android), derivado de
 * [AppSettings]; a renderização (fatia F4) consome este objeto para compor a tela do dream.
 *
 * O teto de resolução (RF-09) é resolvido separadamente por [ResolutionPolicy] na camada de
 * imagens; o deslocamento de pixel-shift e o escurecimento (RF-12/13) vêm do
 * [SlideshowController].
 */
data class RenderSpec(
    val frameStyle: FrameStyle,
    val matteActive: Boolean,
    val matteWidth: MatteWidthLevel,
    val fillMode: FillMode,
    val preset: Preset,
    /** RF-17 (rodada 92): "Adaptar moldura ao quadro" ligado (conjunto segue a obra). */
    val frameAdapt: Boolean,
) {
    companion object {
        fun from(settings: AppSettings): RenderSpec =
            RenderSpec(
                frameStyle = settings.frameStyle,
                matteActive = settings.matteActive,
                matteWidth = settings.matteWidth,
                fillMode = settings.fillMode,
                preset = settings.preset,
                frameAdapt = settings.frameAdaptToArtwork,
            )
    }
}
