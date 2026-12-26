package dev.brutal.artinframe.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RF-02/RF-14: filtro por período + rotação aleatória sem repetir a obra anterior. */
class SelectionPolicyTest {
    private fun artwork(
        period: Period,
        id: String = "id-$period",
    ) = Artwork(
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
        val list =
            listOf(
                artwork(Period.RENASCIMENTO, "a"),
                artwork(Period.BARROCO, "b"),
                artwork(Period.MODERNISMO, "c"),
            )
        assertEquals(list, SelectionPolicy.filter(list, WorkTypeFilter.TODAS_ALEATORIO))
    }

    @Test
    fun filtro_por_periodo_retorna_apenas_o_periodo() {
        val list =
            listOf(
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

    // --- Filtro sem obras no acervo (bug: abertura vazia / tela branca no preview) ---

    @Test
    fun hasWorks_marca_periodos_presentes_e_ausentes_no_acervo() {
        val list =
            listOf(
                artwork(Period.RENASCIMENTO, "a"),
                artwork(Period.ROMANTISMO, "b"),
                artwork(Period.ROMANTISMO, "c"),
            )
        assertTrue(SelectionPolicy.hasWorks(list, WorkTypeFilter.TODAS_ALEATORIO))
        assertTrue(SelectionPolicy.hasWorks(list, WorkTypeFilter.RENASCIMENTO))
        assertTrue(SelectionPolicy.hasWorks(list, WorkTypeFilter.ROMANTISMO))
        // Starter Pack não tem Barroco/Modernismo: chip deve ficar desabilitado.
        assertEquals(false, SelectionPolicy.hasWorks(list, WorkTypeFilter.BARROCO))
        assertEquals(false, SelectionPolicy.hasWorks(list, WorkTypeFilter.MODERNISMO))
        assertEquals(false, SelectionPolicy.hasWorks(emptyList(), WorkTypeFilter.TODAS_ALEATORIO))
    }

    @Test
    fun effectiveFilter_cai_em_todas_quando_periodo_selecionado_nao_tem_obras() {
        val list =
            listOf(
                artwork(Period.RENASCIMENTO, "a"),
                artwork(Period.ROMANTISMO, "b"),
            )
        assertEquals(
            WorkTypeFilter.TODAS_ALEATORIO,
            SelectionPolicy.effectiveFilter(list, WorkTypeFilter.BARROCO),
        )
        assertEquals(
            WorkTypeFilter.TODAS_ALEATORIO,
            SelectionPolicy.effectiveFilter(list, WorkTypeFilter.MODERNISMO),
        )
        // Período com obras permanece; catálogo vazio também cai em Todas (rede de segurança).
        assertEquals(WorkTypeFilter.ROMANTISMO, SelectionPolicy.effectiveFilter(list, WorkTypeFilter.ROMANTISMO))
        assertEquals(WorkTypeFilter.TODAS_ALEATORIO, SelectionPolicy.effectiveFilter(emptyList(), WorkTypeFilter.BARROCO))
        assertEquals(WorkTypeFilter.TODAS_ALEATORIO, SelectionPolicy.effectiveFilter(list, WorkTypeFilter.TODAS_ALEATORIO))
    }
}
