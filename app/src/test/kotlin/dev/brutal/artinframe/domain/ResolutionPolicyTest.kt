package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** RF-09: teto de resolução + seleção do maior tier disponível abaixo do teto. */
class ResolutionPolicyTest {
    @Test
    fun automatico_usa_nativa_com_teto_2160p() {
        // teto em largura px: 3840 = 2160p (RF-09 "teto de 4K")
        assertEquals(3840, ResolutionPolicy.capPx(ResolutionMode.AUTOMATICO, 3840))
        assertEquals(1920, ResolutionPolicy.capPx(ResolutionMode.AUTOMATICO, 1920))
        assertEquals(1280, ResolutionPolicy.capPx(ResolutionMode.AUTOMATICO, 1280))
    }

    @Test
    fun modos_forcados_fixam_teto() {
        assertEquals(1280, ResolutionPolicy.capPx(ResolutionMode.P720, 3840))
        assertEquals(1920, ResolutionPolicy.capPx(ResolutionMode.P1080, 3840))
        assertEquals(3840, ResolutionPolicy.capPx(ResolutionMode.P2160, 1280))
    }

    @Test
    fun tier_selecao_maior_abaixo_do_teto() {
        assertEquals(3840, ResolutionPolicy.selectTierFor(ResolutionMode.AUTOMATICO, 3840))
        assertEquals(1920, ResolutionPolicy.selectTierFor(ResolutionMode.AUTOMATICO, 1920))
        assertEquals(1280, ResolutionPolicy.selectTierFor(ResolutionMode.AUTOMATICO, 1280))
        assertEquals(1920, ResolutionPolicy.selectTierFor(ResolutionMode.P1080, 3840))
        assertEquals(3840, ResolutionPolicy.selectTierFor(ResolutionMode.P2160, 1280))
    }

    @Test
    fun url_seleciona_maior_tier_disponivel_abaixo_do_teto() {
        val obra =
            Artwork(
                id = "x",
                title = "X",
                artist = "A",
                year = 1800,
                museum = "M",
                period = Period.ROMANTISMO,
                license = License.PD,
                attribution = "PD",
                aspectRatio = 1.6,
                images = ImageUrls(p720 = "u720", p1080 = "u1080"),
                source = "test",
            )
        assertEquals("u1080", obra.imageUrlFor(3840)) // sem 2160 no acervo → 1080 (RF-09)
        assertEquals("u1080", obra.imageUrlFor(1920))
        assertEquals("u720", obra.imageUrlFor(1280))
        val so720 = obra.copy(images = ImageUrls(p720 = "u720"))
        assertEquals("u720", so720.imageUrlFor(3840))
    }

    @Test
    fun dims_de_decode_16x9_por_tier() {
        // RNF-01: downsample ao teto do tier (16:9).
        assertEquals(1280, ResolutionPolicy.tierWidthPx(ResolutionPolicy.TIER_720))
        assertEquals(720, ResolutionPolicy.tierHeightPx(ResolutionPolicy.TIER_720))
        assertEquals(1920, ResolutionPolicy.tierWidthPx(ResolutionPolicy.selectTier(1920)))
        assertEquals(1080, ResolutionPolicy.tierHeightPx(ResolutionPolicy.selectTier(1920)))
        assertEquals(3840, ResolutionPolicy.tierWidthPx(ResolutionPolicy.selectTier(3840)))
        assertEquals(2160, ResolutionPolicy.tierHeightPx(ResolutionPolicy.selectTier(3840)))
        // tier desconhecido cai no menor (720p), sem erro visível (RN-07).
        assertEquals(1280, ResolutionPolicy.tierWidthPx(0))
    }
}
