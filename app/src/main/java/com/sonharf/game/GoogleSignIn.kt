package com.sonharf.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonharf.game.data.SupabaseProvider
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.CodeVerifierCache
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.createSupabaseClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

internal fun Context.googleActivity(): Activity = generateSequence(this) {
    (it as? ContextWrapper)?.baseContext?.takeIf { base -> base !== it }
}.filterIsInstance<Activity>().firstOrNull { !it.isFinishing && !it.isDestroyed }
    ?: error("google_no_activity")

/** A pending login cannot replace a guest. A link must return to exactly the original player. */
internal object GoogleReturnPolicy {
    const val REDIRECT = "sonharf://auth"
    fun fresh(started: Long, now: Long) = started > 0 && now - started in 0L..600_000L
    fun accepts(owner: String?, current: String?, returned: String, email: String?, google: Boolean): Boolean =
        returned.isNotBlank() && !email.isNullOrBlank() && google && owner == current &&
            (owner == null || owner == returned)
}

/**
 * The Android OAuth registration is bound to an APK certificate. Test runners generate a
 * new debug certificate, so use Google's web account chooser for those APKs. The verifier
 * is private to this transaction. The normal client keeps its email and recovery flow.
 */
internal object GoogleBrowser {
    private const val STORE = "google_pkce"
    private fun store(context: Context) = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
    private var isolated: Auth? = null
    private var opening = false
    var exchanging by mutableStateOf(false)
        private set
    var notice by mutableStateOf("")
    private fun auth(context: Context): Auth {
        isolated?.let { return it }
        val prefs = store(context)
        val cache = object : CodeVerifierCache {
            override suspend fun saveCodeVerifier(codeVerifier: String) {
                prefs.edit().putString("verifier", codeVerifier).apply()
            }
            override suspend fun loadCodeVerifier(): String? = prefs.getString("verifier", null)
            override suspend fun deleteCodeVerifier() { prefs.edit().remove("verifier").apply() }
        }
        return createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
            install(Auth) {
                minimalConfig()
                flowType = FlowType.PKCE
                codeVerifierCache = cache
            }
        }.auth.also { isolated = it }
    }

    fun pending(context: Context) = GoogleReturnPolicy.fresh(store(context).getLong("started", 0L), System.currentTimeMillis())

    suspend fun abandon(context: Context) {
        if (opening || exchanging) return
        store(context).edit().clear().apply()
        isolated?.clearSession()
    }

    // This also lets the debug fixture exercise the real SDK without launching an account.
    suspend fun prepare(context: Context, link: Boolean): Uri {
        val live = SupabaseProvider.client.auth
        live.awaitInitialization()
        val guest = live.currentSessionOrNull()
        val owner = guest?.user?.id
        check(if (link) owner != null && PlayerAccount.isGuest() else guest == null) { "google_session_changed" }
        val browser = auth(context)
        browser.clearSession()
        val address = if (link) {
            browser.importSession(checkNotNull(guest), autoRefresh = false)
            checkNotNull(browser.linkIdentity(Google, redirectUrl = GoogleReturnPolicy.REDIRECT) {
                automaticallyOpenUrl = false
                queryParams["prompt"] = "select_account"
            })
        } else {
            browser.getOAuthUrl(Google, redirectUrl = GoogleReturnPolicy.REDIRECT) {
                queryParams["prompt"] = "select_account"
            }
        }
        // The SDK stores the verifier on its own coroutine. Wait for it before leaving the app.
        withTimeout(3_000L) { while (browser.codeVerifierCache.loadCodeVerifier().isNullOrBlank()) delay(15L) }
        val url = Uri.parse(address)
        val host = if (link) "accounts.google.com" else Uri.parse(BuildConfig.SUPABASE_URL).host
        check(url.scheme == "https" && url.host == host && url.userInfo == null && url.port == -1)
        if (!link) check(url.getQueryParameter("code_challenge_method").equals("s256", true) &&
            !url.getQueryParameter("code_challenge").isNullOrBlank())
        store(context).edit().putLong("started", System.currentTimeMillis()).putString("owner", owner).apply()
        return url
    }

    suspend fun open(context: Context, link: Boolean = false) {
        if (opening || exchanging) return
        opening = true
        notice = ""
        try {
            val activity = context.googleActivity()
            val url = withTimeout(18_000L) { prepare(activity, link) }
            activity.startActivity(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (error: Throwable) {
            store(context).edit().clear().apply()
            isolated?.clearSession()
            throw error
        } finally {
            opening = false
        }
    }

    /** Consume the code once. Never accept a token from the URL as a Google session. */
    suspend fun finish(context: Context, uri: Uri): Boolean {
        check(!exchanging && pending(context)) { "google_expired" }
        exchanging = true
        val prefs = store(context)
        val owner = prefs.getString("owner", null)
        prefs.edit().remove("started").apply()
        try {
            // Map server error identifiers only. Never echo callback parameters to the screen.
            val reason = uri.getQueryParameter("error_code")
            reason?.takeIf { it == "identity_already_exists" || it == "manual_linking_disabled" }?.let { error(it) }
            val code = uri.getQueryParameters("code").singleOrNull()
            check(uri.authority == "auth" && uri.scheme == "sonharf" &&
                (uri.path.isNullOrEmpty() || uri.path == "/") && uri.fragment.isNullOrEmpty() &&
                uri.getQueryParameter("error") == null && !code.isNullOrBlank() && code.length <= 2048) {
                if (uri.getQueryParameter("error") == "access_denied") "google_canceled" else "google_return_error"
            }
            val live = SupabaseProvider.client.auth
            withTimeout(20_000L) {
                live.awaitInitialization()
                val session = auth(context).exchangeCodeForSession(code, saveSession = false)
                val user = checkNotNull(session.user) { "google_return_error" }
                check(GoogleReturnPolicy.accepts(owner, live.currentUserOrNull()?.id, user.id, user.email,
                    user.identities?.any { it.provider == "google" } == true)) { "google_session_changed" }
                live.importSession(session)
                PlayerAccount.rememberGoogle(context)
            }
            return owner != null
        } finally {
            prefs.edit().clear().apply()
            exchanging = false
            isolated?.clearSession()
        }
    }
}
