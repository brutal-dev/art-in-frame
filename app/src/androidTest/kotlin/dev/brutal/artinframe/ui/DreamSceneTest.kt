package dev.brutal.artinframe.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.brutal.artinframe.data.ImageLoaderFactory
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.ImageUrls
import dev.brutal.artinframe.domain.License
import dev.brutal.artinframe.domain.Period
import dev.brutal.artinframe.domain.SlideshowState
import dev.brutal.artinframe.ui.dream.DreamScene
import dev.brutal.artinframe.ui.screens.AifSurface
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * RF-04 (legenda discreta, rodadas 45–51): a legenda aparece enquanto o timer da obra está
 * ativo (`SlideshowState.captionVisible`, controlado por [dev.brutal.artinframe.domain.SlideshowController])
 * e some quando a opção "ocultar permanentemente" desliga o cartão. Rótulos de conteúdo são
 * metadados do acervo (não localizados — RN-05).
 */
@RunWith(AndroidJUnit4::class)
class DreamSceneTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun obra() =
        Artwork(
            id = "t-temeraire",
            title = "The Fighting Temeraire",
            artist = "J. M. W. Turner",
            year = 1839,
            museum = "National Gallery, Londres",
            period = Period.ROMANTISMO,
            license = License.PD,
            attribution = "PD",
            aspectRatio = 1.35,
            images = ImageUrls(p720 = "res:starter_temeraire"),
            source = "test",
        )

    private val caption = "The Fighting Temeraire · J. M. W. Turner · 1839 · National Gallery, Londres"

    @Test
    fun legenda_exibida_enquanto_timer_ativo() {
        val imageLoader = ImageLoaderFactory.create(context)
        composeTestRule.setContent {
            AifSurface {
                DreamScene(
                    settings = AppSettings(),
                    slide = SlideshowState(captionVisible = true),
                    artworks = listOf(obra()),
                    imageLoader = imageLoader,
                )
            }
        }
        composeTestRule.onNodeWithText(caption).assertIsDisplayed()
    }

    @Test
    fun legenda_oculta_com_cartao_desligado() {
        val imageLoader = ImageLoaderFactory.create(context)
        composeTestRule.setContent {
            AifSurface {
                DreamScene(
                    settings = AppSettings(),
                    slide = SlideshowState(captionVisible = false),
                    artworks = listOf(obra()),
                    imageLoader = imageLoader,
                )
            }
        }
        composeTestRule.onNodeWithText(caption).assertDoesNotExist()
    }
}
