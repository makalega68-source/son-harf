package com.sonharf.game

import com.sonharf.game.data.CircuitCastle
import com.sonharf.game.data.CircuitPlayer
import com.sonharf.game.data.CircuitRoom
import com.sonharf.game.data.CircuitRound
import com.sonharf.game.data.CircuitWord
import java.time.Instant
import kotlin.random.Random

/** Entirely local. No room IDs, scores or votes are sent to the backend. */
internal class PracticeWar(private val format:String, private val lang:String,
    private val dictionary:Set<String>, private val racks:List<String>, private val random:Random=Random.Default, val rush:Boolean=false) {
    private val team = if(format=="clubs") 5 else 1
    private val roster = List(team*2) { CircuitPlayer("cpu$it", if(it==0) "Sen" else "AI $it", it/team) }
    private val byLetter = dictionary.asSequence().filter { it.length in 3..8 }.groupBy { it.first() }
    private val matches = racks.map { rack -> dictionary.filter { it.length in 3..7 && fitsWorkshopRack(it,rack) } }
    private val due = LongArray(team*2)
    private var start=0L
    private var end=0L
    private var turnEnd=0L
    private var extra=0
    private var rackIndex=0
    private var previous = -1000L
    private fun iso(t:Long)=Instant.ofEpochMilli(t).toString()
    var room=CircuitRoom("local-bots","AI",format,lang,"playing","",serverTime=iso(0),mySide=0,
        players=roster,hostName="Sen + 4 AI",guestName="5 AI",capacity=team*2,rewardReason="practice")
        private set
    fun begin(now:Long) = stage(if(format=="clubs"||format=="castles") "castles" else "deathmatch",now)
    private fun stage(phase:String,now:Long) {
        start=now+3000
        end=start+when(phase) { "castles"->if(team==5)120000L else 90000L; "final"->10000L; else->60000L }
        turnEnd=start+15000
        extra=if(phase=="final") extra+1 else 0
        rackIndex=if(phase=="mind") racks.lastIndex else 0
        for(i in due.indices) due[i]=start+random.nextLong(2000,4500)+i*610
        room=room.copy(phase=phase,phaseNo=room.phaseNo+1,startsAt=iso(start),endsAt=iso(end),turnDeadline=iso(turnEnd),
            turnUser=if(room.roundNo%2==1)"cpu0" else "cpu1",letters=racks[rackIndex],
            target=(if(lang=="en") "astm" else "aksm").random(random).toString(),
            castles=listOf(CircuitCastle(0,0,80),CircuitCastle(1,-1,60),CircuitCastle(2,1,80)),
            score0=0,score1=0,flags0=0,flags1=0,lastWord="",lastAction="",eventSeq=room.eventSeq+1)
    }
    private fun used(i:Int,w:String)=room.words.any { it.phaseNo==room.phaseNo && it.word==w &&
        (room.phase=="deathmatch" || it.userId==roster[i].id) }
    private fun expired(now:Long)=now>=end || (room.phase=="deathmatch" && now>=turnEnd)
    fun submit(raw:String,slot:Int,defend:Boolean,now:Long):String? {
        val w=CircuitRules.normalize(raw,lang)
        if(now<start || expired(now) || room.status!="playing") return "Süre dışında"
        if(room.phase=="deathmatch" && room.turnUser!="cpu0") return "AI sırası"
        if(now-previous<400) return "Biraz bekle"
        if(w.length !in 3..24 || w !in dictionary) return "Geçerli bir kelime gir"
        if(used(0,w)) return "Bu kelime kullanıldı"
        if(room.phase in listOf("castles","mind")) {
            if(!CircuitRules.fits(w,room.letters,lang)) return "Raftaki harfleri kullan"
        } else if(!w.startsWith(room.target)) return "Hedef harfle başla"
        if(room.phase=="castles") {
            val c=room.castles.getOrNull(slot) ?: return "Kale seç"
            if(defend && (c.owner!=0 || c.health==100)) return "Hasarlı kendi kaleni seç"
            if(!defend && c.owner==0) return "Tarafsız veya rakip kale seç"
        }
        play(0,w,slot,defend,now)
        previous=now
        return null
    }
    private fun play(i:Int,w:String,slot:Int,repair:Boolean,now:Long) {
        val r=room
        val side=roster[i].side
        val death=r.phase=="deathmatch"
        val critical=death && w.length>=8
        val strength=if(rush && r.phase=="castles" && end-now in 1L..20_000L) 2 else 1
        var captured=false
        val fort=r.castles.map { c->
            if(r.phase!="castles" || c.slot!=slot) c
            else if(repair) c.copy(health=minOf(100,c.health+strength*CircuitRules.defenseRepair(w.length)))
            else {
                val hp=c.health-strength*CircuitRules.attackDamage(w.length)
                captured=hp<=0
                if(captured) c.copy(owner=side,health=65,captures=c.captures+1) else c.copy(health=hp)
            }
        }
        if(death) {
            turnEnd=now+if(critical)12000L else 15000L
            due[1]=now+random.nextLong(2400,6200)
        }
        val pts=w.length*10
        room=r.copy(castles=fort,eventSeq=r.eventSeq+1,
            words=listOf(CircuitWord(roster[i].id,w,r.roundNo,r.phaseNo,r.phase,pts))+r.words,
            score0=r.score0+(if(side==0)pts else 0),score1=r.score1+(if(side==1)pts else 0),
            flags0=r.flags0+(if(captured && side==0)1 else 0),flags1=r.flags1+(if(captured && side==1)1 else 0),
            lastAction=when {captured->"capture";critical->"critical";repair->"defense";else->"word"},
            lastWord=if(r.phase=="mind" || r.phase=="final") "" else w,
            target=if(death) w.last().toString() else r.target,turnDeadline=iso(turnEnd),
            turnUser=if(death) roster[1-i].id else r.turnUser)
    }
    fun tick(now:Long) {
        if(room.status!="playing" || now<start) return
        if(expired(now)) { finishRound(now); return }
        for(i in 1 until roster.size) {
            val r=room
            if(now<due[i] || (r.phase=="deathmatch" && r.turnUser!=roster[i].id)) continue
            due[i]=now+when { team==5->random.nextLong(13000,26000); r.phase=="final"->3500L;else->random.nextLong(6000,11500) }
            val pool=if(r.phase=="castles" || r.phase=="mind") matches[rackIndex] else byLetter[r.target.first()].orEmpty()
            if(pool.isEmpty()) continue
            val offset=random.nextInt(pool.size)
            val w=pool.indices.asSequence().map { pool[(offset+it)%pool.size] }.firstOrNull { !used(i,it) } ?: continue
            val side=roster[i].side
            val hit=r.castles.filter { it.owner!=side }.minByOrNull { it.health }
            val fix=r.castles.filter { it.owner==side && it.health<100 }.minByOrNull { it.health }
            val repair=r.phase=="castles" && fix!=null && (hit==null || (fix.health<50 && random.nextBoolean()))
            val slot=if(repair) requireNotNull(fix).slot else hit?.slot ?: continue
            play(i,w,slot,repair,now)
        }
    }
    private fun finishRound(now:Long) {
        val r=room
        val moves=r.words.filter { it.phaseNo==r.phaseNo }
        fun words(id:String)=moves.filter { it.userId==id }.map { it.word }
        fun score(s:Int):Int {
            val base=if(s==0)r.score0 else r.score1
            return when(r.phase) {
                "mind","final"->CircuitRules.uniqueScore(words("cpu$s"),words("cpu"+(1-s)),lang)
                "castles"->base+100*(if(s==0)r.flags0 else r.flags1)+200*r.castles.count { it.owner==s }
                else->base
            }
        }
        val a=score(0)
        val b=score(1)
        val win=when {
            r.phase=="deathmatch" && turnEnd<=end -> if(r.turnUser=="cpu0")1 else 0
            a>b->0; b>a->1; else->-1
        }
        if(format=="throne" && win<0 && extra<3) { stage("final",now);return }
        val x=r.wins0+if(win==0)1 else 0
        val y=r.wins1+if(win==1)1 else 0
        room=r.copy(score0=a,score1=b,wins0=x,wins1=y,history=r.history+CircuitRound(r.roundNo,r.phase,win,a,b))
        if(format in listOf("clubs","castles") || x==2 || y==2 || r.roundNo>=3 || (format=="throne" && win<0)) {
            room=room.copy(status="finished",winner=win)
        } else {
            room=room.copy(roundNo=r.roundNo+1)
            stage(if(format=="throne") CircuitRules.nextStage(room.roundNo) else if(x==1 && y==1)"final" else "deathmatch",now)
        }
    }
    fun view():CircuitRoom {
        val r=room
        if(r.status=="finished" || r.phase !in listOf("mind","final")) return r
        val hidden=r.words.filter { it.phaseNo==r.phaseNo && it.userId!="cpu0" }
        return r.copy(score1=-1,words=r.words-hidden.toSet(),rivalCount=hidden.size)
    }
}
