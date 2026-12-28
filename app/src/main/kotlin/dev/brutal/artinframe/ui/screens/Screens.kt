package dev.brutal.artinframe.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import dev.brutal.artinframe.R
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.FillMode
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.domain.MatteWidthLevel
import dev.brutal.artinframe.domain.Preset
import dev.brutal.artinframe.domain.ResolutionMode
import dev.brutal.artinframe.domain.SelectionPolicy
import dev.brutal.artinframe.domain.SlideshowController
import dev.brutal.artinframe.domain.SlideshowState
import dev.brutal.artinframe.domain.UiLanguage
import dev.brutal.artinframe.domain.WorkTypeFilter
import dev.brutal.artinframe.ui.components.AifChip
import dev.brutal.artinframe.ui.components.AifSwitch
import dev.brutal.artinframe.ui.components.HubCard
import dev.brutal.artinframe.ui.components.SettingRow
import dev.brutal.artinframe.ui.components.VoltarButton
import dev.brutal.artinframe.ui.dream.DreamScene
import dev.brutal.artinframe.ui.dream.TextureCache
import dev.brutal.artinframe.ui.theme.AifColors
import dev.brutal.artinframe.ui.theme.AifRadii
import dev.brutal.artinframe.ui.theme.AifScale
import dev.brutal.artinframe.ui.theme.AifScaleHolder
import dev.brutal.artinframe.ui.theme.AifTypography
import dev.brutal.artinframe.ui.theme.LocalAifType
import dev.brutal.artinframe.ui.theme.aif
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/** Telas do fluxo (RF-14/15/16): home → hub → 4 submenus; preview in-app do screensaver. */
enum class AifScreen { HOME, HUB, MOLDURA, TELA, OBRA, SISTEMA, PREVIEW }

/** Raiz de design units: converte px de canvas 1080p do protótipo para dp/sp da tela. */
@Composable
fun AifSurface(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // TV = tela fixa: define a escala antes de compor os filhos (`.aif` a lê sem @Composable).
        // `maxHeight` é Dp (espaço dp da tela); `constraints.maxHeight` seria px — usar o valor em dp.
        AifScaleHolder.scale = maxHeight.value / 1080f
        val scale = AifScale(AifScaleHolder.scale)
        CompositionLocalProvider(LocalAifType provides AifTypography(scale)) {
            content()
        }
    }
}

private fun cycle(
    current: Int,
    size: Int,
    dir: Int,
): Int = (current + dir).mod(size)

private fun frameStyleLabel(style: FrameStyle): Int =
    when (style) {
        FrameStyle.SEM_MOLDURA -> R.string.thumb_sem_moldura
        FrameStyle.PRETA -> R.string.thumb_preta
        FrameStyle.CARVALHO -> R.string.thumb_carvalho
        FrameStyle.NOGUEIRA -> R.string.thumb_nogueira
        FrameStyle.DOURADA_BARROCA -> R.string.thumb_dourada
    }

private fun presetLabel(preset: Preset): Int =
    when (preset) {
        Preset.ORIGINAL -> R.string.preset_original
        Preset.TELA_MATTE -> R.string.preset_tela_matte
        Preset.LUZ_QUENTE -> R.string.preset_luz_quente
        Preset.ALTO_CONTRASTE -> R.string.preset_alto_contraste
    }

private fun resolutionLabel(mode: ResolutionMode): Int =
    when (mode) {
        ResolutionMode.AUTOMATICO -> R.string.res_automatico
        ResolutionMode.P720 -> R.string.res_720
        ResolutionMode.P1080 -> R.string.res_1080
        ResolutionMode.P2160 -> R.string.res_2160
    }

private fun workTypeLabel(filter: WorkTypeFilter): Int =
    when (filter) {
        WorkTypeFilter.TODAS_ALEATORIO -> R.string.tipo_todas
        WorkTypeFilter.RENASCIMENTO -> R.string.tipo_renascimento
        WorkTypeFilter.BARROCO -> R.string.tipo_barroco
        WorkTypeFilter.ROMANTISMO -> R.string.tipo_romantismo
        WorkTypeFilter.MODERNISMO -> R.string.tipo_modernismo
    }

/** RF-16: tela inicial — identidade + resumo dinâmico + dica + CTAs + stack de prévias. */
@Composable
fun HomeScreen(
    settings: AppSettings,
    artworks: List<Artwork>,
    imageLoader: ImageLoader,
    onOpenSettings: () -> Unit,
    onPreview: () -> Unit,
    onOpenDream: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(AifColors.page)) {
        Column(
            Modifier
                .align(Alignment.TopStart)
                .offset(96.aif, 410.aif),
            verticalArrangement = Arrangement.spacedBy(40.aif),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.aif)) {
                Text(stringResource(R.string.app_name), style = LocalAifType.current.brand)
                Text(stringResource(R.string.home_tagline), style = LocalAifType.current.tagline)
                Text(
                    stringResource(
                        R.string.home_summary,
                        stringResource(frameStyleLabel(settings.frameStyle)),
                        stringResource(presetLabel(settings.preset)),
                        stringResource(resolutionLabel(settings.resolutionMode)),
                    ),
                    style = LocalAifType.current.sublabel,
                )
                // Rodada 60 (R60-10): tamanho do acervo — info específica (a home estava
                // genérica demais; feedback do usuário). Plurals cobrem 1/many nos 3 locales.
                Text(
                    pluralStringResource(R.plurals.home_acervo, artworks.size, artworks.size),
                    style = LocalAifType.current.sublabel,
                )
                Text(stringResource(R.string.home_hint_enable), style = LocalAifType.current.sublabel)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.aif)) {
                HomeCta(stringResource(R.string.home_cta_settings), primary = true, initialFocus = true) { onOpenSettings() }
                HomeCta(stringResource(R.string.home_cta_preview), primary = false) { onPreview() }
                // Rodada 57 (D3): redirecionamento acionável para a ativação do screensaver.
                HomeCta(stringResource(R.string.home_cta_dream), primary = false) { onOpenDream() }
            }
        }
        // Stack de prévias empilhadas (rodadas 40–41): mini DreamScene 460×259 por estilo.
        // R82: os 4 estilos aprovados (nogueira, barroca, carvalho, preta) e bandas como
        // miniatura fiel do look de tela cheia (`miniatureFrame`).
        // R83: geometria da pilha rebalanceada em relação aos demais componentes — margem
        // direita ≈96 px (antes o último cartão colava na borda, ~10 px), cascata centrada
        // verticalmente (passo 120) e passo horizontal 90 para a pilha respirar entre a
        // coluna esquerda (CTAs terminam ≈1000) e a borda direita.
        PreviewMini(FrameStyle.NOGUEIRA, artworks.getOrNull(3), 1094, 230, imageLoader)
        PreviewMini(FrameStyle.DOURADA_BARROCA, artworks.getOrNull(0), 1184, 350, imageLoader)
        PreviewMini(FrameStyle.CARVALHO, artworks.getOrNull(1), 1274, 470, imageLoader)
        PreviewMini(FrameStyle.PRETA, artworks.getOrNull(2), 1364, 590, imageLoader)
    }
}

@Composable
private fun HomeCta(
    text: String,
    primary: Boolean,
    initialFocus: Boolean = false,
    onClick: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    // Rodada 59: o foco inicial pede retry — requestFocus() falha antes do layout da
    // primeira composição (o anel nunca aparecia em repouso no arranque). Rodada 60:
    // retry mais rápido (30 ms) — foco inicial sem impressão de app pesado.
    // R64: só considera sucesso quando o foco É OBSERVADO (onFocusChanged → focused),
    // nunca quando requestFocus() retorna true — em TV real o pedido pode ser aceito sem
    // o foco de fato pousar (janela ainda sem foco / nó em anexação), e o anel não aparecia.
    LaunchedEffect(Unit) {
        if (!initialFocus) return@LaunchedEffect
        // Janela ampla (3 s): em SoC lento o layout pode demorar a ficar disponível.
        repeat(60) {
            if (focused) {
                return@LaunchedEffect
            }
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
                // nó ainda não anexado (layout pendente): tenta de novo no próximo tick
            }
            delay(50)
        }
    }
    // RF-16/rodada 52: raio 12, altura 70, stroke INSIDE. Rodada 60 (R60-1): foco D-pad
    // visível e imediato — scale + fill elevado (accentLift no dourado, cardLift no escuro)
    // + anel 3 px de design com cor por fill; sem foco: fill limpo + borda de controle.
    Box(
        Modifier
            .focusRequester(focusRequester)
            // R64: observador único de foco ANTES do alvo (padrão tv-screen-control D-13r3);
            // foco único via focusTarget — SEM clickable (clickable + alvo de foco cria DOIS
            // alvos independentes e a busca D-pad quebrava na tvbox). OK é tratado abaixo.
            .onFocusChanged {
                focused = it.isFocused
            }.focusTarget()
            .graphicsLayer {
                val s = if (focused) 1.04f else 1f
                scaleX = s
                scaleY = s
            }.height(70.aif)
            .clip(RoundedCornerShape(AifRadii.card.aif))
            .background(
                when {
                    primary && focused -> AifColors.accentLift
                    primary -> AifColors.accent
                    focused -> AifColors.cardLift
                    else -> AifColors.card
                },
            ).border(
                width = if (focused) 3.aif else 2.aif,
                color =
                    when {
                        focused && primary -> AifColors.onPrimary
                        focused -> AifColors.accent
                        primary -> Color.Transparent
                        else -> AifColors.borderControl
                    },
                shape = RoundedCornerShape(AifRadii.card.aif),
            ).onPreviewKeyEvent { e ->
                // R64: OK (D-pad center / Enter) ativa no KeyUp — mesmo padrão do hub.
                when {
                    (e.key == Key.DirectionCenter || e.key == Key.Enter) && e.type == KeyEventType.KeyUp -> {
                        onClick()
                        true
                    }
                    else -> false
                }
            }.padding(horizontal = 40.aif),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style =
                LocalAifType.current.control.copy(
                    color = if (primary) AifColors.onPrimary else AifColors.textPrimary,
                    fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
                ),
        )
    }
}

@Composable
private fun BoxScope.PreviewMini(
    style: FrameStyle,
    artwork: Artwork?,
    x: Int,
    y: Int,
    imageLoader: ImageLoader,
) {
    if (artwork == null) return
    Box(
        Modifier
            .align(Alignment.TopStart)
            .offset(x.aif, y.aif)
            .size(460.aif, 259.aif)
            .shadow(elevation = 14.dp, shape = RoundedCornerShape(2.aif))
            .clip(RoundedCornerShape(2.aif)),
    ) {
        DreamScene(
            settings = AppSettings(frameStyle = style),
            slide = SlideshowState(),
            artworks = listOf(artwork),
            imageLoader = imageLoader,
            // Prévias empilhadas da home: obra full-bleed preenchendo a abertura (protótipo
            // rodada 41); o screensaver real (PreviewScreen/ArtDreamService) segue o fillMode.
            coverArtwork = true,
            // R82: bandas da moldura como miniatura fiel do look aprovado em tela cheia.
            miniatureFrame = true,
        )
    }
}

/**
 * R87: opção de moldura nas configurações = **SOMENTE o material/cor** da moldura
 * (decisão do usuário: "a prévia deve exibir SOMENTE O MATERIAL/COR da moldura, para
 * facilitar o diferencial") — o swatch (144×78) tileia o material da moldura 1:1 (pedaço
 * pequeno do width da textura, ~80–100% da altura da seção transversal); sem obra, sem
 * imagem reduzida. A prévia da tela inteira vive na home.
 */
@Composable
private fun FrameThumb(
    style: FrameStyle,
    selected: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    // Rodada 60 (R60-1): a mini clicável também mostra o foco D-pad (anel accent 3 px).
    var focused by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var material by remember(style) { mutableStateOf<ImageBitmap?>(null) }
    // Rodada 57 (D1, docs/09-audit-tvbox.md): decodificação fora da main thread, cache por estilo.
    LaunchedEffect(style) { material = TextureCache.thumbHorizontal(context, style) }
    Column(
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        verticalArrangement = Arrangement.spacedBy(2.aif),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            Modifier
                .size(144.aif, 78.aif)
                .clip(RoundedCornerShape(2.aif))
                .then(
                    if (selected || focused) {
                        Modifier.border(
                            if (focused) 3.aif else 2.aif,
                            AifColors.accent,
                            RoundedCornerShape(2.aif),
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // R87: material 1:1; "sem moldura" mostra o matte (ivôreo) como o swatch
                // anterior (R59) — não há textura de moldura para tilear.
                val m = material
                when {
                    m != null -> drawTiledMaterial(m)
                    style == FrameStyle.SEM_MOLDURA -> drawRect(AifColors.matte)
                    else -> drawRect(AifColors.card)
                }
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

/** Tileia o material 1:1 no swatch (convenção do `drawTiled` do DreamScene). */
private fun DrawScope.drawTiledMaterial(bitmap: ImageBitmap) {
    var y = 0f
    while (y < size.height) {
        var x = 0f
        while (x < size.width) {
            val dw = minOf(bitmap.width.toFloat(), size.width - x).toInt()
            val dh = minOf(bitmap.height.toFloat(), size.height - y).toInt()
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

/** Hub de configurações (rodada 28/42): 4 cards de tema; focus por card (anel dourado). */
@Composable
fun HubScreen(
    onOpen: (AifScreen) -> Unit,
    onBack: () -> Unit,
    // R64: restauração de foco — o card com foco ao entrar (focusIndex) é o último
    // acessado; ao voltar de um submenu o hub recomõe e foca de novo esse card.
    focusIndex: Int = 0,
    onFocusIndex: (Int) -> Unit = {},
) {
    Box(Modifier.fillMaxSize().background(AifColors.page)) {
        // R59-6: marca "Art in Frame" removida das telas de configuração (ficava desproporcionada
        // sobre o título). R59-7: título no topo, cards centrados no espaço restante e a dica
        // ancorada perto do fundo, acima do "Voltar".
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 96.aif, end = 96.aif, top = 72.aif, bottom = 120.aif),
        ) {
            Text(stringResource(R.string.hub_title), style = LocalAifType.current.screenTitle)
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.aif)) {
                    HubCard(
                        R.drawable.ic_frame,
                        stringResource(R.string.card_moldura),
                        stringResource(R.string.card_moldura_sub),
                        initialFocus = focusIndex == 0,
                        restoreId = 100,
                        onFocused = { if (it) onFocusIndex(0) },
                    ) { onOpen(AifScreen.MOLDURA) }
                    HubCard(
                        R.drawable.ic_monitor,
                        stringResource(R.string.card_tela),
                        stringResource(R.string.card_tela_sub),
                        initialFocus = focusIndex == 1,
                        restoreId = 101,
                        onFocused = { if (it) onFocusIndex(1) },
                    ) { onOpen(AifScreen.TELA) }
                    HubCard(
                        R.drawable.ic_image,
                        stringResource(R.string.card_obra),
                        stringResource(R.string.card_obra_sub),
                        initialFocus = focusIndex == 2,
                        restoreId = 102,
                        onFocused = { if (it) onFocusIndex(2) },
                    ) { onOpen(AifScreen.OBRA) }
                    HubCard(
                        R.drawable.ic_globe,
                        stringResource(R.string.card_sistema),
                        stringResource(R.string.card_sistema_sub),
                        initialFocus = focusIndex == 3,
                        restoreId = 103,
                        onFocused = { if (it) onFocusIndex(3) },
                    ) { onOpen(AifScreen.SISTEMA) }
                }
            }
            Text(stringResource(R.string.hub_hint), style = LocalAifType.current.sublabel)
        }
        VoltarButton(onBack, Modifier.align(Alignment.BottomStart).padding(start = 96.aif, bottom = 42.aif))
    }
}

/** Submenus (RF-14): rows com focus por linha; esquerda/direita dentro da row troca o valor. */
@Composable
fun SubmenuScreen(
    screen: AifScreen,
    settings: AppSettings,
    catalog: List<Artwork>,
    effectiveWorkType: WorkTypeFilter,
    onUpdate: (AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val titleRes =
        when (screen) {
            AifScreen.MOLDURA -> R.string.sub_moldura_title
            AifScreen.TELA -> R.string.sub_tela_title
            AifScreen.OBRA -> R.string.sub_obra_title
            else -> R.string.sub_sistema_title
        }
    Box(Modifier.fillMaxSize().background(AifColors.page)) {
        // R59-7: dica ancorada perto do fundo (acima do "Voltar"), em vez de colada às rows.
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 96.aif, end = 96.aif, top = 72.aif, bottom = 120.aif),
        ) {
            Text(stringResource(titleRes), style = LocalAifType.current.screenTitle)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.aif),
                verticalArrangement = Arrangement.spacedBy(12.aif),
            ) {
                SubmenuRows(screen, settings, catalog, effectiveWorkType, onUpdate)
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.submenu_hint), style = LocalAifType.current.sublabel)
        }
        VoltarButton(onBack, Modifier.align(Alignment.BottomStart).padding(start = 96.aif, bottom = 42.aif))
    }
}

@Composable
private fun SubmenuRows(
    screen: AifScreen,
    settings: AppSettings,
    catalog: List<Artwork>,
    effectiveWorkType: WorkTypeFilter,
    onUpdate: (AppSettings) -> Unit,
) {
    when (screen) {
        AifScreen.MOLDURA -> {
            val styles = FrameStyle.entries
            SettingRow(
                iconRes = R.drawable.ic_frame,
                // R86: "Tipo da moldura" — o título da row repetia "Moldura" do submenu.
                title = stringResource(R.string.row_moldura_title),
                sublabel = stringResource(R.string.row_moldura_sub),
                initialFocus = true,
                restoreId = 200,
                // Rodada 60 (R60-4): 112 → 148 px de design — o rótulo do mini (78 + 2 +
                // linha do label) + padding 32 não cabia em 112 e ficava recortado
                // ("molduras perderam os nomes", feedback do usuário).
                heightDesignPx = 148,
                onCycle = { dir ->
                    onUpdate(settings.copy(frameStyle = styles[cycle(styles.indexOf(settings.frameStyle), styles.size, dir)]))
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.aif)) {
                    styles.forEach { style ->
                        // Clique direto na miniatura (complementa o ciclo D-pad da row).
                        FrameThumb(
                            style = style,
                            selected = style == settings.frameStyle,
                            label = stringResource(frameStyleLabel(style)),
                            modifier = Modifier.clickable { onUpdate(settings.copy(frameStyle = style)) },
                        )
                    }
                }
            }
            val widths = MatteWidthLevel.entries
            SettingRow(
                iconRes = R.drawable.ic_border_bl,
                title = stringResource(R.string.row_pp_label),
                sublabel = stringResource(R.string.row_pp_sub),
                restoreId = 201,
                heightDesignPx = 112,
                // RF-14 v1.5: com preenchimento = crop o passepartout fica desabilitado.
                enabled = settings.fillMode == FillMode.AJUSTAR_COM_PASSEPARTOUT,
                onCycle = { dir ->
                    onUpdate(settings.copy(matteWidth = widths[cycle(widths.indexOf(settings.matteWidth), widths.size, dir)]))
                },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.aif),
                ) {
                    widths.forEach { level ->
                        AifChip(
                            text = stringResource(matteLabel(level)),
                            selected = settings.matteWidth == level,
                            modifier = Modifier.clickable { onUpdate(settings.copy(matteWidth = level)) },
                        )
                    }
                    FocusableSwitch(checked = settings.matteEnabled) { onUpdate(settings.copy(matteEnabled = !settings.matteEnabled)) }
                    Text(
                        stringResource(if (settings.matteEnabled) R.string.switch_on else R.string.switch_off),
                        style = LocalAifType.current.nav,
                    )
                }
            }
        }
        AifScreen.TELA -> {
            val presets = Preset.entries
            SettingRow(
                iconRes = R.drawable.ic_palette,
                title = stringResource(R.string.row_preset_label),
                sublabel = stringResource(R.string.row_preset_sub),
                initialFocus = true,
                restoreId = 300,
                onCycle = { dir -> onUpdate(settings.copy(preset = presets[cycle(presets.indexOf(settings.preset), presets.size, dir)])) },
            ) {
                ChipStrip(presets.map { stringResource(presetLabel(it)) }, presets.indexOf(settings.preset)) { i ->
                    onUpdate(settings.copy(preset = presets[i]))
                }
            }
            val modes = ResolutionMode.entries
            SettingRow(
                iconRes = R.drawable.ic_database,
                title = stringResource(R.string.row_res_label),
                sublabel = stringResource(R.string.row_res_sub),
                restoreId = 301,
                onCycle = { dir ->
                    onUpdate(settings.copy(resolutionMode = modes[cycle(modes.indexOf(settings.resolutionMode), modes.size, dir)]))
                },
            ) {
                ChipStrip(modes.map { stringResource(resolutionLabel(it)) }, modes.indexOf(settings.resolutionMode)) { i ->
                    onUpdate(settings.copy(resolutionMode = modes[i]))
                }
            }
            SettingRow(
                iconRes = R.drawable.ic_moon,
                title = stringResource(R.string.row_dim_label),
                sublabel = stringResource(R.string.row_dim_sub),
                restoreId = 302,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.aif)) {
                    FocusableSwitch(checked = settings.dimEnabled) { onUpdate(settings.copy(dimEnabled = !settings.dimEnabled)) }
                    Text(
                        stringResource(if (settings.dimEnabled) R.string.switch_on else R.string.switch_off),
                        style = LocalAifType.current.nav,
                    )
                }
            }
        }
        AifScreen.OBRA -> {
            val types = WorkTypeFilter.entries
            // RF-14 + RN-07: períodos sem obras no acervo atual ficam desabilitados; a
            // seleção exibida é a efetiva (fallback "Todas" quando o período persistido
            // não tem obras — nunca abre a tela com a abertura vazia).
            val enabledTypes = remember(catalog) { types.map { SelectionPolicy.hasWorks(catalog, it) } }
            val enabledIdx = types.indices.filter { enabledTypes[it] }
            val currentIdx = types.indexOf(effectiveWorkType)
            SettingRow(
                iconRes = R.drawable.ic_image,
                title = stringResource(R.string.row_tipo_label),
                sublabel = stringResource(R.string.row_tipo_sub),
                initialFocus = true,
                restoreId = 400,
                onCycle = { dir ->
                    val pos = enabledIdx.indexOf(currentIdx)
                    if (pos >= 0) {
                        val next = enabledIdx[(pos + dir + enabledIdx.size) % enabledIdx.size]
                        onUpdate(settings.copy(workType = types[next]))
                    }
                },
            ) {
                ChipStrip(
                    labels = types.map { stringResource(workTypeLabel(it)) },
                    selected = currentIdx,
                    enabledFlags = enabledTypes,
                ) { i ->
                    if (enabledTypes[i]) onUpdate(settings.copy(workType = types[i]))
                }
            }
            val fills = FillMode.entries
            SettingRow(
                iconRes = R.drawable.ic_crop,
                title = stringResource(R.string.row_fill_label),
                sublabel = stringResource(R.string.row_fill_sub),
                restoreId = 401,
                onCycle = { dir -> onUpdate(settings.copy(fillMode = fills[cycle(fills.indexOf(settings.fillMode), fills.size, dir)])) },
            ) {
                ChipStrip(fills.map { stringResource(fillLabel(it)) }, fills.indexOf(settings.fillMode)) { i ->
                    onUpdate(settings.copy(fillMode = fills[i]))
                }
            }
            SettingRow(
                iconRes = R.drawable.ic_info,
                title = stringResource(R.string.row_cartao_label),
                sublabel = stringResource(R.string.row_cartao_sub),
                restoreId = 402,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.aif)) {
                    AifChip(
                        text = stringResource(R.string.cartao_ocultar),
                        selected = !settings.captionVisible,
                        modifier = Modifier.clickable { onUpdate(settings.copy(captionVisible = false)) },
                    )
                    FocusableSwitch(
                        checked = settings.captionVisible,
                    ) { onUpdate(settings.copy(captionVisible = !settings.captionVisible)) }
                    Text(
                        stringResource(if (settings.captionVisible) R.string.switch_on else R.string.switch_off),
                        style = LocalAifType.current.nav,
                    )
                }
            }
        }
        else -> {
            val langs = UiLanguage.entries
            SettingRow(
                iconRes = R.drawable.ic_globe,
                title = stringResource(R.string.row_idioma_label),
                sublabel = stringResource(R.string.row_idioma_sub),
                initialFocus = true,
                restoreId = 500,
                onCycle = { dir -> onUpdate(settings.copy(language = langs[cycle(langs.indexOf(settings.language), langs.size, dir)])) },
            ) {
                ChipStrip(langs.map { stringResource(langLabel(it)) }, langs.indexOf(settings.language)) { i ->
                    onUpdate(settings.copy(language = langs[i]))
                }
            }
            SettingRow(
                iconRes = R.drawable.ic_info,
                title = stringResource(R.string.row_sobre_label),
                sublabel = stringResource(R.string.row_sobre_sub),
                restoreId = 501,
            ) {
                Text(stringResource(R.string.sobre_credit), style = LocalAifType.current.control.copy(color = AifColors.textPrimary))
            }
        }
    }
}

private fun matteLabel(level: MatteWidthLevel): Int =
    when (level) {
        MatteWidthLevel.FINA -> R.string.pp_fina
        MatteWidthLevel.MEDIA -> R.string.pp_media
        MatteWidthLevel.GROSSA -> R.string.pp_grossa
    }

private fun fillLabel(mode: FillMode): Int =
    when (mode) {
        FillMode.PREENCHER_TELA_CROP -> R.string.fill_crop
        FillMode.AJUSTAR_COM_PASSEPARTOUT -> R.string.fill_ajustar
    }

private fun langLabel(lang: UiLanguage): Int =
    when (lang) {
        UiLanguage.PT_BR -> R.string.lang_pt
        UiLanguage.EN -> R.string.lang_en
        UiLanguage.ES -> R.string.lang_es
    }

@Composable
private fun ChipStrip(
    labels: List<String>,
    selected: Int,
    enabledFlags: List<Boolean> = List(labels.size) { true },
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.aif)) {
        labels.forEachIndexed { i, label ->
            val enabled = enabledFlags.getOrElse(i) { true }
            AifChip(
                text = label,
                selected = i == selected,
                enabled = enabled,
                modifier = if (enabled) Modifier.clickable { onSelect(i) } else Modifier,
            )
        }
    }
}

/** Switch com focus próprio (up/down sai da row; Enter/click alterna) + anel de foco. */
@Composable
private fun FocusableSwitch(
    checked: Boolean,
    onToggle: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            // R64: observador único de foco ANTES do alvo; foco único via focusTarget —
            // SEM clickable (dois alvos de foco quebram a busca D-pad). OK no onPreviewKeyEvent.
            .onFocusChanged { focused = it.isFocused }
            .focusTarget()
            .clip(RoundedCornerShape(AifRadii.control.aif))
            .border(
                3.aif,
                if (focused) AifColors.accent else androidx.compose.ui.graphics.Color.Transparent,
                RoundedCornerShape(AifRadii.control.aif),
            ).padding(4.aif)
            .onPreviewKeyEvent { e ->
                when {
                    (e.key == Key.DirectionCenter || e.key == Key.Enter) && e.type == KeyEventType.KeyUp -> {
                        onToggle()
                        true
                    }
                    else -> false
                }
            },
    ) {
        AifSwitch(checked = checked)
    }
}

/** Preview in-app do screensaver (RF-16 "Pré-visualizar"): composição real com a configuração atual. */
@Composable
fun PreviewScreen(
    settings: AppSettings,
    artworks: List<Artwork>,
    imageLoader: ImageLoader,
) {
    var slide by remember { mutableStateOf(SlideshowState()) }
    LaunchedEffect(artworks, settings) {
        val controller = SlideshowController({ settings }, { artworks.size })
        val start = SystemClock.uptimeMillis()
        while (currentCoroutineContext().isActive) {
            controller.update(SystemClock.uptimeMillis() - start)
            slide = controller.state
            delay(100L)
        }
    }
    DreamScene(settings = settings, slide = slide, artworks = artworks, imageLoader = imageLoader)
}
