package dev.brutal.artinframe.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * E2E de navegação (RF-14/RF-16, RNF-08): home → hub → submenu → voltar, replicando a
 * fiação do [MainActivity]. R64: os componentes de navegação trocaram clique por D-pad
 * (focusTarget + onPreviewKeyEvent — OK ativa, esquerda/direita cicla a row); o teste
 * injeta os keyevents via [performKeyInput] (injeção interna da árvore Compose, o mesmo
 * caminho de dispatch de um controle real) em vez de performClick — que já não existe
 * nos cabos de navegação. A injeção EXTERNA de keyevents (adb input) segue não-confiável
 * (ver `docs/06-testes.md`); a interna é determinística. Miniaturas de estilo continuam
 * com clique direto (complementa o ciclo D-pad da row).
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

    // --- Injeção de D-pad (mesmo caminho de dispatch de um controle real) ---

    /** OK (D-pad center) — os componentes ativam no KeyUp. */
    private fun okKey(anchor: String) {
        composeTestRule.onNodeWithText(anchor).performKeyInput {
            keyDown(Key.DirectionCenter)
            keyUp(Key.DirectionCenter)
        }
    }

    private fun downKey(anchor: String) {
        composeTestRule.onNodeWithText(anchor).performKeyInput {
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
        }
    }

    private fun rightKey(anchor: String) {
        composeTestRule.onNodeWithText(anchor).performKeyInput {
            keyDown(Key.DirectionRight)
            keyUp(Key.DirectionRight)
        }
    }

    private fun waitScreen(textRes: Int) {
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithText(context.getString(textRes)).assertIsDisplayed()
            }.isSuccess
        }
    }

    /**
     * Navegação home → hub → voltar por D-pad: o 1º CTA recebe foco inicial (retry até
     * o foco pousar — o mainClock auto-advance do teste roda o loop), OK abre o hub; no
     * hub o 1º card foca e DOWN desce ao "Voltar" (único foco abaixo dos cards), OK
     * volta à home. Cobre os cabos de RF-14/RF-16 + o mecanismo OK/KeyUp do R64.
     */
    @Test
    fun navegacao_home_hub_voltar() {
        rewire()
        // initialFocus do CTA "Configurações" (auto-advance roda o retry até o foco pousar).
        composeTestRule.waitForIdle()
        okKey(context.getString(R.string.home_cta_settings))
        waitScreen(R.string.card_moldura)
        // Hub: initialFocus no 1º card; DOWN desce ao Voltar; OK volta à home.
        composeTestRule.waitForIdle()
        downKey(context.getString(R.string.card_moldura))
        composeTestRule.waitForIdle()
        okKey(context.getString(R.string.back))
        waitScreen(R.string.home_cta_settings)
    }

    /**
     * Submenu Moldura: clique na miniatura "Sem moldura" altera o estilo (cabo onUpdate,
     * miniaturas mantêm clique direto); D-pad direita na row focada cicla o estilo
     * (mecanismo onCycle do R64 — KeyDown); DOWN×2 + OK no Voltar volta ao hub
     * (a tela Moldura tem 2 rows — geometria estável do protótipo).
     */
    @Test
    fun navegacao_submenu_estilo_ciclo_e_voltar() {
        currentScreen = AifScreen.MOLDURA
        rewire()
        waitScreen(R.string.row_moldura_sub)
        composeTestRule.waitForIdle() // initialFocus da 1ª row (estilo).
        // Clique na miniatura "Sem moldura" (cabo direto, complementa o ciclo D-pad).
        composeTestRule.onNodeWithText(context.getString(R.string.thumb_sem_moldura)).performClick()
        composeTestRule.runOnIdle {
            assertEquals(FrameStyle.SEM_MOLDURA, currentSettings.frameStyle)
        }
        // D-pad direita na row focada: cicla para o próximo estilo (KeyDown em onCycle).
        val before = currentSettings.frameStyle
        rightKey(context.getString(R.string.row_moldura_sub))
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            assertNotEquals(before, currentSettings.frameStyle)
        }
        // Voltar: 2 rows na tela → DOWN DOWN ao "Voltar" + OK volta ao hub.
        downKey(context.getString(R.string.row_moldura_sub))
        composeTestRule.waitForIdle()
        downKey(context.getString(R.string.row_pp_sub))
        composeTestRule.waitForIdle()
        okKey(context.getString(R.string.back))
        waitScreen(R.string.hub_title)
    }
}
