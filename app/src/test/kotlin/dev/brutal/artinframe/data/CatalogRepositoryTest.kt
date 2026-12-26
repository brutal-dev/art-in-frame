package dev.brutal.artinframe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RF-03/RN-02/RN-04 + RF-10/RN-07: validação do catálogo no parse e fallback em camadas.
 * Fixtures em src/test/resources (matriz de ferramentas: dados de teste).
 */
class CatalogRepositoryTest {
    private val repo = CatalogRepository()

    private fun fixture(name: String): String =
        javaClass.classLoader
            .getResourceAsStream(name)!!
            .bufferedReader()
            .use { it.readText() }

    @Test
    fun parse_valido_mantem_obras_validas_e_exclui_invalidas() {
        val parsed = repo.parseCatalog(fixture("catalog-sample.json"))
        assertTrue(parsed != null)
        assertEquals(1, parsed!!.schemaVersion)
        // sample: 2 válidas + 5 inválidas (proporção 1.2, 2.5, vertical, período desconhecido, CC-BY)
        assertEquals(2, parsed.artworks.size)
        assertEquals(setOf("obra-a", "obra-b"), parsed.artworks.map { it.id }.toSet())
    }

    @Test
    fun schema_version_futuro_e_fatal_para_fallback() {
        assertNull(repo.parseCatalog(fixture("catalog-future.json")))
    }

    @Test
    fun json_malformado_e_fatal_para_fallback() {
        assertNull(repo.parseCatalog("{isso nao é json"))
        assertNull(repo.parseCatalog(null))
        assertNull(repo.parseCatalog(""))
    }

    @Test
    fun catalogo_rejeita_obras_com_esquema_de_imagem_nao_seguro() {
        // Etapa 7 (STRIDE S/T, A05): catálogo malicioso/comprometido não deve conseguir apontar
        // o Coil para file://, content:// ou http://; apenas res: (embutido) e https://.
        val malicioso =
            """
            {
              "schemaVersion": 1,
              "artworks": [
                { "id": "m-file", "title": "t", "artist": "a", "year": 1800, "museum": "m",
                  "period": "ROMANTISMO", "license": "PD", "aspectRatio": 1.5,
                  "images": { "720": "file:///sdcard/passwd" } },
                { "id": "m-content", "title": "t", "artist": "a", "year": 1800, "museum": "m",
                  "period": "ROMANTISMO", "license": "PD", "aspectRatio": 1.5,
                  "images": { "1080": "content://com.outro.provider/img" } },
                { "id": "m-http", "title": "t", "artist": "a", "year": 1800, "museum": "m",
                  "period": "ROMANTISMO", "license": "PD", "aspectRatio": 1.5,
                  "images": { "2160": "http://cdn.example/x.jpg" } },
                { "id": "m-ok", "title": "t", "artist": "a", "year": 1800, "museum": "m",
                  "period": "ROMANTISMO", "license": "PD", "aspectRatio": 1.5,
                  "images": { "720": "https://cdn.example/x.jpg" } }
              ]
            }
            """.trimIndent()
        val parsed = repo.parseCatalog(malicioso)
        assertNotNull(parsed)
        assertEquals(listOf("m-ok"), parsed!!.artworks.map { it.id })
    }

    @Test
    fun resolve_prefere_remoto_e_cai_para_embutido() {
        val embedded = fixture("catalog-embedded.json")
        val remote = fixture("catalog-sample.json")

        val ok = repo.resolve(remote, embedded)
        assertTrue(ok is CatalogRepository.LoadResult.Remote)
        assertEquals(2, (ok as CatalogRepository.LoadResult.Remote).artworks.size)

        val future = repo.resolve(fixture("catalog-future.json"), embedded)
        assertTrue(future is CatalogRepository.LoadResult.Embedded)
        assertEquals(1, (future as CatalogRepository.LoadResult.Embedded).artworks.size)

        val broken = repo.resolve("{malformado", embedded)
        assertTrue(broken is CatalogRepository.LoadResult.Embedded)

        val nada = repo.resolve(null, null)
        assertTrue(nada is CatalogRepository.LoadResult.Unavailable)
    }
}
