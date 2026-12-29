package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderGeometryTest {
    private fun spec(
        frame: FrameStyle = FrameStyle.NOGUEIRA,
        fill: FillMode = FillMode.AJUSTAR_COM_PASSEPARTOUT,
        matte: Boolean = true,
        width: MatteWidthLevel = MatteWidthLevel.MEDIA,
        adapt: Boolean = false,
    ) = RenderSpec(
        frameStyle = frame,
        matteActive = matte && (adapt || fill == FillMode.AJUSTAR_COM_PASSEPARTOUT),
        matteWidth = width,
        fillMode = fill,
        preset = Preset.ORIGINAL,
        frameAdapt = adapt,
    )

    @Test
    fun `protótipo 1080p reproduz bandas 56 matte 56 abertura 1696x856 em 112 112`() {
        val layout = RenderGeometry.compute(1920, 1080, spec())
        assertEquals(56f, layout.bandPx, 1e-3f)
        assertEquals(56f, layout.display.x, 1e-3f)
        assertEquals(56f, layout.display.y, 1e-3f)
        assertEquals(1808f, layout.display.width, 1e-3f)
        assertEquals(968f, layout.display.height, 1e-3f)
        assertEquals(56f, layout.mattePx, 1e-3f)
        assertEquals(112f, layout.opening.x, 1e-3f)
        assertEquals(112f, layout.opening.y, 1e-3f)
        assertEquals(1696f, layout.opening.width, 1e-3f)
        assertEquals(856f, layout.opening.height, 1e-3f)
        assertTrue(layout.hasFrame)
        assertTrue(layout.matteActive)
    }

    @Test
    fun `geometria escala proporcionalmente em 4K`() {
        val layout = RenderGeometry.compute(3840, 2160, spec())
        assertEquals(112f, layout.bandPx, 1e-3f)
        assertEquals(112f, layout.mattePx, 1e-3f)
        assertEquals(224f, layout.opening.x, 1e-3f)
        assertEquals(3392f, layout.opening.width, 1e-3f)
        assertEquals(1712f, layout.opening.height, 1e-3f)
    }

    @Test
    fun `sem moldura ocupa a tela inteira com matte na borda`() {
        val layout = RenderGeometry.compute(1920, 1080, spec(frame = FrameStyle.SEM_MOLDURA))
        assertEquals(0f, layout.bandPx, 1e-3f)
        assertFalse(layout.hasFrame)
        assertEquals(0f, layout.display.x, 1e-3f)
        assertEquals(1920f, layout.display.width, 1e-3f)
        assertEquals(56f, layout.opening.x, 1e-3f)
        assertEquals(1808f, layout.opening.width, 1e-3f)
    }

    @Test
    fun `crop ignora o passepartout (RF-14 v15)`() {
        val layout = RenderGeometry.compute(1920, 1080, spec(fill = FillMode.PREENCHER_TELA_CROP))
        assertFalse(layout.matteActive)
        assertEquals(0f, layout.mattePx, 1e-3f)
        assertEquals(layout.display.x, layout.opening.x, 1e-3f)
        assertEquals(layout.display.width, layout.opening.width, 1e-3f)
    }

    @Test
    fun `níveis de largura do passepartout 32 56 80`() {
        assertEquals(32f, RenderGeometry.mattePx(MatteWidthLevel.FINA), 1e-3f)
        assertEquals(56f, RenderGeometry.mattePx(MatteWidthLevel.MEDIA), 1e-3f)
        assertEquals(80f, RenderGeometry.mattePx(MatteWidthLevel.GROSSA), 1e-3f)
        val layout = RenderGeometry.compute(1920, 1080, spec(width = MatteWidthLevel.GROSSA))
        assertEquals(56f + 80f, layout.opening.x, 1e-3f)
        assertEquals(1920f - 2f * (56f + 80f), layout.opening.width, 1e-3f)
    }

    @Test
    fun `scaleFor proporcional à altura da tela`() {
        assertEquals(0.5f, RenderGeometry.scaleFor(540), 1e-3f)
        assertEquals(1f, RenderGeometry.scaleFor(1080), 1e-3f)
        assertEquals(2f, RenderGeometry.scaleFor(2160), 1e-3f)
    }

    @Test
    fun `ajustar containment dentro da abertura sem cortes`() {
        val opening = RenderBox(92f, 92f, 1736f, 896f)
        val placed = RenderGeometry.placeArtwork(opening, 1.35, FillMode.AJUSTAR_COM_PASSEPARTOUT)
        assertEquals(896f * 1.35f, placed.width, 1e-2f)
        assertEquals(896f, placed.height, 1e-2f)
        assertEquals(92f + (1736f - 896f * 1.35f) / 2f, placed.x, 1e-2f)
        assertEquals(92f, placed.y, 1e-2f)
    }

    @Test
    fun `crop cover preenche a abertura sem barras pretas`() {
        val opening = RenderBox(92f, 92f, 1736f, 896f)
        val placed = RenderGeometry.placeArtwork(opening, 1.35, FillMode.PREENCHER_TELA_CROP)
        assertEquals(1736f, placed.width, 1e-2f)
        assertEquals(1736f / 1.35f, placed.height, 1e-2f)
        assertTrue(placed.y < opening.y) // excede a abertura (crop vertical centrado)
        assertEquals(92f, placed.x, 1e-2f)
    }

    @Test
    fun `proporção da obra preservada nos dois modos (RF-05)`() {
        val opening = RenderBox(92f, 92f, 1736f, 896f)
        for (mode in FillMode.entries) {
            for (ar in listOf(1.35, 1.5, 2.1)) {
                val placed = RenderGeometry.placeArtwork(opening, ar, mode)
                assertEquals(ar.toFloat(), placed.width / placed.height, 1e-3f)
            }
        }
    }

    @Test
    fun `adaptado pillarbox — conjunto limitado pela altura e centralizado (RF-17)`() {
        val layout = RenderGeometry.computeAdapted(1920, 1080, spec(adapt = true), 1.35)
        // borda = banda 56 + matte 56 (design); altura disponível da abertura = 1080 - 2*112.
        assertEquals(856f, layout.opening.height, 1e-2f)
        assertEquals(856f * 1.35f, layout.opening.width, 1e-2f)
        assertEquals(1.35f, layout.opening.width / layout.opening.height, 1e-3f)
        assertEquals(1080f, layout.assembly.height, 1e-2f) // limitada pela altura: tela cheia
        assertEquals(856f * 1.35f + 224f, layout.assembly.width, 1e-2f)
        assertEquals((1920f - layout.assembly.width) / 2f, layout.assembly.x, 1e-2f)
        assertEquals(0f, layout.assembly.y, 1e-2f)
        assertTrue(layout.hasFrame)
        assertTrue(layout.matteActive)
    }

    @Test
    fun `adaptado letterbox — conjunto limitado pela largura com sobra no topo e na base (RF-17)`() {
        val layout = RenderGeometry.computeAdapted(1920, 1080, spec(adapt = true), 2.1)
        // largura disponível da abertura = 1920 - 224 limita a obra; altura = 1696 / 2,1.
        assertEquals(1696f, layout.opening.width, 1e-2f)
        assertEquals(1696f / 2.1f, layout.opening.height, 1e-2f)
        assertEquals(1920f, layout.assembly.width, 1e-2f)
        assertTrue(layout.assembly.height < 1080f)
        assertEquals((1080f - layout.assembly.height) / 2f, layout.assembly.y, 1e-2f)
    }

    @Test
    fun `adaptado com AR da obra igual à abertura disponível ocupa a tela inteira (RF-17)`() {
        val ar = 1696.0 / 856.0
        val layout = RenderGeometry.computeAdapted(1920, 1080, spec(adapt = true), ar)
        assertEquals(1920f, layout.assembly.width, 1e-2f)
        assertEquals(1080f, layout.assembly.height, 1e-2f)
        assertEquals(0f, layout.assembly.x, 1e-2f)
        assertEquals(0f, layout.assembly.y, 1e-2f)
    }

    @Test
    fun `adaptado sem moldura mantém o passepartout como borda (decisão RF-17)`() {
        val layout = RenderGeometry.computeAdapted(1920, 1080, spec(frame = FrameStyle.SEM_MOLDURA, adapt = true), 1.35)
        assertEquals(0f, layout.bandPx, 1e-3f)
        assertEquals(56f, layout.mattePx, 1e-3f)
        // borda = só matte: altura disponível = 1080 - 2*56.
        assertEquals(968f, layout.opening.height, 1e-2f)
        assertEquals(968f * 1.35f + 2f * 56f, layout.assembly.width, 1e-2f)
    }

    @Test
    fun `adaptado com matte desligado — borda é só a banda (RF-14 + RF-17)`() {
        val layout = RenderGeometry.computeAdapted(1920, 1080, spec(matte = false, adapt = true), 1.35)
        assertFalse(layout.matteActive)
        assertEquals(0f, layout.mattePx, 1e-3f)
        assertEquals(1080f - 2f * 56f, layout.opening.height, 1e-2f)
    }

    @Test
    fun `adaptado escala em 4K mantendo a espessura de design (RF-17)`() {
        val layout = RenderGeometry.computeAdapted(3840, 2160, spec(adapt = true), 1.35)
        assertEquals(112f, layout.bandPx, 1e-3f)
        assertEquals(112f, layout.mattePx, 1e-3f)
        assertEquals(2160f, layout.assembly.height, 1e-2f)
    }
}
