package com.sonharf.game

import com.sonharf.game.data.VillageSnapshot
import com.sonharf.game.data.SupabaseProvider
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
    var saved by remember(key) { mutableStateOf(VillageAppearance(
        prefs.getInt(key+"roof",0).coerceIn(0,2), prefs.getInt(key+"flag",0).coerceIn(0,2),
        prefs.getBoolean(key+"night",false))) }
    var draft by remember(key) { mutableStateOf(saved) }
    var expanded by remember(key) { mutableStateOf(false) }
    // The debug fixture has no access to accounts or the live economy.
    val online = player!="fixture" && SupabaseProvider.configured
    var remote by remember(key) { mutableStateOf<VillageSnapshot?>(null) }
    var house by remember(key) { mutableIntStateOf(0) }
    var preview by remember(key) { mutableIntStateOf(0) }
    var busy by remember(key) { mutableStateOf(false) }
    var message by remember(key) { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun storeAppearance(appearance: VillageAppearance) {
        saved=appearance
        draft=appearance
        prefs.edit().putInt(key+"roof",appearance.roof).putInt(key+"flag",appearance.banner)
            .putBoolean(key+"night",appearance.night).apply()
    }
    fun applySnapshot(server: VillageSnapshot) {
        remote=server
        house=server.house.coerceIn(0,3)
        preview=house
        // Preserve the legacy device style until its first explicit account save.
        if(server.revision>0) storeAppearance(VillageAppearance(server.roof,server.banner,server.night))
        else draft=saved
    }
    fun cancelPreview() {
        draft=saved
        preview=house
        expanded=false
        message=""
    }
    suspend fun sync(save: Boolean=false, upgrade: Boolean=false) {
        if(busy) return
        val source=remote
        if(save && source==null) return
        if(upgrade && (source==null || !villageUpgradeAllowed(house,preview,source.seals,source.nextCost))) return
        busy=true
        message=""
        try {
            val payload=if(save) requireNotNull(source).copy(roof=draft.roof,banner=draft.banner,night=draft.night) else null
            val snapshot=kotlinx.coroutines.withTimeout(12000L) { villageRequest(player,payload,upgrade) }
            applySnapshot(snapshot)
            if(save) {
                expanded=false
                message=if(upgrade) sh("Yeni evin hazır!","Your new home is ready!") else sh("Hesabına kaydedildi","Saved to your account")
            }
        } catch(e:kotlinx.coroutines.TimeoutCancellationException) {
            // A timed-out write may already have committed. Require a fresh server revision
            // before offering another purchase or save; do not spend a second seal blindly.
            remote=null
            message=sh("Bağlantı gecikti. Yenilemeden tekrar kaydetme.","Timed out. Reload before saving again.")
        } catch(e:kotlinx.coroutines.CancellationException) { throw e }
        catch(_:Exception) {
            remote=null
            message=sh("Kayıt doğrulanamadı. Güncel köyü yükle.","Unable to verify. Reload your village.")
        } finally { busy=false }
    }

    LaunchedEffect(key) { if(online) sync() }

    val shownHouse=if(expanded) preview else house
    val appearance=if(expanded) draft else saved
    val awarded=progress.total>0 && progress.cleared==progress.total
    val editing=expanded && (preview!=house || draft!=saved)
    val next=progress.next
    Surface(shape=RoundedCornerShape(20.dp),color=LobbyPalette.Paper) {
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            VillagePortrait(shownHouse,appearance.roof,appearance.banner,appearance.night,awarded,editing)
            Column(Modifier.padding(start=14.dp,end=14.dp,bottom=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(sh("Köyüm","My village"),Modifier.weight(1f),color=LobbyPalette.Ink,fontWeight=FontWeight.Black,fontSize=19.sp)
                    TextButton(enabled=!busy,onClick={
                        if(expanded) cancelPreview() else { draft=saved;preview=house;expanded=true;message="" }
                        SonHarfSoundFx.tap()
                    }) {
                        Text(if(expanded) sh("Vazgeç","Cancel") else sh("Evimi düzenle","Style my home"),
                            color=LobbyPalette.Accent,fontWeight=FontWeight.Bold)
                    }
                }
                Text(when {
                    awarded -> sh("Haftalık altın sancak kazanıldı","Weekly gold banner earned")
                    next!=null -> sh("Haftalık sancak · ${progress.cleared}/${progress.total} görev · Sonraki hedefe ${next-points} kulüp puanı",
                        "Earn ${next-points} more points for the next banner tier")
                    else -> sh("Haftalık görevler bekleniyor","Waiting for weekly missions")
                },color=LobbyPalette.Muted,fontSize=13.sp)
                val state=remote
                if(state!=null) {
                    Text("${homeName(house)} · ${state.seals} "+sh("mühür","seals"),color=LobbyPalette.Ink,fontSize=16.sp,fontWeight=FontWeight.Black)
                    Text(sh("Her galibiyet 1 mühür kazandırır. Geliştirmeler yalnızca görünümü değiştirir.",
                        "Each win earns one seal. Upgrades change appearance only."),color=LobbyPalette.Muted,fontSize=13.sp)
                    state.nextCost?.let { price ->
                        val remaining=(price.toLong()-state.seals).coerceAtLeast(0L)
                        val ratio=(state.seals.toDouble()/price).coerceIn(0.0,1.0).toFloat()
                        LinearProgressIndicator(progress={ratio},modifier=Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(20)),
                            color=LobbyPalette.Accent,trackColor=LobbyPalette.Line)
                        Text(if(remaining==0L) sh("Bir sonraki ev hazır: ${homeName(house+1)}","Next home ready: ${homeName(house+1)}")
                            else sh("${homeName(house+1)} için $remaining galibiyet daha","$remaining more wins for ${homeName(house+1)}"),
                            color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
                    }
                }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(expanded) {
                    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        villageScenes.forEachIndexed { i,scene ->
                            val shape=RoundedCornerShape(10.dp)
                            Box(Modifier.weight(1f).height(64.dp).clip(shape)
                                .border(if(preview==i)2.dp else 1.dp,if(preview==i)Color(0xFFFFD883) else LobbyPalette.Line,shape)
                                .clickable(enabled=!busy) { preview=i;SonHarfSoundFx.tap() }) {
                                Image(rememberArtPainter(scene,210),homeName(i),Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                                Text(if(i==house)"✓" else (i+1).toString(),Modifier.align(Alignment.BottomStart).padding(3.dp)
                                    .background(Color(0xDF06161D),RoundedCornerShape(5.dp)).padding(horizontal=6.dp,vertical=1.dp),
                                    fontSize=11.sp,fontWeight=FontWeight.Black,color=Color.White)
                            }
                        }
                    }
                    if(editing) Text(sh("Ön izleme · Kaydedilene kadar evin değişmez.","Preview · Your home will not change until you save."),
                        color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
                    Text(if(online) sh("Görünümü hesabında saklamak için kaydet.","Save to keep changes on your account.")
                        else sh("Bu ön izleme yalnızca bu cihazda saklanır.","This preview is saved on this device only."),
                        color=LobbyPalette.Muted,fontSize=12.sp)
                    OutlinedButton(modifier=Modifier.fillMaxWidth(),enabled=!busy,onClick={SonHarfSoundFx.tap();draft=draft.nextRoof()}) {
                        Text(sh("Çatı · ","Roof · ")+listOf(sh("Kiremit","Clay"),sh("Petrol","Teal"),sh("Mor","Purple"))[draft.roof])
                    }
                    OutlinedButton(modifier=Modifier.fillMaxWidth(),enabled=!busy,onClick={SonHarfSoundFx.tap();draft=draft.nextBanner()}) {
                        Text(sh("Sancak · ","Banner · ")+listOf(sh("Mavi","Blue"),sh("Bordo","Red"),sh("Mor","Purple"))[draft.banner])
                    }
                    OutlinedButton(modifier=Modifier.fillMaxWidth(),enabled=!busy,onClick={SonHarfSoundFx.tap();draft=draft.toggleNight()}) {
                        Text(if(draft.night) sh("Gündüze geç","Day mode") else sh("Geceye geç","Night mode"))
                    }
                    if(online) {
                        if(state!=null) {
                            Button(modifier=Modifier.fillMaxWidth(),enabled=!busy && preview==house && (draft!=saved || state.revision==0L),
                                onClick={scope.launch{sync(save=true)}}) {Text(sh("Görünümü kaydet","Save appearance"))}
                            state.nextCost?.let { price ->
                                var confirm by remember(key,state.revision) { mutableStateOf(false) }
                                Button(modifier=Modifier.fillMaxWidth(),enabled=!busy && villageUpgradeAllowed(house,preview,state.seals,price),onClick={confirm=true}) {
                                    Text(homeName(house+1)+" · "+price+sh(" mühür"," seals"))
                                }
                                if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text(homeName(house+1))},
                                    text={Text(sh("$price mühür harcanacak. Bu yalnızca görünümü değiştirir.",
                                        "$price seals will be spent. This only changes appearance."))},
                                    confirmButton={TextButton(onClick={confirm=false;scope.launch{sync(save=true,upgrade=true)}}){Text(sh("Onayla","Confirm"))}},
                                    dismissButton={TextButton(onClick={confirm=false}){Text(sh("Vazgeç","Cancel"))}})
                            }
                        }
                    } else {
                        Button(modifier=Modifier.fillMaxWidth(),enabled=preview==house && draft!=saved,onClick={
                            storeAppearance(draft);expanded=false;message=sh("Bu cihaza kaydedildi","Saved on this device")
                        }) {Text(sh("Görünümü kaydet","Save appearance"))}
                    }
                }
                if(message.isNotBlank()) Text(message,color=LobbyPalette.Ink,fontSize=13.sp)
                if(online && remote==null && !busy) OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick={scope.launch{sync()}}) {
                    Text(sh("Hesaptan yenile","Reload from account"))
                }
            }
        }
    }
}
