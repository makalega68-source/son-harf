package com.sonharf.game

import com.sonharf.game.data.VillageSnapshot
import com.sonharf.game.data.villageRequest
import kotlinx.coroutines.launch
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


@Composable internal fun PersonalVillage(player: String, club: String, points: Long, goals: List<Long>) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("village_style", 0) }
    val key = "$player/$club/"
    val progress = remember(points, goals) { fortressProgress(points, goals) }
    var roof by remember(key) { mutableIntStateOf(prefs.getInt(key+"roof",0).coerceIn(0,2)) }
    var night by remember(key) { mutableStateOf(prefs.getBoolean(key+"night",false)) }
    var flag by remember(key) { mutableIntStateOf(prefs.getInt(key+"flag",0).coerceIn(0,2)) }
    var expanded by remember(key) { mutableStateOf(false) }
    val online = player!="fixture" && com.sonharf.game.data.SupabaseProvider.configured
    var remote by remember(key) { mutableStateOf<VillageSnapshot?>(null) }
    var busy by remember(key) { mutableStateOf(online) }
    var message by remember(key) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val house = remote?.house ?: 0
    fun applySnapshot(server: VillageSnapshot) {
        remote = server
        if (server.revision > 0) {
            roof = server.roof
            flag = server.banner
            night = server.night
            prefs.edit().putInt(key+"roof",roof).putInt(key+"flag",flag).putBoolean(key+"night",night).apply()
        }
    }
    suspend fun sync(save: Boolean=false, upgrade: Boolean=false) {
        busy = true
        message = ""
        try {
            val payload = if(save) requireNotNull(remote).copy(roof=roof,banner=flag,night=night) else null
            val snapshot = kotlinx.coroutines.withTimeout(12000L) { villageRequest(player,payload,upgrade) }
            applySnapshot(snapshot)
            if(save) message = sh("Hesabına kaydedildi","Saved to your account")
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            message = sh("Bağlantı gecikti. Yenile.","Timed out. Refresh to check.")
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_:Exception) {
            message = sh("Kayıt doğrulanamadı. Güncel köyü yükle.","Unable to verify. Reload your village.")
            remote=null
        } finally { busy=false }
    }
    LaunchedEffect(key) { if(online) sync() }
    val gold = Color(0xFFFFD483)
    val roofs = listOf(Color(0xFFB95142),Color(0xFF247A77),Color(0xFF63548C))
    val flags = listOf(Color(0xFF116C85),Color(0xFFA73246),Color(0xFF664ABC))
    val awarded = progress.total > 0 && progress.cleared == progress.total
    Surface(shape = RoundedCornerShape(20.dp), color = LobbyPalette.Paper) {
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
                val lift = .12f*progress.cleared/progress.total.coerceAtLeast(1)
                for(i in -1..1) {
                    val x = .50f+i*.18f
                    val y = if(i==0) .47f-lift else .51f
                    block(x-.06f,y,.12f,.82f-y,stone)
                    block(x+.025f,y,.035f,.82f-y,shade)
                    for(j in -1..1) block(x+j*.045f-.015f,y-.04f,.03f,.05f,stone)
                    block(x-.012f,y+.05f,.024f,.07f,if(night) gold else shade)
                    if(i==0 || progress.cleared>0) {
                        block(x,y-.23f,.005f,.22f,gold)
                        block(x+.005f,y-.23f,.08f,.086f,if(awarded) gold else flags[flag])
                        block(x+.035f,y-.215f,.016f,.056f,if(awarded) flags[flag] else gold)
                    }
                }
                block(.47f,.67f,.06f,.15f,Color(0xFF513D42))
                for(i in 0..1) {
                    val x = .145f+.71f*i
                    if(house>=1) block(x+.034f,.54f,.03f,.17f,shade)
                    if(house>=2) {
                        block(x-.072f,.60f,.144f,.13f,stone)
                        for(side in -1..1 step 2) block(x+.039f*side-.012f,.624f,.024f,.054f,if(night) gold else shade)
                    }
                    if(house>=3) {
                        block(x-.003f,.31f,.006f,.25f,gold)
                        block(x,.31f,.072f,.075f,flags[flag])
                        block(x-.099f,.90f,.198f,.025f,gold)
                    }
                    block(x-.084f,.73f,.168f,.18f,stone)
                    peak(x,if(house>=2) .60f else .73f,.105f,.17f,roofs[roof])
                    block(x-.016f,.79f,.032f,.12f,shade)
                    for(side in -1..1 step 2) block(x+.05f*side-.012f,.78f,.024f,.06f,if(night) gold else shade)
                }
            }
            Column(Modifier.padding(start=14.dp,end=14.dp,bottom=10.dp)) {
                Text(sh("Köyüm","My village"),color=LobbyPalette.Ink,fontWeight=FontWeight.Black,fontSize=17.sp)
                val next = progress.next
                Text(when {
                    awarded -> sh("Haftalık altın sancak kazanıldı","Weekly gold banner earned")
                    next != null -> sh("Haftalık sancak · ${progress.cleared}/${progress.total} görev · Sonraki hedefe ${next-points} kulüp puanı","Earn ${next-points} more points for the next banner tier")
                    else -> sh("Haftalık görevler bekleniyor","Waiting for weekly missions")
                },color=LobbyPalette.Muted,fontSize=13.sp)
                TextButton(onClick={ expanded = !expanded }) {
                    Text(if(expanded) sh("Kapat","Close") else sh("Evimi ve köyümü düzenle","Customize my village"))
                }
                if(expanded) {
                    Text(if(online) sh("Hesabında saklamak için kaydet.","Save to keep changes on your account.")
                        else sh("Görünüm bu cihazda sana özel kaydedilir.","Your design is saved on this device."),color=LobbyPalette.Muted,fontSize=12.sp)
                    OutlinedButton(enabled=!busy,onClick={ message="";  roof=(roof+1)%3; prefs.edit().putInt(key+"roof",roof).apply() }) {
                        Text(sh("Çatı · ","Roof · ")+listOf(sh("Kiremit","Clay"),sh("Petrol","Teal"),sh("Mor","Purple"))[roof])
                    }
                    OutlinedButton(enabled=!busy,onClick={ message="";  flag=(flag+1)%3; prefs.edit().putInt(key+"flag",flag).apply() }) {
                        Text(sh("Sancak · ","Banner · ")+listOf(sh("Mavi","Blue"),sh("Bordo","Red"),sh("Mor","Purple"))[flag])
                    }
                    OutlinedButton(enabled=!busy,onClick={ message="";  night=!night; prefs.edit().putBoolean(key+"night",night).apply() }) {
                        Text(if(night) sh("Gündüze geç","Day mode") else sh("Geceye geç","Night mode"))
                    }
                    if(online) {
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        val state = remote
                        if(state!=null) {
                            Button(enabled=!busy,onClick={ scope.launch { sync(save=true) } }) {
                                Text(sh("Köyü kaydet","Save village"))
                            }
                            val names = listOf(sh("Başlangıç evi","Starter home"),sh("Dağ evi","Lodge"),
                                sh("Konak","Manor"),sh("Sancaklı köşk","Banner villa"))
                            Text(names[state.house.coerceIn(0,3)]+" · "+state.seals+sh(" mühür"," seals"),
                                color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
                            Text(sh("Her galibiyet 1 mühür kazandırır. Geliştirme yalnızca görünümü değiştirir.",
                                "Each win earns one seal. Upgrades are cosmetic."),color=LobbyPalette.Muted,fontSize=12.sp)
                            state.nextCost?.let { price ->
                                var confirm by remember(key,state.revision) { mutableStateOf(false) }
                                Button(enabled=!busy && state.canUpgrade,onClick={confirm=true}) {
                                    Text(names[state.house+1]+" · "+price+sh(" mühür"," seals"))
                                }
                                if(confirm) AlertDialog(onDismissRequest={confirm=false},
                                    title={Text(names[state.house+1])},
                                    text={Text(sh("$price mühür harcayarak bu evi almak istiyor musun?",
                                        "Spend $price seals on this home?"))},
                                    confirmButton={TextButton(onClick={confirm=false;scope.launch { sync(true,true) }}) {Text(sh("Satın al","Buy"))}},
                                    dismissButton={TextButton(onClick={confirm=false}) {Text(sh("Vazgeç","Cancel"))}})
                            }
                        }
                        if(message.isNotBlank()) Text(message,color=LobbyPalette.Ink,fontSize=13.sp)
                        TextButton(enabled=!busy,onClick={ scope.launch { sync() } }) { Text(sh("Hesaptan yenile","Reload from account")) }
                    }
                }
            }
        }
    }
}
