package dev.brutal.artinframe.ui.dream

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.ui.components.ThumbTextures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cache compartilhado de texturas/material (fatia de correção tvbox, `docs/09-audit-tvbox.md`,
 * rodada 57): a decodificação sai da main thread (`Dispatchers.IO`) com cache por estilo —
 * a home compõe três `DreamScene` e a decodificação síncrona bloqueava a main thread no SoC
 * fraco da TV box (Choreographer 45/103 frames; cold start +3,9 s).
 *
 * A placa da legenda deixou de existir como bitmap assado: a R74 trocou a placa radial
 * escura por uma placa de museu (cartão ivôreo Compose com sombra) — ver `DreamScene`.
 */
object TextureCache {
    data class SceneTextures(
        val corners: List<ImageBitmap>,
        val matte: ImageBitmap?,
        val linen: ImageBitmap?,
        val bandH: ImageBitmap?,
        val bandV: ImageBitmap?,
        // R65: variantes espelhadas — a moldura real é simétrica (o trilho direito é o
        // espelho do esquerdo; a base, o espelho vertical do topo). Sem o espelho, o perfil
        // entalhado do lado oposto ficava invertido ("trilhos sequenciais se invertem").
        val bandHFlipV: ImageBitmap?,
        val bandVFlipH: ImageBitmap?,
        // R68: fold espelhado do tile — o entalhe da foto é irregular (sem período exato;
        // autocorrelação não detecta período no trilho superior), logo o tile repetido
        // saltava de fase na junção ("recortes descontinuados"). Tiles ímpares são o
        // espelho do par → a junção vira dobra contínua (simetria de friso real).
        val bandHAltH: ImageBitmap?,
        val bandHAltB: ImageBitmap?,
        val bandVAltV: ImageBitmap?,
        val bandVAltR: ImageBitmap?,
    )

    private val sceneCache = mutableMapOf<String, SceneTextures>()
    private val thumbCache = mutableMapOf<FrameStyle, ThumbTextures>()

    /** Texturas da cena do screensaver por estilo (cacheado; decodifica fora da main thread). */
    suspend fun scene(
        context: Context,
        style: FrameStyle,
        matteActive: Boolean,
        linen: Boolean,
    ): SceneTextures =
        withContext(Dispatchers.IO) {
            val key = "$style|$matteActive|$linen"
            sceneCache.getOrPut(key) {
                val pair = DreamTokens.frameTextures(style)
                val hBmp = pair?.let { decodeBitmap(context, it.first) }
                val vBmp = pair?.let { decodeBitmap(context, it.second) }
                SceneTextures(
                    corners =
                        if (style == FrameStyle.DOURADA_BARROCA) {
                            DreamTokens.baroqueCorners().map { decode(context, it) }
                        } else {
                            emptyList()
                        },
                    matte = if (matteActive) decode(context, DreamTokens.MATTE_TEXTURE) else null,
                    linen = if (linen) decode(context, DreamTokens.LINEN_TEXTURE) else null,
                    bandH = hBmp?.asImageBitmap(),
                    bandV = vBmp?.asImageBitmap(),
                    bandHFlipV = hBmp?.let { flip(it, horizontal = false, vertical = true).asImageBitmap() },
                    bandVFlipH = vBmp?.let { flip(it, horizontal = true, vertical = false).asImageBitmap() },
                    bandHAltH = hBmp?.let { flip(it, horizontal = true, vertical = false).asImageBitmap() },
                    bandHAltB = hBmp?.let { flip(it, horizontal = true, vertical = true).asImageBitmap() },
                    bandVAltV = vBmp?.let { flip(it, horizontal = false, vertical = true).asImageBitmap() },
                    bandVAltR = vBmp?.let { flip(it, horizontal = true, vertical = true).asImageBitmap() },
                )
            }
        }

    /** Texturas das miniaturas de estilo (cacheado por estilo). */
    suspend fun thumbs(
        context: Context,
        style: FrameStyle,
    ): ThumbTextures =
        withContext(Dispatchers.IO) {
            thumbCache.getOrPut(style) {
                val pair = DreamTokens.frameTextures(style)
                ThumbTextures(
                    horizontal = pair?.let { decode(context, it.first) },
                    vertical = pair?.let { decode(context, it.second) },
                )
            }
        }

    private fun decode(
        context: Context,
        resId: Int,
    ): ImageBitmap =
        android.graphics.BitmapFactory
            .decodeResource(context.resources, resId)
            .asImageBitmap()

    private fun decodeBitmap(
        context: Context,
        resId: Int,
    ): Bitmap = android.graphics.BitmapFactory.decodeResource(context.resources, resId)

    /**
     * Espelha um bitmap em memória (R68): `horizontal` inverte o eixo X, `vertical` o eixo Y.
     * A moldura é simétrica (banda oposta = espelho) e o fold dos tiles irregulares usa as
     * variantes espelhadas — decodificar uma vez e derivar em memória evita redecodificações.
     */
    private fun flip(
        src: Bitmap,
        horizontal: Boolean,
        vertical: Boolean,
    ): Bitmap {
        val m = android.graphics.Matrix()
        m.setScale(if (horizontal) -1f else 1f, if (vertical) -1f else 1f)
        m.postTranslate(if (horizontal) src.width.toFloat() else 0f, if (vertical) src.height.toFloat() else 0f)
        val out = createBitmap(src.width, src.height, src.config ?: Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(out).drawBitmap(src, m, null)
        return out
    }
}
