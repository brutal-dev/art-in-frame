package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RF-02/RF-04/RF-12/RF-13 — SlideshowController com tempo injetado (sem relógio real). */
class SlideshowControllerTest {
    private fun controller(
        settings: AppSettings = AppSettings(),
        count: Int = 3,
        random: (Int) -> Int = { n -> if (n > 1) 1 else 0 },
    ) = SlideshowController({ settings }, { count }, random)

    @Test
    fun rotacao_inicia_crossfade_em_dois_minutos_e_conclui_em_um_seco_e_meio() {
        val c = controller()
        c.update(0)
        assertEquals(SlidePhase.DISPLAYING, c.state.phase)
        c.update(119_999)
        assertEquals(SlidePhase.DISPLAYING, c.state.phase)
        c.update(120_000)
        assertEquals(SlidePhase.CROSSFADING, c.state.phase)
        assertEquals(0f, c.state.crossfadeProgress, 1e-6f)
        c.update(120_750)
        assertTrue(
            "progresso em (0,1) durante o crossfade",
            c.state.crossfadeProgress > 0.01f && c.state.crossfadeProgress < 0.99f,
        )
        c.update(121_500)
        assertEquals(SlidePhase.DISPLAYING, c.state.phase)
        assertEquals(1, c.state.index)
    }

    @Test
    fun progresso_do_crossfade_e_monotonico_e_limitado() {
        val c = controller()
        c.update(0)
        var prev = -1f
        var elapsed = 120_000L
        // termina em 121_400: em 121_500 o crossfade completa e o progresso reinicia em 0
        while (elapsed < 121_500L) {
            c.update(elapsed)
            val p = c.state.crossfadeProgress
            assertTrue("monotônico", p >= prev)
            assertTrue("limitado em [0,1]", p in 0f..1f)
            prev = p
            elapsed += 100
        }
    }

    @Test
    fun legenda_visivel_por_vinte_segundos_e_depois_oculta() {
        val c = controller()
        c.update(0)
        assertTrue(c.state.captionVisible)
        c.update(19_999)
        assertTrue(c.state.captionVisible)
        c.update(20_000)
        assertTrue("legenda oculta após o timer (rodada 60: 20 s)", !c.state.captionVisible)
    }

    @Test
    fun legenda_permanentemente_oculta_quando_configuracao_desliga() {
        val c = controller(settings = AppSettings(captionVisible = false))
        c.update(0)
        assertTrue(!c.state.captionVisible)
        c.update(5_000)
        assertTrue(!c.state.captionVisible)
    }

    @Test
    fun pixel_shift_cicla_a_cada_trinta_minutos_sem_acumular() {
        val c = controller()
        c.update(1_799_999)
        assertEquals(0, c.state.shiftCycle)
        assertEquals(3, c.state.pixelShiftDx)
        c.update(1_800_000)
        assertEquals(1, c.state.shiftCycle)
        assertEquals(-3, c.state.pixelShiftDx)
        c.update(3_600_000)
        assertEquals(2, c.state.shiftCycle)
        assertEquals(3, c.state.pixelShiftDy)
        c.update(5_400_000)
        assertEquals(3, c.state.shiftCycle)
        assertEquals(-3, c.state.pixelShiftDy)
        c.update(7_200_000)
        assertEquals("ciclo volta ao início", 0, c.state.shiftCycle)
        assertEquals(3, c.state.pixelShiftDx)
    }

    @Test
    fun escurecimento_rampa_ate_cinquenta_por_centro_apos_sessenta_minutos() {
        val c = controller()
        c.update(3_599_999)
        assertEquals(1f, c.state.dimFactor, 1e-6f)
        c.update(3_600_000)
        assertEquals(1f, c.state.dimFactor, 1e-6f)
        c.update(3_675_000)
        assertEquals(0.75f, c.state.dimFactor, 1e-6f)
        c.update(3_750_000)
        assertEquals("RNF-04: 50% de redução ao fim da rampa (2,5 min)", 0.5f, c.state.dimFactor, 1e-6f)
    }

    @Test
    fun escurecimento_desligado_mantem_luminancia() {
        val c = controller(settings = AppSettings(dimEnabled = false))
        c.update(7_200_000)
        assertEquals(1f, c.state.dimFactor, 1e-6f)
    }

    /**
     * Round 97 (user-reported bug): the RF-12 pixel shift is paused while the RF-17
     * adapted composition is on — otherwise the shifted artwork exposes the gallery-wall
     * edge at the opening border ("left side badly cut / black background"). Outside
     * adaptation the shift keeps its approved cycle values.
     */
    @Test
    fun pixel_shift_paused_while_frame_adaptation_is_on() {
        val horizontal = SlideshowState(pixelShiftDx = 3, pixelShiftDy = 0)
        assertEquals(0 to 0, horizontal.effectivePixelShift(adaptActive = true))
        assertEquals(3 to 0, horizontal.effectivePixelShift(adaptActive = false))
        val vertical = SlideshowState(pixelShiftDx = 0, pixelShiftDy = -3)
        assertEquals(0 to 0, vertical.effectivePixelShift(adaptActive = true))
        assertEquals(0 to -3, vertical.effectivePixelShift(adaptActive = false))
    }

    @Test
    fun catalogo_vazio_nao_rotaciona() {
        val c = controller(count = 0)
        c.update(300_000)
        assertEquals(SlidePhase.DISPLAYING, c.state.phase)
        assertEquals(0, c.state.index)
    }
}
