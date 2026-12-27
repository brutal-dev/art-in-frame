package dev.brutal.artinframe.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.brutal.artinframe.R
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.ui.theme.AifColors
import dev.brutal.artinframe.ui.theme.AifRadii
import dev.brutal.artinframe.ui.theme.LocalAifType
import dev.brutal.artinframe.ui.theme.aif

/**
 * Componentes do hub/submenus (protótipo docs/02-ux-ui.md): focus por linha (anel dourado
 * na row) e seleção por anel + fundo nos chips (multi-canal, §4); D-pad esquerda/direita
 * dentro da row troca o valor (padrão de settings de TV, §10). Tamanhos em design units
 * (.aif — protótipo px de canvas 1080p convertidos para dp pela escala da tela).
 */

@Composable
fun AifChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Estado desabilitado (RF-14 + RN-07): chip de período sem obras no acervo — texto
    // secundário em 40% (mesmo padrão de SettingRow.enabled) + borda sutil.
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(AifRadii.control.aif))
                .background(if (selected) AifColors.accentSubtleBg else Color.Transparent)
                .border(
                    2.dp,
                    when {
                        selected -> AifColors.accent
                        enabled -> AifColors.borderControl
                        else -> AifColors.borderSubtle
                    },
                    RoundedCornerShape(AifRadii.control.aif),
                ).padding(horizontal = 20.aif, vertical = 10.aif),
    ) {
        Text(
            text = text,
            style =
                LocalAifType.current.control.copy(
                    color =
                        when {
                            selected -> AifColors.accentSubtleText
                            enabled -> AifColors.textPrimary
                            else -> AifColors.textSecondary.copy(alpha = 0.4f)
                        },
                ),
        )
    }
}

@Composable
fun AifSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(60.aif, 30.aif)
                .clip(CircleShape)
                .background(if (checked) AifColors.accent else AifColors.borderSubtle)
                .then(if (!checked) Modifier.border(1.dp, AifColors.borderControl, CircleShape) else Modifier),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(4.aif)
                .size(22.aif)
                .clip(CircleShape)
                .background(if (checked) AifColors.onPrimary else AifColors.textSecondary),
        )
    }
}

@Composable
fun SettingRow(
    iconRes: Int,
    title: String,
    sublabel: String,
    modifier: Modifier = Modifier,
    heightDesignPx: Int = 80,
    enabled: Boolean = true,
    onCycle: ((direction: Int) -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val textAlpha = if (enabled) 1f else 0.4f
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(heightDesignPx.aif)
                .clip(RoundedCornerShape(AifRadii.card.aif))
                .background(AifColors.card)
                .border(
                    width = 3.dp,
                    color = if (focused && enabled) AifColors.accent else Color.Transparent,
                    shape = RoundedCornerShape(AifRadii.card.aif),
                ).then(if (enabled) Modifier.focusTarget() else Modifier)
                .onFocusChanged { focusState -> focused = focusState.isFocused }
                .onPreviewKeyEvent { event ->
                    if (enabled && onCycle != null && event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.DirectionLeft -> {
                                onCycle(-1)
                                true
                            }
                            Key.DirectionRight -> {
                                onCycle(1)
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }.padding(horizontal = 24.aif),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = if (heightDesignPx > 80) 16.aif else 12.aif),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.aif),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = AifColors.textSecondary.copy(alpha = textAlpha),
                modifier = Modifier.size(32.aif),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.aif)) {
                Text(title, style = LocalAifType.current.rowTitle.copy(color = AifColors.textPrimary.copy(alpha = textAlpha)))
                Text(sublabel, style = LocalAifType.current.sublabel.copy(color = AifColors.textSecondary.copy(alpha = textAlpha)))
            }
            content?.invoke()
        }
    }
}

@Composable
fun HubCard(
    iconRes: Int,
    title: String,
    sublabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier =
            modifier
                .size(400.aif, 220.aif)
                .clip(RoundedCornerShape(AifRadii.card.aif))
                .background(AifColors.card)
                .border(
                    width = 2.dp,
                    color = if (focused) AifColors.accent else AifColors.borderSubtle,
                    shape = RoundedCornerShape(AifRadii.card.aif),
                ).focusTarget()
                .onFocusChanged { focusState -> focused = focusState.isFocused }
                .clickable { onClick() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.aif),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = AifColors.textSecondary,
                modifier = Modifier.size(32.aif),
            )
            Text(title, style = LocalAifType.current.cardTitle, textAlign = TextAlign.Center)
            Text(sublabel, style = LocalAifType.current.cardSub, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun VoltarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(AifRadii.card.aif))
                .border(2.dp, if (focused) AifColors.accent else AifColors.borderControl, RoundedCornerShape(AifRadii.card.aif))
                .focusTarget()
                .onFocusChanged { focusState -> focused = focusState.isFocused }
                .clickable { onClick() }
                .padding(horizontal = 16.aif, vertical = 12.aif),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.aif),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = null,
            tint = AifColors.textPrimary,
            modifier = Modifier.size(27.aif, 26.aif),
        )
        Text(text = stringResource(R.string.back), style = LocalAifType.current.nav)
    }
}

/**
 * Miniatura de estilo (144×78 + rótulo): zoom de canto com o material real do app
 * (bandas tileadas 1:1; barroco = camada-base única), passepartout em L, abertura e sombra
 * sobre a obra — mesma linguagem do protótipo (rodadas 21/32/41).
 */
@Composable
fun FrameThumb(
    style: FrameStyle,
    selected: Boolean,
    label: String,
    textures: ThumbTextures?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.aif),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            Modifier
                .size(144.aif, 78.aif)
                .then(if (selected) Modifier.border(2.dp, AifColors.accent, RoundedCornerShape(2.dp)) else Modifier),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // Rodada 57 (D1): texturas chegam assíncronas (cache fora da main thread);
                // enquanto carregam, o mini-moldura desenha sem textura (placeholder plano).
                drawThumb(style, textures ?: ThumbTextures(null, null, null))
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.aif, end = 8.aif)
                        .size(24.aif)
                        .clip(CircleShape)
                        .background(AifColors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = AifColors.onPrimary,
                        modifier = Modifier.size(14.aif),
                    )
                }
            }
        }
        Text(label, style = LocalAifType.current.nav.copy(color = AifColors.textSecondary))
    }
}

/** Desenha o mini-moldura do estilo (geometria do protótipo: banda 13.5, matte 9, abertura 121.5×55.5). */
private fun DrawScope.drawThumb(
    style: FrameStyle,
    t: ThumbTextures,
) {
    when (style) {
        FrameStyle.SEM_MOLDURA -> {
            drawRect(AifColors.matte)
            drawRect(AifColors.page, Offset(13.5f, 13.5f), Size(130.5f, 64.5f))
            drawRect(Color(0x4D000000), Offset(13.5f, 13.5f), Size(130.5f, 64.5f), style = Stroke(2f))
        }
        FrameStyle.DOURADA_BARROCA -> {
            t.baroque?.let { drawImageCover(it, size.width, size.height) }
            drawMatteL()
            drawObra()
        }
        else -> {
            t.horizontal?.let { drawTiledInto(it, 0f, 0f, size.width, 13.5f) }
            t.vertical?.let { drawTiledInto(it, 0f, 0f, 13.5f, size.height) }
            drawMatteL()
            drawObra()
        }
    }
}

private fun DrawScope.drawMatteL() {
    drawRect(AifColors.matte, Offset(13.5f, 13.5f), Size(130.5f, 9f))
    drawRect(AifColors.matte, Offset(13.5f, 13.5f), Size(9f, 64.5f))
}

private fun DrawScope.drawObra() {
    val o = Offset(22.5f, 22.5f)
    val s = Size(121.5f, 55.5f)
    drawRect(AifColors.page, o, s)
    drawRect(Color(0x4D000000), o, s, style = Stroke(2f))
}

/** Tile 1:1 recortado na região (mesma convenção do DreamScene). */
private fun DrawScope.drawTiledInto(
    bitmap: ImageBitmap,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
) {
    var cy = y
    while (cy < y + h) {
        var cx = x
        while (cx < x + w) {
            val dw = minOf(bitmap.width.toFloat(), x + w - cx).toInt()
            val dh = minOf(bitmap.height.toFloat(), y + h - cy).toInt()
            drawImage(
                bitmap,
                srcSize = IntSize(dw, dh),
                dstOffset = IntOffset(cx.toInt(), cy.toInt()),
                dstSize = IntSize(dw, dh),
            )
            cx += bitmap.width
        }
        cy += bitmap.height
    }
}

/** Cover-fit simples para a camada-base barroca na miniatura. */
private fun DrawScope.drawImageCover(
    bitmap: ImageBitmap,
    w: Float,
    h: Float,
) {
    val s = maxOf(w / bitmap.width, h / bitmap.height)
    val sw = bitmap.width * s
    val sh = bitmap.height * s
    drawImage(
        bitmap,
        srcSize = IntSize(bitmap.width, bitmap.height),
        dstOffset = IntOffset(((w - sw) / 2).toInt(), ((h - sh) / 2).toInt()),
        dstSize = IntSize(sw.toInt(), sh.toInt()),
    )
}

/** Bitmaps de material para as miniaturas (decodificados uma vez por composição). */
data class ThumbTextures(
    val horizontal: ImageBitmap?,
    val vertical: ImageBitmap?,
    val baroque: ImageBitmap?,
)
