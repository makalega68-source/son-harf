package com.sonharf.game

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Device presentation preference only. Never changes mascot ownership, hints or game rules. */
internal object WordSiegeBoardCompanionPreference {
    private const val PREFS = "word_siege_board_presentation"
    private const val KEY = "companion_visible"
    private var restored = false
    var visible by mutableStateOf(true)
        private set

    fun restore(context: Context) {
        if (restored) return
        visible = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)
        restored = true
    }

    fun setVisible(context: Context, value: Boolean) {
        visible = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}

/** Kept outside the grid: hiding a companion never leaves an invisible touch target on a cell. */
@Composable internal fun WordSiegeBoardCompanionControl() {
    val context = LocalContext.current
    remember(context) { WordSiegeBoardCompanionPreference.restore(context); true }
    val visible = WordSiegeBoardCompanionPreference.visible
    Row(Modifier.fillMaxWidth().height(40.dp).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(sh("KUŞATMA TAHTASI", "SIEGE BOARD"), color = WordSiegeGameUi.Muted,
            fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp,
            modifier = Modifier.weight(1f))
        TextButton(onClick = { WordSiegeBoardCompanionPreference.setVisible(context, !visible) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.semantics {
                contentDescription = if (visible) sh("Maskotu gizle", "Hide mascot") else sh("Maskotu göster", "Show mascot")
                stateDescription = if (visible) sh("Görünür", "Visible") else sh("Gizli", "Hidden")
            }) {
            Icon(if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null,
                tint = WordSiegeGameUi.Gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (visible) sh("Maskot açık", "Mascot on") else sh("Maskot kapalı", "Mascot off"),
                color = WordSiegeGameUi.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
