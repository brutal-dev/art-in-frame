package dev.brutal.artinframe.data

import dev.brutal.artinframe.domain.Artwork
import dev.brutal.artinframe.domain.ImageUrls
import dev.brutal.artinframe.domain.License
import dev.brutal.artinframe.domain.Period
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * DTOs do contrato docs/contrato-api.md §2. Parse tolerante (ignoreUnknownKeys) mas com
 * validação de domínio no [toDomainOrNull] (RN-02 licenças PD/CC0; RN-04 proporção 1,3–2,1;
 * taxonomia paralela de períodos) — obra inválida é excluída, não derruba o catálogo.
 */
@Serializable
data class CatalogDto(
    val schemaVersion: Int,
    val generatedAt: String = "",
    val artworks: List<JsonElement> = emptyList(),
)

@Serializable
data class ArtworkDto(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val museum: String,
    val period: Period?,
    val license: License?,
    val attribution: String = "",
    val aspectRatio: Double,
    val images: ImagesDto = ImagesDto(),
    val source: String = "",
)

@Serializable
data class ImagesDto(
    @SerialName("720") val p720: String? = null,
    @SerialName("1080") val p1080: String? = null,
    @SerialName("2160") val p2160: String? = null,
)

fun ArtworkDto.toDomainOrNull(): Artwork? {
    val period = period ?: return null
    val license = license ?: return null
    // RN-02: somente PD/CC0 (enums do domínio já restringem a PD/CC0; revalida por segurança)
    if (license != License.PD && license != License.CC0) return null
    // RN-04: estritamente paisagem, proporção 1.3–2.1
    if (aspectRatio <= 1.0) return null
    if (aspectRatio < 1.3 || aspectRatio > 2.1) return null
    if (id.isBlank() || title.isBlank()) return null
    // Etapa 7 (STRIDE S/T, A05): referências de imagem restritas a recursos embutidos (res:)
    // ou HTTPS. Rejeita file://, content://, http:// e outros esquemas — defesa contra catálogo
    // remoto malicioso/comprometido antes da publicação do CDN (Etapa 8).
    val p720 = images.p720
    val p1080 = images.p1080
    val p2160 = images.p2160
    if (listOfNotNull(p720, p1080, p2160).any { !it.isSafeImageRef() }) return null
    return Artwork(
        id = id,
        title = title,
        artist = artist,
        year = year,
        museum = museum,
        period = period,
        license = license,
        attribution = attribution,
        aspectRatio = aspectRatio,
        images = ImageUrls(p720, p1080, p2160),
        source = source,
    )
}

/** Esquemas aceitos para referências de imagem (Etapa 7): recurso embutido ou HTTPS. */
private fun String.isSafeImageRef(): Boolean = startsWith("res:") || startsWith("https://")

