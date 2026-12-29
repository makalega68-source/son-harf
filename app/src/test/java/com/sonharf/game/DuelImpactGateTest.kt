package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class DuelImpactGateTest {
    @Test fun waitsForWordAndIgnoresRetriesAndRewinds() {
        val gate=DuelImpactGate(4)
        val gain=DuelGain(5,true,12)
        assertFalse(gate.accept(5,4,gain,true,true))
        assertFalse(gate.accept(5,5,null,true,true))
        assertTrue(gate.accept(5,5,gain,true,true))
        assertFalse(gate.accept(5,5,gain,true,true))
        assertFalse(gate.accept(4,4,DuelGain(4,true,15),true,true))
        assertTrue(gate.accept(6,6,DuelGain(6,false,18),false,true))
    }
    @Test fun noEffectOnReconnectWrongSideLowScoreOrInitialSnapshot() {
        val gate=DuelImpactGate(1)
        assertFalse(gate.accept(1,1,DuelGain(1,false,19),false,true))
        assertFalse(gate.accept(2,2,DuelGain(2,true,11),true,true))
        assertFalse(gate.accept(3,3,DuelGain(3,true,16),false,true))
        assertFalse(gate.accept(4,4,DuelGain(4,true,20),true,false))
        assertFalse(gate.accept(4,4,DuelGain(4,true,20),true,true))
    }
}
