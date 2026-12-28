package com.sonharf.game.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val supportedProfileFrameIds = setOf(
    "frame_round_starter_blue",
    "frame_round_starter_pink",
    "frame_round_starter_neutral",
    "frame_round_ocean",
    "frame_round_botanic",
    "frame_round_lilac",
    "frame_round_rose",
    "frame_round_pearl",
    "frame_wing_silver",
    "frame_wing_gold",
    "frame_wing_aurora",
    "frame_wing_pink",
    "frame_wing_blue",
    "frame_flower_pink_blossom",
)

private val supportedGameThemeIds = setOf("theme_black", "theme_dark_arena", "theme_walnut_ivory")

@Serializable
data class ShopItemDto(
    val id: String,
    val kind: String,
    @SerialName("name_tr") val nameTr: String,
    @SerialName("name_en") val nameEn: String,
    @SerialName("description_tr") val descriptionTr: String = "",
    @SerialName("description_en") val descriptionEn: String = "",
    @SerialName("diamond_price") val diamondPrice: Int,
    @SerialName("vip_only") val vipOnly: Boolean = false,
    val active: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("trial_mode") val trialMode: String? = null,
    @SerialName("trial_value") val trialValue: Int? = null,
    val rarity: String? = null,
    val metadata: kotlinx.serialization.json.JsonObject? = null,
) {
    /** Collection tier set by the economy migration (starter/common/rare/epic/legendary/prestige). */
    val economyTier: String? get() = (metadata?.get("economy_tier") as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull()

    /** Wins required before the server lets anyone buy this, whatever their balance. */
    val requiredWins: Int? get() = ((metadata?.get("requirements") as? kotlinx.serialization.json.JsonObject)
        ?.get("min_wins") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
}

private fun kotlinx.serialization.json.JsonPrimitive.contentOrNull(): String? = if (this is kotlinx.serialization.json.JsonNull) null else content

@Serializable
data class InventoryDto(
    @SerialName("user_id") val userId: String,
    @SerialName("item_id") val itemId: String,
)

@Serializable
data class EquippedCosmeticsDto(
    @SerialName("user_id") val userId: String,
    @SerialName("profile_frame_id") val profileFrameId: String? = null,
    @SerialName("name_style_id") val nameStyleId: String? = null,
    @SerialName("game_theme_id") val gameThemeId: String? = null,
    @SerialName("keyboard_theme_id") val keyboardThemeId: String? = null,
    @SerialName("victory_effect_id") val victoryEffectId: String? = null,
    @SerialName("emoji_pack_id") val emojiPackId: String? = null,
    @SerialName("mascot_id") val mascotId: String? = null,
    @SerialName("mascot_hat_id") val mascotHatId: String? = null,
    @SerialName("tile_skin_id") val tileSkinId: String? = null,
)

@Serializable
data class ProfileFrameStateDto(
    @SerialName("owned_profile_frames") val ownedProfileFrames: List<String> = emptyList(),
    @SerialName("equipped_profile_frame") val equippedProfileFrame: String? = null,
    @SerialName("default_profile_frame") val defaultProfileFrame: String? = null,
    @SerialName("vip_pro_frame_access") val vipProFrameAccess: Boolean = false,
)

suspend fun OnlineGameBackend.getProfileFrameState(): ProfileFrameStateDto? {
    val me = currentUserId() ?: return null
    return SupabaseProvider.client.from("profile_frame_state_v1")
        .select { filter { eq("user_id", me) } }
        .decodeList<ProfileFrameStateDto>().firstOrNull()
}

suspend fun OnlineGameBackend.getShopItems(): List<ShopItemDto> =
    SupabaseProvider.client.from("shop_items").select().decodeList<ShopItemDto>()
        .filter { item ->
            item.active && when (item.kind) {
                "profile_frame" -> item.id in supportedProfileFrameIds
                "game_theme" -> item.id in supportedGameThemeIds
                else -> true
            }
        }
        .sortedBy { it.sortOrder }

suspend fun OnlineGameBackend.getInventory(): Set<String> {
    val me = currentUserId() ?: return emptySet()
    return SupabaseProvider.client.from("user_inventory")
        .select { filter { eq("user_id", me) } }
        .decodeList<InventoryDto>().map { it.itemId }.toSet()
}

/**
 * Ownership outlives storefront rotation. The live RLS policy exposes retired shop metadata only
 * to the account that owns the item; the client still intersects rows with its own inventory.
 */
suspend fun OnlineGameBackend.getOwnedShopItems(owned: Set<String>): List<ShopItemDto> {
    if (owned.isEmpty()) return emptyList()
    return SupabaseProvider.client.from("shop_items").select().decodeList<ShopItemDto>()
        .filter { it.id in owned }
        .sortedWith(compareBy<ShopItemDto> { it.kind }.thenBy { it.sortOrder }.thenBy { it.id })
}

suspend fun OnlineGameBackend.getEquippedCosmetics(): EquippedCosmeticsDto? {
    val me = currentUserId() ?: return null
    return SupabaseProvider.client.from("user_equipped_cosmetics")
        .select { filter { eq("user_id", me) } }
        .decodeList<EquippedCosmeticsDto>().firstOrNull()
}

suspend fun OnlineGameBackend.purchaseShopItem(itemId: String) {
    SupabaseProvider.client.postgrest.rpc("purchase_shop_item", buildJsonObject { put("p_item_id", itemId) })
}

suspend fun OnlineGameBackend.equipShopItem(itemId: String) {
    SupabaseProvider.client.postgrest.rpc("equip_shop_item", buildJsonObject { put("p_item_id", itemId) })
}

/** Restores the built-in blue/white visual system without creating a fake purchasable item. */
suspend fun OnlineGameBackend.equipDefaultGameTheme() {
    SupabaseProvider.client.postgrest.rpc("equip_default_game_theme")
}

/** Clears one equipped slot (keyboard, name colour, ...) back to the built-in default look. */
suspend fun OnlineGameBackend.equipDefaultCosmetic(kind: String) {
    SupabaseProvider.client.postgrest.rpc("equip_default_cosmetic", buildJsonObject { put("p_kind", kind) })
}

suspend fun OnlineGameBackend.claimVipMonthlyDiamonds() {
    SupabaseProvider.client.postgrest.rpc("claim_vip_monthly_diamonds")
}
