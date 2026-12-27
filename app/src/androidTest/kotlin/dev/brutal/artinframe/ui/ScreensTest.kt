package dev.brutal.artinframe.ui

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
import dev.brutal.artinframe.domain.ImageUrls
import dev.brutal.artinframe.domain.License
import dev.brutal.artinframe.domain.Period
import dev.brutal.artinframe.domain.WorkTypeFilter
import dev.brutal.artinframe.ui.screens.AifScreen
import dev.brutal.artinframe.ui.screens.AifSurface
import dev.brutal.artinframe.ui.screens.HomeScreen
import dev.brutal.artinframe.ui.screens.HubScreen
import dev.brutal.artinframe.ui.screens.SubmenuScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Smoke de componentes (Etapa 5, matrix §6: connectedAndroidTest em TV): cada tela compõe
 * e exibe os rótulos verbatim do protótipo. Os rótulos são lidos do contexto alvo (mesmo
 * locale que a tela resolve), então o teste é robusto ao locale do dispositivo. O E2E
 * completo (navegação D-pad, foco, persistência, preview) fica para a Etapa 6 (QA).
 */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun homeComposesWithBrandAndCtas() {
        val imageLoader = ImageLoaderFactory.create(context)
        composeTestRule.setContent {
            AifSurface {
                HomeScreen(
                    settings = AppSettings(),
                    artworks = emptyList(),
                    imageLoader = imageLoader,
                    onOpenSettings = {},
                    onPreview = {},
                    onOpenDream = {},
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.app_name)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.home_cta_settings)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.home_cta_preview)).assertIsDisplayed()
    }

    @Test
    fun hubComposesWithFourThemes() {
        composeTestRule.setContent {
            AifSurface {
                HubScreen(onOpen = {}, onBack = {})
            }
        }
        listOf(
            R.string.card_moldura,
            R.string.card_tela,
            R.string.card_obra,
            R.string.card_sistema,
        ).forEach { res ->
            composeTestRule.onNodeWithText(context.getString(res)).assertIsDisplayed()
        }
    }

    @Test
    fun molduraSubmenuComposesWithRows() {
        composeTestRule.setContent {
            AifSurface {
                SubmenuScreen(
                    screen = AifScreen.MOLDURA,
                    settings = AppSettings(),
                    catalog = emptyList(),
                    effectiveWorkType = WorkTypeFilter.TODAS_ALEATORIO,
                    onUpdate = {},
                    onBack = {},
                )
            }
        }
        // Row "Passepartout" (largura) + sublabel da row "Moldura" — rótulos únicos do protótipo.
        composeTestRule.onNodeWithText(context.getString(R.string.row_pp_label)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.row_moldura_sub)).assertIsDisplayed()
    }

    /**
     * RF-14 + RN-07 (bug da abertura vazia): períodos sem obras no acervo ficam
     * desabilitados (click não altera a seleção); períodos com obras seguem clicáveis.
     */
    @Test
    fun obraSubmenuDesabilitaPeriodosSemObras() {
        var last: AppSettings? = null
        val romantico =
            Artwork(
                id = "t-rom",
                title = "Obra teste",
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
        composeTestRule.setContent {
            AifSurface {
                SubmenuScreen(
                    screen = AifScreen.OBRA,
                    settings = AppSettings(),
                    catalog = listOf(romantico),
                    effectiveWorkType = WorkTypeFilter.TODAS_ALEATORIO,
                    onUpdate = { last = it },
                    onBack = {},
                )
            }
        }
        // Barroco sem obras no acervo: click não pode alterar a seleção.
        composeTestRule.onNodeWithText(context.getString(R.string.tipo_barroco)).performClick()
        composeTestRule.runOnIdle { assertEquals(null, last) }
        // Romantismo tem obras: click seleciona.
        composeTestRule.onNodeWithText(context.getString(R.string.tipo_romantismo)).performClick()
        composeTestRule.runOnIdle { assertEquals(WorkTypeFilter.ROMANTISMO, last?.workType) }
    }
}
