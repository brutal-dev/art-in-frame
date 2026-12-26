package dev.brutal.artinframe.domain

/**
 * RF-02/RF-14: rotação de obras. Filtro por período (seleção única, padrão "Todas (aleatório)");
 * aleatório sem repetir a obra imediatamente anterior quando há mais de uma opção.
 */
object SelectionPolicy {
    fun filter(
        artworks: List<Artwork>,
        filter: WorkTypeFilter,
    ): List<Artwork> =
        when (filter) {
            WorkTypeFilter.TODAS_ALEATORIO -> artworks
            WorkTypeFilter.RENASCIMENTO -> artworks.filter { it.period == Period.RENASCIMENTO }
            WorkTypeFilter.BARROCO -> artworks.filter { it.period == Period.BARROCO }
            WorkTypeFilter.ROMANTISMO -> artworks.filter { it.period == Period.ROMANTISMO }
            WorkTypeFilter.MODERNISMO -> artworks.filter { it.period == Period.MODERNISMO }
        }

    /**
     * True quando [filter] tem ao menos uma obra em [artworks] ("Todas" = acervo não vazio).
     * A UI usa isto para desabilitar chips de período sem obras no acervo atual (RF-14).
     */
    fun hasWorks(
        artworks: List<Artwork>,
        filter: WorkTypeFilter,
    ): Boolean = filter(artworks, filter).isNotEmpty()

    /**
     * Filtro efetivo para exibição/render: quando o período selecionado não tem obras no
     * acervo, cai em "Todas (aleatório)" — o app nunca mostra abertura vazia (RN-07: sem
     * tela de erro/vazia ao usuário; bug da prévia com "Barroco" no Starter Pack).
     */
    fun effectiveFilter(
        artworks: List<Artwork>,
        filter: WorkTypeFilter,
    ): WorkTypeFilter = if (hasWorks(artworks, filter)) filter else WorkTypeFilter.TODAS_ALEATORIO

    /** Próximo índice != atual quando count > 1; [random] recebe o range 0 until count (testável). */
    fun nextIndex(
        current: Int,
        count: Int,
        random: (Int) -> Int,
    ): Int {
        if (count <= 1) return 0
        var candidate = random(count)
        var guard = 0
        while (candidate == current && guard < 8) {
            candidate = random(count)
            guard++
        }
        return candidate
    }
}
