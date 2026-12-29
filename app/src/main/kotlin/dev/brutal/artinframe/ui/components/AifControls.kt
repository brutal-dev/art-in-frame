package dev.brutal.artinframe.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import dev.brutal.artinframe.R
import dev.brutal.artinframe.ui.theme.AifColors
import dev.brutal.artinframe.ui.theme.AifRadii
import dev.brutal.artinframe.ui.theme.LocalAifType
import dev.brutal.artinframe.ui.theme.aif
import kotlinx.coroutines.delay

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
                    2.aif,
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
                .then(if (!checked) Modifier.border(1.aif, AifColors.borderControl, CircleShape) else Modifier),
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
    heightDesignPx: Int = 96,
    enabled: Boolean = true,
    initialFocus: Boolean = false,
    restoreId: Int = -1,
    onCycle: ((direction: Int) -> Unit)? = null,
    onCenter: (() -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val textAlpha = if (enabled) 1f else 0.4f
    val focusRequester = remember { FocusRequester() }
    // Rodada 61: foco inicial (a primeira row recebe foco ao entrar — o 1º OK já ativa, em
    // vez de o 1º press ser consumido pelo foco-search) + restauração de posição ao voltar.
    // R64: retry até o foco ser OBSERVADO (focused), não até requestFocus() retornar true.
    LaunchedEffect(Unit) {
        if (!initialFocus || !enabled) return@LaunchedEffect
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
    Box(
        modifier =
            modifier
                // R64: focusRequester ANTES do focusTarget — senão o requestFocus() não
                // encontra o alvo e o foco inicial falha (mesmo motivo do HubCard).
                .then(if (enabled && initialFocus) Modifier.focusRequester(focusRequester) else Modifier)
                .fillMaxWidth()
                .height(heightDesignPx.aif)
                .clip(RoundedCornerShape(AifRadii.card.aif))
                // Rodada 60 (R60-1): foco D-pad visível — fundo elevado + anel accent 3 px de
                // design (antes 3.dp = 6 px físicos e sem lift; foco era sutil demais).
                .background(if (focused && enabled) AifColors.cardLift else AifColors.card)
                .border(
                    width = 3.aif,
                    color = if (focused && enabled) AifColors.accent else Color.Transparent,
                    shape = RoundedCornerShape(AifRadii.card.aif),
                )
                // R64: observador único de foco ANTES do alvo (D-13r3); foco único via
                // focusTarget (a row não tem clickable).
                .onFocusChanged { focusState ->
                    focused = focusState.isFocused
                }.then(if (enabled) Modifier.focusTarget() else Modifier)
                .onPreviewKeyEvent { event ->
                    // R96 (bug do usuário: o switch do passepartout "não funcionava" — o
                    // alvo de foco é a row e o OK nela não fazia nada; o switch minúsculo
                    // era o único alvo do toggle). Modelo TV do app: a row é o alvo e o
                    // OK ativa — onCenter liga o toggle da linha; left/right ciclam os
                    // chips quando a row tem onCycle.
                    if (!enabled) {
                        false
                    } else {
                        when {
                            onCycle != null &&
                                event.type == KeyEventType.KeyDown &&
                                (event.key == Key.DirectionLeft || event.key == Key.DirectionRight) -> {
                                onCycle(if (event.key == Key.DirectionLeft) -1 else 1)
                                true
                            }
                            onCenter != null &&
                                event.type == KeyEventType.KeyUp &&
                                (event.key == Key.DirectionCenter || event.key == Key.Enter) -> {
                                onCenter()
                                true
                            }
                            else -> false
                        }
                    }
                }.padding(horizontal = 24.aif),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                // Rodada 61: padding fixo — a row padrão (96 px) comporta title+sublabel da
                // tipografia 2ª passada (~64 px) sem estourar (textos "quebrados" em
                // Tela/Obra/Sistema com a row de 80 px).
                .padding(vertical = 12.aif),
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
    initialFocus: Boolean = false,
    restoreId: Int = -1,
    onFocused: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // Rodada 61: foco inicial no 1º card (o 1º OK já abre) + restauração ao voltar.
    // R64: retry até o foco ser OBSERVADO (focused), não até requestFocus() retornar true.
    LaunchedEffect(Unit) {
        if (!initialFocus) return@LaunchedEffect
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
    Column(
        modifier =
            modifier
                // R64: focusRequester ANTES do focusTarget — o requester procura o alvo nos
                // modifiers internos ("down the hierarchy"); depois do alvo ele não o
                // encontra e requestFocus() falha em silêncio (era o foco inicial do hub
                // que não pouava). Mesma ordem do HomeCta e do tv-screen-control.
                .then(if (initialFocus) Modifier.focusRequester(focusRequester) else Modifier)
                // Rodada 60 (R60-1): foco D-pad visível — scale imediato (sem animação:
                // feedback instantâneo) + fundo elevado + anel accent 3 px de design.
                .graphicsLayer {
                    val s = if (focused) 1.03f else 1f
                    scaleX = s
                    scaleY = s
                }.size(400.aif, 220.aif)
                .clip(RoundedCornerShape(AifRadii.card.aif))
                .background(if (focused) AifColors.cardLift else AifColors.card)
                .border(
                    width = if (focused) 3.aif else 2.aif,
                    color = if (focused) AifColors.accent else AifColors.borderSubtle,
                    shape = RoundedCornerShape(AifRadii.card.aif),
                )
                // R64: observador único de foco ANTES do alvo; foco único via focusTarget —
                // SEM clickable (clickable + alvo cria DOIS alvos de foco e a busca D-pad
                // quebrava na tvbox). OK tratado no onPreviewKeyEvent abaixo.
                .onFocusChanged { focusState ->
                    focused = focusState.isFocused
                    // R64: reporta ao hub qual card focou (restauração ao voltar de submenu).
                    onFocused?.invoke(focusState.isFocused)
                }.focusTarget()
                .onPreviewKeyEvent { e ->
                    when {
                        (e.key == Key.DirectionCenter || e.key == Key.Enter) && e.type == KeyEventType.KeyUp -> {
                            onClick()
                            true
                        }
                        else -> false
                    }
                },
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
                // Rodada 60 (R60-1): foco D-pad visível — fundo elevado + anel accent 3 px.
                .background(if (focused) AifColors.cardLift else Color.Transparent)
                .border(
                    if (focused) 3.aif else 2.aif,
                    if (focused) AifColors.accent else AifColors.borderControl,
                    RoundedCornerShape(AifRadii.card.aif),
                )
                // R64: observador único de foco ANTES do alvo; foco único via focusTarget —
                // SEM clickable (dois alvos de foco quebram a busca D-pad). OK no onPreviewKeyEvent.
                .onFocusChanged { focusState -> focused = focusState.isFocused }
                .focusTarget()
                .onPreviewKeyEvent { e ->
                    when {
                        (e.key == Key.DirectionCenter || e.key == Key.Enter) && e.type == KeyEventType.KeyUp -> {
                            onClick()
                            true
                        }
                        else -> false
                    }
                }.padding(horizontal = 16.aif, vertical = 12.aif),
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
 * Rodada 60 (R60-2): diálogo no padrão do app — card escuro com borda, tipografia Lora/
 * Playfair e botões focáveis com anel de foco — substituindo o AlertDialog Material (aparência
 * fora do design, feedback do usuário). Backdrop com clique fecha; focus inicial no botão
 * primário; largura 680 px de design.
 */
@Composable
fun AifDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AifColors.page.copy(alpha = 0.72f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(680.aif)
                .clip(RoundedCornerShape(AifRadii.card.aif))
                .background(AifColors.card)
                .border(2.aif, AifColors.accent, RoundedCornerShape(AifRadii.card.aif))
                .padding(40.aif),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.aif),
        ) {
            Text(title, style = LocalAifType.current.cardTitle, textAlign = TextAlign.Center)
            Text(message, style = LocalAifType.current.sublabel, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(16.aif)) {
                DialogButton(text = confirmText, primary = true, onClick = onConfirm)
                DialogButton(text = dismissText, primary = false, onClick = onDismiss)
            }
        }
    }
}

/** Botão de diálogo (fill dourado = primário; escuro com borda = secundário) com foco D-pad. */
@Composable
private fun DialogButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // Focus inicial no primário (retry: requestFocus falha antes do primeiro layout).
    // R64: retry até o foco ser OBSERVADO (focused), não até requestFocus() retornar true.
    LaunchedEffect(Unit) {
        if (!primary) return@LaunchedEffect
        repeat(60) {
            if (focused) return@LaunchedEffect
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
                // nó ainda não anexado (layout pendente): tenta de novo no próximo tick
            }
            delay(50)
        }
    }
    Box(
        Modifier
            .focusRequester(focusRequester)
            // R64: observador único de foco ANTES do alvo; foco único via focusTarget —
            // SEM clickable (dois alvos de foco quebram a busca D-pad). OK no onPreviewKeyEvent.
            .onFocusChanged { focused = it.isFocused }
            .focusTarget()
            .graphicsLayer {
                val s = if (focused) 1.04f else 1f
                scaleX = s
                scaleY = s
            }.clip(RoundedCornerShape(AifRadii.control.aif))
            .background(
                if (primary) {
                    AifColors.accentLift
                } else if (focused) {
                    AifColors.cardLift
                } else {
                    Color.Transparent
                },
            ).border(
                if (focused) 3.aif else 2.aif,
                when {
                    focused && primary -> AifColors.onPrimary
                    focused -> AifColors.accent
                    primary -> Color.Transparent
                    else -> AifColors.borderControl
                },
                RoundedCornerShape(AifRadii.control.aif),
            ).onPreviewKeyEvent { e ->
                when {
                    (e.key == Key.DirectionCenter || e.key == Key.Enter) && e.type == KeyEventType.KeyUp -> {
                        onClick()
                        true
                    }
                    else -> false
                }
            }.padding(horizontal = 28.aif, vertical = 14.aif),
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
