package com.sonharf.game

import android.app.ActivityManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.sonharf.game.data.*
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

internal fun lightEffectsPreference(context: Context): Boolean =
    context.getSharedPreferences("arena_visuals",0).getBoolean("light",
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true)

@Composable internal fun arenaLightEffects(): Boolean {
    val context = LocalContext.current
    return remember(context) { lightEffectsPreference(context) || !android.animation.ValueAnimator.areAnimatorsEnabled() }
}

@Composable internal fun WordReviewButton(word: String, language: String) {
    val scope = rememberCoroutineScope()
    val state = remember(word,language) { mutableStateOf("") }
    FilledTonalButton(colors=ButtonDefaults.filledTonalButtonColors(containerColor=Color(0xFFABEAE9),disabledContainerColor=Color(0xFFAAC7CF)), enabled = state.value in listOf("", "retry"), modifier = Modifier.fillMaxWidth(), onClick = {
        if (state.value == "pending") return@FilledTonalButton
        state.value = "pending"
        scope.launch {
            try {
                state.value = SupabaseProvider.client.postgrest.rpc("tahti_word_review_v1", buildJsonObject {
                    put("p_word",word); put("p_language",language)
                }).decodeAs<String>()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { state.value = "retry" }
        }
    }) {
        Text(when(state.value) {
            "sent", "already_sent" -> sh("İnceleme listesinde · Puanın değişmez","Queued for review · Score unchanged")
            "limit" -> sh("Günlük öneri sınırına ulaştın","Daily suggestion limit reached")
            "pending" -> sh("Gönderiliyor…","Sending…")
            "retry" -> sh("Gönderilemedi · Tekrar dene","Could not send · Retry")
            else -> sh("Bu kelimeyi incelemeye gönder","Suggest this word for review")
        }, color = Color(0xFF073946))
    }
}

@Composable internal fun ArenaInvitation(code: String) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val message = sh("Kelime Tahtı’nda bana katıl! Oda kodu $code", "Join me in Kelime Tahtı! Room code $code")
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "$message\nkelimetahti://arena/$code")
        runCatching { context.startActivity(Intent.createChooser(intent,null)) }
    }) { Text(sh("Arkadaşını davet et","Invite a friend"), color = CircuitBlue) }
}

// Only the scorecard subdirectory is exposed, with a temporary grant to the chosen app.
private fun scoreCard(context: Context, title: String, score: String, detail: String): android.net.Uri {
    val folder = File(context.cacheDir, "scorecards").apply { mkdirs() }
    folder.listFiles()?.filter { it.lastModified() < System.currentTimeMillis()-86_400_000L }?.forEach { it.delete() }
    val file = File.createTempFile("taht-", ".png",folder)
    val image = Bitmap.createBitmap(1080,800,Bitmap.Config.ARGB_8888)
    try {
        val c = Canvas(image)
        val ink = 0xff092331.toInt()
        val gold = 0xffffd585.toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black",Typeface.NORMAL)
            shader = LinearGradient(0f,0f,1080f,800f,0xff125265.toInt(),0xff05111f.toInt(),Shader.TileMode.CLAMP)
        }
        c.drawPaint(paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = 0x3023dddd
        for (radius in 320..760 step 70) c.drawCircle(540f,395f,radius.toFloat(),paint)
        paint.color = gold
        c.drawRoundRect(33f,33f,1047f,767f,51f,51f,paint)
        paint.style = Paint.Style.FILL
        val crown = Path().apply {
            moveTo(464f,102f); lineTo(507f,132f); lineTo(540f,78f); lineTo(573f,132f)
            lineTo(616f,102f); lineTo(600f,170f); lineTo(480f,170f); close()
        }
        c.drawPath(crown,paint)
        fun label(text: String, y: Float, size: Float, color: Int) {
            paint.color = color
            paint.textSize = size
            paint.textSize *= (910f / paint.measureText(text).coerceAtLeast(1f)).coerceAtMost(1f)
            c.drawText(text,540f,y,paint)
        }
        label("KELİME TAHTI",236f,52f,gold)
        label(title,345f,66f,0xffffffff.toInt())
        paint.color = gold
        c.drawRoundRect(78f,395f,1002f,591f,42f,42f,paint)
        label(score,536f,119f,ink)
        label(detail,698f,43f,0xff8decdf.toInt())
        file.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
    } finally { image.recycle() }
    return FileProvider.getUriForFile(context,context.packageName+".scores",file)
}

@Composable internal fun ShareScoreButton(title: String, score: String, detail: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
        busy = true
        scope.launch {
            try {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Kelime Tahtı · $title\n$score · $detail")
                val image = withContext(Dispatchers.IO) { runCatching { scoreCard(context,title,score,detail) }.getOrNull() }
                if (image != null) {
                    send.type = "image/png"
                    send.putExtra(Intent.EXTRA_STREAM,image)
                    send.clipData = ClipData.newUri(context.contentResolver, "Kelime Tahtı", image)
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(Intent.createChooser(send,null)) }
            } finally { busy = false }
        }
    }) { Text(sh("Sonuç kartını paylaş","Share scorecard")) }
}
