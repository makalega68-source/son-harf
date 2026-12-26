package com.sonharf.game

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.HttpURLConnection
import java.net.URL

@Composable
internal fun EntryReview() {
    var choosing by remember { mutableStateOf(true) }
    if (choosing) IntroWelcomeScreen {
        SonHarfUiState.language = it
        choosing = false
    } else CompactAuthGate {}
}

// Stop at the very first redirect. No Google account, cookies, or login data are used or logged.
private fun checkProvider(url: Uri): String {
    val request = URL(url.toString()).openConnection() as HttpURLConnection
    return try {
        request.instanceFollowRedirects = false
        request.connectTimeout = 6000
        request.readTimeout = 6000
        val status = request.responseCode
        val next = Uri.parse(request.getHeaderField("Location").orEmpty())
        when {
            status !in 300..399 -> "HTTP $status"
            next.scheme != "https" || next.host != "accounts.google.com" -> "Unexpected redirect"
            next.getQueryParameter("client_id") != BuildConfig.GOOGLE_WEB_CLIENT_ID -> "Check client ID"
            next.getQueryParameter("redirect_uri") != BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/callback" ->
                "Check callback URL"
            else -> "Google redirect verified"
        }
    } finally {
        request.disconnect()
    }
}

@Composable
internal fun GoogleReturnReview() {
    val context = LocalContext.current
    var result by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        result = try {
            val url = withTimeout(12_000L) { GoogleBrowser.prepare(context, link = false) }
            check(url.getQueryParameter("provider") == "google")
            check(url.getQueryParameter("redirect_to") == GoogleReturnPolicy.REDIRECT)
            check(url.getQueryParameter("code_challenge")?.length == 43)
            check(GoogleBrowser.pending(context))
            val provider = withContext(Dispatchers.IO) {
                runCatching { checkProvider(url) }.getOrElse { "Offline" }
            }
            val denied = Uri.parse(GoogleReturnPolicy.REDIRECT + "?error=access_denied")
            val error = runCatching { GoogleBrowser.finish(context, denied) }.exceptionOrNull()
            check(error?.message == "google_canceled")
            check(!GoogleBrowser.pending(context) && !PlayerAccount.hasPlayableSession())
            check(runCatching { GoogleBrowser.finish(context, denied) }.exceptionOrNull()?.message == "google_expired")
            val retry = GoogleBrowser.prepare(context, link = false)
            check(retry.getQueryParameter("code_challenge") != url.getQueryParameter("code_challenge"))
            for (separator in listOf("?", "#")) {
                if (!GoogleBrowser.pending(context)) GoogleBrowser.prepare(context, link = false)
                val failed = Uri.parse(GoogleReturnPolicy.REDIRECT + separator +
                    "error=server_error&error_code=unexpected_failure&error_description=Unable+to+exchange+external+code")
                val result = runCatching { GoogleBrowser.finish(context, failed) }.exceptionOrNull()
                check(result?.message == "google_provider_configuration")
                check(!GoogleBrowser.pending(context) && !PlayerAccount.hasPlayableSession())
            }
            GoogleBrowser.abandon(context)
            check(!GoogleBrowser.pending(context))
            provider
        } catch (e: Exception) {
            "Failed " + e.javaClass.simpleName
        } finally {
            GoogleBrowser.abandon(context)
        }
    }
    Column(Modifier.statusBarsPadding()) {
        if (result.isNotEmpty() && !result.startsWith("Failed")) Text("PKCE and cancellation verified")
        Text(result)
    }
}
