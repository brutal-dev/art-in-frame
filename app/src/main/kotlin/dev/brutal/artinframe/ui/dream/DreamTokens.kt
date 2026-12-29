package dev.brutal.artinframe.ui.dream

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import dev.brutal.artinframe.R
import dev.brutal.artinframe.domain.FrameStyle

/**
 * Tokens de docs/02-ux-ui.md §5 (fonte única dos hex) + assets de banda de moldura da
 * fatia F4 (gerados por docs/assets/frames/gen_app_bands.py; créditos em NOTICE.md).
 */
object DreamTokens {
    /** color/surface/page — fundo e faixa translúcida da legenda. */
    const val PAGE = 0xFF121212

    /** RF-17 (rodada 92): preto absoluto da sobra fora do conjunto emoldurado adaptado —
     *  #000000 puro (pixels desligados em OLED; sem desgaste diferencial no painel). */
    const val ABSOLUTE_BLACK = 0xFF000000

    /** color/material/passepartout — base da textura de papel do passepartout. */
    const val MATTE = 0xFFE8E0D0

    /**
     * Rodada 58 (direção A "parede de galeria", docs/02-ux-ui.md v1.56): vinheta escura
     * suave da área sem arte na abertura no modo AJUSTAR (letterbox/pillarbox). O centro
     * (onde a obra está) é levemente mais claro; a borda, mais profunda. O passepartout
     * creme fora da abertura é mantido.
     */
    const val WALL_CENTER = 0xFF2A241A
    const val WALL_EDGE = 0xFF161208

    /**
     * Texturas de banda por estilo (horizontal / vertical); null sem banda de moldura.
     */
    fun frameTextures(style: FrameStyle): Pair<Int, Int>? =
        when (style) {
            FrameStyle.SEM_MOLDURA -> null
            FrameStyle.PRETA -> R.drawable.frame_preta_h to R.drawable.frame_preta_v
            FrameStyle.CARVALHO -> R.drawable.frame_carvalho_h to R.drawable.frame_carvalho_v
            FrameStyle.NOGUEIRA -> R.drawable.frame_nogueira_h to R.drawable.frame_nogueira_v
            // Dourada barroca (rodada 59 R59-1): strips talhados dedicated + rosetas de canto
            // ([baroqueCorners]); sem cover-map da foto inteira.
            FrameStyle.DOURADA_BARROCA -> R.drawable.frame_baroque_h to R.drawable.frame_baroque_v
        }

    // val (não const): IDs de recurso não são constantes de compilação no AGP 8+

    /** Rosetas de canto barroco na ordem TL, TR, BL, BR (orientações pré-espelhadas). */
    fun baroqueCorners(): List<Int> =
        listOf(
            R.drawable.frame_baroque_corner_tl,
            R.drawable.frame_baroque_corner_tr,
            R.drawable.frame_baroque_corner_bl,
            R.drawable.frame_baroque_corner_br,
        )

    val MATTE_TEXTURE = R.drawable.matte_texture
    val LINEN_TEXTURE = R.drawable.linen_texture

    /** Decodifica um drawable local uma vez (texturas de banda/matte/miniaturas). */
    fun bitmap(
        context: Context,
        resId: Int,
    ): ImageBitmap = BitmapFactory.decodeResource(context.resources, resId).asImageBitmap()

    private val STARTER_RES =
        mapOf(
            "starter_temeraire" to R.drawable.starter_temeraire,
            "starter_haywain" to R.drawable.starter_haywain,
            "starter_flatford" to R.drawable.starter_flatford,
            "starter_garden" to R.drawable.starter_garden,
            "starter_greatwave" to R.drawable.starter_greatwave,
            // Rodada 62: expansão do Starter Pack ("muitas obras de todos os tipos") —
            // 13 obras PD/CC0 via Wikimedia Commons (curadoria em docs/assets/artworks/;
            // créditos em NOTICE.md). RN-04: somente paisagem 1,3–2,1.
            "starter_birth_venus" to R.drawable.starter_birth_venus,
            "starter_school_athens" to R.drawable.starter_school_athens,
            "starter_rokeby" to R.drawable.starter_rokeby,
            "starter_triumph_bacchus" to R.drawable.starter_triumph_bacchus,
            "starter_impression_sunrise" to R.drawable.starter_impression_sunrise,
            "starter_water_lilies" to R.drawable.starter_water_lilies,
            "starter_creation_adam" to R.drawable.starter_creation_adam,
            "starter_embarkation_sheba" to R.drawable.starter_embarkation_sheba,
            "starter_raft_medusa" to R.drawable.starter_raft_medusa,
            "starter_red_fuji" to R.drawable.starter_red_fuji,
            "starter_luncheon_boating" to R.drawable.starter_luncheon_boating,
            "starter_last_supper" to R.drawable.starter_last_supper,
            "starter_syndics" to R.drawable.starter_syndics,
            // Rodada 88: expansão do Starter Pack 18→36 obras ("aumente a quantidade de obras
            // que o app exibe") — 18 obras PD/CC0 via Wikimedia Commons (curadoria em
            // docs/assets/artworks/; créditos em NOTICE.md). RN-04: somente paisagem 1,3–2,1.
            "starter_view_delft" to R.drawable.starter_view_delft,
            "starter_noah_drunkenness" to R.drawable.starter_noah_drunkenness,
            "starter_sist_eve" to R.drawable.starter_sist_eve,
            "starter_flagellation_piero" to R.drawable.starter_flagellation_piero,
            "starter_middelharnis" to R.drawable.starter_middelharnis,
            "starter_snow_storm" to R.drawable.starter_snow_storm,
            "starter_ulysses_polyphemus" to R.drawable.starter_ulysses_polyphemus,
            "starter_second_may" to R.drawable.starter_second_may,
            "starter_monet_regatta" to R.drawable.starter_monet_regatta,
            "starter_friedrich_greifswald" to R.drawable.starter_friedrich_greifswald,
            "starter_ruisdael_jewish_cemetery" to R.drawable.starter_ruisdael_jewish_cemetery,
            "starter_friedrich_rugen" to R.drawable.starter_friedrich_rugen,
            "starter_friedrich_abby" to R.drawable.starter_friedrich_abby,
            "starter_vangogh_cypresses" to R.drawable.starter_vangogh_cypresses,
            "starter_hals_regents" to R.drawable.starter_hals_regents,
            "starter_wouwerman_landscape" to R.drawable.starter_wouwerman_landscape,
            "starter_constable_dedham" to R.drawable.starter_constable_dedham,
            "starter_rubens_massacre" to R.drawable.starter_rubens_massacre,
            // Rodada 88 (3ª/4ª leva): +14 obras famosas paisagem 1,3-2,1 (total 50).
            "starter_primavera" to R.drawable.starter_primavera,
            "starter_ruisdael_windmill" to R.drawable.starter_ruisdael_windmill,
            "starter_vangoyen_river" to R.drawable.starter_vangoyen_river,
            "starter_cuyp_dortrecht" to R.drawable.starter_cuyp_dortrecht,
            "starter_both_italian" to R.drawable.starter_both_italian,
            "starter_fight_temeraire" to R.drawable.starter_fight_temeraire,
            "starter_hannibal_alps" to R.drawable.starter_hannibal_alps,
            "starter_oxbow" to R.drawable.starter_oxbow,
            "starter_church_andes" to R.drawable.starter_church_andes,
            "starter_great_wave" to R.drawable.starter_great_wave,
            "starter_moulin_galette" to R.drawable.starter_moulin_galette,
            "starter_grande_jatte" to R.drawable.starter_grande_jatte,
            "starter_bruegel_hunters_snow" to R.drawable.starter_bruegel_hunters_snow,
            "starter_course_empire" to R.drawable.starter_course_empire,
        )

    /**
     * Resolve URLs do catálogo (contrato docs/contrato-api.md §3): `res:<name>` aponta para
     * drawable local (Starter Pack — nomes em [STARTER_RES]) e vira URI android.resource
     * (fetcher nativo do Coil 3); demais URLs (CDN) são parseadas diretamente.
     * Null = nada a carregar (RN-07 silencioso).
     */
    fun modelUri(
        context: Context,
        url: String?,
    ): Uri? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith("res:")) {
            val name = url.removePrefix("res:")
            val resId = STARTER_RES[name]
            if (resId == null || resId == 0) null else "android.resource://${context.packageName}/$resId".toUri()
        } else {
            url.toUri()
        }
    }
}
