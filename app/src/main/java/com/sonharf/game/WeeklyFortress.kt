package com.sonharf.game

import com.sonharf.game.data.CompetitionCircuit
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class FortressProgress(val cleared: Int, val next: Long?, val total: Int)
internal fun fortressProgress(points: Long, targets: List<Long>): FortressProgress {
    val goals = targets.filter { it > 0L }.distinct().sorted()
    val completed = goals.count { points >= it }
    return FortressProgress(completed, goals.getOrNull(completed), goals.size)
}

internal fun keepLevel(wins: Long) = fortressProgress(wins, listOf(1L,5L,15L,30L,60L))

@Composable internal fun WeeklyFortress(player: String, club: String, points: Long, goals: List<Long>, fixtureWins: Long? = null) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("village_style", 0) }
    val key = "$player/$club/"
    val wins by produceState<Long?>(fixtureWins, key, fixtureWins) {
        value = fixtureWins
        if (fixtureWins == null) {
            try {
                value = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                    CompetitionCircuit.keep().takeIf { it.clubId == club }?.wins
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { value = null }
        }
    }
    val keep = remember(wins) { keepLevel(wins ?: 0L) }
    val progress = remember(points, goals) { fortressProgress(points, goals) }
    var roof by remember(key) { mutableIntStateOf(prefs.getInt(key+"roof",0).coerceIn(0,2)) }
    var night by remember(key) { mutableStateOf(prefs.getBoolean(key+"night",false)) }
    var flag by remember(key) { mutableIntStateOf(prefs.getInt(key+"flag",0).coerceIn(0,2)) }
    var expanded by remember(key) { mutableStateOf(false) }
    val gold = Color(0xFFFFD483)
    val roofs = listOf(Color(0xFFB95142),Color(0xFF247A77),Color(0xFF63548C))
    val flags = listOf(Color(0xFF116C85),Color(0xFFA73246),Color(0xFF664ABC))
    val awarded = progress.total > 0 && progress.cleared == progress.total
    Surface(shape = RoundedCornerShape(20.dp), color = SonHarfSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Canvas(Modifier.fillMaxWidth().height(148.dp)) {
                val w = size.width
                val h = size.height
                val stone = if (night) Color(0xFF8792AA) else Color(0xFFF1DAB9)
                val shade = if (night) Color(0xFF404868) else Color(0xFF9A7566)
                val sky = if (night) listOf(Color(0xFF111F40),Color(0xFF796A99)) else listOf(Color(0xFF76BDD2),Color(0xFFFFE4AD))
                drawRect(Brush.verticalGradient(sky))
                drawCircle(if(night) Color(0xFFFFF4CE) else gold,h*.11f,Offset(w*.8f,h*.22f))
                if(night) repeat(21) { i ->
                    drawCircle(Color.White.copy(alpha=.72f),1.dp.toPx(),Offset(w*((i*37)%101)/101f,h*(.04f+(i*17%43)/100f)))
                }
                fun block(x:Float,y:Float,dx:Float,dy:Float,c:Color) =
                    drawRect(c,Offset(x*w,y*h), Size(dx*w,dy*h))
                fun peak(x:Float,y:Float,span:Float,rise:Float,c:Color) {
                    drawPath(Path().apply {
                        moveTo((x-span)*w,y*h)
                        lineTo(x*w,(y-rise)*h)
                        lineTo((x+span)*w,y*h)
                        close()
                    },c)
                }
                for(i in 0..6) peak(i/6f,.79f,.27f,.29f+(i%3)*.085f,if(night) Color(0xFF324665) else Color(0xFF609587))
                block(0f,.74f,1f,.26f,if(night) Color(0xFF1B3544) else Color(0xFF457461))
                block(.29f,.59f,.42f,.22f,shade)
                val lift = .16f*keep.cleared/keep.total
                for(i in -1..1) {
                    val x = .50f+i*.18f
                    val y = if(i==0) .47f-lift else .51f
                    block(x-.06f,y,.12f,.82f-y,stone)
                    block(x+.025f,y,.035f,.82f-y,shade)
                    for(j in -1..1) block(x+j*.045f-.015f,y-.04f,.03f,.05f,stone)
                    block(x-.012f,y+.05f,.024f,.07f,if(night) gold else shade)
                    if(i==0 || keep.cleared>0) {
                        block(x,y-.23f,.005f,.22f,gold)
                        block(x+.005f,y-.23f,.08f,.086f,if(awarded) gold else flags[flag])
                        block(x+.035f,y-.215f,.016f,.056f,if(awarded) flags[flag] else gold)
                    }
                }
                block(.47f,.67f,.06f,.15f,Color(0xFF513D42))
                for(i in 0..1) {
                    val x = .145f+.71f*i
                    block(x-.084f,.73f,.168f,.18f,stone)
                    peak(x,.73f,.105f,.17f,roofs[roof])
                    block(x-.016f,.79f,.032f,.12f,shade)
                    for(side in -1..1 step 2) block(x+.05f*side-.012f,.78f,.024f,.06f,if(night) gold else shade)
                }
            }
            Column(Modifier.padding(start=14.dp,end=14.dp,bottom=10.dp)) {
                val verifiedWins = wins
                Text(if(verifiedWins==null) sh("Kulüp kalesi","Club fortress") else
                    sh("Kulüp kalesi · Seviye ","Club fortress · Level ")+(keep.cleared+1),color=SonHarfText,fontWeight=FontWeight.Black)
                if(verifiedWins!=null) {
                    Text(sh("Ödüllü savaş zaferi · ","Rewarded war wins · ")+verifiedWins+
                        (keep.next?.let { " / $it" } ?: sh(" · En yüksek seviye"," · Max level")),color=SonHarfMuted,fontSize=13.sp)
                }
                val next = progress.next
                Text(when {
                    awarded -> sh("Haftalık altın sancak kazanıldı","Weekly gold banner earned")
                    next != null -> sh("Haftalık sancak · ${progress.cleared}/${progress.total} görev · Sonraki hedefe ${next-points} puan","Weekly banner · ${progress.cleared}/${progress.total} quests · ${next-points} points to next target")
                    else -> sh("Haftalık görevler bekleniyor","Waiting for weekly missions")
                },color=SonHarfMuted,fontSize=13.sp)
                TextButton(onClick={ expanded = !expanded }) {
                    Text(if(expanded) sh("Kapat","Close") else sh("Evimi ve köyümü düzenle","Customize my village"))
                }
                if(expanded) {
                    Text(sh("Görünüm bu cihazda sana özel kaydedilir.","Your design is saved on this device."),color=SonHarfMuted,fontSize=12.sp)
                    OutlinedButton(onClick={ roof=(roof+1)%3; prefs.edit().putInt(key+"roof",roof).apply() }) {
                        Text(sh("Çatı · ","Roof · ")+listOf(sh("Kiremit","Clay"),sh("Petrol","Teal"),sh("Mor","Purple"))[roof])
                    }
                    OutlinedButton(onClick={ flag=(flag+1)%3; prefs.edit().putInt(key+"flag",flag).apply() }) {
                        Text(sh("Sancak · ","Banner · ")+listOf(sh("Mavi","Blue"),sh("Bordo","Red"),sh("Mor","Purple"))[flag])
                    }
                    OutlinedButton(onClick={ night=!night; prefs.edit().putBoolean(key+"night",night).apply() }) {
                        Text(if(night) sh("Gündüze geç","Day mode") else sh("Geceye geç","Night mode"))
                    }
                }
            }
        }
    }
}
