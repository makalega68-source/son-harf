package com.sonharf.game

import android.content.Context
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.findViewTreeLifecycleOwner
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotActivity

private const val PACK = "meydan.pck"
private const val SILENT = "muteEffects"
private const val ENGLISH = "english"
private val installLock = Any()

// The Android Godot file adapter only recognises filesDir and cacheDir as private storage.
// noBackupFilesDir is outside its allowed roots. Backup is disabled on the application.
private fun Context.meydanFile() = File(filesDir, "meydan-${BuildConfig.VERSION_CODE}.pck")

// Never load a user-supplied path. Only the signed, bundled asset is copied.
// Godot requires random access. Publish the file atomically after checking its length.
private fun installMeydan(context: Context) = synchronized(installLock) {
    val target = context.meydanFile()
    val expected = context.assets.openFd(PACK).use { it.length }
    check(expected > 0)
    if (target.length() == expected && target.lastModified() >= File(context.applicationInfo.sourceDir).lastModified()) {
        return@synchronized
    }
    val part = File.createTempFile("meydan", ".tmp", context.filesDir)
    try {
        context.assets.open(PACK).use { input ->
            part.outputStream().use { output ->
                check(input.copyTo(output, 128 * 1024) == expected)
                output.fd.sync()
            }
        }
        android.system.Os.rename(part.absolutePath, target.absolutePath)
        context.filesDir.listFiles()?.filter {
            it != target && it.name.matches(Regex("meydan-[0-9]+[.]pck"))
        }?.forEach { it.delete() }
    } finally {
        part.delete()
    }
}

/** Private activity in :meydan. The game never gets the account, chat or room credentials. */
class MeydanActivity : GodotActivity() {
    override fun getCommandLine(): MutableList<String> = super.getCommandLine().toMutableList().apply {
        addAll(listOf("--main-pack", meydanFile().absolutePath, "--rendering-method", "gl_compatibility",
            "--fullscreen", "--", "--embedded"))
        if (BuildConfig.DEBUG) add("--trace-controls")
        if (intent.getBooleanExtra(SILENT, false)) add("--quiet-fx")
        if (intent.getBooleanExtra(ENGLISH, false)) add("--english")
    }

    private fun fullScreenBattle() {
        if (isFinishing || isDestroyed) return
        // The stock embedded engine may set its internal fullscreen flag before
        // Android has actually hidden the three-button navigation strip.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) fullScreenBattle()
    }

    override fun onGodotMainLoopStarted() {
        runOnUiThread { fullScreenBattle() }
        Log.i("KaleMeydani", "Game loop started")
    }

    // GodotActivity's default forceQuit removes the task. Pop only this screen.
    override fun onGodotForceQuit(instance: Godot) {
        runOnUiThread { if (!isFinishing) finish() }
    }

    override fun onGodotRestartRequested(instance: Godot) = onGodotForceQuit(instance)

    override fun onDestroy() {
        super.onDestroy()
        if (!isFinishing) return
        // Native engine state is process-wide. Discard only this dedicated engine
        // process on final exit. Never finish the host task or kill the lobby.
        val pid = android.os.Process.myPid()
        val actual = if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.app.Application.getProcessName()
        } else {
            getSystemService(android.app.ActivityManager::class.java)
                ?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
        }
        if (actual == packageName + ":meydan") android.os.Process.killProcess(pid)
    }
}

internal data class FieldStart(val loading:Boolean, val open:()->Unit)

@Composable
internal fun rememberFieldStart():FieldStart {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = LocalView.current.findViewTreeLifecycleOwner()
    var loading by remember { mutableStateOf(false) }
    val error = sh("Kale açılamadı. Depolama alanını kontrol edip tekrar dene.", "Could not start the battle. Check free space and retry.")
    return FieldStart(loading, start@{
            if (loading) return@start
            loading = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { installMeydan(context.applicationContext) }
                    if (owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) {
                        context.startActivity(Intent(context, MeydanActivity::class.java)
                            .putExtra(SILENT, !SonHarfPreferences.soundEnabled(context))
                            .putExtra(ENGLISH, SonHarfUiState.isEnglish))
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (e: Exception) {
                    Log.w("KaleMeydani", "Cannot open battlefield", e)
                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                } finally { loading = false }
            }
    })
}

@Composable
internal fun MeydanCard(enabled: Boolean = true) {
    val field = rememberFieldStart()
    val loading = field.loading
    val active = enabled && !loading
    val edge = Color(0xFFEAC47E)
    val shape = RoundedCornerShape(17.dp)
    val title = sh("Kale Meydanı", "Castle Field")
    val start = sh("Savaşa gir", "Play battle")
    Box(Modifier.fillMaxWidth().heightIn(min = 116.dp).clip(shape).background(Color(0xFF061B20))
        .border(1.dp, Brush.linearGradient(listOf(edge, Color(0xFF846341), edge)), shape)
        .clickable(enabled = active, role = Role.Button, onClickLabel = start) {
            field.open()
        }, contentAlignment = Alignment.CenterStart) {
        Image(rememberArtPainter(R.drawable.hall_bridge, ArtCache.HERO_MAX_WIDTH_PX), null,
            Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.Center)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color(0xFE06171A), .39f to Color(0xE806171A), .8f to Color(0x280B171A))))
        Image(rememberArtPainter(R.drawable.royal_guard), null,
            Modifier.align(Alignment.BottomEnd).size(117.dp).padding(end = 4.dp), contentScale = ContentScale.Fit)
        Column(Modifier.fillMaxWidth(.71f).padding(start=15.dp, top=11.dp, bottom=11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Color(0xFFFFE3A5), fontFamily = FontFamily.Serif, fontSize = 21.sp,
                lineHeight = 23.sp, fontWeight = FontWeight.Bold)
            Text(sh("3B  ·  Tek oyuncu  ·  2 dk", "3D  ·  Solo  ·  2 min"),
                color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
            Text(if (loading) sh("Hazırlanıyor…","Loading…") else "$start   ›",
                Modifier.background(Color(0xFF036358), RoundedCornerShape(10.dp))
                    .border(1.dp, edge, RoundedCornerShape(10.dp)).padding(vertical = 6.dp, horizontal = 14.dp),
                color = Color(0xFFFFF0D0), fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp)
        }
    }
}
