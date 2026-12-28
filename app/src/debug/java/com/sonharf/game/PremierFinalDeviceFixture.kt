package com.sonharf.game

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*

/** Instrumentation can schedule real screen touches against the actual debug transport deadline. No production clock or input is overridden. */
internal object PremierFinalFixtureTiming {
    @Volatile var startsAt=0L
    @Volatile var acceptedWord:String?=null
    @Volatile var acceptedAt=0L
    @Volatile var keyboardReady=false
    val bounds=java.util.concurrent.ConcurrentHashMap<String,android.graphics.Rect>()
    fun reset(){startsAt=0L;acceptedWord=null;acceptedAt=0L;keyboardReady=false;bounds.clear()}
}

/** Debug-only deterministic transport; the production final UI and keyboard run unchanged.
 * Server arbitration is tested separately in Postgres and with real online accounts. */
@Composable
internal fun PremierFinalDeviceFixture(bot: Boolean) {
    val start = remember { (SystemClock.elapsedRealtime()+10_000L).also { PremierFinalFixtureTiming.startsAt=it } }
    val end = start+10_000L
    var room by remember { mutableStateOf(GameRoomDto(
        id="qa-final",code="QA",hostId="qa-me",guestId=if(bot)null else "qa-rival",
        status="sudden_death",roundNo=3,hostRounds=1,guestRounds=1,isBot=bot,
        finalV1StartAt="2026-12-27T10:00:00Z",finalV1HostReady=true,finalV1GuestReady=!bot,
    )) }
    var submitted by remember { mutableStateOf<String?>(null) }
    if(room.isPremierFinished()) {
        Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().padding(20.dp),
            horizontalAlignment=Alignment.CenterHorizontally) {
            Text(if(room.winnerId=="qa-me") "KAZANDIN!" else "KAYBETTİN",color=SonHarfTheme.TextPrimary,fontSize=26.sp)
            PremierFinalWords(room,"qa-me","tr",SonHarfTheme.TextPrimary)
        }
    } else PremierSimultaneousFinal("tr",room,"qa-me",
        fetch={
            val now=SystemClock.elapsedRealtime()
            val final=now>=end
            val rival=if(bot) "merak" else "mum"
            val next=room.copy(
                status=if(final)"finished" else "sudden_death",
                finalV1HostLocked=submitted!=null,
                finalV1GuestLocked=now>=start+5_000L,
                finalV1HostWord=if(final)submitted else null,
                finalV1GuestWord=if(final)rival else null,
                winnerId=if(final && (submitted?.length ?: 0)>rival.length) "qa-me" else if(final && !bot) "qa-rival" else null,
                winnerIsBot=final && bot && (submitted?.length ?: 0)<rival.length,
            )
            PremierFinalStateDto(next,if(now>=start)"m" else null,(start-now).coerceAtLeast(0L),(end-maxOf(now,start)).coerceAtLeast(0L))
        },
        submit={ word ->
            val clean=word.lowercase(java.util.Locale.forLanguageTag("tr-TR"))
            val accepted=clean=="masa" && SystemClock.elapsedRealtime() in start until end && submitted==null
            if(accepted) { submitted=clean;PremierFinalFixtureTiming.acceptedWord=clean;PremierFinalFixtureTiming.acceptedAt=SystemClock.elapsedRealtime() }
            PremierFinalSubmitDto(room.copy(finalV1HostLocked=submitted!=null),accepted,if(accepted)"accepted" else "not_in_dictionary")
        },
        onRoom={room=it},onForfeit={},
        onKeyBounds={id,bounds->PremierFinalFixtureTiming.bounds[id]=bounds},
        onKeyboardReady={PremierFinalFixtureTiming.keyboardReady=it},
    )
}
