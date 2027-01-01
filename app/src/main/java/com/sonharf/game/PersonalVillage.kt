package com.sonharf.game

import com.sonharf.game.data.VillageSnapshot
import com.sonharf.game.data.villageRequest
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    var preview by remember(key,house) { mutableIntStateOf(house) }
    val shownHouse=if(expanded) preview else house
    val awarded = progress.total > 0 && progress.cleared == progress.total
    Surface(shape = RoundedCornerShape(20.dp), color = LobbyPalette.Paper) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VillagePortrait(shownHouse,roof,flag,night,awarded,shownHouse!=house)
            Column(Modifier.padding(start=14.dp,end=14.dp,bottom=10.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(sh("Köyüm","My village"),Modifier.weight(1f),color=LobbyPalette.Ink,fontWeight=FontWeight.Black,fontSize=17.sp)
                    TextButton(onClick={preview=house;expanded=!expanded;SonHarfSoundFx.tap()}) {
                        Text(if(expanded) sh("Kapat","Close") else sh("Evimi düzenle","Style my home"),color=LobbyPalette.Accent,fontWeight=FontWeight.Bold)
                    }
                }
                val next = progress.next
                Text(when {
                    awarded -> sh("Haftalık altın sancak kazanıldı","Weekly gold banner earned")
                    next != null -> sh("Haftalık sancak · ${progress.cleared}/${progress.total} görev · Sonraki hedefe ${next-points} kulüp puanı","Earn ${next-points} more points for the next banner tier")
                    else -> sh("Haftalık görevler bekleniyor","Waiting for weekly missions")
                },color=LobbyPalette.Muted,fontSize=13.sp)
                if(expanded) {
                    Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        villageScenes.forEachIndexed { i,scene ->
                            val shape=RoundedCornerShape(10.dp)
                            Box(Modifier.weight(1f).height(54.dp).clip(shape)
                                .border(if(preview==i)2.dp else 1.dp,if(preview==i)Color(0xFFFFD883) else LobbyPalette.Line,shape)
                                .clickable { preview=i;SonHarfSoundFx.tap() }) {
                                Image(rememberArtPainter(scene,210),homeName(i),Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                                Text(if(i==house)"✓" else (i+1).toString(),Modifier.align(Alignment.BottomStart).padding(3.dp)
                                    .background(Color(0xDF06161D),RoundedCornerShape(5.dp)).padding(horizontal=6.dp,vertical=1.dp),
                                    fontSize=11.sp,fontWeight=FontWeight.Black,color=Color.White)
                            }
                        }
                    }
                    if(preview!=house) Text(sh("Ön izleme açık. Evin değişmedi.","Preview only. Your home is unchanged."),
                        color=LobbyPalette.Ink,fontSize=12.sp,fontWeight=FontWeight.Bold)

                    Text(if(online) sh("Hesabında saklamak için kaydet.","Save to keep changes on your account.")
                        else sh("Görünüm bu cihazda sana özel kaydedilir.","Your design is saved on this device."),color=LobbyPalette.Muted,fontSize=12.sp)
                    OutlinedButton(enabled=!busy,onClick={ SonHarfSoundFx.tap();message="";  roof=(roof+1)%3; prefs.edit().putInt(key+"roof",roof).apply() }) {
                        Text(sh("Çatı · ","Roof · ")+listOf(sh("Kiremit","Clay"),sh("Petrol","Teal"),sh("Mor","Purple"))[roof])
                    }
                    OutlinedButton(enabled=!busy,onClick={ SonHarfSoundFx.tap();message="";  flag=(flag+1)%3; prefs.edit().putInt(key+"flag",flag).apply() }) {
                        Text(sh("Sancak · ","Banner · ")+listOf(sh("Mavi","Blue"),sh("Bordo","Red"),sh("Mor","Purple"))[flag])
                    }
                    OutlinedButton(enabled=!busy,onClick={ SonHarfSoundFx.tap();message="";  night=!night; prefs.edit().putBoolean(key+"night",night).apply() }) {
                        Text(if(night) sh("Gündüze geç","Day mode") else sh("Geceye geç","Night mode"))
                    }
                    if(online) {
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        val state = remote
                        if(state!=null) {
                            Button(enabled=!busy && preview==house,onClick={ scope.launch { sync(save=true) } }) {
                                Text(sh("Köyü kaydet","Save village"))
                            }
                            val names = villageScenes.indices.map { homeName(it) }
                            Text(names[state.house.coerceIn(0,3)]+" · "+state.seals+sh(" mühür"," seals"),
                                color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
                            Text(sh("Her galibiyet 1 mühür kazandırır. Geliştirme yalnızca görünümü değiştirir.",
                                "Each win earns one seal. Upgrades are cosmetic."),color=LobbyPalette.Muted,fontSize=12.sp)
                            state.nextCost?.let { price ->
                                var confirm by remember(key,state.revision) { mutableStateOf(false) }
                                Button(enabled=!busy && state.canUpgrade && (preview==house || preview==state.house+1),onClick={confirm=true}) {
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
