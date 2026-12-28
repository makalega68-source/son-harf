package com.sonharf.game

import com.sonharf.game.data.CircuitCastle

/** Presentation only: the received health/owner remain authoritative for scoring and controls.
 * Duplicate snapshots and recompositions do not restart damage or reconstruction. */
internal data class CastleMotionFrame(val wallHealth:Float,val impact:Float=0f,val repair:Float=0f)

internal class CastleMotionTimeline {
    private var previous:CircuitCastle?=null
    private var from=100f
    private var target=100f
    private var started=0L
    private var kind=0 // 0 resting, 1 damage, 2 repair, 3 capture/rebuild

    private fun eased(t:Float):Float {
        val v=t.coerceIn(0f,1f)
        return v*v*(3f-2f*v)
    }
    private fun interpolate(a:Float,b:Float,t:Float)=a+(b-a)*eased(t)

    fun sample(castle:CircuitCastle,nowNanos:Long):CastleMotionFrame {
        val old=previous
        val health=castle.health.coerceIn(0,100).toFloat()
        if(old==null) {
            previous=castle;from=health;target=health
            return CastleMotionFrame(health)
        }
        if(old.owner!=castle.owner || old.captures!=castle.captures || old.health!=castle.health) {
            from=frame(nowNanos).wallHealth
            kind=when {
                old.owner!=castle.owner || old.captures!=castle.captures -> 3
                health<target -> 1
                else -> 2
            }
            target=health;started=nowNanos;previous=castle
        }
        return frame(nowNanos)
    }
    private fun frame(now:Long):CastleMotionFrame {
        if(kind==0)return CastleMotionFrame(target)
        val elapsed=(now-started).coerceAtLeast(0L)/1_000_000_000f
        val duration=if(kind==3)1f else .55f
        if(elapsed>=duration) { kind=0;return CastleMotionFrame(target) }
        val t=elapsed/duration
        return when(kind) {
            3 -> if(t<.36f) CastleMotionFrame(interpolate(from,0f,t/.36f),impact=(1f-t/.36f).coerceIn(0f,1f))
                 else CastleMotionFrame(interpolate(0f,target,(t-.36f)/.64f),repair=(1f-(t-.36f)/.64f).coerceIn(0f,1f))
            1 -> CastleMotionFrame(interpolate(from,target,t),impact=1f-t)
            2 -> CastleMotionFrame(interpolate(from,target,t),repair=1f-t)
            else -> CastleMotionFrame(target)
        }
    }
}
