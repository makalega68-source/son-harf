package com.sonharf.game

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class ObiArchiveRestorationTest {
    private fun path(relative: String): File =
        sequenceOf(File("src/main/$relative"), File("app/src/main/$relative")).first { it.isFile }

    @Test fun exactArchivedAssetsAreRetainedWithoutChangingOtherSkins() {
        val expected = mapOf(
            "obi_realistic_orb.webp" to "4992e9acaf73a1cc94672823d209b3be7d80cb82a948af4cd6210016ac87dcc5",
            "obi_realistic_tuft.webp" to "519d6665ffa315453f10c5e987304866277b8f58dba5733e010801549925c6f7"
        )
        for ((name, hash) in expected) {
            val bytes = path("assets/word_siege_mascot/$name").readBytes()
            val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            assertEquals(hash, actual)
        }
        val source = path("java/com/sonharf/game/WordSiegeMascotView.kt").readText()
        assertTrue(source.contains("skin == WordSiegeMascotSkin.ORB) return originalObiLayers"))
        assertTrue(source.contains("drawLayer(canvas, \"obi_realistic_orb\")"))
        assertTrue(source.contains("drawLayer(canvas, \"obi_realistic_tuft\""))
        assertTrue(source.contains("material = glass"))
        assertTrue(source.contains("decor.drawTuft(canvas, now)"))
    }
}
