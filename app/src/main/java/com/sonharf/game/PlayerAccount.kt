package com.sonharf.game

import android.content.Context
import java.security.MessageDigest
import java.util.UUID
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.sonharf.game.data.SupabaseProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.signInAnonymously
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * How a player gets into the game. A new player plays at once on a guest account (no email, no
 * password): their name, coins and games are kept on the server under that account. They can keep
 * it for good by linking Google, which upgrades the same account, so nothing is lost. Google can
 * also sign a returning player straight in. Email sign-in stays as an option.
 */
internal object PlayerAccount {
    private const val GOOGLE_PICKER_TIMEOUT_MS = 120_000L

    /** Any signed-in account, guest or member, may play. */
    fun hasPlayableSession(): Boolean =
        runCatching { SupabaseProvider.client.auth.currentUserOrNull() != null }.getOrDefault(false)

    /** A guest account: no email or Google identity yet, so it lives only on this device. */
    fun isGuest(): Boolean = runCatching {
        val user = SupabaseProvider.client.auth.currentUserOrNull() ?: return@runCatching false
        user.email.isNullOrBlank()
    }.getOrDefault(false)

    /** Google sign-in is offered once the app has its Google web client ID. */
    val googleAvailable: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /** The profile RPC takes the gender without Turkish letters. */
    fun serverGender(gender: String): String = when (gender.trim().lowercase()) {
        "kadın", "kadin" -> "kadin"
        "diğer", "diger" -> "diger"
        else -> "erkek"
    }

    /** Starts playing on a new guest account with the chosen name, kept on this device. */
    suspend fun startGuest(context: Context, name: String, gender: String) {
        val auth = SupabaseProvider.client.auth
        if (auth.currentUserOrNull() == null) auth.signInAnonymously()
        try {
            SupabaseProvider.client.postgrest.rpc(
                "complete_profile_identity_v2",
                buildJsonObject {
                    put("p_display_name", name.trim())
                    put("p_gender", serverGender(gender))
                },
            )
        } catch (error: Throwable) {
            // A taken or invalid name: drop the half-made guest so the player can simply try again.
            runCatching { auth.signOut() }
            throw error
        }
        // Remembered so the app opens straight into the game next time (no stored password).
        SonHarfPreferences.setRememberLogin(context, true)
    }

    // Android OAuth clients are identified by package and signing certificate, not build name.
    @Suppress("DEPRECATION")
    fun preferBrowser(context: Context): Boolean {
        val type = BuildConfig.BUILD_TYPE
        if (type != "releaseCheck") return GoogleReturnPolicy.browserFirst(type, null)
        val fingerprint = runCatching {
            val pm = context.packageManager
            val signatures = if (android.os.Build.VERSION.SDK_INT >= 28) {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo?.apkContentsSigners
            } else {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures
            }
            val signer = signatures?.singleOrNull() ?: return@runCatching null
            MessageDigest.getInstance("SHA-256").digest(signer.toByteArray())
                .joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
        }.getOrNull()
        return GoogleReturnPolicy.browserFirst(type, fingerprint)
    }

    private suspend fun googleIdToken(context: Context, rawNonce: String): String {
        val activity = context.googleActivity()
        val digest = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID.trim())
            .setNonce(digest).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = withTimeout(GOOGLE_PICKER_TIMEOUT_MS) {
            CredentialManager.create(activity).getCredential(activity, request)
        }.credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "google_no_credential"
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    fun rememberGoogle(context: Context) {
        val email = SupabaseProvider.client.auth.currentUserOrNull()?.email
        check(!email.isNullOrBlank()) { "google_return_error" }
        // Never silently re-open an older password account after a Google login.
        RememberedCredentialVault.clear(context)
        SonHarfPreferences.setRememberLogin(context, true, email)
    }

    suspend fun signInWithGoogle(activityContext: Context) {
        val raw = UUID.randomUUID().toString()
        val token = googleIdToken(activityContext, raw)
        withTimeout(20_000L) {
            SupabaseProvider.client.auth.signInWith(IDToken) {
                idToken = token
                provider = Google
                nonce = raw
            }
        }
        rememberGoogle(activityContext)
    }

    /** True only after a confirmed link. The browser route completes in MainActivity. */
    suspend fun linkGoogle(activityContext: Context): Boolean {
        check(isGuest()) { "google_session_changed" }
        if (preferBrowser(activityContext)) {
            GoogleBrowser.open(activityContext, link = true)
            return false
        }
        val raw = UUID.randomUUID().toString()
        val token = try {
            googleIdToken(activityContext, raw)
        } catch (e: androidx.credentials.exceptions.GetCredentialException) {
            if (e is androidx.credentials.exceptions.GetCredentialCancellationException) throw e
            GoogleBrowser.open(activityContext, link = true)
            return false
        }
        withTimeout(20_000L) {
            SupabaseProvider.client.auth.linkIdentityWithIdToken(provider = Google, idToken = token) { nonce = raw }
        }
        rememberGoogle(activityContext)
        return true
    }

    /** A readable message for the account errors a player can meet. */
    fun friendlyError(raw: String): String = when {
        "google_canceled" in raw -> ""
        "google_provider_configuration" in raw || "google_provider_unavailable" in raw ->
            if (hasPlayableSession()) sh("Google şu anda bağlanamıyor. Mevcut hesabın korunuyor.",
                "Google linking is unavailable. Your current account is unchanged.")
            else sh("Google şu anda bağlanamıyor. E-posta ile giriş yapabilir veya misafir oynayabilirsin.",
                "Google is unavailable. Sign in with email or play as a guest.")
        "google_expired" in raw -> sh("Giriş süresi doldu. Google ile yeniden dene.", "Sign-in expired. Try Google again.")
        "google_session_changed" in raw -> sh("Oyuncu hesabı değişti. Mevcut hesabını kontrol et.", "The player changed. Check your current account.")
        "ActivityNotFoundException" in raw -> sh("Google girişi için bir tarayıcı gerekli.", "Google sign-in needs a browser.")
        "google_return_error" in raw || "bad_code_verifier" in raw || "flow_state" in raw ->
            sh("Google girişi doğrulanamadı. Yeniden dene.", "Could not verify Google sign-in. Try again.")
        "provider is not enabled" in raw.lowercase() || "provider_disabled" in raw ->
            sh("Google girişi şu an kapalı. E-posta ile giriş yapabilirsin.", "Google sign-in is unavailable. You can use email.")
        "display_name_taken" in raw -> sh("Bu oyuncu adı alınmış. Başka bir ad dene.", "That player name is taken. Try another one.")
        "invalid_display_name" in raw -> sh("Oyuncu adı 2-24 karakter olmalı.", "Player name must be 2-24 characters.")
        "anonymous" in raw.lowercase() && "disabled" in raw.lowercase() ->
            sh("Misafir girişi şu an kapalı. E-posta ile devam et.", "Guest play is turned off right now. Continue with email.")
        "identity_already_exists" in raw || "already linked" in raw.lowercase() ->
            sh("Bu Google hesabı başka bir oyuncu hesabına bağlı. O hesapla girmek için önce çıkış yap.",
                "This Google account belongs to another player account. Sign out first to use it.")
        "manual_linking_disabled" in raw || "Manual linking is disabled" in raw ->
            sh("Google bağlama şu an kapalı. Daha sonra tekrar dene.", "Google linking is turned off right now. Try again later.")
        "GetCredentialCancellationException" in raw || "canceled" in raw.lowercase() || "cancelled" in raw.lowercase() -> ""
        "NoCredentialException" in raw || "google_no_credential" in raw ->
            sh("Telefonda Google hesabı bulunamadı.", "No Google account was found on this phone.")
        "TimeoutCancellationException" in raw || "Timed out waiting" in raw ->
            sh("Giriş zaman aşımına uğradı. Lütfen tekrar dene.", "Sign-in timed out. Please try again.")
        "Developer console is not set up" in raw || "[10]" in raw || "28444" in raw ->
            sh("Google girişi henüz hazır değil (uygulama kaydı). Kısa süre sonra tekrar dene.",
                "Google sign-in isn't ready yet (app registration). Try again soon.")
        "Unable to resolve host" in raw || "timeout" in raw.lowercase() ->
            sh("İnternet bağlantısını kontrol edip tekrar dene.", "Check your internet connection and try again.")
        else -> sh("İşlem tamamlanamadı. Tekrar dene.", "That didn't work. Try again.")
    }
}
