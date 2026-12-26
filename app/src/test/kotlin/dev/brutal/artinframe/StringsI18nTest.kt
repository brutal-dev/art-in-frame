package dev.brutal.artinframe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * RNF-11 / RF-15: cobertura de tradução 100% — as chaves dos 3 arquivos de locale
 * (pt-BR padrão, en, es) são idênticas e todos os valores não vazios. O working directory
 * de teste unitário do módulo é `app/`, então `src/main/res/values*` é resolvido direto.
 */
class StringsI18nTest {
    /** Chaves TRADUZÍVEIS do locale (translatable="false" — ex.: marca — é fora do contrato
     *  de tradução, mesma semântica da verificação de traduções do Android Lint). */
    private fun translatableKeysOf(dir: String): Set<String> {
        val file = File("src/main/res/$dir/strings.xml")
        assertTrue("arquivo de locale ausente: $dir", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length)
            .map { i -> nodes.item(i) as org.w3c.dom.Element }
            .filter { it.getAttribute("translatable") != "false" }
            .map { it.getAttribute("name") }
            .toSet()
    }

    private fun valuesOf(dir: String): Map<String, String> {
        val file = File("src/main/res/$dir/strings.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val el = nodes.item(i) as org.w3c.dom.Element
            el.getAttribute("name") to (el.textContent?.trim() ?: "")
        }
    }

    @Test
    fun tres_locais_com_mesmas_chaves_tradutiveis() {
        val pt = translatableKeysOf("values")
        val en = translatableKeysOf("values-en")
        val es = translatableKeysOf("values-es")
        assertTrue("pt-BR vazio", pt.isNotEmpty())
        assertEquals("chaves en diferem de pt-BR", pt, en)
        assertEquals("chaves es diferem de pt-BR", pt, es)
    }

    @Test
    fun nenhum_valor_traduzido_vazio() {
        for (dir in listOf("values", "values-en", "values-es")) {
            val vazias = valuesOf(dir).filterValues { it.isBlank() }.keys
            assertTrue("$dir com chaves vazias: $vazias", vazias.isEmpty())
        }
    }
}
