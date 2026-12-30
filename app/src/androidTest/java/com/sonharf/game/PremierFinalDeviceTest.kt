package com.sonharf.game

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.InputDevice
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Direct accessibility traversal avoids UiAutomator dump's idle wait during the live clock. */
class PremierFinalDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation = instrumentation.uiAutomation
    private val context = instrumentation.targetContext
    private val evidence = File(context.filesDir, "qa-evidence").apply { mkdirs() }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val root = automation.rootInActiveWindow ?: return emptyList()
        val result = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            result.add(node)
            repeat(node.childCount) { i -> node.getChild(i)?.let(queue::addLast) }
        }
        return result
    }

    private fun matches(node: AccessibilityNodeInfo, value: String): Boolean =
        listOf(node.text?.toString(), node.contentDescription?.toString()).any {
            it == value || (value == "GÖNDER" && it?.startsWith(value) == true) || (value.startsWith("Harf ") && it?.startsWith("$value,") == true)
        }

    // Prefer direct framework search, and stop traversal at the first exact match.
    // A full snapshot of a live keyboard can take a large part of a ten-second match.
    private fun findNode(label:String,enabled:Boolean=false,clickable:Boolean=false):AccessibilityNodeInfo? {
        val root=automation.rootInActiveWindow ?: return null
        fun acceptable(n:AccessibilityNodeInfo)=matches(n,label) && (!enabled || n.isEnabled) && (!clickable || n.isClickable)
        runCatching { root.findAccessibilityNodeInfosByText(label) }.getOrDefault(emptyList()).firstOrNull(::acceptable)?.let { return it }
        val queue=ArrayDeque<AccessibilityNodeInfo>();queue.add(root)
        while(queue.isNotEmpty()) {
            val node=queue.removeFirst()
            if(acceptable(node))return node
            repeat(node.childCount){i->node.getChild(i)?.let(queue::addLast)}
        }
        return null
    }

    private fun await(label: String, timeoutMs: Long = 8_000L, clickable: Boolean = false): AccessibilityNodeInfo {
        val end = SystemClock.elapsedRealtime()+timeoutMs
        do {
            findNode(label,enabled=clickable,clickable=clickable)?.let { return it }
            SystemClock.sleep(80L)
        } while(SystemClock.elapsedRealtime()<end)
        throw AssertionError("Missing '$label': "+nodes().map { it.text?.toString() ?: it.contentDescription?.toString() })
    }

    private fun touch(label: String) {
        // Keys have a distinct accessible label; exercise a physical touch.
        val end=SystemClock.elapsedRealtime()+2_000L
        var candidate: AccessibilityNodeInfo? = null
        do {
            candidate = findNode(label,enabled=true)
            if(candidate!=null) break
            SystemClock.sleep(60L)
        } while(SystemClock.elapsedRealtime()<end)
        val node=requireNotNull(candidate) { "Missing enabled key '$label': "+nodes().filter{matches(it,label)}.map{ "enabled=${it.isEnabled}, clickable=${it.isClickable}, actions=${it.actionList}" } }
        val bounds = Rect().also(node::getBoundsInScreen)
        println("PremierFinalQA touch $label, clickable=${node.isClickable}, actions=${node.actionList}, bounds=$bounds")
        assertTrue("Touch target outside screen: $label", bounds.width()>0 && bounds.height()>0)
        val start = SystemClock.uptimeMillis()
        val x=bounds.exactCenterX(); val y=bounds.exactCenterY()
        val down=MotionEvent.obtain(start,start,MotionEvent.ACTION_DOWN,x,y,0)
        val up=MotionEvent.obtain(start,start+40L,MotionEvent.ACTION_UP,x,y,0)
        down.source = InputDevice.SOURCE_TOUCHSCREEN
        up.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            assertTrue(automation.injectInputEvent(down,true))
            SystemClock.sleep(45L)
            assertTrue(automation.injectInputEvent(up,true))
        } finally { down.recycle(); up.recycle() }
        SystemClock.sleep(90L)
    }

    private fun capture(name: String, prefix: String = "Game-final") {
        val bitmap = requireNotNull(automation.takeScreenshot())
        try { File(evidence,"$prefix-$name-Android.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } }
        finally { bitmap.recycle() }
    }

    // A matched accessibility node can precede the first fully opaque Android
    // frame. Capture actual settled materials, not a pale entrance transition.
    private fun captureSettledTileMatch(name:String) {
        val deadline=SystemClock.elapsedRealtime()+12_000L
        SystemClock.sleep(900L)
        var spread=0
        while(SystemClock.elapsedRealtime()<deadline) {
            val bitmap=automation.takeScreenshot() ?: continue
            try {
                val sample=Bitmap.createScaledBitmap(bitmap,80,160,false)
                val values=IntArray(80*144)
                try {
                    sample.getPixels(values,0,80,0,8,80,144)
                    for(i in values.indices) {
                        val pixel=values[i]
                        values[i]=(54*android.graphics.Color.red(pixel)+183*android.graphics.Color.green(pixel)+19*android.graphics.Color.blue(pixel))/256
                    }
                    values.sort()
                    spread=values[values.size*99/100]-values[values.size/100]
                } finally { if(sample!==bitmap)sample.recycle() }
                if(spread>=105) {
                    File(evidence,"Game-tile-match-$name-Android.png").outputStream().use {
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                    return
                }
            } finally { bitmap.recycle() }
            SystemClock.sleep(300L)
        }
        fail("Tile match frame never reached visible contrast: $name, spread=$spread")
    }

    private fun launch(theme: String, ai: Boolean): Activity {
        PremierFinalFixtureTiming.reset()
        return launchStage(theme, if(ai) "simultaneous-final-ai" else "simultaneous-final", "review_stage")
    }

    private fun waitForFixtureStart():Long {
        val deadline=SystemClock.elapsedRealtime()+3_000L
        while(PremierFinalFixtureTiming.startsAt==0L && SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(20)
        return PremierFinalFixtureTiming.startsAt.also { assertTrue("Missing debug transport clock",it>0L) }
    }
    private fun sleepUntil(at:Long) { val remaining=at-SystemClock.elapsedRealtime();if(remaining>0)SystemClock.sleep(remaining) }
    private fun physicalTap(bounds:Rect) {
        assertTrue(bounds.width()>0 && bounds.height()>0)
        val start=SystemClock.uptimeMillis();val x=bounds.exactCenterX();val y=bounds.exactCenterY()
        val down=MotionEvent.obtain(start,start,MotionEvent.ACTION_DOWN,x,y,0)
        val up=MotionEvent.obtain(start,start+35L,MotionEvent.ACTION_UP,x,y,0)
        down.source=InputDevice.SOURCE_TOUCHSCREEN;up.source=InputDevice.SOURCE_TOUCHSCREEN
        try { assertTrue(automation.injectInputEvent(down,true));SystemClock.sleep(40);assertTrue(automation.injectInputEvent(up,true)) }
        finally {down.recycle();up.recycle()}
        SystemClock.sleep(140)
    }

    private fun launchStage(theme: String, stage: String, extra: String, tile: String?=null): Activity {
        // startActivitySync waits for main-loop idleness, potentially only after the
        // continuously animated 20-second fixture has completed. Observe creation instead.
        val monitor = instrumentation.addMonitor(UiScreenshotActivity::class.java.name, null, false)
        return try {
            context.startActivity(Intent(context, UiScreenshotActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(extra,stage)
                putExtra("theme_review", theme)
                tile?.let { putExtra("tile_review",it) }
            })
            requireNotNull(monitor.waitForActivityWithTimeout(8_000L)) { "Final fixture activity did not launch" }
        } finally { instrumentation.removeMonitor(monitor) }
    }

    private fun close(activity: Activity) {
        instrumentation.runOnMainSync { activity.finish() }
        SystemClock.sleep(350L)
    }

    private fun hidden() {
        assertFalse(nodes().any { n -> listOf(n.text,n.contentDescription).any { it?.contains("MUM (3)") == true || it?.contains("MERAK (5)") == true } })
    }

    private fun play(theme: String, ai: Boolean) {
        val activity=launch(theme,ai)
        try {
            val start=waitForFixtureStart()
            // Real Compose layout bounds, observed during preparation. This does
            // not trigger input: every letter and submit still use physical touch.
            val keys=listOf("M","A","S","submit")
            while(SystemClock.elapsedRealtime()<start-500 && !keys.all{PremierFinalFixtureTiming.bounds[it]?.let{r->r.width()>10 && r.height()>10}==true})SystemClock.sleep(25)
            assertTrue("All keyboard targets must be visibly laid out: "+PremierFinalFixtureTiming.bounds,keys.all{PremierFinalFixtureTiming.bounds[it]?.let{r->r.width()>10 && r.height()>10}==true})
            capture("prep-$theme")
            sleepUntil(start+650L)
            while(!PremierFinalFixtureTiming.keyboardReady && SystemClock.elapsedRealtime()<start+3_000L)SystemClock.sleep(20)
            assertTrue("Production screen never enabled live keyboard",PremierFinalFixtureTiming.keyboardReady)
            "MASA".forEach { ch->physicalTap(requireNotNull(PremierFinalFixtureTiming.bounds[ch.toString()])) }
            capture("live-$theme")
            physicalTap(requireNotNull(PremierFinalFixtureTiming.bounds["submit"]))
            val until=minOf(start+10_000L,SystemClock.elapsedRealtime()+3_000L)
            while(PremierFinalFixtureTiming.acceptedWord==null && SystemClock.elapsedRealtime()<until)SystemClock.sleep(30)
            assertEquals("Production keyboard did not submit the expected word", "masa",PremierFinalFixtureTiming.acceptedWord)
            assertTrue("Submission outside the shared ten-second window",PremierFinalFixtureTiming.acceptedAt in start until start+10_000L)
            hidden();capture("locked-$theme")
            await(if(ai)"KAYBETTİN" else "KAZANDIN!",14_000L)
            await("Sen · MASA (4)")
            await(if(ai)"Rakip · MERAK (5)" else "Rakip · MUM (3)")
            capture("result-$theme")
        } finally { close(activity) }
    }

    @Test fun clubThroneShowsClubOwnerAndVacancyInProductionCard() {
        for(theme in listOf("black","classic","petrol","walnut","aurora","neon","blue-white")) {
            val activity=launchStage(theme,"throne","game_stage")
            try {
                await("KULÜP TAHTI")
                await("Kuzey Kalesi")
                await("KULÜBÜN TAHTI SAVUNUYOR")
                await("Kulüp arması: Kale · Orman")
                assertFalse(nodes().any { matches(it,"Ümit") || matches(it,"HAFTANIN HÜKÜMDARI") })
                capture("owner-$theme","Game-club-throne")
                if(theme=="black") {
                    touch("TAÇ GİYME TÖRENİ")
                    await("TAHT KULÜBÜNÜN!")
                    SystemClock.sleep(2300L)
                    capture("coronation","Game-club-throne")
                    touch("DEVAM")
                    await("KULÜP TAHTI")
                }
            } finally { close(activity) }
        }
        val activity=launchStage("black","throne-vacant","game_stage")
        try {
            await("Taht çekişmeli")
            await("Henüz geçerli kulüp galibiyeti yok.")
            assertFalse(nodes().any { matches(it,"Kuzey Kalesi") })
            capture("contested","Game-club-throne")
        } finally { close(activity) }
    }

    @Test fun authenticBoardMaterialPreviewRendersAllPremiumSets() {
        val activity=launchStage("classic","tile-materials","game_stage")
        try {
            await("3B taş materyalleri")
            await("Nehir Vadisi")
            await("Buz Kalesi")
            await("Obsidyen")
            SystemClock.sleep(600L)
            capture("premium-materials","Game-store")
        } finally { close(activity) }
    }

    /** Two real touch pointers drive the production pinch handler, not a synthetic state update. */
    private fun pinch(board:Rect,expand:Boolean) {
        val start=SystemClock.uptimeMillis()
        val cx=board.exactCenterX(); val cy=board.exactCenterY()
        val narrow=board.width()*.10f; val wide=board.width()*.34f
        val first=if(expand)narrow else wide;val last=if(expand)wide else narrow
        fun emit(action:Int,count:Int,span:Float) {
            val properties=Array(count){i->MotionEvent.PointerProperties().apply {id=i;toolType=MotionEvent.TOOL_TYPE_FINGER}}
            val coords=Array(count){i->MotionEvent.PointerCoords().apply {
                x=cx+if(i==0)-span else span;y=cy;pressure=1f;size=.1f
            }}
            val event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,count,properties,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0)
            try { assertTrue("Could not inject board gesture",automation.injectInputEvent(event,true)) } finally { event.recycle() }
        }
        emit(MotionEvent.ACTION_DOWN,1,first)
        emit(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,first)
        for(i in 1..20){
            emit(MotionEvent.ACTION_MOVE,2,first+(last-first)*i/20f)
            SystemClock.sleep(18L)
        }
        emit(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,last)
        emit(MotionEvent.ACTION_UP,1,last)
    }

    @Test fun villageStyleSurvivesActivityRestartAndStaysLocal() {
        val prefs=context.getSharedPreferences("village_style",0)
        val keys=listOf("roof","flag","night").map { "fixture/village/"+it }
        fun cleanFixture() { val edit=prefs.edit();keys.forEach { edit.remove(it) };edit.commit() }
        cleanFixture()
        try {
            for(theme in listOf("classic","black")) {
                val activity=launchStage(theme,"personal-village","game_stage")
                try {
                    await("Haftalık altın sancak kazanıldı")
                    touch("Evimi ve köyümü düzenle")
                    if(theme=="classic") {
                        await("Çatı · Kiremit")
                        touch("Çatı · Kiremit")
                        await("Çatı · Petrol")
                        touch("Sancak · Mavi")
                        await("Sancak · Bordo")
                        touch("Geceye geç")
                    }
                    await("Gündüze geç")
                    await("Çatı · Petrol")
                    await("Sancak · Bordo")
                    SystemClock.sleep(550)
                    capture(theme,"Game-village")
                } finally { close(activity) }
            }
        } finally { cleanFixture() }
    }

    @Test fun castlePreviewPreservesEarnedLevel()=compactDisplay {
        val activity=launchStage("black","club-keep","game_stage")
        try {
            await("Seviye 2/5")
            await("Taş Surlar")
            SystemClock.sleep(1350)
            capture("2","Game-keep")
            listOf("Gözcü Kulesi","İkiz Kuleler","Sancak Hisarı","Taç Kalesi").forEachIndexed { i,name ->
                val goal=listOf(0,3,6,10)[i]
                val state=if(i==0)"açık" else "kilitli"
                if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                touch("$name, $goal galibiyet, $state")
                SystemClock.sleep(1350)
                if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                await("Ön izleme · "+name)
                await("Seviye 2/5")
                capture(listOf("1","3","4","5")[i],"Game-keep")
            }
        } finally { close(activity) }
    }

    @Test fun criticalRailsLeaveTheTargetAndWordVisible() {
        for(theme in listOf("classic","black","petrol")) {
            val activity=launchStage(theme,"critical-review","game_stage")
            try {
                await("Kritik hamle")
                await("DENİZCİ")
                SystemClock.sleep(1250L)
                if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                val words=nodes().filter { matches(it,"DENİZCİ") && it.isVisibleToUser }
                assertTrue("Both impact directions must preserve word visibility",words.size>=2)
                capture(theme,"Game-impact")
            } finally { close(activity) }
        }
    }

    @Test fun siegePinchMotionProducesRealWindowFrameMetrics() {
        siegeMotion("classic",4)
    }
    @Test fun darkAndWoodCachedFieldsRetainPhysicalPinchAndTap() {
        siegeMotion("black",2)
        siegeMotion("walnut",2)
    }
    private fun siegeMotion(theme:String,pairs:Int) {
        val activity=launchStage(theme,"sculpted-board","game_stage")
        val worker=android.os.HandlerThread("SiegeFrameMetrics").apply { start() }
        val samples=java.util.Collections.synchronizedList(mutableListOf<LongArray>())
        val metricIds=intArrayOf(android.view.FrameMetrics.TOTAL_DURATION,android.view.FrameMetrics.LAYOUT_MEASURE_DURATION,android.view.FrameMetrics.DRAW_DURATION,android.view.FrameMetrics.SYNC_DURATION,android.view.FrameMetrics.COMMAND_ISSUE_DURATION,android.view.FrameMetrics.SWAP_BUFFERS_DURATION,android.view.FrameMetrics.GPU_DURATION,android.view.FrameMetrics.UNKNOWN_DELAY_DURATION)
        val drops=java.util.concurrent.atomic.AtomicInteger(0)
        val listener=android.view.Window.OnFrameMetricsAvailableListener { _,metrics,dropCount ->
            drops.addAndGet(dropCount)
            val duration=metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
            if(duration>0 && metrics.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME)==0L)samples.add(LongArray(metricIds.size){index->metrics.getMetric(metricIds[index])})
        }
        try {
            val board=Rect().also(await("Kuşatma tahtası")::getBoundsInScreen)
            assertTrue("Board viewport missing",board.width()>100 && board.height()>100)
            instrumentation.runOnMainSync { activity.window.addOnFrameMetricsAvailableListener(listener,android.os.Handler(worker.looper)) }
            repeat(pairs) { pinch(board,true); pinch(board,false) }
            SystemClock.sleep(800L)
            instrumentation.runOnMainSync { activity.window.removeOnFrameMetricsAvailableListener(listener) }
            val frames=synchronized(samples){samples.toList().sortedBy{it[0]}}
            val durations=frames.map{it[0]}
            File(evidence,if(theme=="classic")"siege-motion-frames.csv" else "siege-motion-frames-$theme.csv").writeText("frame,total_duration_ns,layout_ns,draw_ns,sync_ns,command_issue_ns,swap_ns,gpu_ns,unknown_delay_ns\n"+frames.mapIndexed { i,value->"$i,"+value.joinToString(",") }.joinToString("\n"))
            assertTrue("No meaningful window motion frame sample: ${durations.size}",durations.size>=15)
            fun percentile(q:Double)=durations[((durations.size-1)*q).toInt()]/1_000_000.0
            println("SiegeFrameQA theme=$theme frames=${durations.size} p50_ms=${percentile(.5)} p95_ms=${percentile(.95)} slow_16_7ms=${durations.count{it>16_666_667}} callbacks_dropped=${drops.get()}")
            capture(if(theme=="classic")"siege-performance" else "siege-performance-$theme","Game-siege")
            // The optimized static field must not swallow a real tap on the live grid.
            val tapAt=SystemClock.uptimeMillis()
            val x=board.left+board.width()*.22f;val y=board.top+board.height()*.32f
            for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)){
                val event=MotionEvent.obtain(tapAt,SystemClock.uptimeMillis(),action,x,y,0)
                event.source=InputDevice.SOURCE_TOUCHSCREEN
                try{assertTrue(automation.injectInputEvent(event,true))}finally{event.recycle()}
            }
            await("Kare seçildi",timeoutMs=10_000)
            capture(if(theme=="classic")"siege-hit-target" else "siege-hit-target-$theme","Game-siege")
        } finally {
            instrumentation.runOnMainSync { runCatching { activity.window.removeOnFrameMetricsAvailableListener(listener) } }
            worker.quitSafely()
            close(activity)
        }
    }

    @Test fun memberProfileShowsClubPrestigeNotIndividualThrone() {
        val activity=launchStage("walnut","club-prestige","game_stage")
        try {
            await("[KK] Kuzey Kalesi")
            await("Kulübün tahtı savunuyor")
            capture("club-prestige","Game-profile")
        } finally { close(activity) }
    }
    @Test fun clubWarMapShowsAuthoritativeFixtureOwnershipTransfer() {
        val activity=launchStage("black","club-war-map","game_stage")
        try {
            await("HAFTALIK SAVAŞ HARİTASI")
            await("Kuzey Kalesi",timeoutMs=8000)
            capture("club-map-transfer","Game-club-throne")
        } finally { close(activity) }
    }

    @Test fun independentTileCollectionsRenderOnDarkAndLightThemes() {
        for(theme in listOf("classic","black")) {
            val activity=launchStage(theme,"tile-collections","game_stage")
            try {
                await("Usta Ceviz")
                await("Saray Porseleni")
                await("Lacivert Mücevher")
                SystemClock.sleep(600L)
                capture("tile-collections-$theme","Game-store")
            } finally { close(activity) }
        }
    }

    @Test fun boardSelectionIsAccountScopedAndPreservesOwnedChoice() {
        val isolated = object : android.content.ContextWrapper(context) {
            override fun getSharedPreferences(name:String,mode:Int):android.content.SharedPreferences =
                super.getSharedPreferences("qa_board_account_" + name,mode)
        }
        val prefs = isolated.getSharedPreferences("word_siege_board_skin",android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().putString("selected","board_frost_citadel").commit()
        instrumentation.runOnMainSync {
            try {
                WordSiegeBoardSkins.unbindAccount()
                WordSiegeBoardSkins.bindAccount(isolated,"account-A",null)
                assertNull(WordSiegeBoardSkins.selectedId)
                WordSiegeBoardSkins.reconcileOwned(isolated,"account-A",setOf("board_frost_citadel"))
                assertEquals("board_frost_citadel",WordSiegeBoardSkins.selectedId)
                WordSiegeBoardSkins.bindAccount(isolated,"account-B","account-A")
                WordSiegeBoardSkins.reconcileOwned(isolated,"account-B",emptySet())
                assertNull(WordSiegeBoardSkins.selectedId)
                WordSiegeBoardSkins.select(isolated,"board_obsidian")
                assertNull(WordSiegeBoardSkins.selectedId)
                WordSiegeBoardSkins.bindAccount(isolated,"account-A","account-B")
                assertEquals("board_frost_citadel",WordSiegeBoardSkins.selectedId)
                WordSiegeBoardSkins.reconcileOwned(isolated,"account-A",setOf("board_frost_citadel"))
                assertEquals("board_frost_citadel",WordSiegeBoardSkins.selectedId)
            } finally {
                WordSiegeBoardSkins.unbindAccount()
                prefs.edit().clear().commit()
            }
        }
    }

    @Test fun specialDayAndWordJournalUseProductionScreens() {
        val special=launchStage("classic","special-day","game_stage")
        try {
            await("Yeni Yıl Kelimeleri")
            await("Özel gün · Ücretsiz alıştırma")
            capture("new-year","Game-special-day")
        } finally { close(special) }
        val learning=launchStage("walnut","learning","game_stage")
        try {
            await("Kelime Defterim")
            touch("Anlamını göster")
            touch("Deftere ekle")
            await("Kayıtlı")
            capture("saved-word","Game-learning")
        } finally { close(learning) }
    }

    @Test fun purchasedTileCollectionsLookDistinctInActualMatch() {
        for(theme in listOf("classic","black")) {
            for(item in listOf("tile_walnut","tile_porcelain","tile_lapis")) {
                val activity=launchStage(theme,"tile-match","game_stage",item)
                try {
                    await("Raftaki K",20_000L)
                    assertEquals(item, SonHarfCosmetics.tileSkinId)
                    captureSettledTileMatch("$theme-$item")
                } finally { close(activity) }
            }
        }
        instrumentation.runOnMainSync { SonHarfCosmetics.tileSkinId=null }
    }

    @Test fun workshopAiRealClockAndRepeatedTiles() {
        val activity=launchStage("black","workshop-ai-repeat","game_stage")
        try {
            await("AI MAÇINI BAŞLAT",30_000L)
            touch("AI MAÇINI BAŞLAT")
            await("Raftaki M, taş 1",15_000L)
            // Wait for the three-second shared start, not a bypass of the production clock.
            SystemClock.sleep(3_500L)
            touch("Raftaki M, taş 1")
            touch("Raftaki A, taş 2")
            touch("Raftaki S, taş 3")
            touch("Raftaki A, taş 4")
            await("MASA")
            capture("duplicate-selected","Game-workshop")
            touch("Seçili harf 2 A")
            await("MSA")
            assertTrue("First A has not returned", findNode("Raftaki A, taş 2",enabled=true)!=null)
            // Rebuild with the second physical copy first, then the first one.
            touch("TEMİZLE")
            touch("Raftaki M, taş 1")
            touch("Raftaki A, taş 4")
            touch("Raftaki S, taş 3")
            touch("Raftaki A, taş 2")
            await("MASA")
            touch("GÖNDER")
            await("Kelime kabul edildi")
            await("MASA  +40")
            await("KELİMENİ KUR")
            capture("accepted","Game-workshop")
            // Before the deadline only the rival count is visible.
            await("Finalde açılır")
            assertFalse(nodes().any { it.text?.toString()=="ORTAK · 0" })
            await("AI İLE RÖVANŞ",75_000L)
            capture("result","Game-workshop")
        } finally { close(activity) }
    }

    private fun shell(command:String):String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    // This instrumentation only runs on the disposable CI emulator.
    private fun compactDisplay(block:()->Unit) {
        val oldScale=shell("settings get system font_scale").trim()
        val oldSize=shell("wm size").lineSequence().firstOrNull{it.startsWith("Override size:")}?.substringAfter(":")?.trim()
        val oldDensity=shell("wm density").lineSequence().firstOrNull{it.startsWith("Override density:")}?.substringAfter(":")?.trim()
        try {
            shell("wm size 720x1280");shell("wm density 320");shell("settings put system font_scale 1.15")
            SystemClock.sleep(800)
            block()
        } finally {
            shell("wm size ${oldSize ?: "reset"}");shell("wm density ${oldDensity ?: "reset"}")
            if(oldScale=="null" || oldScale.isBlank()) shell("settings delete system font_scale")
            else shell("settings put system font_scale $oldScale")
            SystemClock.sleep(600)
        }
    }

    @Test fun conversationsKeepReadingPositionWhenNewMessagesArrive()=compactDisplay {
        for(world in listOf(false,true)) {
            ConversationFixture.extra=0
            val label=if(world)"Dünya" else "Kulüp"
            val stage=if(world)"conversation-world" else "conversation-club"
            val activity=launchStage(if(world)"petrol" else "black",stage,"game_stage")
            try {
                fun fresh(value:String) {
                    val deadline=SystemClock.elapsedRealtime()+12500L
                    do {
                        if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                        if(findNode(value)?.isVisibleToUser==true)return
                        SystemClock.sleep(170L)
                    } while(SystemClock.elapsedRealtime()<deadline)
                    throw AssertionError("Missing $value in $stage")
                }
                fresh("$label mesajı 40")
                capture("$stage-start","Game-chat")
                shell("input swipe 360 360 360 920 640")
                fresh("En yeniye git")
                SystemClock.sleep(1000)
                fun visible():Map<String,Int> = nodes().filter { it.isVisibleToUser && it.text?.toString()?.startsWith("$label mesajı ")==true }
                    .associate { it.text.toString() to Rect().also(it::getBoundsInScreen).centerY() }
                val anchor=visible().entries.minByOrNull { kotlin.math.abs(it.value-640) } ?: error("No visible message")
                ConversationFixture.extra=1
                fresh("1 yeni mesaj")
                val after=visible()[anchor.key] ?: error("Lost reading position: $anchor")
                assertTrue("Reading position shifted: $anchor -> $after",kotlin.math.abs(after-anchor.value)<=4)
                capture("$stage-unread","Game-chat")
                touch("1 yeni mesaj")
                fresh("$label mesajı 41")
                val until=SystemClock.elapsedRealtime()+5000L
                var reached=false
                do {
                    SystemClock.sleep(150)
                    if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                    val position=visible()["$label mesajı 41"]
                    reached=position!=null && position in 300..1120 &&
                        findNode("1 yeni mesaj")==null && findNode("En yeniye git")==null
                } while(!reached && SystemClock.elapsedRealtime()<until)
                assertTrue("Failed to reach newest message: ${visible()}",reached)
                instrumentation.waitForIdleSync()
                SystemClock.sleep(850)
                capture("$stage-latest","Game-chat")
            } finally { close(activity);ConversationFixture.extra=0 }
        }
    }

    @Test fun compactCipherKeepsFullKeyboardAndSubmitVisible()=compactDisplay {
        CipherKeyLayout.bounds.clear()
        val activity=launchStage("neon","daily-cipher","game_stage")
        try {
            await("KELİME AVI")
            fun keyBounds(label:String):Rect {
                val bounds=requireNotNull(CipherKeyLayout.bounds[label]) { "Missing layout $label" }
                assertTrue("$label outside compact viewport: $bounds",bounds.left>=0 && bounds.right<=720 &&
                    bounds.top>=0 && bounds.bottom<=1280 && bounds.width()>=24 && bounds.height()>=24)
                return bounds
            }
            instrumentation.waitForIdleSync()
            for(key in listOf("Q","D","Z")) {
                val node=await("Harf $key")
                val bounds=keyBounds(key)
                assertTrue("$key is outside visible display: $bounds",node.isVisibleToUser && bounds.height()>=24 && bounds.bottom<=1280)
            }
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertTrue("Cipher window lacks focus",activity.hasWindowFocus()) }
            capture("compact-ready","Game-cipher")
            fun awaitCipher(label:String) {
                val end=SystemClock.elapsedRealtime()+5_000
                do {
                    if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                    if(findNode(label)?.isVisibleToUser==true) return
                    SystemClock.sleep(120)
                } while(SystemClock.elapsedRealtime()<end)
                throw AssertionError("Missing $label, touch=${CipherKeyLayout.touch} callback=${CipherKeyLayout.callback} rendered=${CipherKeyLayout.rendered}")
            }
            "DENİZ".forEachIndexed { index,key ->
                await("Harf $key")
                CipherKeyLayout.touch=""
                val area=keyBounds(key.toString())
                physicalTap(area)
                try {
                    awaitCipher("${index+1}/5")
                    awaitCipher("DENİZ".take(index+1))
                } catch(error:AssertionError) {
                    capture("compact-failed-$index","Game-cipher")
                    throw AssertionError("Key $key at $area failed: ${error.message}",error)
                }
            }
            await("DENİZ")
            val send=await("GÖNDER")
            val sendBounds=keyBounds("submit")
            assertTrue("Submit clipped: $sendBounds",send.isVisibleToUser && sendBounds.height()>=24 && sendBounds.bottom<=1280)
            capture("compact-keyboard","Game-cipher")
            physicalTap(sendBounds)
            awaitCipher("Deneme kaydedildi")
            capture("compact-accepted","Game-cipher")
        } finally { close(activity) }
    }

    @Test fun compactFinalShowsSharedLetterAndSendWithoutScrolling()=compactDisplay {
        val activity=launch("black",false)
        try {
            val start=waitForFixtureStart()
            sleepUntil(start+650)
            while(!PremierFinalFixtureTiming.keyboardReady && SystemClock.elapsedRealtime()<start+3_500L)SystemClock.sleep(20)
            assertTrue("Final keyboard not enabled",PremierFinalFixtureTiming.keyboardReady)
            val prompt=await("Ortak harf: M",1_200L)
            val bounds=Rect().also(prompt::getBoundsInScreen)
            val submit= requireNotNull(PremierFinalFixtureTiming.bounds["submit"])
            assertTrue("Shared letter clipped: $bounds",prompt.isVisibleToUser && bounds.height()>=52 && bounds.top>=0 && bounds.bottom<submit.top)
            assertTrue("Submit clipped: $submit",submit.height()>=30 && submit.bottom<=1280)
            capture("compact-live")
        } finally { close(activity) }
    }

    @Test fun weeklyHallTargets() {
        val activity=launchStage("petrol","hall","game_stage")
        try {
            await("PRO")
            SystemClock.sleep(1500)
            capture("hall","Game-weekly")
            touch("PRO"); await("vip")
            touch("Maskot al"); await("shop")
            touch("Kulüp"); await("nav2")
            touch("Oyuncu sıralaması"); await("solo")
            touch("Kulüp sıralaması"); await("team")
        } finally { close(activity) }
    }

    @Test fun arenaGalleryAndShowdown() {
        for((stage,label) in listOf("practice-gallery" to "Antrenman","circuit-final" to "SON 10 SANİYE")) {
            val activity=launchStage("petrol",stage,"game_stage")
            try {
                await(label)
                SystemClock.sleep(1350)
                capture(stage,"Game-royal")
            } finally { close(activity) }
        }
    }

    @Test fun castleTileInputWithoutKeyboard() = compactDisplay {
        val activity=launchStage("petrol","fort-playable","game_stage")
        try {
            await("Raftaki K")
            SystemClock.sleep(1400)
            capture("rack","Game-fort")
            assertFalse(nodes().any { matches(it,"Harf Q") || matches(it,"GÖNDER") })
            fun step(label:String, expected:String) {
                touch(label)
                await(if(expected.isEmpty()) "Kelime boş" else "Kelime $expected")
                SystemClock.sleep(180)
            }
            step("Raftaki K","K")
            step("Raftaki A","KA")
            step("Raftaki L","KAL")
            step("Çıkar A","KL")
            step("Raftaki A","KLA")
            step("Temizle","")
            step("Raftaki K","K")
            step("Raftaki A","KA")
            step("Raftaki L","KAL")
            step("Raftaki E","KALE")
            capture("word","Game-fort")
            touch("Saldır")
            await("36 / 100")
            await("Kelime boş")
            capture("hit","Game-fort")
        } catch (failure:Throwable) {
            capture("failure","Game-fort")
            throw failure
        } finally {close(activity)}
    }

    @Test fun castleMotionRendersDamageRepairAndOwnershipTransitions() {
        val activity=launchStage("classic","circuit-castle-motion","game_stage")
        try {
            await("Kale 2 · 60")
            await("Üç boyutlu üç kale savaş alanı")
            SystemClock.sleep(700)
            capture("initial","Game-castle-motion")
            touch("SURLARA SALDIR");await("Kale 2 · 15")
            SystemClock.sleep(650);capture("damaged","Game-castle-motion")
            touch("SURLARI ONAR");await("Kale 2 · 75")
            SystemClock.sleep(650);capture("repaired","Game-castle-motion")
            touch("KALEYİ ELE GEÇİR");await("Kale oyuncunun")
            SystemClock.sleep(1_100);await("Kale 2 · 100")
            capture("captured","Game-castle-motion")
        } finally { close(activity) }
    }

    @Test fun humanAndAiFinalAndSevenThemes() {
        play("black",false)
        play("walnut",true)
        for(theme in listOf("classic","petrol","aurora","neon","blue-white")) {
            val activity=launch(theme,false)
            try {
                val start=waitForFixtureStart()
                // The fixture preserves the production ten-second phase; capture each phase at its actual clock.
                sleepUntil(start-1_000L);capture("prep-$theme")
                sleepUntil(start+700L);hidden();capture("live-$theme")
            } finally { close(activity) }
        }
    }
}
