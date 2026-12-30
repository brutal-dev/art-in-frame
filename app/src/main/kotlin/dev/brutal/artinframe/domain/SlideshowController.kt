package dev.brutal.artinframe.domain

/** Fases do slideshow (RF-02: crossfade ~1,5 s sem flash branco). */
enum class SlidePhase {
    DISPLAYING,
    CROSSFADING,
}

/** Estado exposto à UI (dream/preview) — determinístico para testes de unidade. */
data class SlideshowState(
    val index: Int = 0,
    val phase: SlidePhase = SlidePhase.DISPLAYING,
    val crossfadeProgress: Float = 0f,
    val dimFactor: Float = 1f,
    val pixelShiftDx: Int = 0,
    val pixelShiftDy: Int = 0,
    val shiftCycle: Int = 0,
    val captionVisible: Boolean = false,
    /** Índice da obra nova durante o crossfade (RF-02); igual a [index] fora da transição. */
    val targetIndex: Int = index,
) {
    /**
     * RF-12 × RF-17 (rodada 97, bug reportado pelo usuário): na composição adaptada a
     * abertura é o retângulo exato da obra, logo o pixel shift de ±3 px expõe a borda da
     * parede da galeria na faixa que o deslocamento deixa para trás ("lado esquerdo mal
     * cortado / fundo preto"; evidência `logs/tvbox-debug-2026-12-30/adapt-current.png`).
     * O shift é pausado enquanto a adaptação está ligada (decisão do usuário, 2026-12-30);
     * fora da adaptação segue o ciclo aprovado do RF-12.
     */
    fun effectivePixelShift(adaptActive: Boolean): Pair<Int, Int> = if (adaptActive) 0 to 0 else pixelShiftDx to pixelShiftDy
}

/**
 * RF-02 (rotação 2 min + crossfade 1,5 s), RF-12 (pixel shift 30 min), RF-13 (dim 60 min),
 * RF-04 (legenda 20 s — R60-12). Kotlin puro: o tempo é injetado via [update] (testável sem relógio real);
 * o glue Android (Etapa 5) chama [update] num loop de coroutines com o elapsed do dream.
 *
 * Crossfade sem flash branco: a UI faz blend Alpha entre a obra antiga (alpha = 1 - progress)
 * e a nova por baixo — a luminância interpolada nunca excede a das imagens de origem (RNF-10).
 */
class SlideshowController(
    private val settingsProvider: () -> AppSettings,
    private val countProvider: () -> Int,
    private val random: (Int) -> Int = { n -> (Math.random() * n).toInt() },
) {
    companion object {
        const val ROTATION_MS = 120_000L // RF-02
        const val CROSSFADE_MS = 1_500L // RNF-10 / Q3
        const val SHIFT_MS = 1_800_000L // RF-12
        const val DIM_AFTER_MS = 3_600_000L // RF-13
        const val DIM_RAMP_MS = 150_000L // 2–3 min (RF-13)

        /** RF-12: deslocamentos 2–4 px ciclando (não acumula). */
        val SHIFT_OFFSETS = listOf(3 to 0, -3 to 0, 0 to 3, 0 to -3)
    }

    private var currentIndex = 0
    private var targetIndex = 0
    private var lastRotationStart = 0L
    private var crossfadeStart = -1L
    private var captionStart = 0L
    private var shiftLastAt = 0L
    private var shiftCycle = 0
    private var started = false

    var state: SlideshowState = SlideshowState()
        private set

    fun update(elapsedMs: Long) {
        if (!started) {
            started = true
            captionStart = elapsedMs
        }
        val settings = settingsProvider()
        val count = countProvider()

        var phase = state.phase
        var progress = state.crossfadeProgress
        if (phase == SlidePhase.CROSSFADING) {
            progress = ((elapsedMs - crossfadeStart).toFloat() / CROSSFADE_MS).coerceIn(0f, 1f)
            if (progress >= 1f) {
                currentIndex = targetIndex
                phase = SlidePhase.DISPLAYING
                lastRotationStart = elapsedMs
                captionStart = elapsedMs
                progress = 0f
            }
        } else if (count > 0 && elapsedMs - lastRotationStart >= ROTATION_MS) {
            targetIndex = SelectionPolicy.nextIndex(currentIndex, count, random)
            phase = SlidePhase.CROSSFADING
            crossfadeStart = elapsedMs
            progress = 0f
        }

        if (elapsedMs - shiftLastAt >= SHIFT_MS) {
            shiftCycle = (shiftCycle + 1) % SHIFT_OFFSETS.size
            shiftLastAt = elapsedMs
        }
        val (dx, dy) = SHIFT_OFFSETS[shiftCycle]

        val dim =
            if (settings.dimEnabled && elapsedMs >= DIM_AFTER_MS) {
                val p = ((elapsedMs - DIM_AFTER_MS).toFloat() / DIM_RAMP_MS).coerceIn(0f, 1f)
                1f - 0.5f * p // RNF-04: >= 40% de redução de luminância ao fim da rampa
            } else {
                1f
            }

        val captionVisible =
            settings.captionVisible &&
                (elapsedMs - captionStart) < settings.captionTimerSeconds * 1000L

        state =
            SlideshowState(
                index = currentIndex,
                phase = phase,
                crossfadeProgress = progress,
                dimFactor = dim,
                pixelShiftDx = dx,
                pixelShiftDy = dy,
                shiftCycle = shiftCycle,
                captionVisible = captionVisible,
                targetIndex = targetIndex,
            )
    }
}
