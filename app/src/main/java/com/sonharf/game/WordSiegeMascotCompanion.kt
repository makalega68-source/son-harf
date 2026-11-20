package com.sonharf.game

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Game moments the companion may respond to. The mascot decides itself whether and how. */
internal enum class WordSiegeMascotEvent {
    PRAISE, BIG_PRAISE, RARE_WORD, COMFORT, CRITICAL, BEHIND, RIVAL_STRONG, AHEAD, STREAK, STREAK_LOST,
}

internal enum class WordSiegeMascotOutcome { WIN, LOSS, DRAW }

/** Where the speech bubble goes; it falls back to the other side when the preferred one does not fit. */
internal enum class WordSiegeMascotBubblePlacement { PREFER_ABOVE, PREFER_BELOW }

/** One occurrence of a game moment; a new [key] means a new occurrence. */
internal data class WordSiegeMascotSignal(
    val key: String,
    val event: WordSiegeMascotEvent,
    /** The player's word for praise events, remembered as a shared memory. */
    val word: String = "",
    /** Streak length for [WordSiegeMascotEvent.STREAK]. */
    val count: Int = 0,
)

internal enum class WordSiegeMascotVisitKind {
    CAPTURE,
    HINT,
    /** A hint the player asked for: fly straight over the answer word and point at it. */
    ANSWER,
}

/** A spot in the game area worth flying to: fresh territory, or (practice only) a bonus square. */
internal data class WordSiegeMascotVisit(
    val key: String,
    /** Fraction (0..1) of the companion area. */
    val point: Offset,
    val kind: WordSiegeMascotVisitKind,
)

/** Where the player last touched, observed without consuming the touch. */
internal class WordSiegeMascotTouchState {
    var position by mutableStateOf(Offset.Unspecified)
    var tick by mutableIntStateOf(0)
    var dragPosition by mutableStateOf(Offset.Unspecified)
    var dragTick by mutableIntStateOf(0)
    var lastDragAt = 0L
}

/**
 * Lets the mascot notice touches on the game area. Put it on the same parent that hosts the
 * companion. Events are only observed, never consumed, so game gestures work as before.
 */
internal fun Modifier.wordSiegeMascotTouchWatcher(state: WordSiegeMascotTouchState): Modifier =
    pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                when (event.type) {
                    PointerEventType.Press -> {
                        state.position = change.position
                        state.tick += 1
                    }
                    PointerEventType.Move -> if (change.pressed) {
                        val now = SystemClock.uptimeMillis()
                        if (now - state.lastDragAt > 120L) {
                            state.lastDragAt = now
                            state.dragPosition = change.position
                            state.dragTick += 1
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

/** Keep the draggable hit box fully reachable, including after a keyboard/rotation resize. */
internal fun mascotBoundCenter(point: Offset, area: Size, sizePx: Float, margin: Float): Offset {
    val halfX = min(area.width / 2f, sizePx / 2f + margin)
    val halfY = min(area.height / 2f, sizePx / 2f + margin)
    return Offset(point.x.coerceIn(halfX, max(halfX, area.width - halfX)),
        point.y.coerceIn(halfY, max(halfY, area.height - halfY)))
}

/** Friendship memory between the player and the mascot. Stored only on this device. */
internal class WordSiegeMascotBond(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    val points: Int get() = prefs.getInt(KEY_BOND, 0)
    val level: Int get() = when {
        points >= 150 -> 2
        points >= 40 -> 1
        else -> 0
    }

    /** Registers a meeting; returns the meeting count and the days since the previous one. */
    fun meet(): Pair<Int, Long> {
        val today = today()
        val lastDay = prefs.getLong(KEY_LAST_DAY, -1L)
        val meetings = prefs.getInt(KEY_MEETINGS, 0) + 1
        val editor = prefs.edit()
            .putInt(KEY_MEETINGS, meetings)
            .putLong(KEY_LAST_DAY, today)
            .putInt(KEY_BOND, min(MAX_BOND, points + 2))
            .putInt(KEY_MOOD, mood - mood.sign)
        if (prefs.getLong(KEY_FIRST_DAY, -1L) < 0L) editor.putLong(KEY_FIRST_DAY, today)
        editor.apply()
        return meetings to if (lastDay < 0L) 0L else today - lastDay
    }

    fun add(amount: Int) {
        prefs.edit().putInt(KEY_BOND, (points + amount).coerceIn(0, MAX_BOND)).apply()
    }

    val wins: Int get() = prefs.getInt(KEY_WINS, 0)
    val winStreak: Int get() = prefs.getInt(KEY_WIN_STREAK, 0)
    val bestWinStreak: Int get() = prefs.getInt(KEY_BEST_WIN_STREAK, 0)
    val longestWord: String get() = prefs.getString(KEY_LONGEST_WORD, "").orEmpty()

    /** -5 (down after losses) .. 5 (buoyant after wins); drifts back toward 0 every meeting. */
    val mood: Int get() = prefs.getInt(KEY_MOOD, 0)

    /** Whole days since the first meeting, or -1 before it. */
    fun daysTogether(): Long {
        val first = prefs.getLong(KEY_FIRST_DAY, -1L)
        return if (first < 0L) -1L else today() - first
    }

    fun recordWin() {
        val streak = winStreak + 1
        prefs.edit()
            .putInt(KEY_WINS, wins + 1)
            .putInt(KEY_WIN_STREAK, streak)
            .putInt(KEY_BEST_WIN_STREAK, max(bestWinStreak, streak))
            .putInt(KEY_MOOD, (mood + 2).coerceIn(-5, 5))
            .putInt(KEY_BOND, min(MAX_BOND, points + 6))
            .apply()
    }

    fun recordLoss() {
        prefs.edit()
            .putInt(KEY_WIN_STREAK, 0)
            .putInt(KEY_MOOD, (mood - 2).coerceIn(-5, 5))
            .putInt(KEY_BOND, min(MAX_BOND, points + 2))
            .apply()
    }

    /** Remembers the longest word the player has played in front of the mascot. */
    fun recordWord(word: String) {
        val clean = word.trim()
        if (clean.length > longestWord.length && clean.length <= 20) {
            prefs.edit().putString(KEY_LONGEST_WORD, clean).apply()
        }
    }

    /** The character the player picked with a long press, or null to follow the default. */
    var skinChoice: WordSiegeMascotSkin?
        get() = when (val stored = prefs.getString(KEY_SKIN, "")) {
            // Earlier builds stored only these two looks.
            "pink" -> WordSiegeMascotSkin.PINK
            "orb" -> WordSiegeMascotSkin.ORB
            else -> WordSiegeMascotSkin.fromId(stored)
        }
        set(value) {
            prefs.edit().putString(KEY_SKIN, value?.id.orEmpty()).apply()
            // Every mascot on screen follows a new choice at once (profile, picker or store).
            MascotSkinChoice.version += 1
        }

    private fun today(): Long = System.currentTimeMillis() / 86_400_000L

    private companion object {
        const val FILE = "word_siege_mascot_bond"
        const val KEY_BOND = "bond"
        const val KEY_MEETINGS = "meetings"
        const val KEY_LAST_DAY = "last_day"
        const val KEY_WINS = "wins"
        const val KEY_WIN_STREAK = "win_streak"
        const val KEY_BEST_WIN_STREAK = "best_win_streak"
        const val KEY_LONGEST_WORD = "longest_word"
        const val KEY_MOOD = "mood"
        const val KEY_FIRST_DAY = "first_day"
        const val KEY_SKIN = "skin"
        const val MAX_BOND = 1_000
    }
}

/** Turkish/English line pairs. "%s" is replaced with the player's first name when it is known. */
internal object WordSiegeMascotLines {
    val greetFirst = listOf(
        "Merhaba! Ben senin oyun arkadaşınım. Birlikte kazanalım!" to "Hi! I'm your game buddy. Let's win together!",
        "Selam %s! Seninle oynamak için sabırsızlanıyordum." to "Hi %s! I couldn't wait to play with you.",
    )
    val greet = listOf(
        "Yine geldin! Hazır mısın?" to "You're back! Ready?",
        "Hadi bakalım, güzel kelimeler bekliyorum." to "Let's go, I'm expecting great words.",
        "Tahtayı ısıttım, başlayabiliriz!" to "Board's warmed up, let's start!",
    )
    val greetFriend = listOf(
        "%s! Seni görmek güzel." to "%s! Good to see you.",
        "Ekip yine bir arada!" to "The team is back together!",
        "Bugün şanslı günümüz, hissediyorum." to "I feel it, today's our lucky day.",
    )
    val greetBest = listOf(
        "En iyi arkadaşım geldi! ✨" to "My best friend is here! ✨",
        "%s, seninle her maç bir macera." to "%s, every match with you is an adventure.",
    )
    val missed = listOf(
        "Seni özledim %s! Neredeydin?" to "I missed you, %s! Where have you been?",
        "Uzun zaman oldu! Kaldığımız yerden devam." to "It's been a while! Let's pick up where we left off.",
        "%n gündür kapıyı gözlüyorum %s… 🥺" to "I've watched the door for %n days, %s… 🥺",
        "Sensiz tahta çok sessizdi %s." to "The board was so quiet without you, %s.",
    )
    /** Away for a day or two. */
    val missedDay = listOf(
        "Dün seni bekledim %s… 🥺" to "I waited for you yesterday, %s… 🥺",
        "Bir gün bile yoktun ama özledim seni!" to "You were gone just a day, but I missed you!",
        "Neredeydin? Merak ettim seni %s." to "Where were you? I wondered about you, %s.",
    )
    /** Away for a week or more. */
    val missedLong = listOf(
        "Tam %n gün oldu… Seni çok özledim %s! 🥹" to "%n whole days… I missed you so much, %s! 🥹",
        "%n gündür yoktun! Bir daha bu kadar uzun gitme, olur mu? 🥹" to "%n days away! Don't stay away this long again, okay? 🥹",
        "Her gün seni düşündüm %s. %n gün çok uzundu!" to "I thought of you every day, %s. %n days was so long!",
    )
    /** Right after missing them: joy that they are back. */
    val gladBack = listOf(
        "Ama iyi ki geldin! Hadi, birlikte kazanalım! 💛" to "But I'm so glad you're here! Come on, let's win together! 💛",
        "Geldin ya, gerisi önemli değil! ✨" to "You're here now, nothing else matters! ✨",
        "Yaşasın, takım yeniden bir arada! 🎉" to "Hooray, the team is back together! 🎉",
    )
    /** The first meeting with a newly bought mascot (%w is the mascot's name). */
    val introHello = listOf(
        "Yaşasın! Sonunda tanıştık %s! 🎉" to "Hooray! We finally meet, %s! 🎉",
        "Merhaba %s! Beni seçtiğin için çok mutluyum! 🎉" to "Hi %s! I'm so happy you picked me! 🎉",
    )
    val introWho = listOf(
        "Ben %w! Bugünden sonra her maçta yanındayım." to "I'm %w! From today on I'm with you in every match.",
        "Adım %w. Artık senin oyun arkadaşınım!" to "My name is %w. I'm your game buddy now!",
    )
    val introPromise = listOf(
        "Her maçta sana 3 ipucu vereceğim. Birlikte tahtı fethedelim! ✨" to "I'll give you 3 hints every match. Let's conquer the throne together! ✨",
        "Kazandığında dans edeceğim, zorlandığında yanında olacağım. Söz! 💛" to "I'll dance when you win and stay by you when it's tough. Promise! 💛",
    )
    val praise = listOf(
        "Güzel hamle!" to "Nice move!",
        "Bunu sevdim!" to "I love that!",
        "Harika gidiyorsun!" to "You're doing great!",
        "İşte bu!" to "That's it!",
        "Tam isabet!" to "Spot on!",
        "Helal olsun!" to "Nailed it!",
        "Aferin sana!" to "Well played!",
        "Bravo! 👏" to "Bravo! 👏",
    )
    val bigPraise = listOf(
        "Vay canına, muhteşem!" to "Wow, magnificent!",
        "Bu kelime efsane! ✨" to "That word is legendary! ✨",
        "Rakip şokta!" to "The rival is in shock!",
        "Sen bir dâhisin %s!" to "You're a genius, %s!",
        "Oha! Bu ne kelime böyle! 🤯" to "Whoa! What a word! 🤯",
        "Eline sağlık %s, döktürdün! ✨" to "Brilliant work, %s! ✨",
    )
    val comfort = listOf(
        "Olsun, bir sonrakinde!" to "No worries, next one!",
        "Sorun yok, yeniden dene." to "It's okay, try again.",
        "Hata yapmak da oyunun parçası." to "Mistakes are part of the game.",
        "Derin bir nefes… sen yaparsın." to "Deep breath… you've got this.",
        "Canın sağ olsun, sıradakine bakalım." to "Never mind, on to the next one.",
        "Düşe kalka öğrenilir 💪" to "Every pro was once a beginner 💪",
    )
    val critical = listOf(
        "Hızlı ol, yapabilirsin!" to "Quick, you can do it!",
        "Son saniyeler, odaklan!" to "Last seconds, focus!",
        "Kısa bir kelime de iş görür!" to "A short word works too!",
        "Sakin ol, aklına gelecek!" to "Stay calm, it'll come to you!",
        "Hadi hadi hadi! ⏳" to "Come on, come on! ⏳",
    )
    val behind = listOf(
        "Daha bitmedi, geri döneriz!" to "It's not over, we'll come back!",
        "Pes etmek yok, az kaldı!" to "No giving up, we're close!",
        "Tek büyük hamle her şeyi değiştirir." to "One big move changes everything.",
    )
    val rivalStrong = listOf(
        "Rakip iyi oynadı ama biz daha iyisini yaparız." to "The rival played well, but we'll do better.",
        "Üzülme, sıradaki hamle bizim!" to "Don't worry, the next move is ours!",
        "Bu can yaktı… ama toparlarız." to "That hurt… but we'll recover.",
    )
    val ahead = listOf(
        "Öndeyiz, böyle devam!" to "We're ahead, keep it up!",
        "Rakip bize yetişemiyor!" to "The rival can't keep up!",
    )
    val chat = listOf(
        "Hmm… tahtayı izliyorum 👀" to "Hmm… I'm watching the board 👀",
        "Sence rakip ne yapacak?" to "What do you think the rival will do?",
        "Güzel harfler var gibi…" to "Looks like there are nice letters…",
        "Işıldamak yorucu iş, biliyor musun?" to "Glowing is hard work, you know?",
    )
    val chatFriend = listOf(
        "Seninle oynamayı seviyorum." to "I love playing with you.",
        "%s, sana güveniyorum." to "%s, I believe in you.",
        "Birlikte çok iyi takımız." to "We make a great team.",
    )
    val tap = listOf(
        "Hihi, gıdıklanıyorum!" to "Hehe, that tickles!",
        "Hop! Şuraya konayım." to "Whee! I'll perch over here.",
        "Beni yakalayamazsın!" to "You can't catch me!",
        "Wiii!" to "Wheee!",
    )
    val poked = listOf(
        "Tamam tamam, gidiyorum!" to "Okay okay, I'm going!",
        "Hey! Başım döndü 😵" to "Hey! I'm dizzy 😵",
    )
    val dance = listOf(
        "Tadaa! ✨" to "Ta-da! ✨",
        "Bir dans daha mı? 💃" to "One more dance? 💃",
    )
    val stretch = listOf(
        "Ohh, iyi geldi bu gerinme!" to "Ahh, that stretch felt good!",
        "Biraz esneyelim mi? 🙆" to "Shall we stretch a bit? 🙆",
    )
    val win = listOf(
        "KAZANDIK! 🎉" to "WE WON! 🎉",
        "Şampiyon sensin %s!" to "You're the champion, %s!",
        "Bu zafer ikimizin! ✨" to "This victory is ours! ✨",
        "Muhteşem bir maçtı!" to "What a match!",
        "Helal olsun bize, kazandık! 🏆" to "Way to go, team! We won! 🏆",
    )
    val loss = listOf(
        "Üzülme… bir dahaki sefere biz kazanacağız." to "Don't be sad… we'll win next time.",
        "İyi mücadeleydi, seninle gurur duyuyorum." to "Good fight, I'm proud of you.",
        "Yanındayım, rövanşı alırız!" to "I'm with you, we'll get our revenge!",
        "Bu sefer olmadı, kısmet bir dahakine 💛" to "Not this time, but the next one's ours 💛",
    )
    val morning = listOf(
        "Günaydın %s! ☀️ Güne bir zaferle başlayalım." to "Good morning, %s! ☀️ Let's start the day with a win.",
        "Günaydın! Kahveni aldıysan başlayalım ☕" to "Good morning! Got your coffee? Let's go ☕",
        "Hayırlı sabahlar %s! Çayını demledin mi? 🫖" to "Morning, %s! Tea's brewing? Let's play 🫖",
    )
    val night = listOf(
        "Geç oldu… bir maç daha, sonra uyu 🌙" to "It's late… one more match, then sleep 🌙",
        "Gece kuşu %s! Ben de uykusuzum 🦉" to "Night owl %s! I can't sleep either 🦉",
        "İyi geceler demeden bir el daha? 🌙" to "One more round before bed? 🌙",
    )
    val milestone = listOf(
        "Bu bizim %n. buluşmamız! 🎉" to "We've met up %n times now! 🎉",
        "%n kez birlikte oynadık, harikasın! ✨" to "We've played together %n times, you're amazing! ✨",
    )
    val anniversary = listOf(
        "Bugün tanışmamızın yıldönümü! 🎂" to "Today is our anniversary! 🎂",
    )
    val memoryLongest = listOf(
        "En uzun kelimen hâlâ %w, rekoru kırar mısın?" to "Your longest word is still %w. Can you beat it?",
        "%w kelimesini hiç unutmayacağım!" to "I'll never forget the word %w!",
    )
    val memoryWins = listOf(
        "Birlikte %n maç kazandık!" to "We've won %n matches together!",
        "Tam %n galibiyetimiz var, devam!" to "We have %n wins, let's keep going!",
    )
    val memoryStreak = listOf(
        "Üst üste %n galibiyet! Seriyi bozmayalım 🔥" to "%n wins in a row! Let's keep the streak 🔥",
    )
    val sadMood = listOf(
        "Son maçlar zor geçti… ama birlikte toparlarız." to "The last matches were tough… but we'll bounce back together.",
    )
    val happyMood = listOf(
        "Bugün çok iyi hissediyorum! ✨" to "I feel great today! ✨",
    )
    val streak = listOf(
        "%n'lü seri! 🔥" to "%n in a row! 🔥",
        "Durdurulamıyorsun! 🔥" to "You're unstoppable! 🔥",
        "Seri devam ediyor, harikasın!" to "The streak goes on, amazing!",
    )
    val streakLost = listOf(
        "Seri bitti ama sorun yok, yenisini yaparız." to "The streak ended, no worries, we'll start a new one.",
        "Olsun! Yeni seri seni bekliyor." to "That's okay! A new streak awaits.",
    )
    val rareWord = listOf(
        "Bu kelimeyi nereden buldun?! 😲" to "Where did you find that word?! 😲",
        "Vay, %w! Sözlük gibisin." to "Wow, %w! You're a walking dictionary.",
        "Böyle uzun kelime görmemiştim!" to "I've never seen such a long word!",
    )
    val capture = listOf(
        "Burası artık bizim! 🏰" to "This is ours now! 🏰",
        "Bayrağı diktik! 🚩" to "Flag planted! 🚩",
    )
    val hint = listOf(
        "Şuradaki güç hücresine bir bak 👀" to "Take a look at this power cell 👀",
        "Burası puanı katlayabilir…" to "This spot could multiply your points…",
    )
    /** Little jokes and tongue twisters while giggling. */
    val giggle = listOf(
        "Hihi, aklıma komik bir kelime geldi: gıdıklamak! 🤭" to "Hehe, a funny word popped into my head: tickle! 🤭",
        "Ğ harfi neden hiç kelimeye başlamaz? Çünkü çok utangaç! 🤭" to "Why is Q always followed by U? It hates going out alone! 🤭",
        "Tekerleme zamanı: Şu köşe yaz köşesi, şu köşe kış köşesi… 😄" to "Tongue twister time: she sells seashells by the seashore! 😄",
        "Bir berber bir berbere… hihi, dilim dolandı! 😆" to "Red lorry, yellow lorry… oops, tongue-tied! 😆",
        "Kelimeler de gıdıklanır mı? Bence “kıkır” gıdıklanır 🤭" to "Do words get ticklish? I bet “giggle” does 🤭",
    )
    val shiver = listOf(
        "Brr… hava mı soğudu, ben mi üşüdüm? 🥶" to "Brr… is it cold or is it just me? 🥶",
        "Şimdi bir sıcak çay olsa ne güzel olurdu ☕" to "I could really go for a hot cocoa right now ☕",
        "Üşüdüm! Isınmak için bir el oynayalım mı? 🔥" to "I'm freezing! A quick round to warm up? 🔥",
    )
    val love = listOf(
        "Seni seviyorum oyun arkadaşım! 💛" to "Love you, game buddy! 💛",
        "İyi ki varsın %s! 💛" to "So glad you're here, %s! 💛",
        "Nazar değmesin bize, harika takımız 🧿" to "Knock on wood, we're the best team 🍀",
    )
    val proud = listOf(
        "Bu tahtanın en havalı maskotu kim? Benim tabii! 😎" to "Who's the coolest mascot here? Me, obviously! 😎",
        "Helal olsun bize! 💪" to "Go team us! 💪",
        "Bugün kendimi bir harika hissediyorum ✨" to "Feeling fabulous today ✨",
    )
    val shy = listOf(
        "Öyle bakınca utanıyorum ama… ☺️" to "When you look at me like that, I get shy… ☺️",
        "Bir şey söyleyecektim… yok, boş ver ☺️" to "I wanted to say something… never mind ☺️",
    )
    val bounce = listOf(
        "Hop hop hop! Enerjim tavan! ⚡" to "Boing boing boing! I'm full of energy! ⚡",
        "Yerimde duramıyorum, hadi oynayalım! 🎈" to "I can't sit still, let's play! 🎈",
    )
    /** After a sneeze: the Turkish "çok yaşa" custom. */
    val sneeze = listOf(
        "Hapşu! Çok yaşa bana! 😄" to "Achoo! Bless me! 😄",
        "Hapşu! Biri beni mi andı? 🤧" to "Achoo! Is someone talking about me? 🤧",
    )
    /** Word culture: proverbs, idioms and language trivia. */
    val wordFacts = listOf(
        "Biliyor muydun? Türkçede Ğ ile başlayan kelime yok." to "Did you know? “Strengths” has nine letters and just one vowel.",
        "Damlaya damlaya göl olur. Puanlar da öyle! 💧" to "Slow and steady wins the race. Points too! 🐢",
        "Söz gümüşse sükût altındır… ama burada kelime altın! ✨" to "Silence is golden… but here, words are gold! ✨",
        "Ayağını yorganına göre uzat, kelimeni de harflerine göre 😉" to "Cut your coat to fit your cloth, and your word to fit your letters 😉",
        "Pijamalı hasta yağız şoföre çabucak güvendi: tüm harfler tek cümlede!" to "The quick brown fox jumps over the lazy dog: every letter in one sentence!",
        "Bir lisan bir insan, iki lisan iki insan derler 🌍" to "They say a new language is a new way of seeing the world 🌍",
        "Türkçe eklemeli bir dil: tek kelimeyle koca cümle kurulur! 🧩" to "English borrows words from everywhere, even “yogurt” is Turkish! 🧩",
        "Az olsun, öz olsun: kısa kelime de puan getirir." to "Short and sweet: small words score points too.",
    )
    val monday = listOf(
        "Pazartesi sendromu mu? Bir kelime iyi gelir 😅" to "Case of the Mondays? A word game helps 😅",
    )
    val friday = listOf(
        "Cuma geldi, hafta sonu kokusu var! 🎉" to "It's Friday! I can smell the weekend! 🎉",
    )
    val weekend = listOf(
        "Hafta sonu keyfi: bol kelime, bol kahkaha ☀️" to "Weekend mode: lots of words, lots of laughs ☀️",
    )
    val chaseCatch = listOf(
        "Yakaladım! ✨" to "Got it! ✨",
        "Hop! Bir harf daha bizim." to "Whee! Another letter for us.",
    )
    val skinPink = listOf(
        "Pembe hâlim nasıl? 💖" to "How do you like me in pink? 💖",
        "Kurdelemi taktım! 🎀" to "I put on my bow! 🎀",
    )
    val skinOrb = listOf(
        "Klasik hâlime döndüm ✨" to "Back to my classic look ✨",
    )
    val skinNew = listOf(
        "Yeni hâlim nasıl? ✨" to "How do I look now? ✨",
        "Tadaa! Yeni ben! 💫" to "Ta-da! The new me! 💫",
    )
    val draw = listOf(
        "Berabere! Ne çekişmeydi!" to "A draw! What a battle!",
        "Kıl payı… rövanşa ne dersin?" to "So close… rematch?",
    )
}

internal enum class WordSiegeMascotIdle {
    WATCH, LOOK_AROUND, NOD, HOP, SPARKLE, DANCE, STRETCH, CHAT, WANDER, PEEK, CHASE, THINK, WAVE,
    /** Cute idles of their own: rocks side to side, winks, balances, claps, peekaboo, blows a kiss, sneezes, nuzzles. */
    SWAY, WINK, BALANCE, CLAP, PEEKABOO, KISS, SNEEZE, NUZZLE,
    /** Livelier habits: giggles, shivers, hearts, a proud pose, triple hops and shyness. */
    GIGGLE, SHIVER, LOVE, PROUD, BOUNCE, SHY,
}

/**
 * The mascot's decision making: weighted choices with cooldowns and a short memory of what it did
 * and said recently, so it rarely repeats itself and often just quietly watches the game.
 */
internal class WordSiegeMascotMind(private val random: Random = Random.Default) {
    private val lastUsed = HashMap<String, Long>()
    private val recentLines = ArrayDeque<String>()
    private val recentIdle = ArrayDeque<WordSiegeMascotIdle>()

    fun ready(key: String, cooldownMillis: Long, now: Long): Boolean =
        now - (lastUsed[key] ?: NEVER) >= cooldownMillis

    fun mark(key: String, now: Long) {
        lastUsed[key] = now
    }

    fun chance(probability: Float): Boolean = random.nextFloat() < probability

    fun nextIdleDelay(): Long = 6_000L + random.nextLong(8_000L)

    fun pickIdle(
        now: Long,
        bondLevel: Int,
        stayCalm: Boolean,
        rivalTurn: Boolean = false,
        playfulness: Float = 1f,
        /** The character's own habits: extra weight per idle (see [WordSiegeMascotPersonality]). */
        bias: Map<WordSiegeMascotIdle, Float> = emptyMap(),
    ): WordSiegeMascotIdle {
        val options = if (stayCalm) {
            // The player is thinking or under pressure: do not distract.
            listOf(WordSiegeMascotIdle.WATCH to 8f, WordSiegeMascotIdle.NOD to .5f)
        } else {
            listOf(
                WordSiegeMascotIdle.WATCH to 4.5f,
                WordSiegeMascotIdle.LOOK_AROUND to 1.5f,
                WordSiegeMascotIdle.NOD to .7f,
                WordSiegeMascotIdle.HOP to .8f * playfulness,
                WordSiegeMascotIdle.SPARKLE to .8f,
                WordSiegeMascotIdle.DANCE to .5f * playfulness,
                WordSiegeMascotIdle.STRETCH to .28f * playfulness,
                WordSiegeMascotIdle.CHAT to (.55f + .25f * bondLevel) * playfulness,
                WordSiegeMascotIdle.WANDER to .3f,
                // Curious about the rival's move: stretches up to peek.
                WordSiegeMascotIdle.PEEK to (if (rivalTurn) 1.3f else 0f),
                WordSiegeMascotIdle.CHASE to .22f * playfulness,
                WordSiegeMascotIdle.THINK to .6f,
                WordSiegeMascotIdle.WAVE to .35f * playfulness,
                WordSiegeMascotIdle.SWAY to .6f,
                WordSiegeMascotIdle.WINK to .55f * playfulness,
                WordSiegeMascotIdle.BALANCE to .35f * playfulness,
                WordSiegeMascotIdle.CLAP to .4f * playfulness,
                WordSiegeMascotIdle.PEEKABOO to .4f * playfulness,
                WordSiegeMascotIdle.KISS to .3f * playfulness,
                WordSiegeMascotIdle.SNEEZE to .2f,
                WordSiegeMascotIdle.NUZZLE to .45f,
                WordSiegeMascotIdle.GIGGLE to .45f * playfulness,
                WordSiegeMascotIdle.SHIVER to (if (coldSeason()) .35f else .06f),
                WordSiegeMascotIdle.LOVE to (.25f + .12f * bondLevel),
                WordSiegeMascotIdle.PROUD to .35f,
                WordSiegeMascotIdle.BOUNCE to .4f * playfulness,
                WordSiegeMascotIdle.SHY to .3f,
            )
        }
        val weighted = options.map { (idle, baseWeight) ->
            val weight = baseWeight * (bias[idle] ?: 1f)
            val w = when {
                !ready("idle:$idle", cooldown(idle), now) -> 0f
                idle != WordSiegeMascotIdle.WATCH && idle in recentIdle -> weight * .15f
                else -> weight
            }
            idle to w
        }
        val total = weighted.sumOf { it.second.toDouble() }.toFloat()
        var roll = random.nextFloat() * total
        var chosen = WordSiegeMascotIdle.WATCH
        for ((idle, weight) in weighted) {
            if (weight <= 0f) continue
            if (roll < weight) {
                chosen = idle
                break
            }
            roll -= weight
        }
        mark("idle:$chosen", now)
        recentIdle.addLast(chosen)
        while (recentIdle.size > 3) recentIdle.removeFirst()
        return chosen
    }

    private fun cooldown(idle: WordSiegeMascotIdle): Long = when (idle) {
        WordSiegeMascotIdle.WATCH -> 0L
        WordSiegeMascotIdle.LOOK_AROUND -> 25_000L
        WordSiegeMascotIdle.NOD -> 30_000L
        WordSiegeMascotIdle.HOP -> 50_000L
        WordSiegeMascotIdle.SPARKLE -> 40_000L
        WordSiegeMascotIdle.DANCE -> 200_000L
        WordSiegeMascotIdle.STRETCH -> 360_000L
        WordSiegeMascotIdle.CHAT -> 60_000L
        WordSiegeMascotIdle.WANDER -> 240_000L
        WordSiegeMascotIdle.PEEK -> 40_000L
        WordSiegeMascotIdle.CHASE -> 420_000L
        WordSiegeMascotIdle.THINK -> 70_000L
        WordSiegeMascotIdle.WAVE -> 180_000L
        WordSiegeMascotIdle.SWAY -> 90_000L
        WordSiegeMascotIdle.WINK -> 80_000L
        WordSiegeMascotIdle.BALANCE -> 240_000L
        WordSiegeMascotIdle.CLAP -> 150_000L
        WordSiegeMascotIdle.PEEKABOO -> 200_000L
        WordSiegeMascotIdle.KISS -> 300_000L
        WordSiegeMascotIdle.SNEEZE -> 400_000L
        WordSiegeMascotIdle.NUZZLE -> 120_000L
        WordSiegeMascotIdle.GIGGLE -> 100_000L
        WordSiegeMascotIdle.SHIVER -> 300_000L
        WordSiegeMascotIdle.LOVE -> 240_000L
        WordSiegeMascotIdle.PROUD -> 150_000L
        WordSiegeMascotIdle.BOUNCE -> 90_000L
        WordSiegeMascotIdle.SHY -> 200_000L
    }

    /** Picks a line it has not said recently. */
    fun line(options: List<Pair<String, String>>, name: String?, number: Int = 0, word: String = ""): String {
        val usable = options.filter { name != null || !it.first.contains("%s") }.ifEmpty { options }
        val fresh = usable.filter { it.first !in recentLines }.ifEmpty { usable }
        val chosen = fresh[random.nextInt(fresh.size)]
        recentLines.addLast(chosen.first)
        while (recentLines.size > 12) recentLines.removeFirst()
        val text = sh(chosen.first, chosen.second)
        return text.replace("%s", name ?: "").replace("%n", number.toString()).replace("%w", word)
            .replace(" !", "!").replace(" ,", ",").trim()
    }

    /** Winter months (and late nights) make shivering believable. */
    private fun coldSeason(): Boolean {
        val calendar = java.util.Calendar.getInstance()
        val month = calendar.get(java.util.Calendar.MONTH)
        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        return month in setOf(java.util.Calendar.DECEMBER, java.util.Calendar.JANUARY, java.util.Calendar.FEBRUARY) || hour < 5
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE / 2
    }
}

private const val STAGE = -1
private const val VISIT = -2
private const val USER_ANCHOR = -3

/** How long the mascot keeps a perch it fled to before going back to the player's safe spot. */
private const val SAFE_SPOT_RETURN_MILLIS = 6_000L

/** Eve's box against Obi's: a little taller, and wide enough for her side view while walking. */
private const val EVE_IN_GAME_SCALE = 1.1f
private const val EVE_BOX_ASPECT = 1.2f
/** Eve's walking pace when her box is 128 dp tall (her Walk clip's stride), and how much brisker it may get. */
private const val EVE_WALK_DP_PER_SEC_AT_128 = 46f
private const val EVE_MAX_WALK_RATE = 2f
/** About how long a trip should take her before she steps out more briskly. */
private const val EVE_TRIP_SECONDS = 2.2f

/** A drifting letter the mascot sometimes chases for fun. Positions are area fractions. */
private data class WordSiegeMascotChase(val id: Int, val letter: String, val start: Offset, val end: Offset)

/**
 * A living companion layer: place it over a game area with `Modifier.matchParentSize()`.
 * The mascot flies in, perches on one of [anchors] (fractions of the area, 0..1, of its centre),
 * flies to another perch when tapped, celebrates a win on centre stage, comforts after a loss and
 * sometimes speaks in a bubble. Touches outside the mascot pass through to the game; with
 * [touches] (see [wordSiegeMascotTouchWatcher]) it glances wherever the player touches.
 */
@Composable
internal fun WordSiegeMascotCompanion(
    anchors: List<Offset>,
    mascotSize: Dp,
    moveId: Long?,
    lastMoveMine: Boolean,
    playerTurn: Boolean,
    modifier: Modifier = Modifier,
    moveScore: Int = 0,
    capturedCells: Int = 0,
    opponentCaptured: Int = 0,
    moveCell: Int? = null,
    pendingCells: Collection<Int> = emptyList(),
    requestedEmotion: WordSiegeMascotEmotion? = null,
    urgency: Float = 0f,
    momentum: Float = 0f,
    idleGazeX: Float = 0f,
    idleGazeY: Float = .2f,
    typingKey: Int = 0,
    signal: WordSiegeMascotSignal? = null,
    outcome: WordSiegeMascotOutcome? = null,
    playerName: String? = null,
    greet: Boolean = true,
    stageY: Float = .42f,
    celebrationScale: Float = 1.7f,
    touches: WordSiegeMascotTouchState? = null,
    visit: WordSiegeMascotVisit? = null,
    /** The player's profile gender; picks the pink girl look by default for female players. */
    playerGender: String? = null,
    /** A fixed greeting instead of the usual one (e.g. the bilingual first-run welcome). */
    greeting: String? = null,
    /** Something to say right now with a little hop; a new key says it again. */
    announcement: Pair<Int, String>? = null,
    /** A hint to give now: the mascot thinks, points and says it; a new key gives it again. */
    hint: Pair<Int, String>? = null,
    /** Mascots are purchased characters: without one the companion stays hidden. */
    requireOwnership: Boolean = true,
    /** Always show this character (the first-run welcome uses the classic one). */
    forcedSkin: WordSiegeMascotSkin? = null,
    /** Which side of the mascot the speech bubble prefers (screens with key content above use below). */
    bubblePlacement: WordSiegeMascotBubblePlacement = WordSiegeMascotBubblePlacement.PREFER_ABOVE,
    /** Explicit opt-in for menu scenes; game companions keep their original size and schedule. */
    ambientScenes: Boolean = false,
    /** Speech bubbles are shown everywhere by default; the mascot never speaks aloud (no voice audio). */
    allowSpeech: Boolean = true,
    /** The home screen: shows its hello (missing you, first meeting after a purchase) in a speech bubble, once per app session. */
    greetAloud: Boolean = false,
    positionKey: String = "arena",
    /**
     * Match screens keep the mascot on safe spots only. With this set, a drag no longer leaves
     * the mascot at any point: it reports where it was dropped (area fractions) and how far it
     * was dragged (px), and the mascot flies back to its first perch, which the screen may move.
     */
    onDropSpot: ((dropped: Offset, dragDelta: Offset) -> Unit)? = null,
) {
    if (anchors.isEmpty()) return
    val context = LocalContext.current
    val ownedSkins = WordSiegeMascotOwnership.owned
    // The throne owner is served by the Altın Kral for the week, mascot bought or not.
    val throneKing = SonHarfCosmetics.throneChampion
    // Eve (owned and chosen) takes the mascot's place: the same spots, trips and reactions.
    val eve = forcedSkin == null && EveOwnership.activeForCurrentUser(context)
    if (requireOwnership && ownedSkins.isEmpty() && !throneKing && !eve) return
    val bond = remember { WordSiegeMascotBond(context) }
    val mind = remember { WordSiegeMascotMind() }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalView.current.findViewTreeLifecycleOwner()?.lifecycle
    var foreground by remember { mutableStateOf(lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    val requestedSize = mascotSize * 1.3f
    val placementPrefs = remember(context) { context.getSharedPreferences("mascot_placement", Context.MODE_PRIVATE) }
    val safeSpots = onDropSpot != null
    val currentOnDropSpot by rememberUpdatedState(onDropSpot)
    // A free spot saved earlier is ignored where only safe spots are allowed.
    var userPoint by remember(positionKey, safeSpots) { mutableStateOf(
        if (!safeSpots && placementPrefs.contains("$positionKey:x")) Offset(
            placementPrefs.getFloat("$positionKey:x", .5f).coerceIn(0f, 1f),
            placementPrefs.getFloat("$positionKey:y", .5f).coerceIn(0f, 1f)) else null) }
    var dragging by remember { mutableStateOf(false) }
    var dragCenter by remember { mutableStateOf(Offset.Zero) }
    // How far the finger travelled in this drag; a mascot boxed into a small slot cannot follow it.
    var dragTravel by remember { mutableStateOf(Offset.Zero) }
    val firstName = playerName?.trim()?.split(' ')?.firstOrNull()?.takeIf { it.isNotBlank() && it.length <= 14 }

    var anchorIndex by remember { mutableIntStateOf(0) }
    var homeIndex by remember { mutableIntStateOf(0) }
    var visitPoint by remember { mutableStateOf(Offset(.5f, .5f)) }
    var fromPosition by remember { mutableStateOf(Offset.Unspecified) }
    val flight = remember { Animatable(0f) }
    var flying by remember { mutableStateOf(false) }
    // How brisk Eve's steps are on the current walk (set with each trip).
    var eveWalkRate by remember { mutableStateOf(1f) }
    var flightId by remember { mutableIntStateOf(0) }
    val scale = remember { Animatable(1f) }
    var speech by remember { mutableStateOf<String?>(null) }
    var speechId by remember { mutableIntStateOf(0) }
    var talking by remember { mutableStateOf(false) }
    var speechJob by remember { mutableStateOf<Job?>(null) }
    // The current multi-step trip (visit, celebration, escape); a new one replaces the old.
    var tripJob by remember { mutableStateOf<Job?>(null) }
    var actionKey by remember { mutableLongStateOf(0L) }
    var action by remember { mutableStateOf<WordSiegeMascotAction?>(null) }
    var watching by remember { mutableStateOf(true) }
    var stageEmotion by remember { mutableStateOf<WordSiegeMascotEmotion?>(null) }
    var busy by remember { mutableStateOf(false) }
    var lastTypingAt by remember { mutableLongStateOf(0L) }
    var lastInteractionAt by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var glanceKey by remember { mutableIntStateOf(0) }
    var glance by remember { mutableStateOf(Offset.Zero) }
    var lastEscapeAt by remember { mutableLongStateOf(0L) }
    var chase by remember { mutableStateOf<WordSiegeMascotChase?>(null) }
    val chaseProgress = remember { Animatable(0f) }
    var snackLetter by remember { mutableStateOf("A") }
    var guestSkin by remember { mutableStateOf<WordSiegeMascotSkin?>(null) }
    var guestAction by remember { mutableStateOf(WordSiegeMascotAction.WAVE) }
    var guestKey by remember { mutableLongStateOf(0L) }
    val guestProgress = remember { Animatable(0f) }
    var ambientSceneIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(foreground) {
        if (!foreground) {
            tripJob?.cancel(); speechJob?.cancel()
            guestSkin = null; chase = null; speech = null; stageEmotion = null
            talking = false; busy = false; watching = true; dragging = false
            if (userPoint != null) anchorIndex = USER_ANCHOR
            scale.snapTo(1f)
        } else lastInteractionAt = SystemClock.uptimeMillis()
    }
    val tapTimes = remember { ArrayDeque<Long>() }
    var tapBond by remember { mutableIntStateOf(0) }
    val initialSignalKey = remember { signal?.key }
    val initialVisitKey = remember { visit?.key }
    val initialOutcome = remember { outcome }
    // A win earns a party hat (or the purchased victory crown) for the rest of the screen;
    // otherwise Obi wears the hat bought for it in the store (if any).
    val hat = when {
        // The king's own jewelled crown never shares the head with a hat.
        throneKing && forcedSkin == null -> WordSiegeMascotHat.NONE
        outcome != WordSiegeMascotOutcome.WIN -> SonHarfCosmetics.mascotHat
        SonHarfCosmetics.crownVictory -> WordSiegeMascotHat.CROWN
        else -> WordSiegeMascotHat.PARTY
    }

    // Long-pressing the mascot switches between the blue orb and the pink girl; the choice is kept.
    // Re-read whenever the choice changes anywhere (e.g. the profile's "Kullan"), not only at start.
    val skinChoice = remember(MascotSkinChoice.version) { bond.skinChoice }
    var showPicker by remember { mutableStateOf(false) }
    val preferred = skinChoice ?: if (playerGender?.trim()?.lowercase() in FEMALE_GENDERS) {
        WordSiegeMascotSkin.PINK
    } else {
        WordSiegeMascotSkin.ORB
    }
    // Only characters the player owns can appear.
    val skin = forcedSkin ?: when {
        throneKing -> WordSiegeMascotSkin.GOLD_KING
        !requireOwnership || preferred in ownedSkins -> preferred
        else -> ownedSkins.minBy { it.ordinal }
    }

    // Each character has its own temperament and voice.
    val personality = if (eve) WordSiegeMascotPersonality.EVE else WordSiegeMascotPersonality.of(skin)
    val currentPersonality by rememberUpdatedState(personality)
    val currentUrgency by rememberUpdatedState(urgency)
    val currentPendingCount by rememberUpdatedState(pendingCells.size)
    val currentAnchors by rememberUpdatedState(anchors)
    val currentName by rememberUpdatedState(firstName)
    val currentPlayerTurn by rememberUpdatedState(playerTurn)

    LaunchedEffect(typingKey) {
        lastTypingAt = SystemClock.uptimeMillis()
        lastInteractionAt = lastTypingAt
    }
    LaunchedEffect(moveId, pendingCells.size) { lastInteractionAt = SystemClock.uptimeMillis() }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val areaWidth = constraints.maxWidth.toFloat()
        val areaHeight = constraints.maxHeight.toFloat()
        val displayedSize = with(density) { min(requestedSize.toPx(), min(areaWidth, areaHeight)).toDp() }
        val baseSizePx = with(density) { displayedSize.toPx() }
        val marginPx = with(density) { 4.dp.toPx() }
        val area by rememberUpdatedState(Size(areaWidth, areaHeight))

        fun anchorCenter(index: Int, sizePx: Float): Offset {
            val w = area.width
            val h = area.height
            val raw = when (index) {
                STAGE -> Offset(w / 2f, h * stageY)
                VISIT -> Offset(visitPoint.x * w, visitPoint.y * h)
                USER_ANCHOR -> userPoint?.let { Offset(it.x * w, it.y * h) } ?: Offset(w / 2f, h / 2f)
                else -> {
                    val anchor = currentAnchors[index.coerceIn(0, currentAnchors.lastIndex)]
                    Offset(anchor.x * w, anchor.y * h)
                }
            }
            return mascotBoundCenter(raw, area, sizePx, marginPx)
        }

        /** Where the first trip starts: Obi flies in from the top corner, Eve walks in from the side. */
        fun entrance(target: Offset): Offset =
            if (eve) Offset(area.width + baseSizePx, target.y) else Offset(area.width + baseSizePx, -baseSizePx)

        fun currentCenter(): Offset {
            if (dragging) return mascotBoundCenter(dragCenter, area, baseSizePx, marginPx)
            val sizePx = baseSizePx * scale.value
            val target = anchorCenter(anchorIndex, sizePx)
            if (anchorIndex == USER_ANCHOR && !flying) return target
            val start = if (fromPosition.isSpecified) fromPosition else entrance(target)
            val t = flight.value
            if (t >= 1f) return target
            // A curved flight path that rises above both ends, like a real hop through the air.
            // Eve never flies: she walks the straight way on her paws.
            val lift = max(abs(target.x - start.x) * .25f, baseSizePx * .6f)
            val control = if (eve) Offset((start.x + target.x) / 2f, (start.y + target.y) / 2f)
            else Offset((start.x + target.x) / 2f, min(start.y, target.y) - lift)
            val u = 1f - t
            val half = baseSizePx * scale.value / 2f
            val x = u * u * start.x + 2f * u * t * control.x + t * t * target.x
            val y = u * u * start.y + 2f * u * t * control.y + t * t * target.y
            // Only the entrance may start outside; once inside, the flight stays within the area.
            return if (!fromPosition.isSpecified) Offset(x, y) else Offset(
                x.coerceIn(half, max(half, area.width - half)),
                y.coerceIn(half, max(half, area.height - half)),
            )
        }

        /** The current character's lines for [topic], or the shared ones. */
        fun lines(topic: WordSiegeMascotTopic, fallback: List<Pair<String, String>>) =
            currentPersonality.lines(topic, fallback)

        fun perform(next: WordSiegeMascotAction) {
            action = next
            actionKey += 1L
        }

        /** Makes the eyes dart toward a point of the area (in pixels). */
        fun lookAt(point: Offset) {
            val here = currentCenter()
            glance = Offset(
                ((point.x - here.x) / (area.width * .45f)).coerceIn(-1f, 1f),
                ((point.y - here.y) / (area.height * .45f)).coerceIn(-1f, 1f),
            )
            glanceKey += 1
        }

        fun say(text: String, holdExtraMillis: Long = 0L, explicitRequest: Boolean = false) {
            if (!allowSpeech && !explicitRequest) return
            speechJob?.cancel()
            speechId += 1
            speech = MascotVoice.style(text, skin, speechId)
            speechJob = scope.launch {
                talking = true
                delay(text.length * 34L + 250L)
                talking = false
                delay((1_500L + text.length * 30L + holdExtraMillis).coerceAtMost(5_500L))
                speech = null
            }
        }

        // Where the mascot has only its own small slot (the Son Harf arena) there is no room to
        // walk: Eve stays on her spot and only turns, talks and reacts there.
        val eveStaysPut = eve && areaHeight <= baseSizePx * 1.8f
        val flyTo: suspend (Int, Int) -> Unit = flyTo@{ index, durationMillis ->
            if (eveStaysPut) return@flyTo
            fromPosition = currentCenter()
            anchorIndex = if (index >= 0 && userPoint != null) USER_ANCHOR else index
            if (index >= 0) homeIndex = index
            val id = ++flightId
            flying = true
            // Eve walks: her pace follows her stride at her size (so her paws never slide), a little
            // brisker on a long way so a trip still takes only a couple of seconds.
            val millis = if (!eve) durationMillis else {
                val walkDp = (anchorCenter(anchorIndex, baseSizePx * scale.value) - fromPosition).getDistance() / density.density
                val pace = EVE_WALK_DP_PER_SEC_AT_128 * (baseSizePx * scale.value * EVE_IN_GAME_SCALE / density.density) / 128f
                eveWalkRate = (walkDp / (pace * EVE_TRIP_SECONDS)).coerceIn(1f, EVE_MAX_WALK_RATE)
                (walkDp / (pace * eveWalkRate) * 1_000f).roundToInt().coerceIn(300, 4_500)
            }
            try {
                flight.snapTo(0f)
                flight.animateTo(1f, tween(millis, easing = if (eve) LinearOutSlowInEasing else FastOutSlowInEasing))
                if (guestSkin == null) perform(WordSiegeMascotAction.LAND)
            } finally {
                // A newer flight may have taken over; otherwise never stay stuck "in the air".
                if (id == flightId) flying = false
            }
        }

        /**
         * Starts a multi-step trip in the companion scope, replacing any trip in progress. Game
         * events (a new move, the result) never cut a trip short halfway and strand the mascot.
         */
        fun startTrip(block: suspend CoroutineScope.() -> Unit): Job {
            tripJob?.cancel()
            return scope.launch { if (!dragging) block() }.also { tripJob = it }
        }

        /** Flies beside [point] (area fraction) so it does not hide what it is showing. */
        suspend fun flyBeside(point: Offset, durationMillis: Int, onTop: Boolean = false) {
            val sideX = if (point.x > .5f) -.65f else .65f
            visitPoint = if (onTop) point else Offset(
                point.x + sideX * baseSizePx / max(1f, area.width),
                point.y - .35f * baseSizePx / max(1f, area.height),
            )
            flyTo(VISIT, durationMillis)
            lookAt(Offset(point.x * area.width, point.y * area.height))
        }

        fun otherAnchor(): Int {
            val all = currentAnchors.indices.filter { it != anchorIndex }
            if (all.isEmpty()) return 0
            val here = currentCenter()
            // Prefer somewhere noticeably different, but not always the very farthest spot.
            val sorted = all.sortedByDescending {
                val p = anchorCenter(it, baseSizePx)
                abs(p.x - here.x) + abs(p.y - here.y)
            }
            return sorted[Random.nextInt(min(2, sorted.size))]
        }

        /** Flies to another perch because a finger came close. */
        fun moveOutOfTheWay(now: Long) {
            if (dragging || userPoint != null || busy || flying || chase != null || now - lastEscapeAt < 1_500L) return
            lastEscapeAt = now
            startTrip { flyTo(otherAnchor(), 750) }
        }

        /** The player touched the mascot: a little reaction, then it flies to another perch. */
        fun touchedMascot(now: Long) {
            lastInteractionAt = now
            // The press and the click of one tap arrive separately; count them once.
            if (tapTimes.lastOrNull()?.let { now - it < 350L } != true) tapTimes.addLast(now)
            while (tapTimes.size > 4) tapTimes.removeFirst()
            if (busy || flying || chase != null || now - lastEscapeAt < 400L) return
            lastEscapeAt = now
            if (tapBond < 5) {
                tapBond += 1
                bond.add(1)
            }
            val poked = tapTimes.size >= 3 && now - tapTimes[tapTimes.size - 3] < 2_500L
            startTrip {
                when {
                    poked && mind.chance(.8f) -> say(mind.line(lines(WordSiegeMascotTopic.POKED, WordSiegeMascotLines.poked), currentName))
                    mind.ready("talk:tap", 12_000L, now) && mind.chance(.35f) -> {
                        mind.mark("talk:tap", now)
                        say(mind.line(lines(WordSiegeMascotTopic.TAP, WordSiegeMascotLines.tap), currentName))
                    }
                }
                delay(150L)
                flyTo(otherAnchor(), 800)
            }
        }

        fun memoryLine(): String? {
            val options = buildList {
                if (bond.longestWord.length >= 5) add(mind.line(WordSiegeMascotLines.memoryLongest, currentName, word = bond.longestWord))
                if (bond.wins >= 3) add(mind.line(WordSiegeMascotLines.memoryWins, currentName, number = bond.wins))
                if (bond.winStreak >= 2) add(mind.line(WordSiegeMascotLines.memoryStreak, currentName, number = bond.winStreak))
                if (bond.mood <= -3) add(mind.line(WordSiegeMascotLines.sadMood, currentName))
                if (bond.mood >= 3) add(mind.line(WordSiegeMascotLines.happyMood, currentName))
            }
            return options.randomOrNull()
        }

        // Life loop: arrive, greet, then mostly watch with an occasional, never-repeating gesture.
        LaunchedEffect(Unit) {
            delay(250L)
            if (initialOutcome == null) {
                if (userPoint != null) { anchorIndex = USER_ANCHOR; flight.snapTo(1f) }
                else startTrip { flyTo(0, 1_000) }.join()
            }
            if (greeting != null && initialOutcome == null) {
                delay(300L)
                perform(WordSiegeMascotAction.WAVE)
                say(greeting, holdExtraMillis = 2_500L)
                // A little show for new players: a wave, a dance and a sparkle.
                delay(2_600L)
                perform(WordSiegeMascotAction.DANCE)
                delay(2_200L)
                perform(WordSiegeMascotAction.SPARKLE)
            } else if (greet && initialOutcome == null) {
                val (meetings, daysAway) = bond.meet()
                delay(350L)
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                val weekday = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
                val together = bond.daysTogether()
                // Only the home screen greets with a bubble, and only once per app session.
                val aloud = greetAloud && MascotGreetingSession.claim()
                val mascotName = if (eve) "Eve" else sh(skin.titleTr, skin.titleEn)
                when {
                    aloud && !eve && skin != WordSiegeMascotSkin.GOLD_KING && !MascotIntroductions.done(context, skin) -> {
                        // First time with a newly bought mascot: an excited introduction.
                        MascotIntroductions.markDone(context, skin)
                        perform(WordSiegeMascotAction.CHEER)
                        stageEmotion = WordSiegeMascotEmotion.EXCITED
                        say(mind.line(WordSiegeMascotLines.introHello, currentName, word = mascotName), 600L, explicitRequest = true)
                        delay(3_400L)
                        perform(WordSiegeMascotAction.DANCE)
                        say(mind.line(WordSiegeMascotLines.introWho, currentName, word = mascotName), 600L, explicitRequest = true)
                        delay(3_800L)
                        perform(WordSiegeMascotAction.SPARKLE)
                        say(mind.line(WordSiegeMascotLines.introPromise, currentName, word = mascotName), 900L, explicitRequest = true)
                        delay(3_600L)
                        stageEmotion = null
                        bond.add(10)
                    }
                    aloud && daysAway >= 1L -> {
                        // Missed the player: a short sad look, then joy and a nuzzle that they came back.
                        stageEmotion = WordSiegeMascotEmotion.SAD
                        val missLines = when {
                            daysAway >= 7L -> WordSiegeMascotLines.missedLong
                            daysAway >= 3L -> WordSiegeMascotLines.missed
                            else -> WordSiegeMascotLines.missedDay
                        }
                        say(mind.line(missLines, currentName, number = daysAway.toInt()), 900L, explicitRequest = true)
                        delay(2_600L)
                        stageEmotion = WordSiegeMascotEmotion.HAPPY
                        perform(WordSiegeMascotAction.NUZZLE)
                        delay(2_400L)
                        perform(WordSiegeMascotAction.HOP)
                        say(mind.line(WordSiegeMascotLines.gladBack, currentName), 400L, explicitRequest = true)
                        delay(2_400L)
                        stageEmotion = null
                        bond.add(3)
                    }
                    meetings in MILESTONES -> {
                        perform(WordSiegeMascotAction.CHEER)
                        say(mind.line(WordSiegeMascotLines.milestone, currentName, number = meetings), holdExtraMillis = 800L, explicitRequest = aloud)
                    }
                    together > 0L && together % 365L == 0L -> {
                        perform(WordSiegeMascotAction.SPARKLE)
                        say(mind.line(WordSiegeMascotLines.anniversary, currentName), holdExtraMillis = 800L, explicitRequest = aloud)
                    }
                    meetings <= 1 -> say(mind.line(lines(WordSiegeMascotTopic.GREET_FIRST, WordSiegeMascotLines.greetFirst), currentName), explicitRequest = aloud)
                    daysAway >= 3L -> say(mind.line(WordSiegeMascotLines.missed, currentName), explicitRequest = aloud)
                    mind.chance(.7f) -> {
                        val greetLines = when {
                            hour in 5..10 && mind.chance(.6f) -> WordSiegeMascotLines.morning
                            (hour >= 23 || hour < 5) && mind.chance(.7f) -> WordSiegeMascotLines.night
                            mind.chance(.35f) && weekday == java.util.Calendar.MONDAY -> WordSiegeMascotLines.monday
                            mind.chance(.35f) && weekday == java.util.Calendar.FRIDAY -> WordSiegeMascotLines.friday
                            mind.chance(.35f) && (weekday == java.util.Calendar.SATURDAY || weekday == java.util.Calendar.SUNDAY) -> WordSiegeMascotLines.weekend
                            bond.level >= 2 -> WordSiegeMascotLines.greetBest
                            bond.level == 1 -> WordSiegeMascotLines.greetFriend
                            else -> lines(WordSiegeMascotTopic.GREET, WordSiegeMascotLines.greet)
                        }
                        if (aloud) perform(WordSiegeMascotAction.WAVE)
                        say(mind.line(greetLines, currentName), explicitRequest = aloud)
                    }
                }
            }
            while (true) {
                // After losses it is a little quieter; after wins a little livelier.
                val moodFactor = 1f + bond.mood * .08f
                delay((mind.nextIdleDelay() / moodFactor.coerceIn(.6f, 1.4f)).toLong())
                if (!foreground || dragging || busy || flying || speech != null || chase != null || guestSkin != null) continue
                if (ambientScenes) {
                    // Rotate stories instead of repeatedly drawing the same random idle.
                    val quiet = SystemClock.uptimeMillis() - lastInteractionAt > 40_000L
                    val now = SystemClock.uptimeMillis()
                    if (quiet && mind.ready("screen-knock", 120_000L, now)) {
                        mind.mark("screen-knock", now)
                        startTrip {
                            busy = true
                            try {
                                flyBeside(Offset(.5f, .48f), 900, onTop = true)
                                scale.animateTo(1.65f, tween(700, easing = FastOutSlowInEasing))
                                perform(WordSiegeMascotAction.KNOCK)
                                delay(1_160L)
                                delay(1_548L)
                                val name = currentName.orEmpty()
                                val line = if (SonHarfUiState.language == "en") {
                                    if (name.isBlank()) "Are you there?" else "$name, are you there?"
                                } else if (name.isBlank()) "Orada mısın?" else "$name, orada mısın?"
                                say(line, 1_000L)
                                delay(2_600L)
                                scale.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
                            } finally {
                                busy = false
                                scale.snapTo(1f)
                            }
                            flyTo(homeIndex, 900)
                        }.join()
                    } else {
                        val story = ambientSceneIndex++ % 12
                        startTrip {
                            busy = true
                            watching = false
                            try {
                                when (story) {
                                    0, 4 -> {
                                        val fromLeft = Random.nextBoolean()
                                        val letters = if (SonHarfUiState.language == "en") "ABC" else "AÜİ"
                                        val cube = WordSiegeMascotChase(Random.nextInt(), letters[Random.nextInt(letters.length)].toString(),
                                            Offset(if (fromLeft) .18f else .82f, .48f), Offset(.5f, .5f))
                                        snackLetter = cube.letter
                                        chase = cube
                                        chaseProgress.snapTo(0f)
                                        perform(WordSiegeMascotAction.FOOD_LOOK)
                                        lookAt(Offset(cube.start.x * area.width, cube.start.y * area.height))
                                        delay(900L)
                                        launch { chaseProgress.animateTo(1f, tween(1_200, easing = FastOutSlowInEasing)) }
                                        flyBeside(cube.end, 1_200, onTop = true)
                                        chase = null // The same black cube now belongs to the mouth/hand rig.
                                        perform(WordSiegeMascotAction.EAT)
                                        delay(1_230L)
                                        delay(2_280L)
                                        delay(890L)
                                        perform(WordSiegeMascotAction.BURP)
                                        delay(400L)
                                        delay(1_400L)
                                        perform(WordSiegeMascotAction.HIDE_FACE)
                                        delay(1_100L)
                                    }
                                    2, 6 -> {
                                        // The visiting characters are Obi's friends; Eve just winks.
                                        if (eve || !mind.ready("guest-visit", 90_000L, now)) {
                                            perform(WordSiegeMascotAction.WINK)
                                            delay(mascotActionMillis(WordSiegeMascotAction.WINK))
                                        } else {
                                            mind.mark("guest-visit", now)
                                            guestSkin = if (story == 2) WordSiegeMascotSkin.PINK else WordSiegeMascotSkin.CAT
                                            guestAction = WordSiegeMascotAction.WAVE
                                            guestKey++
                                            guestProgress.snapTo(0f)
                                            guestProgress.animateTo(.25f, tween(1_100, easing = FastOutSlowInEasing))
                                            lookAt(Offset(area.width * .45f, area.height * .5f))
                                            perform(WordSiegeMascotAction.FLINCH)
                                            delay(700L)
                                            guestAction = if (story == 2) WordSiegeMascotAction.KISS else WordSiegeMascotAction.DANCE
                                            guestKey++
                                            delay(1_600L)
                                            stageEmotion = WordSiegeMascotEmotion.ANGRY
                                            perform(WordSiegeMascotAction.CHASE_RUN)
                                            guestAction = WordSiegeMascotAction.CHASE_RUN
                                            guestKey++
                                            launch { guestProgress.animateTo(1f, tween(3_400, easing = LinearEasing)) }
                                            repeat(8) {
                                                val u = guestProgress.value
                                                flyBeside(Offset((.12f + u * .85f).coerceIn(.15f, .85f), .5f + .08f * kotlin.math.sin(u * 9f)), 390, onTop = true)
                                            }
                                            guestSkin = null
                                            stageEmotion = WordSiegeMascotEmotion.HAPPY
                                            perform(WordSiegeMascotAction.WINK)
                                            delay(1_000L)
                                        }
                                    }
                                    8 -> {
                                        perform(WordSiegeMascotAction.GIGGLE)
                                        say(mind.line(WordSiegeMascotLines.giggle, currentName), 600L)
                                        delay(mascotActionMillis(WordSiegeMascotAction.GIGGLE) + 600L)
                                        perform(WordSiegeMascotAction.BOUNCE)
                                        delay(mascotActionMillis(WordSiegeMascotAction.BOUNCE))
                                    }
                                    9 -> {
                                        perform(WordSiegeMascotAction.THINK)
                                        delay(1_400L)
                                        perform(WordSiegeMascotAction.POINT)
                                        say(mind.line(WordSiegeMascotLines.wordFacts, currentName), 1_200L)
                                        delay(3_200L)
                                    }
                                    10 -> {
                                        perform(WordSiegeMascotAction.SHY)
                                        delay(mascotActionMillis(WordSiegeMascotAction.SHY))
                                        perform(WordSiegeMascotAction.LOVE)
                                        say(mind.line(WordSiegeMascotLines.love, currentName), 600L)
                                        delay(mascotActionMillis(WordSiegeMascotAction.LOVE))
                                    }
                                    11 -> {
                                        perform(WordSiegeMascotAction.PROUD_POSE)
                                        say(mind.line(WordSiegeMascotLines.proud, currentName), 400L)
                                        delay(mascotActionMillis(WordSiegeMascotAction.PROUD_POSE))
                                        if (mind.chance(.5f)) {
                                            perform(WordSiegeMascotAction.SHIVER)
                                            delay(mascotActionMillis(WordSiegeMascotAction.SHIVER))
                                        }
                                    }
                                    else -> {
                                        val move = when (story) {
                                            1 -> WordSiegeMascotAction.WINK
                                            3 -> WordSiegeMascotAction.HIDE_FACE
                                            5 -> WordSiegeMascotAction.SNEEZE
                                            else -> WordSiegeMascotAction.BALANCE
                                        }
                                        perform(move)
                                        delay(mascotActionMillis(move))
                                        if (move == WordSiegeMascotAction.SNEEZE) {
                                            perform(WordSiegeMascotAction.GROOM)
                                            delay(1_000L)
                                        }
                                    }
                                }
                                flyTo(homeIndex, 900)
                            } finally {
                                chase = null; guestSkin = null; stageEmotion = null
                                watching = true; busy = false
                            }
                        }.join()
                    }
                    continue
                }
                val now = SystemClock.uptimeMillis()
                // Nobody around for a while: just keep watching (the rig dozes off by itself).
                if (now - lastInteractionAt > 40_000L) {
                    watching = true
                    continue
                }
                val stayCalm = currentUrgency > .3f || currentPendingCount > 0 || now - lastTypingAt < 3_000L
                val choice = mind.pickIdle(
                    now,
                    bond.level,
                    stayCalm,
                    rivalTurn = !currentPlayerTurn,
                    playfulness = moodFactor * currentPersonality.playfulness,
                    bias = currentPersonality.idleBias,
                )
                when (choice) {
                    WordSiegeMascotIdle.WATCH -> watching = true
                    WordSiegeMascotIdle.LOOK_AROUND -> {
                        watching = false
                        perform(WordSiegeMascotAction.LOOK_AROUND)
                    }
                    WordSiegeMascotIdle.NOD -> perform(WordSiegeMascotAction.NOD)
                    WordSiegeMascotIdle.HOP -> {
                        watching = false
                        perform(WordSiegeMascotAction.HOP)
                    }
                    WordSiegeMascotIdle.SPARKLE -> perform(WordSiegeMascotAction.SPARKLE)
                    WordSiegeMascotIdle.THINK -> perform(WordSiegeMascotAction.THINK)
                    WordSiegeMascotIdle.WAVE -> {
                        watching = false
                        perform(WordSiegeMascotAction.WAVE)
                    }
                    WordSiegeMascotIdle.DANCE -> {
                        watching = false
                        perform(WordSiegeMascotAction.DANCE)
                        if (mind.chance(.3f)) {
                            delay(900L)
                            say(mind.line(lines(WordSiegeMascotTopic.DANCE, WordSiegeMascotLines.dance), currentName))
                        }
                    }
                    WordSiegeMascotIdle.STRETCH -> {
                        watching = false
                        perform(WordSiegeMascotAction.STRETCH)
                        if (mind.chance(.4f)) {
                            delay(700L)
                            say(mind.line(lines(WordSiegeMascotTopic.STRETCH, WordSiegeMascotLines.stretch), currentName))
                        }
                    }
                    WordSiegeMascotIdle.CHAT -> {
                        val memory = if (mind.chance(.35f)) memoryLine() else null
                        val chatLines = when {
                            mind.chance(.3f) -> WordSiegeMascotLines.wordFacts
                            bond.level >= 1 && mind.chance(.4f) -> WordSiegeMascotLines.chatFriend
                            else -> lines(WordSiegeMascotTopic.CHAT, WordSiegeMascotLines.chat)
                        }
                        say(memory ?: mind.line(chatLines, currentName))
                    }
                    WordSiegeMascotIdle.WANDER -> {
                        watching = false
                        // With a chosen safe spot it stays home instead of wandering off.
                        if (currentAnchors.size > 1 && !safeSpots) startTrip { flyTo(otherAnchor(), 1_100) }.join()
                    }
                    WordSiegeMascotIdle.PEEK -> {
                        watching = false
                        perform(WordSiegeMascotAction.PEEK)
                    }
                    WordSiegeMascotIdle.SWAY -> perform(WordSiegeMascotAction.SWAY)
                    WordSiegeMascotIdle.WINK -> perform(WordSiegeMascotAction.WINK)
                    WordSiegeMascotIdle.BALANCE -> {
                        watching = false
                        perform(WordSiegeMascotAction.BALANCE)
                    }
                    WordSiegeMascotIdle.CLAP -> perform(WordSiegeMascotAction.CLAP)
                    WordSiegeMascotIdle.PEEKABOO -> perform(WordSiegeMascotAction.HIDE_FACE)
                    WordSiegeMascotIdle.KISS -> perform(WordSiegeMascotAction.KISS)
                    WordSiegeMascotIdle.SNEEZE -> {
                        perform(WordSiegeMascotAction.SNEEZE)
                        if (mind.chance(.5f)) {
                            delay(1_700L)
                            say(mind.line(WordSiegeMascotLines.sneeze, currentName))
                        }
                    }
                    WordSiegeMascotIdle.NUZZLE -> perform(WordSiegeMascotAction.NUZZLE)
                    WordSiegeMascotIdle.GIGGLE -> {
                        perform(WordSiegeMascotAction.GIGGLE)
                        if (mind.chance(.45f)) say(mind.line(WordSiegeMascotLines.giggle, currentName))
                    }
                    WordSiegeMascotIdle.SHIVER -> {
                        perform(WordSiegeMascotAction.SHIVER)
                        if (mind.chance(.5f)) say(mind.line(WordSiegeMascotLines.shiver, currentName))
                    }
                    WordSiegeMascotIdle.LOVE -> {
                        perform(WordSiegeMascotAction.LOVE)
                        if (mind.chance(.4f)) say(mind.line(WordSiegeMascotLines.love, currentName))
                    }
                    WordSiegeMascotIdle.PROUD -> {
                        watching = false
                        perform(WordSiegeMascotAction.PROUD_POSE)
                        if (mind.chance(.35f)) say(mind.line(WordSiegeMascotLines.proud, currentName))
                    }
                    WordSiegeMascotIdle.BOUNCE -> {
                        watching = false
                        perform(WordSiegeMascotAction.BOUNCE)
                        if (mind.chance(.25f)) say(mind.line(WordSiegeMascotLines.bounce, currentName))
                    }
                    WordSiegeMascotIdle.SHY -> {
                        watching = false
                        perform(WordSiegeMascotAction.SHY)
                        if (mind.chance(.35f)) say(mind.line(WordSiegeMascotLines.shy, currentName))
                    }
                    WordSiegeMascotIdle.CHASE -> {
                        // A glowing letter drifts by; it follows it with its eyes, then catches it.
                        watching = false
                        val fromLeft = Random.nextBoolean()
                        val letters = if (SonHarfUiState.language == "en") "ABCDEFGHIJKLMNOPRSTUVWYZ" else "ABCÇDEFGĞHIİKLMNOÖPRSŞTUÜVYZ"
                        val next = WordSiegeMascotChase(
                            id = Random.nextInt(),
                            letter = letters[Random.nextInt(letters.length)].toString(),
                            start = Offset(if (fromLeft) -.05f else 1.05f, .15f + Random.nextFloat() * .35f),
                            end = Offset(if (fromLeft) .7f else .3f, .2f + Random.nextFloat() * .4f),
                        )
                        startTrip {
                            try {
                                chase = next
                                chaseProgress.snapTo(0f)
                                launch { chaseProgress.animateTo(1f, tween(2_700, easing = LinearEasing)) }
                                repeat(9) {
                                    lookAt(chasePosition(next, chaseProgress.value, area))
                                    delay(180L)
                                }
                                val home = homeIndex
                                flyBeside(next.end, 1_000, onTop = true)
                                chase = null
                                perform(WordSiegeMascotAction.SPARKLE)
                                if (mind.chance(.6f)) say(mind.line(WordSiegeMascotLines.chaseCatch, currentName))
                                delay(1_100L)
                                flyTo(home, 1_000)
                            } finally {
                                chase = null
                            }
                        }.join()
                    }
                }
                if (choice != WordSiegeMascotIdle.WATCH) {
                    delay(2_500L)
                    watching = true
                }
            }
        }

        LaunchedEffect(announcement?.first) {
            val text = announcement?.second ?: return@LaunchedEffect
            lastInteractionAt = SystemClock.uptimeMillis()
            perform(WordSiegeMascotAction.HOP)
            say(text, holdExtraMillis = 800L)
        }

        LaunchedEffect(hint?.first) {
            val text = hint?.second ?: return@LaunchedEffect
            lastInteractionAt = SystemClock.uptimeMillis()
            perform(WordSiegeMascotAction.THINK)
            delay(1_300L)
            perform(WordSiegeMascotAction.POINT)
            say(text, holdExtraMillis = 3_500L, explicitRequest = true)
        }

        // Game moments: support, praise and comfort, chosen with restraint.
        LaunchedEffect(signal?.key) {
            val current = signal ?: return@LaunchedEffect
            if (current.key == initialSignalKey || busy) return@LaunchedEffect
            val now = SystemClock.uptimeMillis()
            lastInteractionAt = now
            if (current.word.isNotBlank()) bond.recordWord(current.word)
            fun speakIf(topic: String, cooldown: Long, probability: Float, lines: List<Pair<String, String>>) {
                // Apart from real emergencies it keeps long quiet stretches between remarks.
                val urgent = topic == "critical"
                val chattiness = currentPersonality.chattiness
                if (!urgent && !mind.ready("talk:any", (40_000L / chattiness).toLong(), now)) return
                val chance = if (urgent) probability else (probability * chattiness).coerceAtMost(1f)
                if (mind.ready("talk:$topic", cooldown, now) && mind.chance(chance)) {
                    mind.mark("talk:$topic", now)
                    mind.mark("talk:any", now)
                    say(mind.line(lines, currentName, number = current.count, word = current.word))
                }
            }
            when (current.event) {
                WordSiegeMascotEvent.PRAISE -> speakIf("praise", 60_000L, .15f, lines(WordSiegeMascotTopic.PRAISE, WordSiegeMascotLines.praise))
                WordSiegeMascotEvent.BIG_PRAISE -> {
                    delay(700L)
                    if (mind.ready("act:praise", 30_000L, now)) {
                        mind.mark("act:praise", now)
                        perform(WordSiegeMascotAction.SPARKLE)
                    }
                    speakIf("praise", 30_000L, .5f, lines(WordSiegeMascotTopic.BIG_PRAISE, WordSiegeMascotLines.bigPraise))
                }
                WordSiegeMascotEvent.RARE_WORD -> {
                    delay(500L)
                    perform(WordSiegeMascotAction.SPARKLE)
                    speakIf("rare", 20_000L, .85f, lines(WordSiegeMascotTopic.RARE_WORD, WordSiegeMascotLines.rareWord))
                }
                WordSiegeMascotEvent.COMFORT -> speakIf("comfort", 45_000L, .4f, lines(WordSiegeMascotTopic.COMFORT, WordSiegeMascotLines.comfort))
                WordSiegeMascotEvent.CRITICAL -> {
                    watching = false
                    speakIf("critical", 25_000L, 1f, lines(WordSiegeMascotTopic.CRITICAL, WordSiegeMascotLines.critical))
                }
                WordSiegeMascotEvent.BEHIND -> speakIf("behind", 70_000L, .55f, lines(WordSiegeMascotTopic.BEHIND, WordSiegeMascotLines.behind))
                WordSiegeMascotEvent.RIVAL_STRONG -> {
                    // Let the sad reaction play first, then lift the player's spirits.
                    delay(1_100L)
                    speakIf("rival", 60_000L, .4f, lines(WordSiegeMascotTopic.RIVAL_STRONG, WordSiegeMascotLines.rivalStrong))
                }
                WordSiegeMascotEvent.AHEAD -> {
                    if (mind.ready("talk:ahead", 90_000L, now) && mind.chance(.35f)) perform(WordSiegeMascotAction.NOD)
                    speakIf("ahead", 90_000L, .35f, lines(WordSiegeMascotTopic.AHEAD, WordSiegeMascotLines.ahead))
                }
                WordSiegeMascotEvent.STREAK -> {
                    // Each step of a streak is celebrated a little bigger.
                    delay(600L)
                    if (mind.ready("act:streak", 25_000L, now) || current.count >= 5) {
                        mind.mark("act:streak", now)
                        perform(if (current.count >= 5) WordSiegeMascotAction.CHEER else WordSiegeMascotAction.HOP)
                    }
                    speakIf("streak", 30_000L, if (current.count >= 5) .8f else .4f, lines(WordSiegeMascotTopic.STREAK, WordSiegeMascotLines.streak))
                }
                WordSiegeMascotEvent.STREAK_LOST -> {
                    perform(WordSiegeMascotAction.SHRUG)
                    speakIf("streak-lost", 30_000L, .6f, WordSiegeMascotLines.streakLost)
                }
            }
        }

        // Places worth a visit: freshly won territory, or (practice) a bonus square as a hint.
        // The trip runs in the companion's own scope so a new move cannot cut it short midway.
        LaunchedEffect(visit?.key) {
            val current = visit ?: return@LaunchedEffect
            if (current.key == initialVisitKey) return@LaunchedEffect
            when (current.kind) {
                WordSiegeMascotVisitKind.CAPTURE -> {
                    delay(900L)
                    val now = SystemClock.uptimeMillis()
                    if (busy || flying || !mind.ready("visit:capture", 60_000L, now) || !mind.chance(.4f)) return@LaunchedEffect
                    mind.mark("visit:capture", now)
                    startTrip {
                        val home = homeIndex
                        flyBeside(current.point, 1_000)
                        perform(WordSiegeMascotAction.NOD)
                        if (mind.chance(.5f)) say(mind.line(WordSiegeMascotLines.capture, currentName))
                        delay(1_200L)
                        flyTo(home, 1_000)
                    }
                }
                WordSiegeMascotVisitKind.ANSWER -> {
                    // Right away: the mascot hovers just above the answer so everyone sees whose
                    // answer it is, points at the glowing tiles, then goes home.
                    delay(250L)
                    startTrip {
                        val home = homeIndex
                        val above = Offset(current.point.x, current.point.y - .55f * baseSizePx / max(1f, area.height))
                        flyBeside(above, 900, onTop = true)
                        perform(WordSiegeMascotAction.POINT)
                        delay(3_800L)
                        flyTo(home, 1_000)
                    }
                }
                WordSiegeMascotVisitKind.HINT -> {
                    // Only when the player seems stuck: their turn, nothing placed, no touches for a while.
                    delay(12_000L)
                    val now = SystemClock.uptimeMillis()
                    if (busy || flying || !currentPlayerTurn || currentPendingCount > 0) return@LaunchedEffect
                    if (now - lastInteractionAt < 10_000L || !mind.ready("visit:hint", 45_000L, now)) return@LaunchedEffect
                    mind.mark("visit:hint", now)
                    startTrip {
                        val home = homeIndex
                        flyBeside(current.point, 1_000)
                        perform(WordSiegeMascotAction.NOD)
                        say(mind.line(WordSiegeMascotLines.hint, currentName), holdExtraMillis = 1_000L)
                        delay(2_500L)
                        flyTo(home, 1_000)
                    }
                }
            }
        }

        // Touches on the game: glance at them. A finger on or near the mascot sends it flying
        // to another perch so it never stays in the player's way.
        // With a chosen safe spot, a perch it fled to (a tap, a finger nearby) is only for a moment:
        // it goes back to the player's spot a few seconds later.
        if (safeSpots) LaunchedEffect(anchorIndex, flying, busy, dragging) {
            if (anchorIndex <= 0 || flying || busy || dragging || currentAnchors.size < 2) return@LaunchedEffect
            delay(SAFE_SPOT_RETURN_MILLIS)
            if (!flying && !busy && !dragging && chase == null) startTrip { flyTo(0, 700) }
        }
        LaunchedEffect(touches?.tick) {
            val touch = touches?.position ?: return@LaunchedEffect
            if (!touch.isSpecified) return@LaunchedEffect
            val now = SystemClock.uptimeMillis()
            lastInteractionAt = now
            if (busy || dragging) return@LaunchedEffect
            val here = currentCenter()
            val radius = baseSizePx * scale.value / 2f
            val distance = (touch - here).getDistance()
            when {
                distance <= radius -> Unit // Taps and long presses on the mascot are handled by the view.
                distance < radius * 1.9f -> moveOutOfTheWay(now)
                !flying -> lookAt(touch)
            }
        }
        LaunchedEffect(touches?.dragTick) {
            val drag = touches?.dragPosition ?: return@LaunchedEffect
            if (!drag.isSpecified || busy || dragging || userPoint != null) return@LaunchedEffect
            val now = SystemClock.uptimeMillis()
            lastInteractionAt = now
            val here = currentCenter()
            val radius = baseSizePx * scale.value / 2f
            if ((drag - here).getDistance() < radius * 1.7f) moveOutOfTheWay(now)
        }

        // Match result: fly to centre stage, celebrate or grieve, then return to a perch.
        LaunchedEffect(outcome) {
            val result = outcome ?: return@LaunchedEffect
            // Runs in the companion scope so the celebration always finishes and lands on a perch.
            startTrip {
                busy = true
                try {
                    watching = false
                    chase = null
                    speechJob?.cancel()
                    speech = null
                    when (result) {
                        WordSiegeMascotOutcome.WIN -> {
                            bond.recordWin()
                            stageEmotion = WordSiegeMascotEmotion.EXCITED
                            launch { scale.animateTo(celebrationScale, tween(900)) }
                            flyTo(STAGE, 950)
                            perform(WordSiegeMascotAction.CHEER)
                            val line = if (bond.winStreak >= 2 && mind.chance(.6f)) {
                                mind.line(WordSiegeMascotLines.memoryStreak, currentName, number = bond.winStreak)
                            } else {
                                mind.line(lines(WordSiegeMascotTopic.WIN, WordSiegeMascotLines.win), currentName)
                            }
                            say(line, holdExtraMillis = 1_200L)
                            delay(1_700L)
                            perform(WordSiegeMascotAction.DANCE)
                            delay(2_000L)
                            perform(WordSiegeMascotAction.CLAP)
                            delay(1_000L)
                            if (mind.chance(.3f)) {
                                perform(WordSiegeMascotAction.STRETCH)
                                delay(3_100L)
                            } else {
                                perform(WordSiegeMascotAction.SPARKLE)
                                delay(1_400L)
                            }
                        }
                        WordSiegeMascotOutcome.LOSS -> {
                            bond.recordLoss()
                            stageEmotion = WordSiegeMascotEmotion.TEARY
                            launch { scale.animateTo(1.3f, tween(900)) }
                            flyTo(STAGE, 1_100)
                            delay(700L)
                            say(mind.line(lines(WordSiegeMascotTopic.LOSS, WordSiegeMascotLines.loss), currentName), holdExtraMillis = 1_500L)
                            delay(3_400L)
                            // After the tears, a brave little smile for the player.
                            stageEmotion = WordSiegeMascotEmotion.CALM
                            perform(WordSiegeMascotAction.NOD)
                            delay(1_300L)
                        }
                        WordSiegeMascotOutcome.DRAW -> {
                            stageEmotion = WordSiegeMascotEmotion.SURPRISED
                            launch { scale.animateTo(1.4f, tween(900)) }
                            flyTo(STAGE, 1_000)
                            say(mind.line(lines(WordSiegeMascotTopic.DRAW, WordSiegeMascotLines.draw), currentName))
                            delay(1_200L)
                            stageEmotion = WordSiegeMascotEmotion.HAPPY
                            perform(WordSiegeMascotAction.HOP)
                            delay(2_000L)
                        }
                    }
                    stageEmotion = null
                    launch { scale.animateTo(1f, tween(800)) }
                    flyTo(0, 1_000)
                } finally {
                    stageEmotion = null
                    busy = false
                    watching = true
                    // If the celebration was cut short, still shrink back to normal size.
                    if (scale.targetValue != 1f) scope.launch { scale.animateTo(1f, tween(600)) }
                }
            }
        }

        val sizePx = baseSizePx * scale.value
        val center = currentCenter()
        val target = anchorCenter(anchorIndex, sizePx)
        val start = if (fromPosition.isSpecified) fromPosition else entrance(target)
        val direction = if (flying) sign(target.x - start.x) else 0f

        chase?.let { current ->
            val u = chaseProgress.value
            val travel = chasePosition(current, u, Size(areaWidth, areaHeight))
            val handoff = if (ambientScenes) WordSiegeMascotView.easeInOut((u - .72f) / .28f) else 0f
            val held = center + Offset(sizePx * .240f, sizePx * .214f)
            val p = travel + (held - travel) * handoff
            val tileSize = 30.dp * (1f - handoff) + displayedSize * (.099f * handoff)
            val tilePx = with(density) { tileSize.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((p.x - tilePx / 2f).roundToInt(), (p.y - tilePx / 2f).roundToInt()) }
                    .requiredSize(tileSize)
                    .graphicsLayer {
                        rotationZ = kotlin.math.sin(u * 12f) * 12f * (1f - handoff)
                        alpha = if (ambientScenes) 1f else min(1f, chaseProgress.value * 5f)
                    }
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color(0x99FFF4C2), Color.Transparent)),
                            radius = size.minDimension * .9f,
                        )
                        drawRoundRect(
                            brush = Brush.linearGradient(listOf(Color(0xFF414141), Color(0xFF090909))),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(current.letter, color = Color.White, fontSize = (16f * (1f - handoff) + displayedSize.value * .053f * handoff).sp, fontWeight = FontWeight.Black)
            }
        }

        guestSkin?.let { visitor ->
            val u = guestProgress.value
            val guestPx = baseSizePx * .9f
            val gx = areaWidth * (-.12f + 1.3f * u)
            val gy = areaHeight * (.5f + .08f * kotlin.math.sin(u * 9f))
            WordSiegeMascot(
                moveId = null, lastMoveMine = false, pendingCells = emptyList(), playerTurn = false,
                modifier = Modifier.offset { IntOffset((gx - guestPx / 2f).roundToInt(), (gy - guestPx / 2f).roundToInt()) }
                    .requiredSize(displayedSize * .9f),
                skin = visitor, action = guestAction, actionKey = guestKey,
                requestedEmotion = if (u > .3f) WordSiegeMascotEmotion.SURPRISED else WordSiegeMascotEmotion.HAPPY,
                idleGazeX = if (u > .3f) 1f else 0f,
                flying = false, flightDirection = 1f, hat = WordSiegeMascotHat.NONE,
            )
        }

        // Picking the mascot up and putting it somewhere else (kept for this screen).
        val startDrag: () -> Unit = {
            dragCenter = currentCenter()
            dragTravel = Offset.Zero
            dragging = true
            tripJob?.cancel()
            speechJob?.cancel()
            speech = null; talking = false; chase = null; guestSkin = null
            flying = false; busy = false; stageEmotion = null
            anchorIndex = USER_ANCHOR
            scope.launch { scale.snapTo(1f) }
            lastInteractionAt = SystemClock.uptimeMillis()
        }
        val moveDrag: (Offset) -> Unit = { delta ->
            dragTravel += delta
            dragCenter = mascotBoundCenter(dragCenter + delta, area, baseSizePx, marginPx)
            userPoint = Offset(dragCenter.x / max(1f, area.width), dragCenter.y / max(1f, area.height))
            lastInteractionAt = SystemClock.uptimeMillis()
        }
        val endDrag: () -> Unit = endDrag@{
            val dropped = Offset(dragCenter.x / max(1f, area.width), dragCenter.y / max(1f, area.height))
            val report = currentOnDropSpot
            if (report != null) {
                // Safe spots only: land back on the (possibly newly chosen) home perch.
                visitPoint = dropped
                anchorIndex = VISIT
                userPoint = null
                dragging = false
                report(dropped, dragTravel)
                startTrip {
                    flight.snapTo(1f)
                    flyTo(0, 650)
                    perform(WordSiegeMascotAction.NOD)
                }
                return@endDrag
            }
            userPoint = dropped
            dragging = false
            userPoint?.let { point -> placementPrefs.edit().putFloat("$positionKey:x", point.x)
                .putFloat("$positionKey:y", point.y).apply() }
            perform(WordSiegeMascotAction.NOD)
        }

        if (eve) {
            // Her box is wider than Obi's (her side view while walking) and a little taller, so
            // she reads as big as Obi; she stands on exactly the same spot. Where the mascot has
            // just its own slot (the Son Harf arena) she keeps to the slot's height.
            val eveHeightPx = min(sizePx * EVE_IN_GAME_SCALE, max(sizePx, areaHeight))
            val eveWidthPx = eveHeightPx * EVE_BOX_ASPECT
            // Towards where she walks: 0 = the player, 90 = screen right, 180 = up the screen.
            val heading = if (!flying) 0f else Math.toDegrees(
                kotlin.math.atan2((target.x - start.x).toDouble(), (target.y - start.y).toDouble()),
            ).toFloat()
            EveMascotBody(
                modifier = Modifier
                    .offset { IntOffset((center.x - eveWidthPx / 2f).roundToInt(), (center.y - eveHeightPx / 2f).roundToInt()) }
                    .requiredSize(with(density) { eveWidthPx.toDp() }, with(density) { eveHeightPx.toDp() }),
                action = action,
                actionKey = actionKey,
                emotion = stageEmotion ?: requestedEmotion,
                speaking = talking,
                moving = flying,
                heading = heading,
                walkRate = eveWalkRate,
                glanceKey = glanceKey,
                glanceX = glance.x,
                glanceY = glance.y,
                moveId = moveId,
                lastMoveMine = lastMoveMine,
                moveScore = moveScore,
                capturedCells = capturedCells,
                opponentCaptured = opponentCaptured,
                urgency = urgency,
                onTap = { touchedMascot(SystemClock.uptimeMillis()) },
                onDragStart = startDrag,
                onDrag = moveDrag,
                onDragEnd = endDrag,
            )
        } else Box(
            Modifier
                .offset { IntOffset((center.x - sizePx / 2f).roundToInt(), (center.y - sizePx / 2f).roundToInt()) }
                .requiredSize(displayedSize * scale.value),
        ) {
            WordSiegeMascot(
                moveId = moveId,
                lastMoveMine = lastMoveMine,
                moveScore = moveScore,
                capturedCells = capturedCells,
                opponentCaptured = opponentCaptured,
                moveCell = moveCell,
                pendingCells = pendingCells,
                playerTurn = playerTurn,
                requestedEmotion = stageEmotion ?: requestedEmotion,
                modifier = Modifier.matchParentSize(),
                urgency = urgency,
                momentum = (momentum + bond.mood * .05f).coerceIn(-1f, 1f),
                idleGazeX = idleGazeX,
                idleGazeY = idleGazeY,
                typingKey = typingKey,
                actionKey = actionKey,
                action = action,
                flying = flying && guestSkin == null,
                snackLetter = snackLetter,
                flightDirection = direction,
                speaking = talking,
                watching = watching && !busy,
                glanceKey = glanceKey,
                glanceX = glance.x,
                glanceY = glance.y,
                hat = hat,
                skin = skin,
                // A long press opens the character picker.
                onLongPress = if (forcedSkin == null) ({ if (!busy) showPicker = true }) else null,
                onDragStart = startDrag,
                onDrag = moveDrag,
                onDragEnd = endDrag,
                onTap = { touchedMascot(SystemClock.uptimeMillis()) },
            )
        }

        // A companion boxed into its own slot (the Son Harf arena) has no room for a bubble: it
        // would be cut off to a stray tail. There the screen shows the words (a hint goes under
        // the clock) and the mascot only acts.
        val bubbleRoom = areaHeight > baseSizePx * 1.8f
        if (bubbleRoom) speech?.let { text ->
            WordSiegeMascotSpeechBubble(
                text = text,
                id = speechId,
                mascotCenter = center,
                mascotRadius = sizePx / 2f,
                areaWidth = areaWidth,
                areaHeight = areaHeight,
                placement = bubblePlacement,
            )
        }

        if (showPicker) {
            WordSiegeMascotPicker(
                current = skin,
                owned = ownedSkins,
                onPick = { next ->
                    showPicker = false
                    if (next != skin) {
                        bond.skinChoice = next
                        perform(WordSiegeMascotAction.SPARKLE)
                        // The newly chosen character introduces itself in its own voice.
                        say(mind.line(WordSiegeMascotPersonality.of(next).lines(WordSiegeMascotTopic.HELLO, WordSiegeMascotLines.skinNew), currentName))
                    }
                },
                onDismiss = { showPicker = false },
            )
        }
    }
}

/** Character picker: every look is shown alive, so the player sees exactly what they get. */
@Composable
internal fun WordSiegeMascotPicker(
    current: WordSiegeMascotSkin,
    owned: Set<WordSiegeMascotSkin>,
    onPick: (WordSiegeMascotSkin) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(sh("KAPAT", "CLOSE"), fontWeight = FontWeight.Black) }
        },
        title = {
            Text(sh("Maskotunu seç", "Choose your mascot"), fontWeight = FontWeight.Black, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Only characters the player owns are shown; the rest live in the shop.
                WordSiegeMascotSkin.entries.filter { it in owned }.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { option ->
                            val selected = option == current
                            val unlocked = option in owned
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) Color(0xFFEDE4FF) else Color(0xFFF6F7FB))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color(0xFF8B5CF6) else Color(0xFFE1E4EC),
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clickable(enabled = unlocked) { onPick(option) }
                                    .graphicsLayer { alpha = if (unlocked) 1f else .45f }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                WordSiegeMascot(
                                    moveId = null,
                                    lastMoveMine = false,
                                    pendingCells = emptyList(),
                                    playerTurn = false,
                                    modifier = Modifier.size(107.9.dp),
                                    watching = true,
                                    skin = option,
                                    onTap = { if (unlocked) onPick(option) },
                                )
                                Text(
                                    sh(option.titleTr, option.titleEn),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    color = Color(0xFF1B2140),
                                )
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (owned.size < WordSiegeMascotSkin.entries.count { it.listed }) {
                    Text(
                        sh("Yeni arkadaşlar Mağaza › Maskotlar bölümünde ✨", "Find new friends in Shop › Mascots ✨"),
                        fontSize = 11.sp,
                        color = Color(0xFF5B6478),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    )
}

private val MILESTONES = setOf(10, 25, 50, 100, 250, 500, 1_000)
private val FEMALE_GENDERS = setOf("kadın", "kadin", "female", "woman", "f")

/** Position (px) of a chased letter: a lazy drift with a gentle wave. */
private fun chasePosition(chase: WordSiegeMascotChase, t: Float, area: Size): Offset {
    val x = chase.start.x + (chase.end.x - chase.start.x) * t
    val y = chase.start.y + (chase.end.y - chase.start.y) * t + kotlin.math.sin(t * 3f * PI_F) * .05f
    return Offset(x * area.width, y * area.height)
}

private const val PI_F = 3.1415927f

/** Silent speech: a small comic bubble that types out what the mascot says. */
@Composable
private fun WordSiegeMascotSpeechBubble(
    text: String,
    id: Int,
    mascotCenter: Offset,
    mascotRadius: Float,
    areaWidth: Float,
    areaHeight: Float = Float.POSITIVE_INFINITY,
    placement: WordSiegeMascotBubblePlacement = WordSiegeMascotBubblePlacement.PREFER_ABOVE,
) {
    val density = LocalDensity.current
    val appear = remember(id) { Animatable(0f) }
    var shown by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(id) {
        launch { appear.animateTo(1f, spring(dampingRatio = .55f, stiffness = 420f)) }
        for (i in 1..text.length) {
            shown = i
            delay(34L)
        }
    }
    val marginPx = with(density) { 6.dp.toPx() }
    val tailPx = with(density) { 9.dp.toPx() }
    val cornerPx = with(density) { 14.dp.toPx() }
    val maxWidthPx = min(areaWidth - marginPx * 2f, with(density) { 220.dp.toPx() }).roundToInt().coerceAtLeast(1)
    // Written during layout, read while drawing the tail in the same frame.
    val geometry = remember { FloatArray(2) }
    val border = Brush.linearGradient(listOf(Color(0xFF56E4F7), Color(0xFFB266F5)))

    Box(
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints(maxWidth = maxWidthPx))
                val fitsAbove = mascotCenter.y - mascotRadius - tailPx - placeable.height > marginPx
                val fitsBelow = mascotCenter.y + mascotRadius * .85f + tailPx + placeable.height < areaHeight - marginPx
                val above = when (placement) {
                    WordSiegeMascotBubblePlacement.PREFER_ABOVE -> fitsAbove
                    WordSiegeMascotBubblePlacement.PREFER_BELOW -> !fitsBelow && fitsAbove
                }
                val x = (mascotCenter.x - placeable.width / 2f)
                    .coerceIn(marginPx, max(marginPx, areaWidth - placeable.width - marginPx))
                val y = if (above) mascotCenter.y - mascotRadius * .85f - tailPx - placeable.height
                    else mascotCenter.y + mascotRadius * .85f + tailPx
                geometry[0] = (mascotCenter.x - x).coerceIn(cornerPx, max(cornerPx, placeable.width - cornerPx))
                geometry[1] = if (above) 1f else 0f
                layout(placeable.width, placeable.height) {
                    placeable.place(x.roundToInt(), y.roundToInt())
                }
            }
            .graphicsLayer {
                val progress = appear.value
                scaleX = .55f + .45f * progress
                scaleY = .55f + .45f * progress
                alpha = progress.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(
                    if (size.width > 0f) geometry[0] / size.width else .5f,
                    if (geometry[1] > .5f) 1f else 0f,
                )
            }
            .drawBehind {
                val tailX = geometry[0]
                val above = geometry[1] > .5f
                val tail = Path().apply {
                    if (above) {
                        moveTo(tailX - tailPx * .8f, size.height - 1f)
                        lineTo(tailX, size.height + tailPx)
                        lineTo(tailX + tailPx * .8f, size.height - 1f)
                    } else {
                        moveTo(tailX - tailPx * .8f, 1f)
                        lineTo(tailX, -tailPx)
                        lineTo(tailX + tailPx * .8f, 1f)
                    }
                    close()
                }
                drawPath(tail, Color.White)
                drawRoundRect(color = Color.White, cornerRadius = CornerRadius(cornerPx, cornerPx))
                drawRoundRect(
                    brush = border,
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        // The full text is laid out from the start so the bubble does not grow while typing.
        Text(
            text = buildAnnotatedString {
                append(text.take(shown))
                withStyle(SpanStyle(color = Color.Transparent)) { append(text.drop(shown)) }
            },
            color = Color(0xFF1B2140),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 3,
        )
    }
}


/** Bumped on every mascot change so all mascots on screen switch to the new choice at once. */
internal object MascotSkinChoice {
    var version by androidx.compose.runtime.mutableIntStateOf(0)
}

/** Once per app session the home mascot greets out loud; later visits to home stay quiet. */
internal object MascotGreetingSession {
    @Volatile private var greeted = false

    @Synchronized
    fun claim(): Boolean {
        if (greeted) return false
        greeted = true
        return true
    }
}

/** Which mascots have already introduced themselves after their purchase (kept on this device). */
internal object MascotIntroductions {
    private const val PREFS = "mascot_introductions"

    fun done(context: android.content.Context, skin: WordSiegeMascotSkin): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getBoolean(skin.id, false)

    fun markDone(context: android.content.Context, skin: WordSiegeMascotSkin) {
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putBoolean(skin.id, true).apply()
    }
}
