package com.sonharf.game
import org.junit.Assert.*
import org.junit.Test
class SiegeTileMaterialTest {
 @Test fun boughtBoardMaterialsAreDistinctAndDefaultRemainsFree() {
  assertEquals(SiegeTileMaterial.MAPLE,tileMaterialForBoard(null))
  assertEquals(SiegeTileMaterial.MAPLE,tileMaterialForBoard(WordSiegeBoardSkin.STONE_KEEP))
  assertEquals(3,WordSiegeBoardSkin.entries.filter{it.id in WordSiegeBoardSkin.productIds}.map(::tileMaterialForBoard).distinct().size)
 }
}
