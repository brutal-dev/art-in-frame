package dev.brutal.artinframe.ui.dream

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.FillMode
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.domain.PresetEffects
import dev.brutal.artinframe.domain.RenderBox
import dev.brutal.artinframe.domain.RenderGeometry
import dev.brutal.artinframe.domain.RenderSpec
import dev.brutal.artinframe.domain.ResolutionMode
import dev.brutal.artinframe.domain.ResolutionPolicy
import dev.brutal.artinframe.domain.SlidePhase
import dev.brutal.artinframe.domain.SlideshowState
import dev.brutal.artinframe.domain.imageUrlFor
import dev.brutal.artinframe.ui.theme.AifColors
import dev.brutal.artinframe.ui.theme.LocalAifType
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Composição do screensaver (RF-01…08, fatia F4): obra + bandas de moldura + passepartout
 * + preset de cor + crossfade + pixel shift + escurecimento gradual. A legenda (RF-04) e o
 * downsample adaptativo (RF-09) entram na fatia F6.
 *
 * Camadas (de baixo para cima): página → base barroca (anel) → passepartout → obra
 * (clipada na abertura, crossfade + pixel shift) → sombras de abertura/linho → bandas de
 * moldura → sombra da moldura sobre o matte → scrim de escurecimento (RF-13).
 *
 * [coverArtwork] (prévias empilhadas da home): a obra preenche (cover) a abertura em
 * full-bleed, independentemente do `fillMode` — as prévias mostram o look "cheio" do
 * protótipo (docs/02-ux-ui.md rodada 41: obra full-bleed na abertura). O screensaver real
 * (ArtDreamService/PreviewScreen) não usa este flag e segue o `fillMode` do usuário.
 *
 * [miniatureFrame] (R82, prévias empilhadas da home): as bandas da moldura renderizam a
 * MINIATURA fiel do look aprovado em tela cheia (seção recortada às BAND_PX linhas e
 * escalada; tile repetido na mesma escala) — sem isto a banda fina do mini recortava só a
 * borda externa da seção e lia como pedra cinzenta. O screensaver real não usa este flag.
 */
@Composable
fun DreamScene(
    settings: AppSettings,
    slide: SlideshowState,
    artworks: List<Artwork>,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    coverArtwork: Boolean = false,
    miniatureFrame: Boolean = false,
) {
    val context = LocalContext.current
    val spec = remember(settings) { RenderSpec.from(settings) }
    BoxWithConstraints(modifier) {
        val screenW = constraints.maxWidth
        val screenH = constraints.maxHeight
        val layout =
            remember(screenW, screenH, spec) {
                RenderGeometry.compute(screenW, screenH, spec)
            }
        val preset = remember(spec.preset) { PresetEffects.forPreset(spec.preset) }
        val colorFilter = preset.colorMatrix?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }

        // Rodada 57 (D1, docs/09-audit-tvbox.md): decodificação FORA da main thread com cache
        // compartilhado por estilo (a home compõe três DreamScene; a decodificação síncrona
        // bloqueava a main thread no SoC fraco da TV box — Choreographer 45/103 frames).
        // Enquanto carrega, as camadas desenham sem textura (placeholder plano).
        var sceneTextures by remember(
            context,
            spec.frameStyle,
            layout.matteActive,
            preset.linenOverlay,
        ) { mutableStateOf<TextureCache.SceneTextures?>(null) }
        LaunchedEffect(context, spec.frameStyle, layout.matteActive, preset.linenOverlay) {
            sceneTextures =
                TextureCache.scene(context, spec.frameStyle, layout.matteActive, preset.linenOverlay)
        }
        val baroqueCorners = sceneTextures?.corners ?: emptyList()
        val matteTexture = sceneTextures?.matte
        val linenTexture = sceneTextures?.linen
        // R65: bandas + variantes espelhadas (base = espelho vertical do topo; direita =
        // espelho horizontal da esquerda) — a moldura real é simétrica.
        val bands =
            sceneTextures?.let { st ->
                val h = st.bandH
                val v = st.bandV
                if (h != null && v != null) {
                    DreamBands(
                        h,
                        v,
                        st.bandHFlipV,
                        st.bandVFlipH,
                        st.bandHAltH,
                        st.bandHAltB,
                        st.bandVAltV,
                        st.bandVAltR,
                    )
                } else {
                    null
                }
            }

        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(DreamTokens.PAGE))
            matteTexture?.let {
                drawRect(
                    color = Color(DreamTokens.MATTE),
                    topLeft = Offset(layout.display.x, layout.display.y),
                    size = Size(layout.display.width, layout.display.height),
                )
                drawTiled(it, layout.display)
            }
        }

        ArtworkLayer(
            layout = layout,
            slide = slide,
            artworks = artworks,
            resolutionMode = settings.resolutionMode,
            screenWidthPx = screenW,
            imageLoader = imageLoader,
            colorFilter = colorFilter,
            fillMode = spec.fillMode,
            coverArtwork = coverArtwork,
        )

        Canvas(Modifier.fillMaxSize()) {
            drawOpeningShadow(layout)
            linenTexture?.let { drawTiled(it, layout.opening) }
            bands?.let { b ->
                drawFrameBands(
                    layout,
                    b,
                    scaleSection = spec.frameStyle == FrameStyle.DOURADA_BARROCA,
                    miniature = miniatureFrame,
                )
            }
            if (layout.hasFrame) drawFrameLighting(layout, spec.frameStyle)
            // R66: medalhão de canto como CAMADA SUPERIOR — sobreposto ao passepartout
            // e à pintura (camada acima), depois da luz para não ser escurecido.
            // R82: na miniatura (prévias empilhadas da home) o medalhão NÃO é desenhado —
            // a 76 px sobre a banda de 13 px lia como notch/defeito ("miniatura bugada");
            // o detalhe do medalhão é do herói em tela cheia.
            if (baroqueCorners.isNotEmpty() && !miniatureFrame) drawBaroqueCorners(layout, baroqueCorners)
            drawRect(
                color = Color.Black.copy(alpha = (1f - slide.dimFactor).coerceIn(0f, 1f)),
            )
        }

        // RF-04: legenda discreta (timer por obra via SlideshowController; ocultável nas
        // configurações). Por cima do scrim de escurecimento (RF-13) para manter contraste
        // >= 4,5:1 com o fundo efetivo (rodadas 45–51: placa radial / scrim translúcido).
        // Rodada 60 (R60-12): sempre composta — o sumir abrupto vinha do composable ser
        // descartado em `captionVisible=false`; agora esvaece (fade out) e surge (fade in).
        artworks.getOrNull(slide.index)?.let { art ->
            CaptionLayer(
                layout = layout,
                art = art,
                hasFrame = layout.hasFrame,
                visible = slide.captionVisible,
            )
        }
    }
}

/**
 * Legenda única da obra (RF-04, docs/02-ux-ui.md rodadas 45–65 + R74): com moldura, **placa
 * de museu** — cartão ivôreo pequeno que abraça o texto (canto arredondado, hairline de
 * latão, sombra suave que o separa do entalhe), centrado na banda inferior: parece etiqueta
 * fixada na moldura, sem mancha escura sobre o relevo (a placa radial R45–R65 lia como
 * defeito no barroco). Sem moldura, faixa translúcido ≤0.6 sobre a obra. Texto Lora, uma
 * linha com ellipsis. Rodada 60: surge/esvaece com alpha animado (`visible`).
 */
@Composable
private fun CaptionLayer(
    layout: RenderGeometry.Layout,
    art: Artwork,
    hasFrame: Boolean,
    visible: Boolean,
) {
    val scale = RenderGeometry.scaleFor(layout.screen.height.toInt())
    val density = LocalDensity.current
    val text = remember(art.id) { "${art.title} · ${art.artist} · ${art.year} · ${art.museum}" }
    // Rodada 60 (R60-12): fade in/out suave (~600 ms) — a legenda esvaece em vez de sumir.
    val captionAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "captionAlpha",
    )
    // Rodada 60: compõe só enquanto visível ou em fade (alpha>0); após o fade-out o nó é
    // descartado (sai da semântica — `legenda_oculta_com_cartao_desligado` segue válido).
    if (visible || captionAlpha > 0f) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = captionAlpha }) {
            if (hasFrame) {
                // R74: placa de museu centrada na banda (altura 44 de design < banda 56: o
                // entalhe aparece acima/abaixo do cartão; sombra o assenta no relevo).
                val labelH = 44f * scale
                val bottomPad = with(density) { ((layout.bandPx - labelH) / 2f).toDp() }
                val padH = with(density) { (28f * scale).toDp() }
                val padV = with(density) { (7f * scale).toDp() }
                val radius = with(density) { (6f * scale).toDp() }
                val maxW = with(density) { (1240f * scale).toDp() }
                val shape = RoundedCornerShape(radius)
                val labelBrush =
                    Brush.verticalGradient(
                        listOf(AifColors.captionLabelBgTop, AifColors.captionLabelBgBottom),
                    )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomPad)
                        .shadow(elevation = 5.dp, shape = shape, clip = false)
                        .background(labelBrush, shape)
                        .border(1.dp, AifColors.captionLabelEdge, shape)
                        .widthIn(max = maxW)
                        .padding(horizontal = padH, vertical = padV),
                ) {
                    Text(
                        text = text,
                        style = LocalAifType.current.caption.copy(color = AifColors.captionLabelInk),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                val centerY = layout.screen.height - 28f * scale
                val halfH = 28f * scale
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.5f),
                        topLeft = Offset(0f, centerY - halfH),
                        size = Size(layout.screen.width, 2f * halfH),
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = with(density) { (centerY - halfH).toDp() })
                        .fillMaxWidth()
                        .padding(horizontal = with(density) { (120f * scale).toDp() })
                        .height(with(density) { (2f * halfH).toDp() }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        style = LocalAifType.current.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Tile 1:1 do bitmap na região (último tile recorta a fonte — sem stretch na costura). */
private fun DrawScope.drawTiled(
    bitmap: ImageBitmap,
    rect: RenderBox,
) {
    var y = rect.y
    while (y < rect.bottom) {
        var x = rect.x
        while (x < rect.right) {
            val dw = min(bitmap.width.toFloat(), rect.right - x).roundToInt()
            val dh = min(bitmap.height.toFloat(), rect.bottom - y).roundToInt()
            drawImage(
                bitmap,
                srcSize = IntSize(dw, dh),
                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                dstSize = IntSize(dw, dh),
            )
            x += bitmap.width
        }
        y += bitmap.height
    }
}

/**
 * R82: miniatura fiel do look 1:1 aprovado (prévias empilhadas da home): a seção
 * transversal é RECORTADA às primeiras `BAND_PX` linhas (o que a tela cheia mostra a
 * 1:1) e escalada por k = band/BAND_PX; o eixo do trilho repete o MESMO tile na mesma
 * escala (como a tela cheia repete o tile 1:1). Sem isto, a banda fina do mini (≈13 px)
 * mostrava só as primeiras 13 linhas da seção (borda externa → lia como pedra cinzenta).
 */
private fun DrawScope.drawTiledApproved(
    bitmap: ImageBitmap,
    rect: RenderBox,
    horizontalStrip: Boolean,
    k: Float,
) {
    val cross = if (horizontalStrip) bitmap.height.toFloat() else bitmap.width.toFloat()
    val span = if (horizontalStrip) bitmap.width.toFloat() else bitmap.height.toFloat()
    if (cross <= 0f || span <= 0f || k <= 0f) return
    val srcCross = min(RenderGeometry.BAND_PX, cross).roundToInt()
    val tileSpan = (span * k).roundToInt()
    val ox = rect.x.roundToInt()
    val oy = rect.y.roundToInt()
    if (horizontalStrip) {
        // R84: dimensão da banda coberta por inteiro (ceil) — sem lacuna de 0,4 px na
        // costura com o matte na escala do mini.
        val ceilH = ceil(rect.height).toInt()
        var x = 0f
        while (x < rect.width) {
            drawImage(
                bitmap,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(bitmap.width, srcCross),
                dstOffset = IntOffset(ox + x.roundToInt(), oy),
                dstSize = IntSize(tileSpan, ceilH),
            )
            x += tileSpan
        }
    } else {
        val ceilW = ceil(rect.width).toInt()
        var y = 0f
        while (y < rect.height) {
            drawImage(
                bitmap,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(srcCross, bitmap.height),
                dstOffset = IntOffset(ox, oy + y.roundToInt()),
                dstSize = IntSize(ceilW, tileSpan),
            )
            y += tileSpan
        }
    }
}

/**
 * R66: medalhão de canto barroco — camada SUPERIOR sobre passepartout e pintura
 * (desenhado após o matte shadow). As 4 orientações pré-espelhadas são desenhadas sem
 * rotação; largura 2,8× a banda (o bitmap 314² é 2x do design → downscale nítido).
 */
private fun DrawScope.drawBaroqueCorners(
    layout: RenderGeometry.Layout,
    corners: List<ImageBitmap>,
) {
    val band = layout.bandPx
    if (band <= 0f || corners.size < 4) return
    val w = layout.screen.width
    val h = layout.screen.height
    // R68: o medalhão é gerado a seção BARROQUE_CROSS_PX de fonte; R71: a escala é
    // derivada do MESMO tile inteiro das bandas (tileW/1320), não de `band/216` em
    // float — arredondar 1200·s e 1320·s independentemente desalinhava a fase na
    // junção (invisível em 1080p, visível como tab/notch no mini da home).
    val tileScale =
        (RenderGeometry.BARROQUE_STRIP_PX * (band / RenderGeometry.BARROQUE_CROSS_PX)).roundToInt().toFloat() /
            RenderGeometry.BARROQUE_STRIP_PX
    val dw = (corners[0].width * tileScale).roundToInt()
    val aspect = corners[0].height.toFloat() / corners[0].width.toFloat()
    val dh = (dw * aspect).roundToInt()
    val offsets =
        listOf(
            IntOffset(0, 0),
            IntOffset((w - dw).roundToInt(), 0),
            IntOffset(0, (h - dh).roundToInt()),
            IntOffset((w - dw).roundToInt(), (h - dh).roundToInt()),
        )
    corners.forEachIndexed { i, img ->
        drawImage(
            img,
            dstOffset = offsets[i],
            dstSize = IntSize(dw, dh),
        )
    }
}

/**
 * Bandas de moldura: topo com a textura horizontal, base com o espelho vertical (R65 —
 * a moldura é simétrica), laterais com a vertical, direita com o espelho horizontal. Sem o
 * espelho, o perfil entalhado do lado oposto ficava invertido ("trilhos se invertem").
 */
private fun DrawScope.drawFrameBands(
    layout: RenderGeometry.Layout,
    bands: DreamBands,
    scaleSection: Boolean,
    miniature: Boolean = false,
) {
    val band = layout.bandPx
    if (band <= 0f) return
    val w = layout.screen.width
    val h = layout.screen.height
    val top = bands.h
    val bottom = bands.hFlipV ?: bands.h
    val left = bands.v
    val right = bands.vFlipH ?: bands.v
    if (scaleSection) {
        // Rodada 60 (R60-9): a seção transversal INTEIRA do trilho entalhado é mapeada na
        // banda (downscale nítido em qualquer resolução). R68: fold espelhado — tiles
        // ímpares usam a variante espelhada, pois o entalhe da foto é irregular (sem
        // período exato) e o tile repetido saltava de fase na junção. R75–76: só a barroca
        // usa este caminho; os estilos de madeira voltaram ao 1:1 espelhado (estilo
        // anterior aprovado pelo usuário).
        drawTiledSection(top, bands.hAltH, RenderBox(0f, 0f, w, band), horizontalStrip = true)
        drawTiledSection(bottom, bands.hAltB, RenderBox(0f, h - band, w, band), horizontalStrip = true)
        drawTiledSection(left, bands.vAltV, RenderBox(0f, band, band, h - 2f * band), horizontalStrip = false)
        drawTiledSection(right, bands.vAltR, RenderBox(w - band, band, band, h - 2f * band), horizontalStrip = false)
    } else if (miniature) {
        // R82: prévias empilhadas da home — miniatura fiel do look 1:1 aprovado (a seção é
        // recortada às BAND_PX linhas e escalada por k; o tile repete na mesma escala).
        val k = band / RenderGeometry.BAND_PX
        drawTiledApproved(top, RenderBox(0f, 0f, w, band), horizontalStrip = true, k = k)
        drawTiledApproved(bottom, RenderBox(0f, h - band, w, band), horizontalStrip = true, k = k)
        drawTiledApproved(left, RenderBox(0f, band, band, h - 2f * band), horizontalStrip = false, k = k)
        drawTiledApproved(right, RenderBox(w - band, band, band, h - 2f * band), horizontalStrip = false, k = k)
    } else {
        drawTiled(top, RenderBox(0f, 0f, w, band))
        drawTiled(bottom, RenderBox(0f, h - band, w, band))
        drawTiled(left, RenderBox(0f, band, band, h - 2f * band))
        drawTiled(right, RenderBox(w - band, band, band, h - 2f * band))
    }
}

/** Bandas de moldura + variantes espelhadas (R65) + variantes de fold (R68). */
private data class DreamBands(
    val h: ImageBitmap,
    val v: ImageBitmap,
    val hFlipV: ImageBitmap?,
    val vFlipH: ImageBitmap?,
    val hAltH: ImageBitmap?,
    val hAltB: ImageBitmap?,
    val vAltV: ImageBitmap?,
    val vAltR: ImageBitmap?,
)

/**
 * Rodada 60: tile com a seção transversal inteira escalada para a banda (fator uniforme —
 * a proporção do motivo entalhado é preservada). `horizontalStrip` indica qual dimensão do
 * bitmap é a seção transversal (altura no strip deitado, largura no de pé). R68: `alt` é a
 * variante espelhada desenhada nos tiles ímpares (fold contínuo para entalhe irregular).
 */
private fun DrawScope.drawTiledSection(
    bitmap: ImageBitmap,
    alt: ImageBitmap?,
    rect: RenderBox,
    horizontalStrip: Boolean,
) {
    val cross = if (horizontalStrip) bitmap.height.toFloat() else bitmap.width.toFloat()
    val span = if (horizontalStrip) rect.height else rect.width
    if (cross <= 0f || span <= 0f) return
    val scale = span / cross
    val tileW = max(1, (bitmap.width * scale).roundToInt())
    val tileH = max(1, (bitmap.height * scale).roundToInt())
    // R84: a dimensão da seção (cross) cobre a banda INTEIRA (ceil) — com round-down o
    // tile ficava 13 px numa banda de 13,4 e o loop desenhava uma SEGUNDA linha/coluna
    // invadindo o passepartout ("topo e lado esquerdo duplicados" no mini barroco, R83).
    // Em tela cheia (banda 56 exata) o comportamento é idêntico ao aprovado.
    val dstCross = ceil(span).toInt()
    var row = 0
    var y = rect.y
    while (y < rect.bottom) {
        var col = 0
        var x = rect.x
        while (x < rect.right) {
            val odd = if (horizontalStrip) col % 2 == 1 else row % 2 == 1
            drawImage(
                if (odd && alt != null) alt else bitmap,
                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                dstSize =
                    if (horizontalStrip) IntSize(tileW, dstCross) else IntSize(dstCross, tileH),
            )
            x += if (horizontalStrip) tileW else dstCross
            col++
        }
        y += if (horizontalStrip) dstCross else tileH
        row++
    }
}

/**
 * Sombra do passepartout sobre a obra (R70 — correção do usuário): a luz do teto é
 * bloqueada pela borda superior da abertura do passepartout e projeta um escurecimento
 * suave para baixo SOBRE A TELA (obra), somente no eixo Y. Não é a moldura que projeta
 * sombra sobre a tela; laterais/inferior ficam sem sombra (a luz vem de cima).
 */
private fun DrawScope.drawOpeningShadow(layout: RenderGeometry.Layout) {
    val o = layout.opening
    if (o.width <= 0f || o.height <= 0f) return
    val t = 12f * layout.bandPx / RenderGeometry.BAND_PX
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent)),
        topLeft = Offset(o.x, o.y),
        size = Size(o.width, t),
    )
}

/**
 * R68 "shader" de luz do teto nos trilhos: a mesma direção da sombra do matte (luz vem de
 * cima) — topo da moldura levemente mais claro, base levemente mais escura. Gradientes
 * baratos (Brush) sobre as bandas; coerente com a oclusão interna do medalhão.
 * R81: a preta PULA o overlay — o branco do topo lia como faixa acinzentada sobre o preto
 * ("igualar com os demais lados"); a textura `brushed_black()` já carrega a luz do teto.
 * (A chamada dupla da R81 anterior dobrava o overlay — corrigida.)
 */
private fun DrawScope.drawFrameLighting(
    layout: RenderGeometry.Layout,
    style: FrameStyle,
) {
    if (style == FrameStyle.PRETA) return
    val band = layout.bandPx
    if (band <= 0f) return
    val w = layout.screen.width
    val h = layout.screen.height
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)),
        topLeft = Offset(0f, 0f),
        size = Size(w, band),
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f))),
        topLeft = Offset(0f, h - band),
        size = Size(w, band),
    )
}

// Sombra da moldura sobre o passepartout (R65): REMOVIDA na R70 — correção do usuário:
// "a sombra é do passepartout para a tela e não da moldura para a tela". A sombra do teto
// agora cai sobre a obra via `drawOpeningShadow` (eixo Y); a moldura não projeta sombra.

/**
 * Rodada 58 (direção A "parede de galeria"): vinheta radial na abertura — centro levemente
 * mais claro, borda mais profunda. Visível no letterbox/pillarbox que sobra da obra no modo
 * AJUSTAR (a obra cobre o centro); o passepartout creme fora da abertura é mantido.
 */
private fun galleryWallBrush(size: Size): Brush =
    Brush.radialGradient(
        colors = listOf(Color(DreamTokens.WALL_CENTER), Color(DreamTokens.WALL_EDGE)),
        center = Offset(size.width / 2f, size.height / 2f),
        radius = max(size.width, size.height) / 2f,
    )

/**
 * Camada da obra: clip na abertura, crossfade sem flash branco (obra nova por baixo, antiga
 * com alpha decrescente — RNF-10), pixel shift (RF-12) e overscan no modo crop para o
 * deslocamento não revelar borda.
 */
@Composable
private fun ArtworkLayer(
    layout: RenderGeometry.Layout,
    slide: SlideshowState,
    artworks: List<Artwork>,
    resolutionMode: ResolutionMode,
    screenWidthPx: Int,
    imageLoader: ImageLoader,
    colorFilter: ColorFilter?,
    fillMode: FillMode,
    coverArtwork: Boolean,
) {
    if (artworks.isEmpty()) return
    val current = artworks.getOrNull(slide.index) ?: return
    val crossfading = slide.phase == SlidePhase.CROSSFADING
    val next = if (crossfading) artworks.getOrNull(slide.targetIndex) else null
    val density = LocalDensity.current
    val context = LocalContext.current

    fun px(v: Float): Dp = Dp(v / density.density)
    val cap = ResolutionPolicy.capPx(resolutionMode, screenWidthPx)
    val scale = RenderGeometry.scaleFor(layout.screen.height.toInt())
    val o = layout.opening
    // RF-09/RNF-01: teto de decode = min(tier da resolução, tamanho efetivo da abertura).
    val targetW = o.width.roundToInt()
    val targetH = o.height.roundToInt()
    val margin = if (fillMode == FillMode.PREENCHER_TELA_CROP) 8f * scale else 0f
    // coverArtwork (prévias empilhadas da home, full-bleed) força cover na abertura
    // independentemente do fillMode; o screensaver real segue apenas o fillMode do usuário.
    val contentScale = if (coverArtwork || fillMode == FillMode.PREENCHER_TELA_CROP) ContentScale.Crop else ContentScale.Fit
    Box(
        modifier =
            Modifier
                .offset(px(o.x), px(o.y))
                .size(px(o.width), px(o.height))
                .clip(RectangleShape)
                // Rodada 58 (direção A "parede de galeria", docs/02-ux-ui.md v1.56): no
                // modo AJUSTAR a obra não preenche a abertura — o excedente (letterbox /
                // pillarbox) vira vinheta escura suave ("parede"); o passepartout creme
                // fora da abertura é mantido (BaseLayer). Em CROP/full-bleed a obra cobre
                // a caixa inteira e a parede não é visível.
                .drawBehind {
                    val wall = fillMode == FillMode.AJUSTAR_COM_PASSEPARTOUT && !coverArtwork
                    if (wall) {
                        drawRect(brush = galleryWallBrush(size))
                    } else {
                        drawRect(
                            color =
                                if (layout.matteActive) Color(DreamTokens.MATTE) else Color(DreamTokens.PAGE),
                        )
                    }
                },
    ) {
        Box(
            modifier =
                Modifier.offset(
                    px(slide.pixelShiftDx * scale),
                    px(slide.pixelShiftDy * scale),
                ),
        ) {
            if (margin > 0f) {
                Box(
                    modifier =
                        Modifier
                            .offset(px(-margin), px(-margin))
                            .size(px(o.width + 2f * margin), px(o.height + 2f * margin)),
                ) {
                    ArtworkImages(next, current, cap, targetW, targetH, imageLoader, colorFilter, contentScale, slide, crossfading, context)
                }
            } else {
                ArtworkImages(next, current, cap, targetW, targetH, imageLoader, colorFilter, contentScale, slide, crossfading, context)
            }
        }
    }
}

@Composable
private fun ArtworkImages(
    next: Artwork?,
    current: Artwork,
    cap: Int,
    targetW: Int,
    targetH: Int,
    imageLoader: ImageLoader,
    colorFilter: ColorFilter?,
    contentScale: ContentScale,
    slide: SlideshowState,
    crossfading: Boolean,
    context: Context,
) {
    val nextReq =
        remember(next?.id, cap, targetW, targetH, context) {
            next?.let { artworkRequest(context, DreamTokens.modelUri(context, it.imageUrlFor(cap)), cap, targetW, targetH) }
        }
    val currentReq =
        remember(current.id, cap, targetW, targetH, context) {
            artworkRequest(context, DreamTokens.modelUri(context, current.imageUrlFor(cap)), cap, targetW, targetH)
        }
    if (next != null && nextReq != null) {
        AsyncImage(
            model = nextReq,
            contentDescription = null,
            imageLoader = imageLoader,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
            alpha = slide.crossfadeProgress,
            colorFilter = colorFilter,
        )
    }
    // currentReq nulo (URL inválida): AsyncImage sem model não desenha — RN-07 silencioso.
    AsyncImage(
        model = currentReq,
        contentDescription = null,
        imageLoader = imageLoader,
        modifier = Modifier.fillMaxSize(),
        contentScale = contentScale,
        alpha = if (crossfading) 1f - slide.crossfadeProgress else 1f,
        colorFilter = colorFilter,
    )
}

/**
 * RF-09/RNF-01: request Coil com downsample ao teto de decode — min(tier da resolução
 * selecionada, tamanho efetivo da abertura em px): o decode nunca excede a resolução
 * solicitada ao usuário nem o espaço efetivamente exibido.
 */
private fun artworkRequest(
    context: Context,
    uri: Uri?,
    cap: Int,
    targetW: Int,
    targetH: Int,
): ImageRequest? {
    if (uri == null) return null
    val tier = ResolutionPolicy.selectTier(cap)
    val tierW = ResolutionPolicy.tierWidthPx(tier)
    val tierH = ResolutionPolicy.tierHeightPx(tier)
    val w = if (targetW > 0) min(tierW, targetW) else tierW
    val h = if (targetH > 0) min(tierH, targetH) else tierH
    return ImageRequest
        .Builder(context)
        .data(uri)
        .size(w, h)
        .build()
}
