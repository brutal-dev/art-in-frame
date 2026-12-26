package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderSpecTest {
    @Test
    fun `from copia os campos de renderização das preferências`() {
        val settings =
            AppSettings(
                frameStyle = FrameStyle.PRETA,
                preset = Preset.LUZ_QUENTE,
                fillMode = FillMode.PREENCHER_TELA_CROP,
                matteEnabled = true,
                matteWidth = MatteWidthLevel.GROSSA,
            )
        val spec = RenderSpec.from(settings)
        assertEquals(FrameStyle.PRETA, spec.frameStyle)
        assertEquals(Preset.LUZ_QUENTE, spec.preset)
        assertEquals(FillMode.PREENCHER_TELA_CROP, spec.fillMode)
        assertEquals(MatteWidthLevel.GROSSA, spec.matteWidth)
        // RF-14 v1.5: com crop o passepartout é ignorado na renderização
        assertFalse(spec.matteActive)
    }

    @Test
    fun `matte ativo somente com passepartout ligado e ajuste com passepartout`() {
        val ajust = AppSettings(fillMode = FillMode.AJUSTAR_COM_PASSEPARTOUT, matteEnabled = true)
        assertTrue(RenderSpec.from(ajust).matteActive)
        assertFalse(RenderSpec.from(ajust.copy(matteEnabled = false)).matteActive)
        val crop = AppSettings(fillMode = FillMode.PREENCHER_TELA_CROP, matteEnabled = true)
        assertFalse(RenderSpec.from(crop).matteActive)
    }
}
