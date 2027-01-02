package com.sonharf.game

import com.sonharf.game.data.UnifiedMissionDto
import java.text.Normalizer
import java.util.Locale

/** One set of names, purposes, access rules and destinations for the lobby, catalogue and missions. */
internal enum class PlayKind { SOLO, DUEL, TEAM }
internal enum class PlaySection(val tr: String, val en: String) {
    CORE("Ana oyunlar", "Main games"),
    ARENA("Arena ve kulüp savaşları", "Arena and club wars"),
    DAILY("Günlük kısa oyunlar", "Daily short games");
    val title get() = sh(tr, en)
}
internal enum class PlayPath(
    val kind: PlayKind, val art: Int, val tr: String, val en: String,
    val goalTr: String, val goalEn: String, val paceTr: String, val paceEn: String,
    val tags: String = "", val quick: Boolean = false,
) {
    LAST(PlayKind.DUEL,R.drawable.hall_duel,"Son Harf","Last Letter",
        "Son harfle kelime bul, iki raundu kazan.","Chain words by their last letter and win two rounds.",
        "Hamle başına 15 sn","15 s per turn","zincir düello lig puan klasik çevrimiçi online"),
    FIELD(PlayKind.SOLO,R.drawable.hall_bridge,"Kale Meydanı","Castle Field",
        "Kelime kur, asker gönder ve rakip kaleyi yık.","Build words, send troops and destroy the rival keep.",
        "2 dk · Çevrim dışı","2 min · Offline","asker mancınık köprü ok atış savaş 3d battle solo tek kişi",true),
    ATELIER(PlayKind.SOLO,R.drawable.hall_press,"Kelime Atölyesi","Word Workshop",
        "7 harften kelime üret, presle görevleri tamamla.","Use seven letters and the press to finish tasks.",
        "1–5 dk · Antrenman ve yarış","1–5 min · Practice and race","makine makina harf presi günlük yarış turnuva practice"),
    SIEGE(PlayKind.DUEL,R.drawable.hall_keep,"Kelime Kuşatması","Word Siege",
        "Taşları tahtaya diz, komşu alanları ele geçir.","Set tiles on the board to capture territory.",
        "Hızlı veya 12/24 saatlik hamle","Quick or 12/24 h turns","strateji tahta küp taktik seri klasik arkadaş"),
    HUNT(PlayKind.SOLO,R.drawable.kt77_mode_hunt,"Kelime Avı","Word Hunt",
        "Renkli ipuçlarıyla gizli 5 harfli kelimeyi bul.","Use colour clues to guess the hidden five-letter word.",
        "Günlük · 6 deneme · Çevrim içi","Daily · 6 tries · Online","şifre tahmin bulmaca cipher"),
    MIND(PlayKind.DUEL,R.drawable.royal_duel,"Akıl Savaşı","Battle of Wits",
        "Aynı 7 harfle rakibinin bulamadığı kelimeleri yaz.","Find words your rival misses from the same seven tiles.",
        "60 sn · Rakip veya yapay zekâ","60 s · Rival or AI","arena atölye bot ai hız",true),
    CASTLES(PlayKind.DUEL,R.drawable.kt76_keep_twins,"Üç Kale","Three Castles",
        "Hedef seç, kelimenle saldır veya surlarını onar.","Choose a target and attack or repair with words.",
        "90 sn · Arena","90 s · Arena","strateji savaş savunma",true),
    SUDDEN(PlayKind.DUEL,R.drawable.kt77_mode_sudden,"Ölüm Kalım","Sudden Death",
        "İki raundu kazan. Beraberlikte 10 saniyelik final oyna.","Win two rounds. Ties go to a 10-second final.",
        "Arena · Eleme","Arena · Knockout","final hızlı"),
    SERIES(PlayKind.DUEL,R.drawable.throne_hero_art,"Üçlü Düello","Triple Duel",
        "Aynı rakibe karşı üç oyunun ikisini kazan.","Beat the same rival in two of three games.",
        "Arena · Üç oyun","Arena · Best of three","taht savaşı seri"),
    WAR(PlayKind.TEAM,R.drawable.kt76_keep_crown,"Kulüp Savaşı","Club War",
        "Takımınla bölge fethet, kulüp kaleni geliştir.","Take territory as a team and upgrade your club keep.",
        "5’e 5 · 2 dk","5v5 · 2 min","taht savaşı kale arena takım",true),
    CHAIN(PlayKind.SOLO,R.drawable.kt77_mode_chain,"Günün Zinciri","Daily Chain",
        "Son harften yeni kelimeler türet. Lig puanın değişmez.","Chain words without affecting your rating.",
        "60 sn · Günde 1 hak","60 s · Once a day","alıştırma practice günlük zincir",true),
    MISSING(PlayKind.SOLO,R.drawable.kt77_mode_missing,"Kayıp Harf","Missing Letter",
        "Eksik harfi seçip beş kelimeyi tamamla.","Pick the missing letter in five words.",
        "Günlük · 5 bulmaca","Daily · 5 puzzles","kolay kısa çevrim dışı offline"),
    MIX(PlayKind.SOLO,R.drawable.kt77_mode_shuffle,"Harf Karışıklığı","Letter Shuffle",
        "İpucunu oku ve harfleri doğru sıraya diz.","Read the clue and rearrange the letters.",
        "Günlük · 5 bulmaca","Daily · 5 puzzles","anagram çevrim dışı offline"),
    MEMORY(PlayKind.SOLO,R.drawable.kt77_mode_memory,"Hafıza Turu","Memory Round",
        "Kelimeye dört saniye bak, sonra hatırla.","Study a word for four seconds, then recall it.",
        "Günlük · 5 bulmaca","Daily · 5 puzzles","ezber çevrim dışı offline");

    val title get() = sh(tr,en)
    val section get() = when (this) {
        LAST, FIELD, ATELIER, SIEGE, HUNT -> PlaySection.CORE
        MIND, CASTLES, SUDDEN, SERIES, WAR -> PlaySection.ARENA
        CHAIN, MISSING, MIX, MEMORY -> PlaySection.DAILY
    }
    val goal get() = sh(goalTr,goalEn)
    val pace get() = sh(paceTr,paceEn)
    val daily get() = when(this) {
        MISSING -> DailyWordEvent.MISSING
        MIX -> DailyWordEvent.MIX
        MEMORY -> DailyWordEvent.MEMORY
        else -> null
    }
    val circuit get() = when(this) {
        MIND -> "mind"
        CASTLES -> "castles"
        SUDDEN -> "deathmatch"
        SERIES -> "throne"
        WAR -> "clubs"
        else -> null
    }
    val available get() = when(this) {
        ATELIER -> GameAvailability.wordWorkshop
        SIEGE,FIELD -> GameAvailability.wordSiege
        MISSING,MIX,MEMORY -> GameAvailability.dailyPuzzles
        else -> true
    }
}
internal enum class PlayFilter { ALL, SOLO, DUEL, TEAM, FAST }

private fun searchKey(value:String):String = Normalizer.normalize(value.lowercase(Locale.ROOT),Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"),"").replace('ı','i').replace('’',' ').trim()

internal fun gameChoices(filter: PlayFilter, text:String):List<PlayPath> {
    val words = searchKey(text).split(Regex("\\s+")).filter(String::isNotEmpty)
    return PlayPath.entries.filter { p ->
        p.available && when(filter) {
            PlayFilter.ALL -> true
            PlayFilter.FAST -> p.quick
            else -> filter.name == p.kind.name
        } && (words.isEmpty() || searchKey("${p.tr} ${p.en} ${p.tags} ${p.paceTr} ${p.paceEn} ${p.goalTr} ${p.goalEn}")
            .let { haystack -> words.all { it in haystack } })
    }
}

internal fun PlayPath.missionAction():String = when(this) {
    PlayPath.ATELIER -> sh("Günlük yarış","Daily race")
    PlayPath.SIEGE -> sh("Kuşatma","Siege")
    else -> title
}

internal fun UnifiedMissionDto.ready() = completed || (target>0 && progress>=target)
internal fun UnifiedMissionDto.localizedTitle() = if(SonHarfUiState.isEnglish) titleEn else titleTr
internal fun missionPlay(mode:String): PlayPath? = when(mode.lowercase(Locale.ROOT)) {
    "duel","last_letter","son_harf" -> PlayPath.LAST
    "word_siege","siege","classic","series" -> PlayPath.SIEGE
    "atelier","workshop","word_workshop" -> PlayPath.ATELIER
    "daily_cipher","cipher" -> PlayPath.HUNT
    else -> null
}?.takeIf { it.available }

/** A route counts tasks in the same period. Only recommend a remaining, playable child. */
internal fun missionPath(m:UnifiedMissionDto, all:List<UnifiedMissionDto>):PlayPath? {
    if (m.claimed || m.ready()) return null
    if(m.modeKey!="route") return missionPlay(m.modeKey)
    return all.asSequence().filter { it.scope==m.scope && it.periodStart==m.periodStart && !it.claimed && !it.ready() }
        .sortedBy { it.routeOrder }.mapNotNull { missionPlay(it.modeKey) }.firstOrNull()
}
internal fun orderedGoals(all:List<UnifiedMissionDto>) = all.sortedWith(
    compareBy<UnifiedMissionDto> { when { it.claimed -> 3; it.ready() -> 0; it.modeKey=="route" -> 2; else -> 1 } }
        .thenBy { it.scope!="daily" }
        .thenByDescending { it.progress.toDouble() / it.target.coerceAtLeast(1) }
        .thenBy { it.routeOrder }
)
internal fun homeGoal(all:List<UnifiedMissionDto>):UnifiedMissionDto? = orderedGoals(all)
    .firstOrNull { !it.claimed && (it.ready() || missionPath(it,all)!=null) }

/** Only the actual server mission for this exact game, never a promised reward per match. */
internal fun nextGameMission(path: PlayPath, all: List<UnifiedMissionDto>): UnifiedMissionDto? =
    orderedGoals(all).firstOrNull {
        it.scope in setOf("daily", "weekly") && it.target > 0 && it.progress >= 0 &&
            it.rewardCoins > 0 && !it.claimed && !it.ready() && missionPlay(it.modeKey) == path
    }
internal data class TurnTarget(val kind:String, val id:String)
internal data class HomeQueue(val turns:List<TurnTarget> = emptyList(),val invites:Int=0)
internal fun TurnTarget.path() = if(kind=="son_harf") PlayPath.LAST else PlayPath.SIEGE
