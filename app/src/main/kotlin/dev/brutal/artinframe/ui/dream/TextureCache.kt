package dev.brutal.artinframe.ui.dream

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.ui.components.ThumbTextures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
        val baroque: ImageBitmap?,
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
                    baroque =
                        if (style == FrameStyle.DOURADA_BARROCA) {
                            decode(context, DreamTokens.BAROQUE_BASE)
                        } else {
                            null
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
                    baroque =
                        if (style == FrameStyle.DOURADA_BARROCA) {
                            decode(context, DreamTokens.BAROQUE_BASE)
                        } else {
                            null
                        },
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
        val width = (1240f * scale).roundToInt()
        if (width <= 0) return null
        return plateCache.getOrPut(width) {
            val s = 620
            val bmp = createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader =
                RadialGradient(
                    s / 2f,
                    s / 2f,
                    s / 2f,
                    intArrayOf(0xA6000000.toInt(), 0xA6000000.toInt(), 0x00000000),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP,
                )
            canvas.drawRect(0f, 0f, s.toFloat(), s.toFloat(), paint)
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
