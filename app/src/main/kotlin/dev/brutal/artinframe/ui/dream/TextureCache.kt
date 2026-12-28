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
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Cache compartilhado de texturas/material (fatia de correção tvbox, `docs/09-audit-tvbox.md`,
 * rodada 57): a decodificação sai da main thread (`Dispatchers.IO`) com cache por estilo —
 * a home compõe três `DreamScene` e a decodificação síncrona bloqueava a main thread no SoC
 * fraco da TV box (Choreographer 45/103 frames; cold start +3,9 s).
 *
 * A placa da legenda (D2) é **assarada em software**: gradiente radial (rodada 51) rasterizado
 * num bitmap quadrado e desenhado escalado para 1240×44 — o gradiente radial sob escala Y
 * extrema não dependia de driver GPU na TV box (placa ausente no aparelho).
 */
object TextureCache {
    data class SceneTextures(
        val corners: List<ImageBitmap>,
        val matte: ImageBitmap?,
        val linen: ImageBitmap?,
        val bandH: ImageBitmap?,
        val bandV: ImageBitmap?,
    )

    private val sceneCache = mutableMapOf<String, SceneTextures>()
    private val thumbCache = mutableMapOf<FrameStyle, ThumbTextures>()
    private val plateCache = mutableMapOf<Int, ImageBitmap>()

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
                SceneTextures(
                    corners =
                        if (style == FrameStyle.DOURADA_BARROCA) {
                            DreamTokens.baroqueCorners().map { decode(context, it) }
                        } else {
                            emptyList()
                        },
                    matte = if (matteActive) decode(context, DreamTokens.MATTE_TEXTURE) else null,
                    linen = if (linen) decode(context, DreamTokens.LINEN_TEXTURE) else null,
                    bandH = pair?.let { decode(context, it.first) },
                    bandV = pair?.let { decode(context, it.second) },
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

    /**
     * Placa da legenda (RF-04, rodada 51 + rodada 59 R59-3): bitmap quadrado 620² com o
     * gradiente radial (paradas 0→0,65 · 0,65→0,65 · 1→0) assado em software; quem desenha
     * escala para 1240×56 px de design (falloff elíptico 360º). Cacheado por largura efetiva.
     */
    fun plate(
        context: Context,
        scale: Float,
    ): ImageBitmap? {
        val w = (1240f * scale).roundToInt()
        val h = (56f * scale).roundToInt()
        if (w <= 0 || h <= 0) return null
        return plateCache.getOrPut(w) {
            // R64: falloff elíptico suave assado na proporção FINAL (1240×56 de design).
            // A versão antiga esticava um radial quadrado (620²) para 22:1 e produzia um
            // borrão desigual ("bugado") sobre a banda. Aqui o núcleo sólido (#000 @65%)
            // cobre o centro e o fade (smoothstep) zera na borda da elipse contida.
            val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(w * h)
            val cx = (w - 1) / 2f
            val cy = (h - 1) / 2f
            val hx = w / 2f
            val hy = h / 2f
            var i = 0
            for (y in 0 until h) {
                val ny = (y - cy) / hy
                for (x in 0 until w) {
                    val nx = (x - cx) / hx
                    val d = sqrt(nx * nx + ny * ny)
                    val a =
                        when {
                            d <= 0.65f -> 0xA6
                            d >= 1f -> 0
                            else -> {
                                val t = (d - 0.65f) / 0.35f
                                val smooth = t * t * (3f - 2f * t)
                                (0xA6f * (1f - smooth)).toInt()
                            }
                        }
                    pixels[i++] = a shl 24
                }
            }
            bmp.setPixels(pixels, 0, w, 0, 0, w, h)
            bmp.asImageBitmap()
        }
    }

    private fun decode(
        context: Context,
        resId: Int,
    ): ImageBitmap =
        android.graphics.BitmapFactory
            .decodeResource(context.resources, resId)
            .asImageBitmap()
}
