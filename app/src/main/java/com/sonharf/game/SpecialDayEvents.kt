package com.sonharf.game

import java.time.LocalDate
import java.time.MonthDay

/** Original, non-ranked educational decks. Dates use Istanbul local calendar, not paid timers. */
internal data class SpecialDay(val id:String,val day:MonthDay,val tr:String,val en:String,val pairs:List<String>) {
    fun title(english:Boolean)=if(english)en else tr
    fun words(english:Boolean):List<EventWord> {
        val offset=if(english)2 else 0
        return pairs.map { it.split('|').let { p->EventWord(p[offset],p[offset+1]) } }
    }
}
internal data class SpecialDayWindow(val event:SpecialDay,val date:LocalDate) {
    val start get()=date.minusDays(1)
    val end get()=date.plusDays(1)
    fun active(today:LocalDate)=today>=start && today<=end
}
internal val specialDayCatalog=listOf(
    SpecialDay("new_year",MonthDay.of(1,1),"Yeni Yıl Kelimeleri","New Year Words",listOf(
        "TAKVİM|Günleri, ayları ve yılları sıralayan çizelge|CALENDAR|A chart of days, months and years",
        "HEDEF|Ulaşılması istenen sonuç|GOAL|A result you aim to achieve",
        "UMUT|Güzel bir sonucun mümkün olduğuna inanma|HOPE|Belief that something good may happen",
        "KIŞ|Yılın en soğuk mevsimi|WINTER|The coldest season of the year",
        "DİLEK|Olması arzulanan şey|WISH|Something you hope will happen")),
    SpecialDay("mother_language",MonthDay.of(2,21),"Ana Dil Günü","Mother Language Day",listOf(
        "HECE|Tek nefeste söylenen ses birimi|SYLLABLE|A spoken unit usually built around a vowel",
        "SÖZCÜK|Bir anlam taşıyan dil birimi|WORD|A unit of language carrying meaning",
        "ANLAM|Bir sözün ifade ettiği düşünce|MEANING|The idea expressed by a word",
        "LEHÇE|Bir dilin tarihî veya bölgesel kolu|DIALECT|A regional or social variety of a language",
        "DEYİM|Kalıplaşmış, çoğu kez mecazlı söz grubu|IDIOM|A phrase with a meaning beyond its individual words")),
    SpecialDay("children",MonthDay.of(4,23),"23 Nisan · Çocuk Bayramı","Children’s Day · 23 April",listOf(
        "UÇURTMA|Rüzgârla havalanan ipli oyuncak|KITE|A toy flown on a string in the wind",
        "MASAL|Hayalî olaylarla örülmüş öykü|TALE|A story, often with imaginary events",
        "NEŞE|İnsanı güldüren sevinç duygusu|JOY|A feeling of great happiness",
        "OYUN|Eğlenmek için yapılan etkinlik|GAME|An activity played for enjoyment",
        "BARIŞ|Çatışmanın olmadığı huzurlu durum|PEACE|A state without conflict")),
    SpecialDay("youth",MonthDay.of(5,19),"19 Mayıs · Gençlik ve Spor","Youth and Sports Day · 19 May",listOf(
        "AZİM|Zorluğa rağmen hedefinden vazgeçmeme|RESOLVE|Determination to keep going",
        "KOŞU|Hızlı adımlarla ilerleme sporu|RUNNING|Moving quickly on foot as a sport",
        "TAKIM|Ortak amaç için çalışan grup|TEAM|A group working toward a common goal",
        "EMEK|Bir iş için harcanan çaba|EFFORT|Energy spent trying to achieve something",
        "DENGE|Güçlerin eşitlenmesiyle oluşan durum|BALANCE|An even distribution of weight or influence")),
    SpecialDay("literacy",MonthDay.of(9,8),"Okuryazarlık Günü","Literacy Day",listOf(
        "SATIR|Yazının yan yana dizilmiş bir sırası|LINE|A horizontal row of written words",
        "KİTAP|Okunmak için bir araya getirilmiş sayfalar|BOOK|A collection of pages for reading",
        "KAVRAM|Bir düşünceyi temsil eden genel fikir|CONCEPT|A general idea representing something",
        "METİN|Anlamlı bütün oluşturan yazılı sözler|TEXT|Written words that form a coherent whole",
        "BİLGİ|Öğrenmeyle elde edilen gerçek ve anlayış|KNOWLEDGE|Facts and understanding gained by learning")),
    SpecialDay("republic",MonthDay.of(10,29),"29 Ekim · Cumhuriyet Bayramı","Republic Day · 29 October",listOf(
        "ULUS|Ortak kimlik ve geçmiş etrafında birleşen topluluk|NATION|A people sharing an identity and history",
        "MECLİS|Karar almak için toplanan temsilciler kurulu|ASSEMBLY|A group of representatives gathered to make decisions",
        "SANCAK|Bir topluluğu temsil eden bayrak|BANNER|A flag representing a group",
        "YURT|Bir kişinin kendini ait hissettiği ülke|HOMELAND|The country a person calls home",
        "ÖZGÜRLÜK|Baskı altında olmadan seçim yapabilme|FREEDOM|The ability to make choices without oppression")),
    SpecialDay("teachers",MonthDay.of(11,24),"24 Kasım · Öğretmenler Günü","Teachers’ Day · 24 November",listOf(
        "ÖĞRETİ|Bir düşünceyi veya bilgiyi aktaran açıklamalar bütünü|TEACHING|Ideas or knowledge passed on to learners",
        "SORU|Bir bilgi edinmek için yöneltilen söz|QUESTION|Words used to ask for information",
        "DEFTER|Yazı yazmak için bir araya getirilmiş sayfalar|NOTEBOOK|A book of blank pages for writing",
        "MERAK|Bir şeyi öğrenme isteği|CURIOSITY|The desire to find out about something",
        "SABIR|Beklerken sakin kalabilme|PATIENCE|The ability to remain calm while waiting"))
)
internal fun specialDayWindows(today:LocalDate):List<SpecialDayWindow> =
    (today.year-1..today.year+1).flatMap { year->specialDayCatalog.map { SpecialDayWindow(it,it.day.atYear(year)) } }
        .filter { it.end>=today }.sortedBy { it.date }
internal fun specialEventProgressKey(user:String,english:Boolean,window:SpecialDayWindow)=
    "$user:${window.date}:$english:special:${window.event.id}"
