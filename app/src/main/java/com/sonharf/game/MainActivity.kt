package com.sonharf.game

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.SupabaseProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

/** Match status icons to the actual theme, including Android's edge-to-edge status bar. */
@Suppress("DEPRECATION")
internal fun applyThemeStatusBar(window: android.view.Window, background: Color) {
    if (android.os.Build.VERSION.SDK_INT < 35) window.statusBarColor = background.toArgb()
    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
        background.luminance() > .179f
}

internal val SonHarfBg: Color get() = SonHarfTheme.Background
internal val SonHarfSurface: Color get() = SonHarfTheme.Surface
internal val SonHarfSurface2: Color get() = SonHarfTheme.SurfaceSecondary
internal val SonHarfPurple: Color get() = SonHarfTheme.Purple
internal val SonHarfCyan: Color get() = SonHarfTheme.Turquoise
internal val SonHarfBlue: Color get() = SonHarfTheme.PrimaryBlue
internal val SonHarfGold: Color get() = SonHarfTheme.PremiumGold
internal val SonHarfGreen: Color get() = SonHarfTheme.Success
internal val SonHarfText: Color get() = SonHarfTheme.TextPrimary
internal val SonHarfMuted: Color get() = SonHarfTheme.TextSecondary
internal val SonHarfPink: Color get() = SonHarfTheme.Error

internal val SonHarfTypography = Typography(
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
    labelSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
)

internal val SonHarfShapes = Shapes(
    extraSmall = MainUiShape.Control,
    small = MainUiShape.Control,
    medium = MainUiShape.Card,
    large = MainUiShape.Hero,
    extraLarge = MainUiShape.Hero,
)

enum class AppScreen { HOME, GAME, SHOP, PROFILE, MORE, LEADERBOARD }

internal fun isPasswordRecoveryDeepLink(intent: Intent): Boolean {
    val uri = intent.data ?: return false
    if (uri.scheme != "sonharf" || uri.host != "auth") return false

    val queryType = uri.getQueryParameter("type")
    if (queryType.equals("recovery", ignoreCase = true)) return true

    return uri.fragment
        ?.split('&')
        ?.any { part ->
            val key = part.substringBefore('=', missingDelimiterValue = "")
            val value = part.substringAfter('=', missingDelimiterValue = "")
            key == "type" && value.equals("recovery", ignoreCase = true)
        } == true
}

class MainActivity : ComponentActivity() {
    companion object {
        /**
         * "Remember me" cleanup is a process-start policy, not an Activity-recreation policy.
         * Keeping this in process memory prevents rotations/configuration changes from signing
         * out an active non-remembered session while still re-applying the policy after process death.
         */
        private var startupSessionPolicyApplied = false
        private const val PASSWORD_RECOVERY_STATE_KEY = "password_recovery_requested"
    }

    private var passwordRecoveryRequested by mutableStateOf(false)

    private fun bestEffortStartup(name: String, block: () -> Unit) {
        val started = android.os.SystemClock.elapsedRealtime()
        if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "begin $name")
        runCatching(block).onFailure { Log.e("SonHarfStartup", "$name failed; continuing launch", it) }
        if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "end $name (+${android.os.SystemClock.elapsedRealtime()-started} ms)")
    }

    private fun handleAuthDeepLink(intent: Intent) {
        if (PlayerLinks.parse(intent.dataString) != null) {
            PlayerLinks.accept(this, intent.dataString)
            intent.data = null
            return
        }
        val uri = intent.data
        if (!SupabaseProvider.configured || uri?.scheme != "sonharf" || uri.host != "auth") return
        val recoveryRequested = isPasswordRecoveryDeepLink(intent)
        val pending = GoogleBrowser.pending(this)
        val googleCode = uri.getQueryParameter("code") != null
        if (googleCode || (pending && !recoveryRequested)) {
            // Never send an OAuth code through the implicit email importer or replay it.
            setIntent(Intent(intent).apply { data = null })
            if (GoogleBrowser.exchanging) return
            if (!pending) {
                if (!PlayerAccount.hasPlayableSession()) {
                    GoogleBrowser.notice = PlayerAccount.friendlyError("google_expired")
                }
                lifecycleScope.launch { GoogleBrowser.abandon(this@MainActivity) }
                return
            }
            lifecycleScope.launch {
                try {
                    val linked = GoogleBrowser.finish(this@MainActivity, uri)
                    if (linked) android.widget.Toast.makeText(this@MainActivity,
                        sh("Google hesabın bağlandı.", "Google account linked."), android.widget.Toast.LENGTH_LONG).show()
                    recreate()
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException &&
                        error !is kotlinx.coroutines.TimeoutCancellationException) throw error
                    val message = PlayerAccount.friendlyError(error.toString())
                    if (PlayerAccount.hasPlayableSession()) {
                        if (message.isNotBlank()) android.widget.Toast.makeText(this@MainActivity,
                            message, android.widget.Toast.LENGTH_LONG).show()
                    } else GoogleBrowser.notice = message
                }
            }
            return
        }
        bestEffortStartup("auth deeplink") {
            SupabaseProvider.client.handleDeeplinks(
                intent = intent,
                onSessionSuccess = { session ->
                    if (recoveryRequested) {
                        // A password-recovery session must never be promoted to a normal remembered login.
                        runOnUiThread { passwordRecoveryRequested = true }
                    } else {
                        val verifiedEmail = session.user?.email.orEmpty()
                        if (verifiedEmail.isNotBlank()) {
                            bestEffortStartup("remember login") {
                                SonHarfPreferences.setRememberLogin(this, true, verifiedEmail)
                            }
                        }
                        runOnUiThread {
                            // Drop the consumed link so the recreated activity does not import it again.
                            setIntent(Intent(intent).apply { data = null })
                            recreate()
                        }
                    }
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthDeepLink(intent)
    }

    override fun onResume() {
        super.onResume()
        // Back from the browser without a code is cancellation, never a successful login.
        if (GoogleBrowser.pending(this) && !GoogleBrowser.exchanging) {
            lifecycleScope.launch { GoogleBrowser.abandon(this@MainActivity) }
        }
    }

    override fun onStart() {
        super.onStart()
        if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "onStart")
        SonHarfSoundFx.setForeground(true)
        bestEffortStartup("background music") { SonHarfBackgroundMusic.start(this) }
        bestEffortStartup("mascot icon") { MascotLauncherIcon.onAppOpened(this) }
        bestEffortStartup("reminders") { ReminderNotifications.onAppOpened(this) }
    }

    override fun onStop() {
        SonHarfSoundFx.setForeground(false)
        runCatching { SonHarfBackgroundMusic.pause() }
        // Not while rotating or finishing into another screen of ours: only a real trip away.
        if (!isChangingConfigurations) {
            runCatching { MascotLauncherIcon.onAppBackground(this) }
            runCatching { ReminderNotifications.onAppBackground(this) }
        }
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { SonHarfBackgroundMusic.release() }
        runCatching { SonHarfSoundFx.release() }
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(PASSWORD_RECOVERY_STATE_KEY, passwordRecoveryRequested)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "onCreate")
        // The TR/EN dictionaries ship inside the app; they are read from here, never downloaded.
        // First thing: a crash anywhere later is kept and reported on the next launch.
        CrashReporter.install(this)
        com.sonharf.game.data.SharedDictionaryService.attach(this)
        passwordRecoveryRequested = savedInstanceState?.getBoolean(PASSWORD_RECOVERY_STATE_KEY) == true

        // Nothing optional is allowed to prevent the first frame from being rendered. Audio,
        // cached cosmetics/experience data and privacy SDKs are useful, but a device-specific
        // initialization failure must degrade that feature instead of crashing the whole app.
        bestEffortStartup("sound effects") { SonHarfSoundFx.init(this) }
        bestEffortStartup("sound preferences") { SonHarfPreferences.syncSound(this) }
        bestEffortStartup("ui preferences") { SonHarfPreferences.syncUi(this) }
        bestEffortStartup("cosmetics") { SonHarfCosmetics.restore(this) }
        bestEffortStartup("siege board skins") { WordSiegeBoardSkins.restore(this) }
        bestEffortStartup("siege bonus icons") { WordSiegeBonusIcons.init(this) }
        bestEffortStartup("game chat badge") { GameChatBadge.init(this) }
        bestEffortStartup("seen badges") { SeenBadges.init(this) }
        bestEffortStartup("remote experience cache") { RemoteExperience.loadCached(this) }
        // Your own profile and photo from the last session, so "you" appears on the first frame.
        bestEffortStartup("own profile") { OwnProfile.init(this) }
        bestEffortStartup("profile photo") { ProfilePhotoRuntime.init(this) }
        // Decode the large lobby art in the background now, so the first pages show it at once.
        bestEffortStartup("art cache") {
            lifecycleScope.launch {
                if (!SonHarfPreferences.rememberLogin(this@MainActivity)) {
                    ArtCache.prefetchAt(this@MainActivity, ArtCache.HERO_MAX_WIDTH_PX, R.drawable.obi_royal_library)
                }
                ArtCache.prefetch(this@MainActivity, R.drawable.kelime_tahti_brand_logo, R.drawable.son_harf_game_icon, R.drawable.kelime_atolyesi_game_icon)
                // Frames and the page heroes, so avatars and pages open with their art already drawn.
                FrameBitmaps.prefetchAll(resources)
                ArtCache.prefetchAt(this@MainActivity, ArtCache.HERO_MAX_WIDTH_PX, R.drawable.profile_hero_art, R.drawable.throne_hero_art)
                ArtCache.prefetchAt(this@MainActivity, 1200, R.drawable.weekly_podium_blue, R.drawable.weekly_podium_gold)
            }
        }

        val authDeepLink = intent.data?.let { it.scheme == "sonharf" && it.host == "auth" } == true
        // A damaged/unreadable preference is not consent to sign out an existing account.
        val rememberLogin = runCatching { SonHarfPreferences.rememberLogin(this) }.getOrDefault(true)
        val applySessionPolicy = !startupSessionPolicyApplied
        startupSessionPolicyApplied = true
        val clearUnrememberedSession = SupabaseProvider.configured && applySessionPolicy && !rememberLogin && !authDeepLink

        safeSetContent {
            LaunchedEffect(Unit) {
                if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "Compose installed")
                withFrameNanos { }
                if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "Compose frame callback")
                // Start the optional privacy SDK after Compose has had time to
                // display the actual startup frame, rather than before setContent.
                kotlinx.coroutines.delay(750L)
                if (!isFinishing && !isDestroyed) {
                    bestEffortStartup("ad privacy") { AdPrivacyManager.requestConsent(this@MainActivity) }
                }
            }
            val statusBarBackground = SonHarfTheme.Background
            SideEffect { applyThemeStatusBar(window, statusBarBackground) }
            SonHarfMaterialTheme {
                if (GoogleBrowser.exchanging) GoogleVerificationScreen() else AppStartupGate(
                    clearUnrememberedSession = clearUnrememberedSession,
                    passwordRecoveryRequested = passwordRecoveryRequested,
                    onPasswordRecoveryFinished = {
                        passwordRecoveryRequested = false
                        if (isPasswordRecoveryDeepLink(intent)) {
                            setIntent(Intent(intent).apply { data = null })
                        }
                    },
                )
            }
        }

        if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "content attached")
        handleAuthDeepLink(intent)
    }
}

/** Shared between the actual app and the debug Android QA host. */
@Composable
internal fun SonHarfMaterialTheme(content:@Composable ()->Unit) {
    val appColors = if (SonHarfTheme.IsDark) {
        darkColorScheme(
            primary = SonHarfBlue,
            secondary = SonHarfCyan,
            tertiary = SonHarfGreen,
            background = SonHarfBg,
            surface = SonHarfSurface,
            surfaceVariant = SonHarfSurface2,
            onPrimary = SonHarfTheme.OnPrimary,
            onSecondary = SonHarfTheme.OnSecondary,
            onTertiary = SonHarfTheme.OnTertiary,
            onBackground = SonHarfText,
            onSurface = SonHarfText,
            onSurfaceVariant = SonHarfText,
            error = SonHarfPink,
        )
    } else {
        lightColorScheme(
            primary = SonHarfBlue,
            secondary = SonHarfCyan,
            tertiary = SonHarfGreen,
            background = SonHarfBg,
            surface = SonHarfSurface,
            surfaceVariant = SonHarfSurface2,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onTertiary = Color.White,
            onBackground = SonHarfText,
            onSurface = SonHarfText,
            onSurfaceVariant = SonHarfText,
            error = SonHarfPink,
        )
    }
    MaterialTheme(
        colorScheme = appColors,
        typography = SonHarfTypography,
        shapes = SonHarfShapes,
        content = content,
    )
}

@Composable
private fun AppStartupGate(
    clearUnrememberedSession: Boolean,
    passwordRecoveryRequested: Boolean,
    onPasswordRecoveryFinished: () -> Unit,
) {
    var state by remember { mutableStateOf<StartupState>(StartupState.Loading) }
    LaunchedEffect(clearUnrememberedSession) {
        state = StartupState.Loading
        withTimeoutOrNull(1_500) {
            if (clearUnrememberedSession) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { SupabaseProvider.client.auth.signOut() } }
            }
        }
        // Session cleanup is best-effort: a slow/offline backend must never block app launch.
        if (BuildConfig.DEBUG) Log.i("SonHarfStartup", "session cleanup finished")
        state = StartupState.Ready
    }

    when (state) {
        StartupState.Loading -> StartupLoading()
        StartupState.Ready -> Box(Modifier.fillMaxSize()) {
            if (passwordRecoveryRequested) {
                PasswordRecoveryScreen(onFinished = onPasswordRecoveryFinished)
            } else {
                StableV1App()
            }
        }
    }
}

private sealed interface StartupState {
    data object Loading : StartupState
    data object Ready : StartupState
}

@Composable
private fun StartupLoading() = LaunchSplashFrame()

/**
 * Shown for the moment the app checks the session between screens: the plain app background,
 * no mascot and no logo, so nothing flashes by. Only a slow check (over ~0.7 s) gets a small
 * spinner, so the player can tell the app is working.
 */
@Composable
internal fun LaunchSplashFrame() {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(700L)
        slow = true
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(SonHarfTheme.Background)
            .semantics { contentDescription = sh("Kelime Tahtı hazırlanıyor…", "Preparing Word Throne…") },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // No logo here: it flashed for a split second on every launch.
            if (slow) CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = Color(0xFF9AA8B8),
                strokeWidth = 2.5.dp,
            )
        }
    }
}

/**
 * Some Huawei tablets hand a relaunched activity a decor view without its content frame, and
 * Compose's setContent then crashes on getChildAt. Fall back to installing a ComposeView directly.
 */
private fun ComponentActivity.safeSetContent(content: @Composable () -> Unit) {
    // Phones that force dark mode on apps would recolour the board's letters; the game keeps its own colours.
    if (android.os.Build.VERSION.SDK_INT >= 29) runCatching { window.decorView.isForceDarkAllowed = false }
    val frame = runCatching { window.decorView.findViewById<ViewGroup?>(android.R.id.content) }.getOrNull()
    if (frame == null) {
        setContentView(ComposeView(this).apply { setContent(content) })
    } else {
        setContent(content = content)
    }
}
