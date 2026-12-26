package dev.brutal.artinframe.data

import dev.brutal.artinframe.domain.Artwork
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * RF-10 / RN-07: o catálogo remoto (CDN, contrato docs/contrato-api.md) é a fonte primária;
 * falha de parse ou schemaVersion futuro → catálogo embutido (Starter Pack); nunca tela de erro.
 * Parse tolerante a chaves desconhecidas; obras inválidas (RN-02/RN-04) são excluídas individualmente.
 */
class CatalogRepository(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    companion object {
        const val SUPPORTED_SCHEMA_VERSION = 1
    }

    data class ParsedCatalog(
        val schemaVersion: Int,
        val artworks: List<Artwork>,
    )

    sealed interface LoadResult {
        data class Remote(
            val artworks: List<Artwork>,
            val schemaVersion: Int,
        ) : LoadResult

        data class Embedded(
            val artworks: List<Artwork>,
        ) : LoadResult

        data object Unavailable : LoadResult
    }

    /** null = falha fatal (JSON inválido ou schemaVersion não suportado) → chamador usa fallback. */
    fun parseCatalog(text: String?): ParsedCatalog? {
        if (text.isNullOrBlank()) return null
        val root: JsonObject =
            try {
                json.parseToJsonElement(text).jsonObject
            } catch (e: Exception) {
                return null
            }
        val version = (root["schemaVersion"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return null
        if (version > SUPPORTED_SCHEMA_VERSION) return null
        val artworks = (root["artworks"] as? JsonArray) ?: return null
        val parsed =
            artworks.mapNotNull { element ->
                runCatching { json.decodeFromJsonElement(ArtworkDto.serializer(), element) }
                    .getOrNull()
                    ?.toDomainOrNull()
            }
        return ParsedCatalog(version, parsed)
    }

    fun resolve(
        remoteText: String?,
        embeddedText: String?,
    ): LoadResult {
        val remote = parseCatalog(remoteText)
        if (remote != null) {
            return LoadResult.Remote(remote.artworks, remote.schemaVersion)
        }
        val embedded = parseCatalog(embeddedText)
        if (embedded != null) {
            return LoadResult.Embedded(embedded.artworks)
        }
        return LoadResult.Unavailable
    }
}
