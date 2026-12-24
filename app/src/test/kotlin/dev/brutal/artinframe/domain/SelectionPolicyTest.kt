package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RF-02/RF-14: filtro por período + rotação aleatória sem repetir a obra anterior. */
class SelectionPolicyTest {

    private fun artwork(period: Period, id: String = "id-$period") = Artwork(
        id = id,
        title = "Obra $id",
        artist = "Artista",
        year = 1800,
        museum = "Museu",
        period = period,
        license = License.PD,
        attribution = "PD",
        aspectRatio = 1.6,
        images = ImageUrls(p720 = "u720"),
        source = "test",
    )

    @Test
    fun filtro_todas_retorna_tudo() {
        val list = listOf(
            artwork(Period.RENASCIMENTO, "a"),
            artwork(Period.BARROCO, "b"),
            artwork(Period.MODERNISMO, "c"),
        )
        assertEquals(list, SelectionPolicy.filter(list, WorkTypeFilter.TODAS_ALEATORIO))
    }

    @Test
    fun filtro_por_periodo_retorna_apenas_o_periodo() {
        val list = listOf(
            artwork(Period.RENASCIMENTO, "a"),
            artwork(Period.BARROCO, "b"),
            artwork(Period.BARROCO, "c"),
        )
        val bar = SelectionPolicy.filter(list, WorkTypeFilter.BARROCO)
        assertEquals(2, bar.size)
        assertTrue(bar.all { it.period == Period.BARROCO })
    }

    @Test
    fun proximo_indice_diferente_do_atual_quando_hai_opcoes() {
        assertEquals(1, SelectionPolicy.nextIndex(current = 0, count = 3, random = { 1 }))
        assertEquals(2, SelectionPolicy.nextIndex(current = 1, count = 3, random = { 2 }))
    }

    @Test
    fun random_degenerado_cai_no_indice_apos_o_guard() {
        // random constante igual ao atual: o guard (8 tentativas) devolve o candidato final
        assertEquals(1, SelectionPolicy.nextIndex(current = 1, count = 3, random = { 1 }))
    }

    @Test
    fun catalogo_unitario_sempre_indice_zero() {
        assertEquals(0, SelectionPolicy.nextIndex(current = 0, count = 1, random = { 5 }))
    }
}