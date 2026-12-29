package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.sonharf.game.data.ClubEmblem

private val emblemSymbols = listOf("shield","castle","bolt","flag","star","crown")
private val emblemTones = listOf("gold","forest","ocean","ember","violet","slate")
private fun emblemIcon(symbol: String): ImageVector = when(symbol) {
    "castle" -> Icons.Rounded.Castle
    "bolt" -> Icons.Rounded.Bolt
    "flag" -> Icons.Rounded.Flag
    "star" -> Icons.Rounded.Star
    "crown" -> Icons.Rounded.WorkspacePremium
    else -> Icons.Rounded.Shield
}
private fun emblemSymbolName(symbol: String) = when(symbol) {
    "castle" -> sh("Kale","Castle")
    "bolt" -> sh("Şimşek","Lightning")
    "flag" -> sh("Sancak","Banner")
    "star" -> sh("Yıldız","Star")
    "crown" -> sh("Taç","Crown")
    else -> sh("Kalkan","Shield")
}
private fun emblemToneName(tone: String) = when(tone) {
    "forest" -> sh("Orman","Forest")
    "ocean" -> sh("Okyanus","Ocean")
    "ember" -> sh("Kor","Ember")
    "violet" -> sh("Ametist","Amethyst")
    "slate" -> sh("Çelik","Slate")
    else -> sh("Altın","Gold")
}
internal fun emblemColors(tone: String): Pair<Color,Color> = when(tone) {
    "forest" -> Color(0xFF397A5A) to Color(0xFF143D32)
    "ocean" -> Color(0xFF3185AD) to Color(0xFF183B67)
    "ember" -> Color(0xFFB65445) to Color(0xFF54252D)
    "violet" -> Color(0xFF795FB0) to Color(0xFF362654)
    "slate" -> Color(0xFF687C8D) to Color(0xFF283746)
    else -> Color(0xFF9D752E) to Color(0xFF543916)
}

/** A fully original, high-contrast geometric emblem; no artwork or stats borrowed from another game. */
@Composable internal fun ClubEmblemBadge(
    symbol: String, tone: String, size: Dp = 48.dp, modifier: Modifier = Modifier,
) {
    val (light,dark) = emblemColors(tone)
    val shape=RoundedCornerShape(size*.27f)
    Box(modifier.size(size).clip(shape).background(Brush.verticalGradient(listOf(light,dark)))
        .border(1.5.dp,Color(0xFFF0D49A),shape),contentAlignment=Alignment.Center) {
        Icon(emblemIcon(symbol),sh("Kulüp arması: ","Club emblem: ")+emblemSymbolName(symbol)+" · "+emblemToneName(tone),
            tint=Color(0xFFFFE9BD),modifier=Modifier.size(size*.62f))
    }
}

@Composable internal fun ClubEmblemDialog(current: ClubEmblem, busy: Boolean, onDismiss: () -> Unit, onSave: (String,String) -> Unit) {
    var symbol by remember(current.clubId) { mutableStateOf(current.symbol) }
    var tone by remember(current.clubId) { mutableStateOf(current.tone) }
    AlertDialog(
        onDismissRequest={if(!busy)onDismiss()},
        title={Text(sh("Kulüp arması","Club emblem"))},
        text={
            Column(Modifier.fillMaxWidth().heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                ClubEmblemBadge(symbol,tone,84.dp)
                Text(sh("Şekil","Symbol"),modifier=Modifier.fillMaxWidth(),fontWeight=FontWeight.Bold,fontSize=13.sp)
                emblemSymbols.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        row.forEach { choice ->
                            FilterChip(selected=symbol==choice,onClick={symbol=choice},enabled=!busy,
                                modifier=Modifier.weight(1f),label={Text(emblemSymbolName(choice),fontSize=11.sp,maxLines=1)})
                        }
                    }
                }
                Text(sh("Renk","Color"),modifier=Modifier.fillMaxWidth(),fontWeight=FontWeight.Bold,fontSize=13.sp)
                emblemTones.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        row.forEach { choice ->
                            FilterChip(selected=tone==choice,onClick={tone=choice},enabled=!busy,
                                modifier=Modifier.weight(1f),label={Text(emblemToneName(choice),fontSize=11.sp,maxLines=1)})
                        }
                    }
                }
                Text(sh("Ücretsiz görünüm. Oyun gücünü değiştirmez.","Free appearance. No gameplay advantage."),fontSize=11.sp)
            }
        },
        confirmButton={Button(enabled=!busy,onClick={onSave(symbol,tone)}){Text(if(busy)sh("Kaydediliyor","Saving")else sh("Kaydet","Save"))}},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(sh("Vazgeç","Cancel"))}},
    )
}
