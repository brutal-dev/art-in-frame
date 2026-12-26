package dev.brutal.artinframe.dream

import android.os.SystemClock
import android.service.dreams.DreamService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import dev.brutal.artinframe.data.CatalogRepository
import dev.brutal.artinframe.data.ImageLoaderFactory
import dev.brutal.artinframe.data.SettingsRepository
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.SelectionPolicy
import dev.brutal.artinframe.domain.SlideshowController
import dev.brutal.artinframe.domain.SlideshowState
import dev.brutal.artinframe.ui.dream.DreamScene
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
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
class ArtDreamService : DreamService() {
    private data class DreamUi(
        val settings: AppSettings = AppSettings(),
        val artworks: List<Artwork> = emptyList(),
        val slide: SlideshowState = SlideshowState(),
    )

    private var ui by mutableStateOf(DreamUi())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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
            DreamScene(
                settings = ui.settings,
                slide = ui.slide,
                artworks = ui.artworks,
                imageLoader = imageLoader,
            )
        }
        setContentView(view)
    }

    override fun onDetachedFromWindow() {
        scope.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        /** Tick do loop do slideshow: crossfade de 1,5 s => ~15 passos por transição. */
        const val SLIDE_TICK_MS = 100L
    }
}
