package com.sonharf.game

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.io.File

class OpenDefinitionTest {
    @Test fun languageAndPartMustMatchAndExamplesAreNotDefinitions() {
        val wiki="""
== English ==
=== Noun ===
# A different language.
== {{Dil|tr}} ==
=== {{Söztürü|ad|tr}} ===
# [[el emeği|El emeği]] ile yapılmış ürün.
#: A quotation must not appear.
#* Another quotation.
# {{unclear|tr}} A template must not appear.
# A <ref>quotation</ref> must not appear.
=== Özel ad ===
# A surname must not appear.
=== Sıfat ===
# Kullanışlı olan.
==== Çekimleme ====
# A table item must not appear.
== Almanca ==
=== Ad ===
# Another language.
        """.trimIndent()
        assertEquals(listOf("El emeği ile yapılmış ürün.","Kullanışlı olan."),wikiSimpleDefinitions(wiki,"tr"))
        assertEquals(listOf("A different language."),wikiSimpleDefinitions(wiki,"en"))
    }

    @Test fun exactPageAndRevisionAttribution() {
        fun payload(title:String,revision:Long=81)=buildJsonObject {
            put("parse",buildJsonObject {
                put("title",title)
                put("revid",revision)
                put("wikitext","== Türkçe ==\n=== Ad ===\n# Özgün test tanımı.")
            })
        }.toString()
        val result=DictionaryDefinitionService.parsePayload(payload("yapıt"),"yapıt","tr")!!
        assertEquals(listOf("Özgün test tanımı."),result.meanings)
        assertTrue(result.sourceUrl!!.startsWith("https://tr.wiktionary.org/"))
        assertTrue(result.sourceUrl!!.endsWith("oldid=81"))
        assertTrue(result.sourceLabel.contains("CC BY-SA 4.0"))
        assertNull(DictionaryDefinitionService.parsePayload(payload("Yapıt"),"yapıt","tr"))
        assertNull(DictionaryDefinitionService.parsePayload(payload("yapıt",0),"yapıt","tr"))
        assertNull(DictionaryDefinitionService.parsePayload(payload("yapıt"),"yapıt","en"))
    }

    @Test fun datedRealApiResponsesHaveAtLeastOneUsableExactSensePerLanguage() {
        val folder=System.getenv("KELIME_WIKI_API_FIXTURES")
        assumeTrue("Live API audit supplies temporary response fixtures",!folder.isNullOrBlank())
        val base=File(requireNotNull(folder))
        for((lang,words) in mapOf("tr" to listOf("yardım","kalem","deniz"),"en" to listOf("river","ocean","house"))) {
            val definitions=words.mapNotNull { word->
                val path=File(base,"$lang-$word.json")
                if(!path.isFile)null else runCatching {
                    DictionaryDefinitionService.parsePayload(path.readText(),word,lang)
                }.getOrNull()
            }
            assertTrue("No usable simple $lang definition from real API",definitions.isNotEmpty())
            assertTrue(definitions.all { it.sourceUrl?.contains("oldid=")==true && it.meanings.isNotEmpty() })
        }
    }

    @Test fun sourceLinksHaveKnownHostAndNoPunctuationInput() {
        assertEquals("https://en.wiktionary.org/wiki/apple",DictionaryDefinitionService.pageUrl("APPLE","en"))
        assertEquals("https://tr.wiktionary.org/wiki/masa",DictionaryDefinitionService.pageUrl("MASA","tr"))
        assertNull(DictionaryDefinitionService.pageUrl("https://bad.invalid","tr"))
    }
}
