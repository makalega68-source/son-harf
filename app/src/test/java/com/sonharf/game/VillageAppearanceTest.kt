package com.sonharf.game
import org.junit.Assert.*
import org.junit.Test

class VillageAppearanceTest {
    @Test fun previewDoesNotModifySavedAppearance() {
        val saved = VillageAppearance(1,2,false)
        val draft = saved.nextRoof().nextBanner().toggleNight()
        assertEquals(VillageAppearance(1,2,false),saved)
        assertEquals(VillageAppearance(2,0,true),draft)
        assertEquals(saved,saved.copy())
    }
    @Test fun previewOnlyNextHomeCanBePurchased() {
        assertTrue(villageUpgradeAllowed(0,0,1,1))
        assertTrue(villageUpgradeAllowed(0,1,1,1))
        assertFalse(villageUpgradeAllowed(0,2,100,1))
        assertFalse(villageUpgradeAllowed(1,0,100,3))
        assertFalse(villageUpgradeAllowed(1,2,2,3))
        assertFalse(villageUpgradeAllowed(3,3,100,null))
    }
    @Test fun negativeAndUnknownCostsNeverEnableUpgrade() {
        assertFalse(villageUpgradeAllowed(0,1,10,-1))
        assertFalse(villageUpgradeAllowed(0,1,10,null))
        assertFalse(villageUpgradeAllowed(2,3,-1,6))
    }
}
