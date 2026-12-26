package dev.brutal.artinframe.domain

/** Períodos da taxonomia paralela (RF-14 v1.5 / RN-04). */
enum class Period {
    RENASCIMENTO,
    BARROCO,
    ROMANTISMO,
    MODERNISMO,
}

/** Licenças aceitas pelo RN-02 (domínio público / CC0 apenas). */
enum class License {
    PD,
    CC0,
}

/** URLs por resolução (contrato docs/contrato-api.md §3); chaves podem faltar acima do teto disponível. */
data class ImageUrls(
    val p720: String? = null,
    val p1080: String? = null,
    val p2160: String? = null,
)

/** Entidade de domínio do catálogo (RN-02/RN-04 validadas no parse — data/CatalogRepository). */
data class Artwork(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val museum: String,
    val period: Period,
    val license: License,
    val attribution: String,
    val aspectRatio: Double,
    val images: ImageUrls,
    val source: String,
) {
    val isLandscape: Boolean get() = aspectRatio > 1.0
}
