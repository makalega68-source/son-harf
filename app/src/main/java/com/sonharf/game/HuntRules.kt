package com.sonharf.game

import java.util.Locale

/** No rankings, currencies or network writes for unlimited local practice. */
internal object HuntRules {
    fun upper(s: String, lang: String) = s.trim().uppercase(if (lang == "tr") Locale.forLanguageTag("tr-TR") else Locale.ENGLISH)

    // Reserve exact matches first. An unmatched copy can be consumed only once.
    fun mark(target: String, word: String): String {
        require(target.length == 5 && word.length == 5)
        val result = CharArray(5) { 'X' }
        val spare = mutableListOf<Char>()
        for (i in target.indices) {
            if (target[i] == word[i]) result[i] = 'G' else spare.add(target[i])
        }
        for (i in word.indices) if (result[i] != 'G' && spare.remove(word[i])) result[i] = 'Y'
        return result.concatToString()
    }

    fun keyMarks(rows: List<String>, clues: List<String>, lang: String): Map<Char, Char> {
        val marks = mutableMapOf<Char, Char>()
        rows.zip(clues).forEach { (row, feedback) ->
            upper(row, lang).zip(feedback).forEach { (letter, mark) ->
                if ("XYG".indexOf(mark) > "XYG".indexOf(marks[letter] ?: '?')) marks[letter] = mark
            }
        }
        return marks
    }

    // Curated everyday words serve as prompts. The full packaged lexicon validates guesses.
    fun pool(lang: String): List<String> = (if (lang == "en")
        "APPLE PEACH GRAPE CLOUD PLANE BRUSH SNAKE GREEN RIVER BREAD HOUSE TIGER STONE HONEY HORSE WATER CLOCK WORLD CROWN GRASS LIGHT TRAIN FLAME SHORE FIELD HEART FRUIT SHELL MUSIC NIGHT EARTH SUGAR QUEEN MOUSE OLIVE CHAIR STEAM BRAIN WHALE SHEEP JEWEL PLANT BRICK SWORD TRAIL DREAM PIANO TOWER BEACH EAGLE LEMON MAPLE RAINY FROST PUPPY PLATE SUNNY LASER SMILE STORE BERRY STORM OCEAN"
        else "DENİZ KALEM LİMON EKMEK BULUT NEHİR KAŞIK KİTAP DÜNYA ORMAN ARMUT KOYUN FIRÇA DOLAP GÜNEŞ GÖLGE HALAT KÜREK BAHAR ÇİÇEK AKŞAM SABAH KÖPRÜ ŞEHİR KÖPEK KAVUN YÜZÜK ÇORAP SİMİT YATAK TABAK DAVUL KUMRU ÇİLEK TARLA PERDE KİLİT MOTOR KAZAK KAYIK KANAT TOPUK PİLAV BİBER ÇADIR DESTE İNCİR DÜĞÜN RESİM DUVAR KAPAK KEMAN KEMER TABLO TAVUK BALIK ÇINAR PAMUK FİDAN KARIN HİLAL KİRAZ BİTKİ ÇOCUK ŞARKI ŞEKER").split(' ')
}
