package com.sonharf.game

import com.sonharf.game.data.EquippedCosmeticsDto
import com.sonharf.game.data.ShopItemDto
import org.junit.Assert.*
import org.junit.Test

class SiegeTileCollectionTest {
    private fun tile(id:String, active:Boolean=true)=ShopItemDto(id,"tile_skin","Taş","Tile",diamondPrice=1500,active=active)
    @Test fun distinctMaterialsAreIndependentOfBoard() {
        assertEquals(3, SiegeTileCollectionIds.mapNotNull(::tileCollectionMaterial).toSet().size)
        for(board in WordSiegeBoardSkin.entries) {
            assertEquals(tileMaterialForBoard(board), selectedSiegeMaterial(board,null))
            assertEquals(tileMaterialForBoard(board), selectedSiegeMaterial(board,"unknown"))
            for(id in SiegeTileCollectionIds) assertEquals(tileCollectionMaterial(id),selectedSiegeMaterial(board,id))
        }
    }
    @Test fun catalogAndOwnershipHaveExactWhitelistAndSlot() {
        val eq=EquippedCosmeticsDto(userId="player", gameThemeId="theme_black",tileSkinId="tile_walnut")
        for(id in SiegeTileCollectionIds) {
            assertTrue(tile(id).isRuntimeReadyStyle())
            assertTrue(tile(id,false).isSupportedOwnedStyle())
            assertFalse(tile(id,false).isRuntimeReadyStyle())
            assertEquals(id=="tile_walnut",eq.isEquipped(tile(id)))
        }
        assertFalse(tile("tile_fake").isRuntimeReadyStyle())
        assertFalse(tile("tile_fake").isSupportedOwnedStyle())
        assertTrue(eq.isEquipped(ShopItemDto("theme_black","game_theme","Tema","Theme",diamondPrice=100)))
    }
}
