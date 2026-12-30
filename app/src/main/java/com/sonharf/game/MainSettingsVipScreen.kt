package com.sonharf.game

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.OnlineGameBackend
import com.sonharf.game.data.ProfileDto
import com.sonharf.game.data.setAvatarVisibility
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

@Composable
internal fun MainSettingsScreen(
    backend: OnlineGameBackend,
    onBack: () -> Unit,
    onAccount: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<ProfileDto?>(OwnProfile.snapshot()) }
    val displayPrefs = remember(context) { context.getSharedPreferences("arena_visuals",0) }
    var measure by remember { mutableStateOf(displayPrefs.getBoolean("measure",false)) }
    var light by remember { mutableStateOf(lightEffectsPreference(context)) }
    var gameInvites by remember { mutableStateOf(SonHarfPreferences.gameInviteNotificationsEnabled(context)) }
    var friendRequests by remember { mutableStateOf(SonHarfPreferences.friendRequestNotificationsEnabled(context)) }
    var systemNotifications by remember { mutableStateOf(SonHarfPreferences.systemNotificationsEnabled(context)) }
    var reminders by remember { mutableStateOf(ReminderNotifications.enabled(context)) }
    var profileVisible by remember { mutableStateOf(true) }
    var visibilityBusy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var helpDialog by remember { mutableStateOf(false) }
    var logoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val id = backend.currentUserId()
        profile = id?.let { runCatching { backend.getProfile(it) }.getOrNull() }
        profileVisible = profile?.avatarVisibility != "hidden"
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MainScreenHeader(
                title = sh("Ayarlar", "Settings"),
                subtitle = "",
                onBack = onBack,
            )
        }

        item {
            MainSettingsGroup(sh("GÖRÜNTÜ", "DISPLAY")) {
                MainToggleSetting(icon = Icons.Rounded.Bolt, title = sh("Hafif efektler", "Reduced effects"),
                    subtitle = sh("Arenada daha az hareket ve grafik yükü", "Less motion and graphics work in the arena"),
                    checked = light) {
                    light = it
                    displayPrefs.edit().putBoolean("light",it).apply()
                }
                val games = mapOf("LAST_LETTER" to sh("Son Harf","Last Letter"),"SIEGE" to sh("Kuşatma","Siege"),
                    "WORD_WORKSHOP" to sh("Atölye","Workshop"),"CIRCUIT" to sh("Arena","Arena"))
                MainToggleSetting(icon=Icons.Rounded.Speed, title=sh("Akıcılığı ölç","Measure rendering"),
                    subtitle=sh("Son oyunun kare sürelerini bu telefonda tutar. Kapatınca silinir.",
                        "Frame times stay on this device. Turn off to clear."), checked=measure) { enabled ->
                    measure = enabled
                    val edit = displayPrefs.edit().putBoolean("measure",enabled)
                    if (!enabled) games.keys.forEach { edit.remove("frames_$it") }
                    edit.apply()
                }
                if(measure) {
                    Text(sh("Bir maçtan sonra buraya dön. p95, karelerin %95’inin tamamlandığı süre. Δ alınamayan rapor sayısı.",
                        "Return after playing. p95 is the time within which 95% of frames finished. Δ counts missed reports."),
                        color=LobbyPalette.Muted,fontSize=12.sp)
                    games.forEach { (key,label) ->
                        displayPrefs.getString("frames_$key",null)?.let { Text("$label  ·  $it",color=LobbyPalette.Ink,fontSize=12.sp) }
                    }
                }
            }
        }
        item { MainAudioSettingsGroup() }

        item {
            MainSettingsGroup(sh("BİLDİRİMLER", "NOTIFICATIONS")) {
                // One switch for all notifications; the detailed ones only show while it is on.
                val anyOn = gameInvites || friendRequests || systemNotifications || reminders
                MainToggleSetting(Icons.Rounded.Notifications, sh("Bildirimler", "Notifications"),
                    if (anyOn) sh("Açık · aşağıdan tek tek seçebilirsin", "On · choose each kind below") else sh("Kapalı · hiç bildirim gelmez", "Off · no notifications at all"),
                    anyOn) {
                    gameInvites = it; friendRequests = it; systemNotifications = it; reminders = it
                    SonHarfPreferences.setNotificationsEnabled(context, it)
                    ReminderNotifications.setEnabled(context, it)
                }
                if (anyOn) {
                HorizontalDivider(color = MainUi.Border)
                MainToggleSetting(Icons.Rounded.SportsEsports, sh("Oyun davetleri", "Game invitations"), sh("Arkadaşların düelloya çağırdığında", "When friends invite you to a duel"), gameInvites) {
                    gameInvites = it
                    SonHarfPreferences.setGameInviteNotificationsEnabled(context, it)
                }
                HorizontalDivider(color = MainUi.Border)
                MainToggleSetting(Icons.Rounded.GroupAdd, sh("Arkadaşlık istekleri", "Friend requests"), sh("Yeni arkadaşlık isteği geldiğinde", "When a new friend request arrives"), friendRequests) {
                    friendRequests = it
                    SonHarfPreferences.setFriendRequestNotificationsEnabled(context, it)
                }
                HorizontalDivider(color = MainUi.Border)
                MainToggleSetting(Icons.Rounded.Notifications, sh("Maç bildirimleri", "Match notifications"), sh("Sıra sende ve maç sonuçları", "Your turn and match results"), systemNotifications) {
                    systemNotifications = it
                    SonHarfPreferences.setSystemNotificationsEnabled(context, it)
                }
                HorizontalDivider(color = MainUi.Border)
                MainToggleSetting(Icons.Rounded.Alarm, sh("Hatırlatmalar", "Reminders"), sh("Turnuva, seri uyarısı ve Obi'nin mesajları", "Tournament, streak alerts and notes from Obi"), reminders) {
                    reminders = it
                    ReminderNotifications.setEnabled(context, it)
                }
                }
            }
        }

        item {
            MainSettingsGroup(sh("PROFİL GÖRÜNÜRLÜĞÜ", "PROFILE VISIBILITY")) {
                MainToggleSetting(
                    Icons.Rounded.Visibility,
                    sh("Profil fotoğrafını göster", "Show profile photo"),
                    sh("Arkadaşlar, lig ve maç yüzeylerinde", "On friends, league and match surfaces"),
                    profileVisible,
                    enabled = !visibilityBusy,
                ) { visible ->
                    if (visibilityBusy) return@MainToggleSetting
                    scope.launch {
                        visibilityBusy = true
                        runCatching { backend.setAvatarVisibility(hidden = !visible) }
                            .onSuccess {
                                profile = it
                                profileVisible = it.avatarVisibility != "hidden"
                                notice = sh("Profil görünürlüğü güncellendi.", "Profile visibility updated.")
                            }
                            .onFailure { notice = sh("Görünürlük güncellenemedi.", "Visibility could not be updated.") }
                        visibilityBusy = false
                    }
                }
                Text(
                    sh("Gizli olduğunda fotoğraf yerine adının baş harfi görünür.", "When hidden, your initial appears instead of the photo."),
                    color = SettingsMutedInk,
                    fontSize = 9.sp,
                )
            }
        }

        item {
            MainSettingsGroup(sh("GİZLİLİK VE DESTEK", "PRIVACY & SUPPORT")) {
                MainSettingsLink(Icons.Rounded.PrivacyTip, sh("Reklam gizlilik seçenekleri", "Ad privacy options"), sh("Google UMP tercihlerini yönet", "Manage Google UMP choices")) {
                    val activity = AdPrivacyManager.findActivity(context)
                    if (activity == null || !AdPrivacyManager.privacyOptionsRequired) {
                        notice = sh("Bölgen için ayrıca bir reklam gizlilik formu gerekmiyor.", "No additional ad privacy form is required for your region.")
                    } else {
                        AdPrivacyManager.showPrivacyOptions(activity) { success ->
                            notice = if (success) sh("Gizlilik tercihleri güncellendi.", "Privacy choices updated.")
                            else sh("Gizlilik formu açılamadı.", "Privacy form could not be opened.")
                        }
                    }
                }
                HorizontalDivider(color = MainUi.Border)
                MainSettingsLink(Icons.Rounded.Help, sh("Yardım", "Help"), sh("Oyun ve hesap yardımı", "Game and account help")) { helpDialog = true }
            }
        }

        item {
            MainSettingsGroup(sh("HESAP", "ACCOUNT")) {
                val email = runCatching { com.sonharf.game.data.SupabaseProvider.client.auth.currentUserOrNull()?.email }.getOrNull().orEmpty()
                var guest by remember { mutableStateOf(PlayerAccount.isGuest()) }
                var linking by remember { mutableStateOf(false) }
                if (email.isNotBlank()) {
                    Text(email, color = LobbyPalette.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                } else if (guest) {
                    // A guest account lives on this phone only: offer to keep it with Google.
                    Text(sh("Misafir hesap", "Guest account"), color = LobbyPalette.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        sh("İlerlemen bu telefonda. Telefon değişirse ya da uygulama silinirse kaybolmaması için Google hesabına bağla.",
                            "Your progress is on this phone. Link Google so it isn't lost if you change phones or delete the app."),
                        color = MainUi.Muted, fontSize = 11.sp,
                    )
                    if (PlayerAccount.googleAvailable) {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                if (linking) return@Button
                                linking = true
                                scope.launch {
                                    runCatching { PlayerAccount.linkGoogle(context) }
                                        .onSuccess { complete ->
                                            if (!complete) return@onSuccess
                                            guest = PlayerAccount.isGuest()
                                            notice = sh("Hesabın Google'a bağlandı. İlerlemen artık güvende.", "Your account is linked to Google. Your progress is safe.")
                                        }
                                        .onFailure { error -> PlayerAccount.friendlyError(error.toString()).takeIf { it.isNotBlank() }?.let { notice = it } }
                                    linking = false
                                }
                            },
                            enabled = !linking,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MainUi.Green),
                        ) { Text(sh("GOOGLE HESABINA BAĞLA", "LINK GOOGLE ACCOUNT"), fontWeight = FontWeight.Black) }
                    }
                    Spacer(Modifier.height(3.dp))
                }
                MainSettingsLink(Icons.Rounded.ManageAccounts, sh("Hesap ve gizlilik", "Account & privacy"), sh("Engellenenler ve hesap silme", "Blocked users and account deletion"), onAccount)
                HorizontalDivider(color = MainUi.Border)
                MainSettingsLink(Icons.Rounded.Logout, sh("Çıkış yap", "Sign out"), sh("Bu cihazdaki oturumu kapat", "End the session on this device")) { logoutDialog = true }
            }
        }

        notice?.let { message ->
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = MainUi.BlueSoft) {
                    Text(message, Modifier.fillMaxWidth().padding(11.dp), color = MainUi.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }

        item {
            Text(
                "Kelime Tahtı ${BuildConfig.VERSION_NAME} • Android",
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                color = MainUi.Muted,
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (helpDialog) {
        AlertDialog(
            onDismissRequest = { helpDialog = false },
            title = { Text(sh("Yardım", "Help"), fontWeight = FontWeight.Black) },
            text = {
                Text(
                    sh(
                        "Bağlantı veya ödeme sorunu yaşarsan önce internet bağlantını ve Google Play hesabını kontrol et. Satın almalar sunucuda doğrulanır ve aynı işlem ikinci kez ödül vermez. Hesap ve gizlilik bölümünden profil verilerini yönetebilirsin.",
                        "For connection or payment issues, first check your internet connection and Google Play account. Purchases are verified on the server and the same transaction cannot grant twice. Manage profile data from Account & privacy.",
                    ),
                    color = MainUi.Muted,
                )
            },
            confirmButton = { TextButton(onClick = { helpDialog = false }) { Text(sh("TAMAM", "OK")) } },
        )
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { logoutDialog = false },
            title = { Text(sh("Çıkış yapılsın mı?", "Sign out?"), fontWeight = FontWeight.Black) },
            text = {
                Text(
                    if (PlayerAccount.isGuest()) sh(
                        "Misafir hesaptasın: çıkış yaparsan bu hesaba bir daha giremezsin ve ilerlemen kaybolur. Önce Google hesabına bağlaman önerilir.",
                        "You're on a guest account: if you sign out you can't get back into it and your progress is lost. Link Google first.",
                    ) else sh("Bu cihazdaki Kelime Tahtı oturumu kapatılacak.", "Your Kelime Tahtı session on this device will end."),
                )
            },
            dismissButton = { TextButton(onClick = { logoutDialog = false }) { Text(sh("VAZGEÇ", "CANCEL")) } },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            runCatching { backend.setPresence("offline") }
                            runCatching { com.sonharf.game.data.SupabaseProvider.client.auth.signOut() }
                            MatchNotifications.signedOut(context)
                            RememberedCredentialVault.clear(context)
                            SonHarfPreferences.setRememberLogin(context, false)
                            AccountCaches.signedOut(context)
                            logoutDialog = false
                            onSignedOut()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MainUi.Red),
                ) { Text(sh("ÇIKIŞ YAP", "SIGN OUT"), fontWeight = FontWeight.Black) }
            },
        )
    }
}

@Composable
internal fun MainVipScreen(
    backend: OnlineGameBackend,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<ProfileDto?>(OwnProfile.snapshot()) }
    var loading by remember { mutableStateOf(true) }
    var showPurchase by remember { mutableStateOf(false) }

    suspend fun reload() {
        loading = true
        val id = backend.currentUserId()
        profile = id?.let { runCatching { backend.getProfile(it) }.getOrNull() }
        loading = false
    }

    LaunchedEffect(Unit) { reload() }
    val active = profile?.isVip == true

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MainScreenHeader(
                title = "Son Harf VIP",
                subtitle = sh("Reklamsız deneyim, PRO hakları ve kişiselleştirme", "Ad-free experience, PRO benefits and personalization"),
                onBack = onBack,
            )
        }

        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = MainUi.Blue, trackColor = MainUi.BlueSoft) }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = SonHarfTheme.HeroMiddle,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = .14f)) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color.White, modifier = Modifier.padding(13.dp).size(34.dp))
                    }
                    Text("VIP", color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.Black)
                    Text(
                        if (active) sh("Üyeliğin aktif", "Your membership is active") else sh("Son Harf deneyimini kişiselleştir", "Personalize your Son Harf experience"),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (active) profile?.displayName.orEmpty() else sh("Google Play ile güvenli üyelik", "Secure membership through Google Play"),
                        color = Color.White.copy(alpha = .75f),
                        fontSize = 10.sp,
                    )
                }
            }
        }

        item { MainSectionTitle(sh("VIP AYRICALIKLARI", "VIP BENEFITS")) }

        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MainUi.Surface, border = BorderStroke(1.dp, MainUi.Border)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    MainVipBenefit(Icons.Rounded.Block, sh("Reklamsız deneyim", "Ad-free experience"), sh("Maç dışında da sade ve kesintisiz", "Clean and uninterrupted outside matches"))
                    MainVipBenefit(Icons.Rounded.Verified, sh("VIP profil rozeti", "VIP profile badge"), sh("Profil ve sosyal alanlarda görünür", "Visible on profile and social surfaces"))
                    MainVipBenefit(Icons.Rounded.Checkroom, sh("Özel Style içerikleri", "Exclusive Style content"), sh("Profil çerçevesi ve kişiselleştirme", "Profile frames and personalization"))
                    MainVipBenefit(Icons.Rounded.Insights, sh("Gelişmiş istatistikler", "Advanced statistics"), sh("Performansını daha ayrıntılı incele", "Review performance in more detail"))
                    MainVipBenefit(Icons.Rounded.Lock, sh("Özel oda oluşturma", "Create private rooms"), sh("Arkadaşlarınla kodlu oda aç", "Open coded rooms with friends"))
                    MainVipBenefit(Icons.Rounded.Storefront, sh("VIP Style görünümü", "VIP Style view"), sh("Üyelere özel ürünleri keşfet", "Discover member-only items"))
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MainUi.Green.copy(alpha = .08f), border = BorderStroke(1.dp, MainUi.Green.copy(alpha = .30f))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(sh("PRO OYUN YARDIMLARI", "PRO GAME HELPERS"), color = MainUi.Green, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text(
                        sh(
                            "PRO: Hamle Önizleme ve Kalan Harfler.",
                            "PRO: Move Preview and Letters Left.",
                        ),
                        color = MainUi.Text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        item {
            if (!active) {
                Button(
                    onClick = { showPurchase = true },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MainUi.Blue, contentColor = androidx.compose.ui.graphics.Color.White),
                ) {
                    Text(sh("VIP PLANLARINI GÖR", "VIEW VIP PLANS"), fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(7.dp))
                    Icon(Icons.Rounded.ArrowForward, null)
                }
            }
        }

        item {
            Text(
                sh("Ödeme ve iptal Google Play hesabın üzerinden yönetilir.", "Payment and cancellation are managed through your Google Play account."),
                Modifier.fillMaxWidth(),
                color = MainUi.Muted,
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (showPurchase) {
        VipPurchaseDialog(
            onVerified = { scope.launch { reload() } },
            onDismiss = { showPurchase = false },
        )
    }
}

/** Local audio preferences, shared by the full settings page and debug device tests. */
@Composable
internal fun MainAudioSettingsGroup() {
    val context = LocalContext.current
    var music by remember(context) { mutableStateOf(SonHarfPreferences.musicEnabled(context)) }
    var sound by remember(context) { mutableStateOf(SonHarfPreferences.soundEnabled(context)) }
    var vibration by remember(context) { mutableStateOf(SonHarfPreferences.vibrationEnabled(context)) }
    MainSettingsGroup(sh("SES", "AUDIO")) {
        MainToggleSetting(
            icon = Icons.Rounded.MusicNote,
            title = sh("Müzik", "Music"),
            subtitle = "Warm Beginnings",
            checked = music,
            automationId = "audio-music",
        ) {
            music = it
            SonHarfPreferences.setMusicEnabled(context, it)
        }
        HorizontalDivider(color = MainUi.Border)
        MainToggleSetting(
            icon = Icons.Rounded.VolumeUp,
            title = sh("Ses efektleri", "Sound effects"),
            subtitle = sh("Butonlar ve oyun geri bildirimleri", "Buttons and game feedback"),
            checked = sound,
            automationId = "audio-effects",
        ) {
            sound = it
            SonHarfPreferences.setSoundEnabled(context, it)
            if (it) SonHarfSoundFx.tap()
        }
        HorizontalDivider(color = MainUi.Border)
        MainToggleSetting(
            icon = Icons.Rounded.Vibration,
            title = sh("Titreşim", "Vibration"),
            subtitle = sh("Harfler ve oyun hareketleri", "Letter and game haptics"),
            checked = vibration,
            automationId = "audio-vibration",
        ) {
            vibration = it
            SonHarfPreferences.setVibrationEnabled(context, it)
            if (it) SonHarfPreferences.hapticTap(context)
        }
    }

}

@Composable
private fun MainSettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val audio = title == sh("SES","AUDIO")
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(audio) }
    Surface(shape=Hf.CardShape,color=LobbyPalette.Paper,contentColor=LobbyPalette.Ink,border=BorderStroke(1.dp,LobbyPalette.Line)) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(role=Role.Button){expanded=!expanded}
                .heightIn(min=52.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(title,Modifier.weight(1f),color=LobbyPalette.Ink,fontSize=14.sp,fontWeight=FontWeight.Bold)
                Icon(if(expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    if(expanded) sh("Daralt","Collapse") else sh("Genişlet","Expand"),tint=LobbyPalette.Gold)
            }
            if(expanded) Column(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,bottom=12.dp),
                verticalArrangement=Arrangement.spacedBy(10.dp)) { content() }
        }
    }
}

private val SettingsMutedInk: Color get() = LobbyPalette.Muted

@Composable
private fun MainToggleSetting(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    automationId: String? = null,
    onChange: (Boolean) -> Unit,
) {
    // The entire labeled row is one accessible Switch. A separate clickable thumb can
    // expose a checkable node without its label on Android accessibility services.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (automationId != null) Modifier.testTag(automationId) else Modifier)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .clearAndSetSemantics {
                contentDescription = title
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                onClick(label = title) { if (enabled) { onChange(!checked); true } else false }
                if (!enabled) disabled()
                if (automationId != null) testTagsAsResourceId = true
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = LobbyPalette.Ink, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = LobbyPalette.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = SettingsMutedInk, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = LobbyPalette.Green,
                checkedBorderColor = LobbyPalette.Green,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = LobbyPalette.Ground,
                uncheckedBorderColor = LobbyPalette.Line,
            ),
        )
    }
}

@Composable
private fun MainSettingsLink(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = LobbyPalette.Ink, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = LobbyPalette.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = SettingsMutedInk, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Hf.GoldDeep, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun MainVipBenefit(icon: ImageVector, title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(12.dp), color = MainUi.BlueSoft) {
            Icon(icon, null, tint = MainUi.Blue, modifier = Modifier.padding(9.dp).size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MainUi.Text, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Text(subtitle, color = MainUi.Muted, fontSize = 9.sp)
        }
        Icon(Icons.Rounded.CheckCircle, null, tint = MainUi.Green, modifier = Modifier.size(18.dp))
    }
}
