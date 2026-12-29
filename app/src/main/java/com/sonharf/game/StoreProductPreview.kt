package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sonharf.game.data.ShopItemDto

/**
 * Product art is intentionally transparent, and it is the product itself: the same images drive
 * what the player uses (Obi wears the hat PNG, keyboards and boards are styled after their art). Product names, prices and ownership
 * states remain real Compose UI text outside the artwork. The vectors mirror the approved Canva
 * product-library language while profile frames keep using their actual packaged runtime assets.
 */
@Composable
internal fun StoreProductPreview(
    item: ShopItemDto,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
) {
    val shape = RoundedCornerShape(if (expanded) 20.dp else 16.dp)
    // Keep scrolling catalog cards static. Animate once when the detail dialog opens.
    val stage = if (expanded && !arenaLightEffects()) {
        val turn = remember(item.id) { Animatable(0f) }
        LaunchedEffect(item.id) { turn.animateTo(1f, tween(1050)) }
        Modifier.graphicsLayer {
            val t = turn.value
            val arc = kotlin.math.sin(t * Math.PI).toFloat()
            cameraDistance = 18f * density
            rotationY = (t - 1f) * 24f + arc * 15f
            translationY = -6.dp.toPx() * arc
            scaleX = .91f + .09f * t + .055f * arc
            scaleY = scaleX
        }
    } else Modifier
    Box(
        modifier = modifier.clip(shape).then(stage),
        contentAlignment = Alignment.Center,
    ) {
        when {
            item.kind == "name_style" -> Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                NameStyleEmblem(if(expanded) 48.dp else 32.dp, item.id)
                Text(sh("İmzan","Signature"),style=premiumNameStyle(item.id),fontSize=if(expanded) 26.sp else 19.sp,color=LobbyPalette.Ink,maxLines=1)
            }
            item.kind == "profile_frame" -> RealFramePreview(item.id, expanded)
            // Painted keyboards: the working keyboard itself, not a picture of it.
            item.kind == "keyboard_theme" && SonHarfCosmetics.keyboardPaletteFor(item.id).keyImage != null ->
                KeyboardSkinPreview(item.id, Modifier.fillMaxSize().padding(if (expanded) 6.dp else 2.dp))
            storeArtworkRes(item.id) != null -> {
                Image(
                    painter = painterResource(storeArtworkRes(item.id)!!),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(if (expanded) 7.dp else 3.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            else -> PremiumArtworkFallback(expanded)
        }
    }
}

@DrawableRes
private fun storeArtworkRes(itemId: String): Int? = when (itemId) {
    "name_cyan" -> R.drawable.store_art_name_cyan
    "name_sapphire" -> R.drawable.store_art_name_sapphire
    "name_amethyst" -> R.drawable.store_art_name_amethyst
    "name_aurelia" -> R.drawable.store_art_name_aurelia
    "keyboard_crystal" -> R.drawable.store_art_keyboard_crystal
    "keyboard_obsidian" -> R.drawable.store_art_keyboard_obsidian
    "keyboard_midnight" -> R.drawable.store_art_keyboard_midnight
    "keyboard_black_gold" -> R.drawable.store_art_keyboard_black_gold
    "keyboard_premium_white" -> R.drawable.store_art_keyboard_premium_white
    "theme_black", "theme_dark_arena" -> R.drawable.store_art_theme_black
    WALNUT_IVORY_THEME_ID -> R.drawable.store_art_theme_walnut_ivory
    MascotHats.BERET -> R.drawable.store_art_hat_beret
    MascotHats.FLOWER -> R.drawable.store_art_hat_flower
    MascotHats.WIZARD -> R.drawable.store_art_hat_wizard
    MascotHats.TOP -> R.drawable.store_art_hat_top
    "victory_crown" -> R.drawable.store_art_victory_crown
    "emoji_vip" -> R.drawable.store_art_emoji_vip
    else -> WordSiegeBoardSkin.fromId(itemId)?.artRes
}

@Composable
private fun RealFramePreview(frameId: String, expanded: Boolean) {
    val frameSize = if (expanded) 108.dp else 66.dp
    Box(
        Modifier.fillMaxSize().padding(if (expanded) 8.dp else 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(frameSize * .72f),
            shape = CircleShape,
            color = SonHarfTheme.Surface,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Person,
                    contentDescription = null,
                    modifier = Modifier.size(frameSize * .40f),
                    tint = SonHarfTheme.TextSecondary,
                )
            }
        }
        ProfileFrameArt(frameId = frameId, size = frameSize * .72f)
    }
}

@Composable
private fun PremiumArtworkFallback(expanded: Boolean) {
    Surface(
        modifier = Modifier.size(if (expanded) 72.dp else 46.dp),
        shape = CircleShape,
        color = Color.Transparent,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(if (expanded) 38.dp else 26.dp),
                tint = SonHarfTheme.Primary,
            )
        }
    }
}

/** What a product does once worn, in one short line (shown on store and collection cards). */
internal fun storeItemEffect(item: ShopItemDto): String? = when {
    item.id == "victory_crown" -> sh(
        "Kazandığında Obi altın taç takar, zafer ekranına taç iner. Profil > Obi'den takılır.",
        "When you win, Obi wears a gold crown and a crown lands on the victory screen. Wear it in Profile > Obi.",
    )
    item.kind == "mascot_hat" -> sh("Obi bu şapkayı her yerde takar.", "Obi wears this hat everywhere.")
    item.kind == "keyboard_theme" -> sh("Oyunlarda yazdığın klavye bu görünümü alır.", "The in-game keyboard takes this look.")
    item.kind == "name_style" -> sh("İsmine özel yazı karakteri, renk ve amblem ekler.", "Adds a distinct typeface, colour and emblem to your name.")
    item.id == WALNUT_IVORY_THEME_ID -> sh("Uygulama, Kuşatma tahtası ve Son Harf ceviz-fildişi olur.", "The app, the siege board and Last Letter turn walnut and ivory.")
    item.kind == "game_theme" -> sh("Uygulama ve oyun alanları bu temaya bürünür.", "The app and game areas take this theme.")
    item.kind == "profile_frame" -> sh("Profil fotoğrafının çevresinde her yerde görünür.", "Shown around your photo everywhere.")
    item.kind == "board_skin" -> sh("Kuşatma tahtan bu görünüme bürünür. Profil > Koleksiyon > Tahta'dan seçilir.", "Your siege board takes this look. Pick it in Profile > Collection > Board.")
    else -> sh(item.descriptionTr, item.descriptionEn).takeIf { it.isNotBlank() }
}
