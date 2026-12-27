package dev.brutal.artinframe.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.brutal.artinframe.R
import dev.brutal.artinframe.data.ImageLoaderFactory
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.domain.ImageUrls
import dev.brutal.artinframe.domain.License
import dev.brutal.artinframe.domain.Period
import dev.brutal.artinframe.domain.SlideshowState
import dev.brutal.artinframe.ui.dream.DreamScene
import dev.brutal.artinframe.ui.screens.AifScreen
import dev.brutal.artinframe.ui.screens.AifSurface
import dev.brutal.artinframe.ui.screens.HomeScreen
import dev.brutal.artinframe.ui.screens.HubScreen
import dev.brutal.artinframe.ui.screens.SubmenuScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * E2E de navegação (RF-14/RF-16, RNF-08): home → hub → submenu → voltar, replicando a
 * fiação do [MainActivity] (sem DataStore) e acionando os cabos de navegação por clique
 * (semântica). Os keyevents D-pad em si não são injetados: a injeção neste emulador é
 * não-confiável (ver `docs/06-testes.md` — tentativas documentadas) e o D-pad fica coberto
 * por roteiro manual executado (§roteiros) + reautomação na Etapa 8 (CI/runner estável).
 */
@RunWith(AndroidJUnit4::class)
class NavigationE2eTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun obra() =
        Artwork(
            id = "t-e2e",
            title = "Obra E2E",
            artist = "Artista",
            year = 1800,
            museum = "Museu",
            period = Period.ROMANTISMO,
            license = License.PD,
            attribution = "PD",
            aspectRatio = 1.6,
            images = ImageUrls(p720 = "res:starter_temeraire"),
            source = "test",
        )

    // O estado de navegação vive fora do composition para o teste observar/acionar.
    private var currentScreen by mutableStateOf(AifScreen.HOME)
    private var currentSettings by mutableStateOf(AppSettings())

    private fun onNavigate(target: AifScreen) {
        currentScreen = target
    }

    private fun rewire() {
        composeTestRule.setContent {
            AifSurface {
                when (currentScreen) {
                    AifScreen.HOME ->
                        HomeScreen(
                            settings = currentSettings,
                            artworks = listOf(obra()),
                            imageLoader = ImageLoaderFactory.create(context),
                            onOpenSettings = { onNavigate(AifScreen.HUB) },
                            onPreview = { onNavigate(AifScreen.PREVIEW) },
                            onOpenDream = {},
                        )
                    AifScreen.HUB -> HubScreen(onOpen = { onNavigate(it) }, onBack = { onNavigate(AifScreen.HOME) })
                    AifScreen.PREVIEW ->
                        DreamScene(
                            settings = currentSettings,
                            slide = SlideshowState(),
                            artworks = listOf(obra()),
                            imageLoader = ImageLoaderFactory.create(context),
                        )
                    else ->
                        SubmenuScreen(
                            screen = currentScreen,
                            settings = currentSettings,
                            catalog = listOf(obra()),
                            effectiveWorkType = currentSettings.workType,
                            onUpdate = { currentSettings = it },
                            onBack = { onNavigate(AifScreen.HUB) },
                        )
                }
            }
        }
    }

    /**
     * Navegação home → hub → voltar por clique (semântica): cobre o fio de navegação
     * (callbacks de RF-14/RF-16) sem depender de injeção de keyevents — a injeção de D-pad
     * neste emulador é não-confiável (3 tentativas documentadas em `docs/06-testes.md`);
     * os keyevents D-pad em si ficam para o roteiro manual (`docs/06-testes.md` §roteiros)
     * e reautomação na Etapa 8 (CI/runner estável) ou dispositivo físico.
     */
    @Test
    fun navegacao_home_hub_voltar() {
        rewire()
        composeTestRule.onNodeWithText(context.getString(R.string.home_cta_settings)).performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithText(context.getString(R.string.card_moldura)).assertIsDisplayed()
            }.isSuccess
        }
        composeTestRule.onNodeWithText(context.getString(R.string.back)).performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithText(context.getString(R.string.home_cta_preview)).assertIsDisplayed()
            }.isSuccess
        }
    }

    /** Submenu: clique na miniatura altera o estilo (cabo de onUpdate) e Voltar volta ao hub. */
    @Test
    fun navegacao_submenu_estilo_e_voltar() {
        currentScreen = AifScreen.MOLDURA
        rewire()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithText(context.getString(R.string.row_moldura_sub)).assertIsDisplayed()
            }.isSuccess
        }
        // Clique na miniatura "Sem moldura" (1º estilo do ciclo).
        composeTestRule.onNodeWithText(context.getString(R.string.thumb_sem_moldura)).performClick()
        composeTestRule.runOnIdle {
            org.junit.Assert.assertEquals(FrameStyle.SEM_MOLDURA, currentSettings.frameStyle)
        }
        composeTestRule.onNodeWithText(context.getString(R.string.back)).performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithText(context.getString(R.string.hub_title)).assertIsDisplayed()
            }.isSuccess
        }
    }
}
