package dev.brutal.artinframe.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.brutal.artinframe.R
import dev.brutal.artinframe.data.CatalogRepository
import dev.brutal.artinframe.data.ImageLoaderFactory
import dev.brutal.artinframe.data.SettingsRepository
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.DreamDialogPolicy
import dev.brutal.artinframe.domain.SelectionPolicy
import dev.brutal.artinframe.domain.UiLanguage
import dev.brutal.artinframe.dream.ArtDreamService
import dev.brutal.artinframe.ui.components.AifDialog
import dev.brutal.artinframe.ui.screens.AifScreen
import dev.brutal.artinframe.ui.screens.AifSurface
import dev.brutal.artinframe.ui.screens.HomeScreen
import dev.brutal.artinframe.ui.screens.HubScreen
import dev.brutal.artinframe.ui.screens.PreviewScreen
import dev.brutal.artinframe.ui.screens.SubmenuScreen
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * RF-16/RF-14/RF-15: fluxo do app — home → hub → 4 submenus, preview in-app do screensaver
 * e persistência via [SettingsRepository] (DataStore). O locale da interface segue
 * [UiLanguage] (seleção manual; fallback do sistema quando o valor persistido falta).
 * "Pré-visualizar screensaver" dispara a composição real in-app (a API pública não permite
 * iniciar o DreamService diretamente; a dica da home orienta a habilitação no sistema).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsRepo = SettingsRepository.fromContext(this)
        val imageLoader = ImageLoaderFactory.create(this)
        // Catálogo embutido (Starter Pack); o CDN remoto entra na Etapa 8 (RF-10).
        val embedded =
            runCatching {
                assets.open("starter-pack/catalog.json").bufferedReader().use { it.readText() }
            }.getOrNull()
        val catalog: List<Artwork> =
            when (val result = CatalogRepository().resolve(null, embedded)) {
                is CatalogRepository.LoadResult.Remote -> result.artworks
                is CatalogRepository.LoadResult.Embedded -> result.artworks
                CatalogRepository.LoadResult.Unavailable -> emptyList()
            }
        setContent {
            var screen by remember { mutableStateOf(AifScreen.HOME) }
            var settings by remember { mutableStateOf(AppSettings()) }
            var dreamDialog by remember { mutableStateOf(false) }
            // R64: índice do card do hub com foco — ao voltar de um submenu restaura o
            // último acessado (não reseta para o 1º); na 1ª abertura vale 0 (Moldura).
            var hubFocusIndex by remember { mutableStateOf(0) }
            // Rodada 57 (D3): redirecionamento para a ativação do screensaver do sistema.
            // Firmware sem tela de screensaver (evidência tvbox G1: DREAM_SETTINGS não resolve)
            // recebe orientação in-app com best effort de abrir as configurações.
            val openDream: () -> Unit = {
                val std = Intent(Settings.ACTION_DREAM_SETTINGS)
                if (packageManager.queryIntentActivities(std, 0).isNotEmpty()) {
                    startActivity(std)
                } else {
                    dreamDialog = true
                }
            }
            // Rodada 91 (correção de bug): o diálogo de orientação fecha sozinho — (a) quando
            // o dream nosso inicia ([ArtDreamService.dreaming]) ou (b) quando o usuário volta
            // ao app depois de tê-lo deixado (ON_STOP → ON_RESUME, [DreamDialogPolicy]) —
            // independentemente do caminho usado para chegar às opções (botão do diálogo,
            // HOME do controle remoto ou hint da home). A API pública do SDK não expõe a
            // leitura do dream selecionado (os stubs trazem apenas DreamService;
            // IDreamManager é system-only).
            LaunchedEffect(Unit) {
                launch {
                    ArtDreamService.dreaming.collect { active ->
                        if (active) dreamDialog = false
                    }
                }
            }
            val dialogPolicy = remember { DreamDialogPolicy() }
            val settingsResumeObserver =
                remember {
                    LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> dialogPolicy.onStopped()
                            Lifecycle.Event.ON_RESUME ->
                                if (dialogPolicy.onResumed()) dreamDialog = false
                            else -> Unit
                        }
                    }
                }
            DisposableEffect(settingsResumeObserver) {
                lifecycle.addObserver(settingsResumeObserver)
                onDispose { lifecycle.removeObserver(settingsResumeObserver) }
            }
            LaunchedEffect(Unit) {
                settingsRepo.settings.collect { settings = it }
            }
            val scope = rememberCoroutineScope()
            val update: (AppSettings) -> Unit = { next -> scope.launch { settingsRepo.update { next } } }
            // RN-07: período sem obras no acervo cai em "Todas" (nunca abertura vazia);
            // o filtro efetivo também guia os chips do submenu Obra.
            val effectiveWorkType =
                remember(catalog, settings.workType) {
                    SelectionPolicy.effectiveFilter(catalog, settings.workType)
                }
            val artworks =
                remember(catalog, effectiveWorkType) {
                    SelectionPolicy.filter(catalog, effectiveWorkType)
                }
            val localized = remember(settings.language) { this.localizedContext(settings.language) }
            CompositionLocalProvider(LocalContext provides localized) {
                AifSurface {
                    when (screen) {
                        AifScreen.HOME ->
                            HomeScreen(
                                settings = settings,
                                artworks = catalog,
                                imageLoader = imageLoader,
                                onOpenSettings = { screen = AifScreen.HUB },
                                onPreview = { screen = AifScreen.PREVIEW },
                                onOpenDream = openDream,
                            )
                        AifScreen.HUB ->
                            HubScreen(
                                onOpen = { screen = it },
                                onBack = { screen = AifScreen.HOME },
                                focusIndex = hubFocusIndex,
                                onFocusIndex = { hubFocusIndex = it },
                            )
                        AifScreen.PREVIEW -> PreviewScreen(settings = settings, artworks = artworks, imageLoader = imageLoader)
                        else ->
                            SubmenuScreen(
                                screen = screen,
                                settings = settings,
                                catalog = catalog,
                                effectiveWorkType = effectiveWorkType,
                                onUpdate = update,
                                onBack = { screen = AifScreen.HUB },
                            )
                    }
                    if (dreamDialog) {
                        // Rodada 60 (R60-2): diálogo no padrão do app (card escuro, Lora/
                        // Playfair, botões focáveis) — o AlertDialog Material fugia do design
                        // (feedback do usuário: "aparência totalmente diferente do padrão").
                        AifDialog(
                            title = stringResource(R.string.dream_dialog_title),
                            message = stringResource(R.string.dream_dialog_message),
                            confirmText = stringResource(R.string.dream_dialog_open),
                            dismissText = stringResource(R.string.dream_dialog_close),
                            onConfirm = {
                                // Rodada 91: NÃO fecha aqui — o diálogo permanece para o
                                // auto-fecho no retorno ao app ([DreamDialogPolicy]) ou no
                                // início do dream.
                                val s = Intent(Settings.ACTION_SETTINGS)
                                if (packageManager.queryIntentActivities(s, 0).isNotEmpty()) {
                                    startActivity(s)
                                }
                            },
                            onDismiss = { dreamDialog = false },
                        )
                    }
                    // TV-DB: BACK em preview/hub volta à home; em submenu volta ao hub.
                    BackHandler(enabled = screen != AifScreen.HOME) {
                        screen =
                            if (screen == AifScreen.HUB || screen == AifScreen.PREVIEW) {
                                AifScreen.HOME
                            } else {
                                AifScreen.HUB
                            }
                    }
                    // Rodada 60: BACK fecha o diálogo primeiro (só ativo sobre a home).
                    BackHandler(enabled = dreamDialog) { dreamDialog = false }
                }
            }
        }
    }
}

/** Locale da interface (RF-15): pt-BR / en / es sobre a configuração do sistema. */
private fun Activity.localizedContext(language: UiLanguage): Context {
    val locale =
        when (language) {
            UiLanguage.PT_BR -> Locale.forLanguageTag("pt-BR")
            UiLanguage.EN -> Locale.ENGLISH
            UiLanguage.ES -> Locale.forLanguageTag("es")
        }
    val config = Configuration(resources.configuration)
    config.setLocales(LocaleList(locale))
    return createConfigurationContext(config)
}
