package com.sonharf.game
import org.junit.Assert.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Test
class SiegeTileMaterialTest {
 @Test fun independentlyPurchasedNeutralColorsAreDistinctAndReadableWithoutChangingTerritory() {
  val face=Color(0xFF2E9E54);val ink=Color.White
  val materials=listOf(SiegeTileMaterial.WALNUT,SiegeTileMaterial.PORCELAIN,SiegeTileMaterial.LAPIS)
  val palettes=materials.map { collectionTilePalette(it,face,ink,true) }
  assertEquals(3,palettes.map{it.face}.distinct().size)
  for(p in palettes) {
   val ratio=(maxOf(p.face.luminance(),p.ink.luminance())+.05f)/(minOf(p.face.luminance(),p.ink.luminance())+.05f)
   assertTrue("Neutral material text contrast $ratio",ratio>=4.5f)
  }
  for(m in materials)assertEquals(SiegeTilePalette(face,ink),collectionTilePalette(m,face,ink,false))
  assertEquals(SiegeTilePalette(face,ink),collectionTilePalette(SiegeTileMaterial.MAPLE,face,ink,true))
 }
 @Test fun boughtBoardMaterialsAreDistinctAndDefaultRemainsFree() {
  assertEquals(SiegeTileMaterial.MAPLE,tileMaterialForBoard(null))
  assertEquals(SiegeTileMaterial.MAPLE,tileMaterialForBoard(WordSiegeBoardSkin.STONE_KEEP))
  assertEquals(3,WordSiegeBoardSkin.entries.filter{it.id in WordSiegeBoardSkin.productIds}.map(::tileMaterialForBoard).distinct().size)
 }
}
