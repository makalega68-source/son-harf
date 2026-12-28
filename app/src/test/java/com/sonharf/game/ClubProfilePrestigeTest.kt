package com.sonharf.game

import com.sonharf.game.data.ClubThroneOwner
import com.sonharf.game.data.ClubThroneState
import com.sonharf.game.data.MyClubDto
import org.junit.Assert.*
import org.junit.Test

class ClubProfilePrestigeTest {
    private val club=MyClubDto("club","Kuzey","KK")
    private val state=ClubThroneState("w","w","end","now","club",ClubThroneOwner("club","Kuzey"),"crowned")
    @Test fun badgeRequiresServerConfirmedClubOwnershipAndMembership() {
        assertTrue(profileClubDefendsThrone(club,state))
        assertFalse(profileClubDefendsThrone(club,null))
        assertFalse(profileClubDefendsThrone(club,state.copy(myClubId="other")))
        assertFalse(profileClubDefendsThrone(club,state.copy(owner=ClubThroneOwner("other","Another"))))
        assertFalse(profileClubDefendsThrone(club,state.copy(state="contested")))
    }
}
