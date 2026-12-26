package dev.brutal.artinframe.domain

/**
 * RF-08: efeito de cor por preset. A matriz segue o layout de `ColorMatrixColorFilter`
 * (20 floats, row-major 4×5); [PresetFx.colorMatrix] é null em ORIGINAL (fidelidade máxima
 * à foto oficial do acervo, sem filtro nem textura). Kotlin puro — a camada de UI embrulha
 * em androidx.compose.ui.graphics.ColorFilter.
 */
object PresetEffects {
    data class PresetFx(
        val colorMatrix: FloatArray?,
        val linenOverlay: Boolean,
    )

    fun forPreset(preset: Preset): PresetFx =
        when (preset) {
            Preset.ORIGINAL -> PresetFx(null, false)
            // Contraste suavizado, pico de brilho levemente reduzido, tom levemente aquecido
            // (~5000K) + micro-textura de linho (RF-08).
            Preset.TELA_MATTE ->
                PresetFx(
                    floatArrayOf(
                        0.95f,
                        0f,
                        0f,
                        0f,
                        0.020f,
                        0f,
                        0.92f,
                        0f,
                        0f,
                        0.010f,
                        0f,
                        0f,
                        0.84f,
                        0f,
                        0.000f,
                        0f,
                        0f,
                        0f,
                        1f,
                        0f,
                    ),
                    true,
                )
            // Luz azul e brilho acentuadamente reduzidos para ambientes escuros (RF-08).
            Preset.LUZ_QUENTE ->
                PresetFx(
                    floatArrayOf(
                        0.92f,
                        0f,
                        0f,
                        0f,
                        0.000f,
                        0f,
                        0.80f,
                        0f,
                        0f,
                        0.000f,
                        0f,
                        0f,
                        0.55f,
                        0f,
                        0.000f,
                        0f,
                        0f,
                        0f,
                        1f,
                        0f,
                    ),
                    false,
                )
            // Saturação s=1,25 (matriz padrão) + contraste c=1,12 em torno do meio (RF-08).
            Preset.ALTO_CONTRASTE -> {
                val s = 1.25f
                val c = 1.12f
                val off = 0.5f * (1f - c)

                fun satRow(
                    r1: Float,
                    r2: Float,
                    r3: Float,
                ) = floatArrayOf(r1 * c, r2 * c, r3 * c, 0f, off)
                val r = satRow(0.213f + 0.787f * s, 0.715f - 0.715f * s, 0.072f - 0.072f * s)
                val g = satRow(0.213f - 0.213f * s, 0.715f + 0.285f * s, 0.072f - 0.072f * s)
                val b = satRow(0.213f - 0.213f * s, 0.715f - 0.715f * s, 0.072f + 0.928f * s)
                PresetFx(floatArrayOf(*r, *g, *b, 0f, 0f, 0f, 1f, 0f), false)
            }
        }
}
