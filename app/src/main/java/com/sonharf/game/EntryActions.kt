package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun EntryActions(
    busy: Boolean,
    notice: String,
    showAlternative: Boolean,
    onGoogle: (Boolean) -> Unit,
    onEmail: () -> Unit,
    onGuest: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val browser = androidx.compose.runtime.remember(context) { PlayerAccount.preferBrowser(context) }
    val ivory = Color(0xFFFFF9EC)
    val gold = Color(0xFFFFD77F)
    val muted = Color(0xFFB2D2DB)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(sh("Hoş geldin", "Welcome"), fontWeight = FontWeight.Black, color = ivory, fontSize = 27.sp,
            lineHeight = 32.sp, textAlign = TextAlign.Center)
        Text(sh("İlerlemeni her cihazda sürdürmek için giriş yap.", "Sign in to keep your progress across devices."),
            color = muted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        if (PlayerAccount.googleAvailable) {
            Surface(
                onClick = { onGoogle(browser) }, enabled = !busy,
                shape = RoundedCornerShape(50), color = Color.White, contentColor = Color(0xFF1F1F1F),
                border = BorderStroke(1.dp, Color(0xFF747775)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF104B62))
                    else Image(painterResource(R.drawable.ic_login_google), null, Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(if (busy) sh("Google açılıyor…", "Opening Google…")
                        else sh("Google ile devam et", "Continue with Google"),
                        fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                }
            }
            if (notice.isNotBlank()) {
                Surface(color = Color(0xFF482B29), shape = RoundedCornerShape(14.dp)) {
                    Text(notice, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.padding(12.dp),
                        color = ivory, fontSize = 14.sp, lineHeight=19.sp, textAlign=TextAlign.Center)
                }
            }
            if (showAlternative) {
                TextButton(onClick = { onGoogle(!browser) }, enabled = !busy) {
                    Text(if (browser) sh("Telefondaki Google hesabını kullan", "Use a Google account on this device")
                        else sh("Google’a tarayıcıdan giriş yap", "Use Google in your browser"),
                        color = gold, textAlign = TextAlign.Center, fontSize = 14.sp)
                }
            }
        }
        OutlinedButton(onClick = onEmail, enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            border = BorderStroke(1.dp, Color(0xFF5F92A0)), shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF103848), contentColor = ivory)) {
            Icon(Icons.Rounded.Email, null, Modifier.size(20.dp), tint = Color(0xFFB0E7EA))
            Spacer(Modifier.width(12.dp))
            Text(sh("E-posta ile giriş yap", "Sign in with email"), fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            HorizontalDivider(Modifier.weight(1f), color=muted.copy(.23f))
            Text(sh("veya", "or"), color = muted, fontSize = 13.sp)
            HorizontalDivider(Modifier.weight(1f), color=muted.copy(.23f))
        }
        DuelAction(onGuest, color = Color(0xFF136452), edge = Color(0xFF04372E),
            modifier = Modifier.fillMaxWidth().height(59.dp), enabled = !busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(23.dp), tint = gold)
                Spacer(Modifier.width(7.dp))
                Text(sh("Misafir olarak oyna", "Play as guest"), color = ivory,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}


// The entry sky is dark in both device themes. Hand system icon contrast back to the lobby.
@Composable
internal fun EntryBarContrast() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = runCatching { view.context.googleActivity().window }.getOrNull()
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val status = controller?.isAppearanceLightStatusBars == true
        val navigation = controller?.isAppearanceLightNavigationBars == true
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = status
            controller?.isAppearanceLightNavigationBars = navigation
        }
    }
}

@Composable
internal fun GoogleVerificationScreen() {
    EntryBarContrast()
    Box(Modifier.fillMaxSize().entrySky().systemBarsPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            CircularProgressIndicator(Modifier.size(36.dp), color = Color(0xFFFFD77F), strokeWidth = 3.dp)
            Text(sh("Google hesabın doğrulanıyor…", "Verifying your Google account…"),
                color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}
