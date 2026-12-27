package dev.brutal.artinframe.ui.dream

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import dev.brutal.artinframe.ui.theme.LocalAifType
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
 */
@Composable
fun DreamScene(
    settings: AppSettings,
    slide: SlideshowState,
    artworks: List<Artwork>,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    coverArtwork: Boolean = false,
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
        val bandTextures = sceneTextures?.bandH?.let { h -> sceneTextures?.bandV?.let { v -> h to v } }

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
            bandTextures?.let { (h, v) ->
                drawFrameBands(
                    layout,
                    h,
                    v,
                    scaleSection = spec.frameStyle == FrameStyle.DOURADA_BARROCA,
                )
            }
            if (baroqueCorners.isNotEmpty()) drawBaroqueCorners(layout, baroqueCorners)
            if (layout.matteActive) drawMatteShadow(layout)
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
 * Legenda única da obra (RF-04, docs/02-ux-ui.md rodadas 45–51 + 59 R59-3 + 60 R60-12): com
 * moldura, placa radial discreta (`caption-plaque` #000 @65%, falloff 360º) centrada no texto,
 * sobre a banda inferior (56 px de design); sem moldura, faixa translúcido ≤0.6 sobre a obra.
 * Texto Lora Regular 24 design px, uma linha com ellipsis, centrado na banda. Rodada 60:
 * surge/esvaece com alpha animado (`visible`) em vez de sumir abrupto.
 */
@Composable
private fun CaptionLayer(
    layout: RenderGeometry.Layout,
    art: Artwork,
    hasFrame: Boolean,
    visible: Boolean,
) {
    val scale = RenderGeometry.scaleFor(layout.screen.height.toInt())
    val context = LocalContext.current
    val density = LocalDensity.current
    val centerY =
        if (hasFrame) {
            layout.screen.height - layout.bandPx / 2f
        } else {
            layout.screen.height - 28f * scale
        }
    val halfW = 620f * scale // placa 1240 px de design (rodada 51)
    val halfH = 28f * scale // placa 56 px de design (rodada 59 R59-3: 44→56)
    val sidePad = with(density) { (120f * scale).toDp() }
    val text = remember(art.id) { "${art.title} · ${art.artist} · ${art.year} · ${art.museum}" }
    val plate = remember(scale) { TextureCache.plate(context, scale) }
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
            Canvas(Modifier.fillMaxSize()) {
                if (hasFrame) {
                    // Rodada 57 (D2): placa ASSADA em software (bitmap quadrado escalado para
                    // 1240×44 → falloff radial 360º, rodada 51). O gradiente radial sob escala Y
                    // extrema não dependia de driver GPU na TV box (placa ausente no aparelho).
                    plate?.let { p ->
                        drawImage(
                            p,
                            dstOffset =
                                IntOffset(
                                    (layout.screen.centerX - halfW).roundToInt(),
                                    (centerY - halfH).roundToInt(),
                                ),
                            dstSize = IntSize((2f * halfW).roundToInt(), (2f * halfH).roundToInt()),
                        )
                    }
                } else {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.5f),
                        topLeft = Offset(0f, centerY - halfH),
                        size = Size(layout.screen.width, 2f * halfH),
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = with(density) { (centerY - halfH).toDp() })
                    .fillMaxWidth()
                    .padding(horizontal = sidePad)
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
 * Rodada 59 (R59-1): rosetas douradas nos 4 cantos da moldura barroca — cobrem a junção das
 * bandas (sem costura visível); as quatro orientações pré-espelhadas são desenhadas sem
 * rotação; largura 2,8× a banda preservando a proporção do crop (docs/02-ux-ui.md v1.57).
 */
private fun DrawScope.drawBaroqueCorners(
    layout: RenderGeometry.Layout,
    corners: List<ImageBitmap>,
) {
    val band = layout.bandPx
    if (band <= 0f || corners.size < 4) return
    val w = layout.screen.width
    val h = layout.screen.height
    val dw = (band * 2.8f).roundToInt()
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

/** Bandas de moldura: top/bottom com a textura horizontal, laterais com a vertical. */
private fun DrawScope.drawFrameBands(
    layout: RenderGeometry.Layout,
    horizontal: ImageBitmap,
    vertical: ImageBitmap,
    scaleSection: Boolean,
) {
    val band = layout.bandPx
    if (band <= 0f) return
    val w = layout.screen.width
    val h = layout.screen.height
    if (scaleSection) {
        // Rodada 60 (R60-9): a seção transversal INTEIRA do trilho entalhado (147/171 px do
        // strip) é mapeada na banda — o recorte 1:1 mostrava só a fatia lisa da borda do
        // trilho e o entalhe interno ficava ilegível (feedback do usuário). Downscale nítido
        // em qualquer resolução (banda 36*scale px).
        drawTiledSection(horizontal, RenderBox(0f, 0f, w, band), horizontalStrip = true)
        drawTiledSection(horizontal, RenderBox(0f, h - band, w, band), horizontalStrip = true)
        drawTiledSection(vertical, RenderBox(0f, band, band, h - 2f * band), horizontalStrip = false)
        drawTiledSection(vertical, RenderBox(w - band, band, band, h - 2f * band), horizontalStrip = false)
    } else {
        drawTiled(horizontal, RenderBox(0f, 0f, w, band))
        drawTiled(horizontal, RenderBox(0f, h - band, w, band))
        drawTiled(vertical, RenderBox(0f, band, band, h - 2f * band))
        drawTiled(vertical, RenderBox(w - band, band, band, h - 2f * band))
    }
}

/**
 * Rodada 60: tile com a seção transversal inteira escalada para a banda (fator uniforme —
 * a proporção do motivo entalhado é preservada). `horizontalStrip` indica qual dimensão do
 * bitmap é a seção transversal (altura no strip deitado, largura no de pé).
 */
private fun DrawScope.drawTiledSection(
    bitmap: ImageBitmap,
    rect: RenderBox,
    horizontalStrip: Boolean,
) {
    val cross = if (horizontalStrip) bitmap.height.toFloat() else bitmap.width.toFloat()
    val span = if (horizontalStrip) rect.height else rect.width
    if (cross <= 0f || span <= 0f) return
    val scale = span / cross
    val tileW = max(1, (bitmap.width * scale).roundToInt())
    val tileH = max(1, (bitmap.height * scale).roundToInt())
    var y = rect.y
    while (y < rect.bottom) {
        var x = rect.x
        while (x < rect.right) {
            drawImage(
                bitmap,
                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                dstSize = IntSize(tileW, tileH),
            )
            x += tileW
        }
        y += tileH
    }
}

/** Sombra do passepartout sobre a obra na borda da abertura (docs/02-ux-ui.md §2). */
private fun DrawScope.drawOpeningShadow(layout: RenderGeometry.Layout) {
    val o = layout.opening
    if (o.width <= 0f || o.height <= 0f) return
    val t = 3f * layout.bandPx / RenderGeometry.BAND_PX
    val strong = Color.Black.copy(alpha = 0.22f)
    val fade = Color.Black.copy(alpha = 0f)
    drawRect(
        brush = Brush.verticalGradient(listOf(strong, fade), startY = o.y, endY = o.y + t),
        topLeft = Offset(o.x, o.y),
        size = Size(o.width, t),
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(fade, strong), startY = o.bottom - t, endY = o.bottom),
        topLeft = Offset(o.x, o.bottom - t),
        size = Size(o.width, t),
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(strong, fade), startX = o.x, endX = o.x + t),
        topLeft = Offset(o.x, o.y),
        size = Size(t, o.height),
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(fade, strong), startX = o.right - t, endX = o.right),
        topLeft = Offset(o.right - t, o.y),
        size = Size(t, o.height),
    )
}

/** Sombra da moldura sobre o passepartout (bordas internas da banda). */
private fun DrawScope.drawMatteShadow(layout: RenderGeometry.Layout) {
    val d = layout.display
    val t = 3f * layout.bandPx / RenderGeometry.BAND_PX
    val strong = Color.Black.copy(alpha = 0.25f)
    val fade = Color.Black.copy(alpha = 0f)
    drawRect(
        brush = Brush.verticalGradient(listOf(strong, fade), startY = d.y, endY = d.y + t),
        topLeft = Offset(d.x, d.y),
        size = Size(d.width, t),
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(fade, strong), startY = d.bottom - t, endY = d.bottom),
        topLeft = Offset(d.x, d.bottom - t),
        size = Size(d.width, t),
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(strong, fade), startX = d.x, endX = d.x + t),
        topLeft = Offset(d.x, d.y),
        size = Size(t, d.height),
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(fade, strong), startX = d.right - t, endX = d.right),
        topLeft = Offset(d.right - t, d.y),
        size = Size(t, d.height),
    )
}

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
