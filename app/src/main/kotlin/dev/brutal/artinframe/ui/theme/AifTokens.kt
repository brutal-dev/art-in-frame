package dev.brutal.artinframe.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.brutal.artinframe.R

/**
 * Tokens de docs/02-ux-ui.md §5 (fonte única dos hex; modo TV Dark) + tipografia clássica
 * (Cinzel/Playfair/Lora, OFL — instâncias estáticas em res/font). Escala da rodada 36:
 * 40 (tela) → 26 (seção) → 20 (controle) → 18 (navegação/sublabel).
 */
object AifColors {
    val page = Color(0xFF121212) // color/surface/page
    val card = Color(0xFF1E1E1E) // color/surface/card
    val cardLift = Color(0xFF2B2418) // color/surface/card-lift: fundo elevado do foco D-pad (rodada 60)
    val textPrimary = Color(0xFFF5F2EC) // color/text/primary
    val textSecondary = Color(0xFFB9B2A4) // color/text/secondary
    val accent = Color(0xFFD4AF37) // color/accent/primary
    val accentLift = Color(0xFFE3C257) // color/accent/lift: fill elevado do foco D-pad (rodada 60)
    val onPrimary = Color(0xFF121212) // color/accent/on-primary
    val accentSubtleBg = Color(0xFF2A2312) // chip selecionado
    val accentSubtleText = Color(0xFFE5C765) // texto de chip selecionado
    val borderSubtle = Color(0xFF2E2E2E) // divisores; track de switch desligado
    val borderControl = Color(0xFF6E6E6E) // bordas de controles (>= 3:1)
    val matte = Color(0xFFE8E0D0) // color/material/passepartout

    // R74 (RF-04): placa de museu — cartão ivôreo sobre a banda inferior da moldura, tinta
    // escura e hairline de latão. Substitui a placa radial escura (R45–R65), que sobre o
    // entalhe dourado lia como mancha (audit 2026-12-28).
    // Rodada 93/95 (pedido do usuário): plaquinha metálica de museu — legenda com
    // aparência de placa de AÇO PRATEADO escovado (gradiente vertical + brilho
    // anisotrópico + chanfro + hairline de aço + parafusos; texto gravado). R93 usou
    // latão dourado; a R95 trocou para o aspecto prateado pedido. Contratos: tinta
    // ≥4,5:1 sobre TODOS os stops da placa (medido por script, docs/02-ux-ui.md).
    val captionPlaqueTop = Color(0xFFD8DADC) // aço escovado (topo)
    val captionPlaqueMid = Color(0xFFC6C9CC) // aço escovado (meio)
    val captionPlaqueBottom = Color(0xFFB4B8BC) // aço escovado (base)
    val captionPlaqueSheen = Color(0x2EFFFFFF) // brilho anisotrópico @~18%
    val captionPlaqueEdgeTop = Color(0x8CF4F6F8) // chanfro: realce superior @~55%
    val captionPlaqueEdgeBottom = Color(0xB35A6066) // chanfro: sombra de base @~70%
    val captionPlaqueHair = Color(0xFF6E747A) // hairline externa (aço escuro)
    val captionScrewCenter = Color(0xFFE8EAEC) // parafuso (centro)
    val captionScrewEdge = Color(0xFF6E747A) // parafuso (borda)
    val captionInk = Color(0xFF23282C) // tinta gravada (grafite escuro)
    val captionInkEmboss = Color(0x80F5F7F8) // emboss da gravação @~50%
}

object AifFonts {
    val cinzel = FontFamily(Font(R.font.cinzel_bold))
    val playfair = FontFamily(Font(R.font.playfair_semibold))
    val loraRegular = FontFamily(Font(R.font.lora_regular))
    val loraMedium = FontFamily(Font(R.font.lora_medium))
    val loraSemibold = FontFamily(Font(R.font.lora_semibold))
}

/** Raio da linguagem do design, em design units (radius/card 12; radius/control 8). */
object AifRadii {
    val card = 12
    val control = 8
}

/**
 * Escala de design: o protótipo mede em px de canvas 1920×1080. O app converte cada medida
 * para o espaço da tela pela proporção da altura: `scale = altura_dp / 1080`. Assim um card
 * de 400 px de design ocupa 400 px na tela em qualquer resolução/densidade (fidelidade ao
 * protótipo). Em TV a tela é fixa: [AifSurface] define [AifScaleHolder.scale] antes de compor
 * os filhos — o que permite `.aif` ler a escala fora de contexto @Composable (`.current` de
 * CompositionLocal só é legível em @Composable). [AifTypography] aplica a mesma escala à
 * tipografia via [LocalAifType].
 */
data class AifScale(
    val scale: Float,
) {
    fun dp(designPx: Float): Dp = Dp(designPx * scale)

    fun sp(designPx: Float): TextUnit = (designPx * scale).sp
}

/** Escala de design da tela atual (definição por [AifSurface]; TV = tela fixa). */
object AifScaleHolder {
    @Volatile
    var scale: Float = 1f
}

val Int.aif: Dp get() = Dp(this * AifScaleHolder.scale)
val Float.aif: Dp get() = Dp(this * AifScaleHolder.scale)

/**
 * Tipografia escalada: os tamanhos do protótipo (rodada 36: 40 → 26 → 20 → 18) são design px
 * de canvas 1080; [AifTypography] multiplica pela escala da tela para produzir `sp` fiéis.
 * Fornecida por [AifSurface] via [LocalAifType]; os componentes leem `LocalAifType.current.<estilo>`.
 */
class AifTypography(
    private val scale: AifScale,
) {
    private fun sp(designPx: Float) = scale.sp(designPx)

    val brand: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.cinzel,
                fontWeight = FontWeight.Bold,
                // R96 (pedido do usuário): título da home maior (40 → 52 design px).
                fontSize = sp(52f),
                color = AifColors.textPrimary,
            )
    val screenTitle: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.playfair,
                fontWeight = FontWeight.SemiBold,
                fontSize = sp(40f),
                color = AifColors.textPrimary,
            )
    val cardTitle: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.playfair,
                fontWeight = FontWeight.SemiBold,
                fontSize = sp(26f),
                color = AifColors.textPrimary,
            )
    val rowTitle: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraSemibold,
                fontWeight = FontWeight.SemiBold,
                fontSize = sp(28f),
                color = AifColors.textPrimary,
            )
    val tagline: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraRegular,
                fontSize = sp(24f),
                color = AifColors.textSecondary,
            )
    val control: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraMedium,
                fontWeight = FontWeight.Medium,
                fontSize = sp(22f),
            )
    val nav: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraMedium,
                fontWeight = FontWeight.Medium,
                fontSize = sp(22f),
                color = AifColors.textPrimary,
            )
    val sublabel: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraRegular,
                fontSize = sp(22f),
                color = AifColors.textSecondary,
            )
    val cardSub: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraRegular,
                fontSize = sp(18f),
                color = AifColors.textSecondary,
            )
    val eyebrow: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraMedium,
                fontWeight = FontWeight.Medium,
                fontSize = sp(24f),
                color = AifColors.textSecondary,
            )

    /** RF-04: legenda única da obra (estilo etiqueta de museu) — Lora SemiBold 24 design px,
     *  centralizada (docs/02-ux-ui.md §2 e rodadas 45–51). R74: peso SemiBold ("negrito" a
     *  pedido do usuário — leitura melhor a 3 m sobre a placa de museu). */
    val caption: TextStyle
        get() =
            TextStyle(
                fontFamily = AifFonts.loraSemibold,
                fontWeight = FontWeight.SemiBold,
                fontSize = sp(24f),
                color = AifColors.textPrimary,
                textAlign = TextAlign.Center,
            )
}

val LocalAifType = staticCompositionLocalOf { AifTypography(AifScale(1f)) }
