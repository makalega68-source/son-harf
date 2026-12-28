package com.sonharf.game

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.sonharf.game.data.SupabaseProvider
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException

/** Legacy cosmetic only. Club ownership comes exclusively from the club RPC. */
internal object ThroneChampion {
    private const val PREFS = "throne_champion"
    private const val KEY_UNTIL = "until"
    private const val KEY_OWNER = "reward_owner"
    fun bindAccount(context: Context, next:AccountCacheSession) {
        val prefs=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
        // An older build saved an anonymous deadline. Never attribute it to a
        // new login. The first successful profile fetch restores earned time.
        SonHarfCosmetics.throneUntil=next.restoredDeadline(
            prefs.getString(KEY_OWNER,null),prefs.getLong(KEY_UNTIL,0L),System.currentTimeMillis())
    }

    fun clearLocal(context:Context) {
        SonHarfCosmetics.throneUntil=0L
        context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun signedIn()=runCatching { SupabaseProvider.client.auth.currentUserOrNull()?.id }.getOrNull()

    suspend fun refresh(context: Context, request:AccountCacheSession) {
        if (!SupabaseProvider.configured || !request.accepts(AccountCaches.session,signedIn())) return
        val me=request.owner
        PublicFrames.invalidate(me)
        val frame=try { PublicFrames.get(me) }
            catch(cancelled:CancellationException) { throw cancelled }
            catch(_:Exception) { return }
        if (!request.accepts(AccountCaches.session,signedIn())) return
        val until=if(frame==ProfileFrameCollection.throneFrame.id) PublicFrames.rewardDeadline(me) ?: 0L else 0L
        SonHarfCosmetics.throneUntil=until
        context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
            .putString(KEY_OWNER,me).putLong(KEY_UNTIL,until).apply()
    }
}

@Composable
internal fun ThroneChampionWatcher() {
    val context = LocalContext.current
    val foreground = rememberAppForeground()
    val request = AccountCaches.session
    LaunchedEffect(foreground,request) {
        if (!foreground || request==null) return@LaunchedEffect
        while (true) {
            ThroneChampion.refresh(context,request)
            delay(5 * 60_000L)
        }
    }
}
