package dev.brutal.artinframe.dream

import android.os.SystemClock
import android.service.dreams.DreamService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.runtime.R
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import coil3.ImageLoader
import dev.brutal.artinframe.data.CatalogRepository
import dev.brutal.artinframe.data.ImageLoaderFactory
import dev.brutal.artinframe.data.SettingsRepository
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.SelectionPolicy
import dev.brutal.artinframe.domain.SlideshowController
import dev.brutal.artinframe.domain.SlideshowState
import dev.brutal.artinframe.ui.dream.DreamScene
import dev.brutal.artinframe.ui.screens.AifSurface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * RF-01: screensaver de sistema. Slice F4 (Etapa 5): a composição completa (obra + moldura
 * + passepartout + preset + crossfade + pixel shift + escurecimento gradual) vive em
 * [DreamScene]; o F1 trazia apenas placeholder.
 *
 * Fluxo D (docs/02-ux-ui.md §3): as alterações persistem e aplicam na próxima execução do
 * dream — as preferências são lidas uma vez no início ([SettingsRepository.settings]).
 * RN-06: o sistema encerra o dream a qualquer pressionar de botão (`isInteractive = false`).
 */
class ArtDreamService :
    DreamService(),
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {
    private data class DreamUi(
        val settings: AppSettings = AppSettings(),
        val artworks: List<Artwork> = emptyList(),
        val slide: SlideshowState = SlideshowState(),
    )

    private var ui by mutableStateOf(DreamUi())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * Rodada 91 (bug do usuário: "Começar agora" não inicia o screensaver — o dream
     * crashava na composição do ComposeView): a janela do `DreamActivity` não carrega os
     * owners da view tree, e o compose-ui aborta sem eles (`ViewTreeLifecycleOwner not
     * found` e `doesn't propagate ViewTreeSavedStateRegistryOwner`). O serviço passa a ser
     * dono dos três owners que o ComposeView exige (receita padrão de Compose em Service):
     * [dreamLifecycle] é dirigido a RESUMED no attach e rebaixado a CREATED no detach;
     * o registry de estado salvo vem do [SavedStateRegistryController] (a ctor pública de
     * [SavedStateRegistry] exige o impl internal); os tags são gravados no próprio view
     * (findViewTree* checa o view primeiro — o walk de `androidx.core.viewtree.ViewTree`
     * nunca roda, inexistente no core 1.13.1 do projeto).
     */
    private val dreamLifecycle = LifecycleRegistry(this)

    override val lifecycle: Lifecycle
        get() = dreamLifecycle

    private val dreamSavedStateController = SavedStateRegistryController.create(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = dreamSavedStateController.savedStateRegistry

    private val dreamViewModelStore = ViewModelStore()

    override val viewModelStore: ViewModelStore
        get() = dreamViewModelStore

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        dreaming.value = true
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        dreaming.value = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isFullscreen = true
        isInteractive = false
        val settingsRepo = SettingsRepository.fromContext(this)
        val imageLoader = ImageLoaderFactory.create(this)
        scope.launch {
            val settings = settingsRepo.settings.first()
            // RF-10: catálogo remoto (CDN) entra na Etapa 8 (publicação); por ora, a cópia
            // embutida (Starter Pack) é resolvida via CatalogRepository — nunca tela de erro.
            val embedded =
                withContext(Dispatchers.IO) {
                    runCatching {
                        assets.open("starter-pack/catalog.json").bufferedReader().use { it.readText() }
                    }.getOrNull()
                }
            val artworks =
                when (val result = CatalogRepository().resolve(null, embedded)) {
                    is CatalogRepository.LoadResult.Remote -> result.artworks
                    is CatalogRepository.LoadResult.Embedded -> result.artworks
                    CatalogRepository.LoadResult.Unavailable -> emptyList()
                }
            // RN-07: período sem obras no acervo cai em "Todas" (nunca abertura vazia).
            val filtered =
                SelectionPolicy.filter(
                    artworks,
                    SelectionPolicy.effectiveFilter(artworks, settings.workType),
                )
            val controller = SlideshowController({ settings }, { filtered.size })
            val start = SystemClock.uptimeMillis()
            ui = DreamUi(settings, filtered, controller.state)
            while (currentCoroutineContext().isActive) {
                controller.update(SystemClock.uptimeMillis() - start)
                ui = ui.copy(slide = controller.state)
                delay(SLIDE_TICK_MS)
            }
        }
        val view = ComposeView(this)
        view.setContent {
            ArtDreamContent(
                settings = ui.settings,
                slide = ui.slide,
                artworks = ui.artworks,
                imageLoader = imageLoader,
            )
        }
        // Rodada 91: owners da view tree + RESUMED antes do attach (ver KDoc de
        // [dreamLifecycle] — o compose-ui aborta sem eles; tags no próprio view).
        dreamLifecycle.currentState = Lifecycle.State.RESUMED
        view.setTag(R.id.view_tree_lifecycle_owner, this)
        view.setTag(androidx.savedstate.R.id.view_tree_saved_state_registry_owner, this)
        view.setTag(androidx.lifecycle.viewmodel.R.id.view_tree_view_model_store_owner, this)
        setContentView(view)
    }

    override fun onDetachedFromWindow() {
        scope.cancel()
        dreamLifecycle.currentState = Lifecycle.State.CREATED
        super.onDetachedFromWindow()
    }

    companion object {
        /**
         * Rodada 91: o dream está rodando agora? A UI usa para fechar o diálogo de
         * orientação assim que o Art in Frame vira o descanso de tela em execução.
         * (A API pública do SDK não expõe a leitura do dream selecionado — os stubs
         * trazem apenas [DreamService]; IDreamManager é system-only.)
         */
        val dreaming = MutableStateFlow(false)

        /** Tick do loop do slideshow: crossfade de 1,5 s => ~15 passos por transição. */
        private const val SLIDE_TICK_MS = 100L
    }
}

/**
 * Conteúdo Compose do dream (caminho de produção do [ArtDreamService]) — extraído para
 * alvo do teste de regressão `DreamSceneTest.legenda_dream_cabe_na_placa` (rodada 91).
 *
 * Rodada 91 (bug do usuário — legenda estourando a moldura): o dream compõe DENTRO de
 * [AifSurface], a mesma superfície de design da home/preview. Sem ela, [LocalAifType]
 * fica na escala default (1.0) enquanto a geometria escala por `altura_dp/1080` — em
 * telas com altura dp ≠ 1080 (densidade > mdpi, ex.: tvbox 1080p @ 320) a tipografia
 * dobra em relação à placa/moldura (legenda 61px numa placa de 44px) e o texto não cabe.
 */
@Composable
internal fun ArtDreamContent(
    settings: AppSettings,
    slide: SlideshowState,
    artworks: List<Artwork>,
    imageLoader: ImageLoader,
) {
    AifSurface {
        DreamScene(
            settings = settings,
            slide = slide,
            artworks = artworks,
            imageLoader = imageLoader,
        )
    }
}
