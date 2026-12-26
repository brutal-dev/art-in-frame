package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetEffectsTest {
    @Test
    fun `original sem filtro nem textura (RF-08 fidelidade máxima)`() {
        val fx = PresetEffects.forPreset(Preset.ORIGINAL)
        assertNull(fx.colorMatrix)
        assertFalse(fx.linenOverlay)
    }

    @Test
    fun `matrices não originais têm 20 floats com linha alfa identidade`() {
        for (preset in Preset.entries.filter { it != Preset.ORIGINAL }) {
            val matrix = PresetEffects.forPreset(preset).colorMatrix
            assertEquals("matriz de $preset", 20, matrix!!.size)
            assertEquals(0f, matrix[15], 1e-6f)
            assertEquals(0f, matrix[16], 1e-6f)
            assertEquals(0f, matrix[17], 1e-6f)
            assertEquals(1f, matrix[18], 1e-6f)
            assertEquals(0f, matrix[19], 1e-6f)
        }
    }

    @Test
    fun `tela matte reduz pico e aquece o tom`() {
        val matrix = PresetEffects.forPreset(Preset.TELA_MATTE).colorMatrix!!

        // branco (1,1,1,1) -> soma de cada linha RGB: R 0.97, G 0.93, B 0.84
        // (pico de brilho reduzido e azul abaixo do vermelho = tom aquecido ~5000K)
        fun rowSum(row: Int) =
            matrix[row * 5] + matrix[row * 5 + 1] + matrix[row * 5 + 2] +
                matrix[row * 5 + 3] + matrix[row * 5 + 4]
        val r = rowSum(0)
        val g = rowSum(1)
        val b = rowSum(2)
        assertTrue("pico de brilho reduzido", r < 1f)
        assertTrue("tom aquecido (~5000K)", b < r)
        assertTrue("verde entre azul e vermelho", b < g && g < r)
        assertTrue(PresetEffects.forPreset(Preset.TELA_MATTE).linenOverlay)
    }

    @Test
    fun `luz quente reduz azul e brilho acentuadamente`() {
        val matrix = PresetEffects.forPreset(Preset.LUZ_QUENTE).colorMatrix!!
        val r = matrix[0] // diagonal R
        val g = matrix[6] // diagonal G
        val b = matrix[12] // diagonal B
        assertTrue(b < g && g < r)
        assertTrue(r < 1f)
        assertFalse(PresetEffects.forPreset(Preset.LUZ_QUENTE).linenOverlay)
    }

    @Test
    fun `alto contraste satura e contrasta mantendo cinzas neutros`() {
        val matrix = PresetEffects.forPreset(Preset.ALTO_CONTRASTE).colorMatrix!!
        // cinza neutro: soma de cada linha RGB = contraste c (saturação preserva luminância)
        val sumR = matrix[0] + matrix[1] + matrix[2]
        val sumG = matrix[5] + matrix[6] + matrix[7]
        val sumB = matrix[10] + matrix[11] + matrix[12]
        assertEquals(1.12f, sumR, 1e-4f)
        assertEquals(1.12f, sumG, 1e-4f)
        assertEquals(1.12f, sumB, 1e-4f)
        // wrap do contraste em torno do meio: offset = 0.5 * (1 - c)
        assertEquals(-0.06f, matrix[4], 1e-4f)
        assertEquals(-0.06f, matrix[9], 1e-4f)
        assertEquals(-0.06f, matrix[14], 1e-4f)
    }

    @Test
    fun `linho somente no preset tela matte`() {
        assertTrue(PresetEffects.forPreset(Preset.TELA_MATTE).linenOverlay)
        assertFalse(PresetEffects.forPreset(Preset.ORIGINAL).linenOverlay)
        assertFalse(PresetEffects.forPreset(Preset.LUZ_QUENTE).linenOverlay)
        assertFalse(PresetEffects.forPreset(Preset.ALTO_CONTRASTE).linenOverlay)
    }
}
