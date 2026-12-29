package com.sonharf.game
import com.sonharf.game.data.*
import org.junit.Assert.*
import org.junit.Test
class VillageAndSeasonTest {
    private val reward=SeasonRewardDto(3,"free","son_coin",amount=50,unlocked=true,premiumAccess=true)
    private val village=VillageSnapshot(0,0,0,false,0,1L)
    @Test fun freeReward() = assertTrue(reward.canCollect(false))
    @Test fun premiumRequiresBothChecks() {
        val paid=reward.copy(track="premium")
        assertFalse(paid.canCollect(false))
        assertFalse(paid.copy(premiumAccess=false).canCollect(true))
        assertTrue(paid.canCollect(true))
    }
    @Test fun noRepeat() = assertFalse(reward.copy(claimed=true).canCollect(true))
    @Test fun lockedRewardsStayLocked() = assertFalse(reward.copy(unlocked=false).canCollect(true))
    @Test fun invalidReward() = assertFalse(reward.copy(amount=0).canCollect(true))
    @Test fun villagePrices() {
        for((tier,cost) in listOf(1,3,6).withIndex()) {
            assertTrue(village.copy(house=tier,seals=cost.toLong()).canUpgrade)
            assertFalse(village.copy(house=tier,seals=cost-1L).canUpgrade)
        }
    }
    @Test fun noFourthCharge() = assertFalse(village.copy(house=3,seals=100L).canUpgrade)
}
