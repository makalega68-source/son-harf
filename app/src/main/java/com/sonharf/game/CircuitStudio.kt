package com.sonharf.game

import android.app.ActivityManager
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sonharf.game.data.CircuitCastle
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Direction
import io.github.sceneview.math.Position
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberFillLightNode
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView
import kotlin.math.sin

internal val CircuitInk = Color(0xFF071B2B)
internal val CircuitGold = Color(0xFFF3CC80)
internal val CircuitBlue = Color(0xFF67E2EB)
internal val CircuitRed = Color(0xFFFF9A82)
internal val CircuitBackground get() = SonHarfTheme.Background
internal val CircuitSurface get() = SonHarfTheme.Surface
internal val CircuitRaised get() = SonHarfTheme.SurfaceSecondary
internal val CircuitText get() = SonHarfTheme.TextPrimary
internal val CircuitMuted get() = SonHarfTheme.TextSecondary
internal val CircuitBorder get() = SonHarfTheme.Border
internal val CircuitHeading get() = if (SonHarfTheme.IsDark) Color(0xFFFFD98B) else Color(0xFF79531C)
internal val CircuitPlayer get() = if (SonHarfTheme.IsDark) Color(0xFF81E6C0) else Color(0xFF16673F)
internal val CircuitOpponent get() = if (SonHarfTheme.IsDark) Color(0xFFFFA893) else Color(0xFF9F302B)

/** The original articulated Obi rig; lightweight 3D scenery for castles and the letter press.
 * No gameplay depends on a renderer. Character identity comes from the authored mascot art.
 */
@Composable
internal fun CircuitStudio(
    asset: String = "obi", emotion: String = "Idle", event: Long = 0L,
    castles: List<CircuitCastle> = emptyList(), modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lowRam = remember {
        val manager = context.getSystemService(ActivityManager::class.java)
        manager?.isLowRamDevice == true || (manager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) < 0x30000
    }
    val lite = arenaLightEffects()
    val foreground = rememberAppForeground()
    var aspect by remember { mutableFloatStateOf(1f) }
    Box(modifier.onSizeChanged { aspect=it.width.toFloat()/it.height.coerceAtLeast(1) }.background(Brush.radialGradient(listOf(Color(0xFF18495A), CircuitInk)))
        .semantics { contentDescription = when(asset) {
            "castles" -> sh("Üç boyutlu üç kale savaş alanı", "Three-dimensional three-castle battlefield")
            "press" -> sh("Üç boyutlu mekanik harf presi", "Three-dimensional mechanical letter press")
            else -> sh("Orijinal Obi", "Original Obi")
        } }) {
        if (!foreground) return@Box
        if (asset == "press") HallArt(R.drawable.hall_press, Modifier.fillMaxSize(), centreAlpha=.60f, edgeAlpha=.17f)
        if (asset=="castles" || asset=="obi") {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(if(asset=="castles") R.drawable.citadel_valley else R.drawable.throne_library),
                null, contentScale=androidx.compose.ui.layout.ContentScale.Crop,modifier=Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,
                CircuitInk.copy(alpha=if(asset=="obi") .67f else .18f)))))
        }
        if (asset == "obi") OriginalObi(emotion, event, Modifier.fillMaxSize())
        else if (lowRam || lite) CircuitCompatibleStage(asset, castles, event, lite)
        else CircuitLiveModel(asset, emotion, event, castles, aspect.coerceAtLeast(.2f))
        if(asset=="castles" && !lite) castles.forEach { fort ->
            key(fort.slot) { BattlementDust(fort) }
        }
    }
}

@Composable private fun CircuitLiveModel(asset: String, emotion: String, event: Long, castles: List<CircuitCastle>, aspect: Float) {
    val engine = rememberEngine()
    val loader = rememberModelLoader(engine)
    val view = rememberView(engine)
    remember(view) {
        view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply { enabled = false }
        view.bloomOptions = view.bloomOptions.apply { enabled = false }
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = false }
        view.dynamicResolutionOptions = view.dynamicResolutionOptions.apply { enabled = false }
        view.setShadowingEnabled(false)
    }
    val model = rememberModelInstance(loader, "models/circuit/$asset.glb") ?: return
    val scene = rememberScene(engine)
    val entities = remember(model) { model.entities }
    // Keep the authored glTF hierarchy and non-uniform mesh scales intact.
    // The scene owns renderable membership; the loader owns the asset's buffers.
    DisposableEffect(scene, model) {
        scene.addEntities(entities)
        onDispose { scene.removeEntities(entities) }
    }
    val camera = rememberCameraNode(engine) { focalLength=28.0 }
    val framing = remember(model, aspect) {
        val bounds=model.asset.boundingBox
        val center=bounds.center
        val half=bounds.halfExtent
        val extraTop=.15f
        // Filament's 28 mm lens uses a 24 mm vertical sensor. Include depth so even
        // the nearest corner fits; the coronation has its own authored motion envelope.
        val distance=(maxOf(half[1]+extraTop*.5f,half[0]/aspect)*(28f/12f)+half[2])*(if(asset=="castles") 1.01f else 1.18f)
        floatArrayOf(center[0],center[1]+extraTop*.5f,center[2],distance.coerceAtLeast(1f))
    }
    LaunchedEffect(model, aspect) {
        if(BuildConfig.DEBUG) {
            val bounds=model.asset.boundingBox
            android.util.Log.i("CircuitScene","asset="+asset+" center="+bounds.center.contentToString()+
                " half="+bounds.halfExtent.contentToString()+" camera="+framing.contentToString())
        }
    }
    val rig = remember(model) { CircuitCastleRig(engine, model.asset) }
    val state = rememberUpdatedState(Triple(emotion, event, castles))
    val clock = remember(model) { longArrayOf(Long.MIN_VALUE, 0L) }
    val clips = remember(model) { (0 until model.animator.animationCount).associateBy { model.animator.getAnimationName(it) } }
    val light = rememberMainLightNode(engine) { intensity = 22_000f; lightDirection = Direction(-.5f, -.8f, -.6f) }
    val fill = rememberFillLightNode(engine) { intensity = 10_000f; lightDirection = Direction(.7f, -.25f, .55f) }
    SceneView(
        modifier = Modifier.fillMaxSize(), engine = engine, modelLoader = loader, view = view, scene = scene,
        isOpaque = false, surfaceType = SurfaceType.TextureSurface, cameraManipulator = null,
        mainLightNode = light, fillLightNode = fill, cameraNode = camera,
        autoCenterContent = false, autoFitContent = false,
        onFrame = { frame ->
            val (mood, key, forts) = state.value
            if (clock[0] != key) { clock[0] = key; clock[1] = frame }
            val elapsed = ((frame - clock[1]) / 1_000_000_000.0).toFloat().coerceAtLeast(0f)
            val chosen = clips[mood]?.takeIf { mood == "Idle" || elapsed <= model.animator.getAnimationDuration(it) }
                ?: clips["Idle"]
            chosen?.let { index ->
                val duration = model.animator.getAnimationDuration(index).coerceAtLeast(.001f)
                model.animator.applyAnimation(index, elapsed % duration)
                model.animator.updateBoneMatrices()
            }
            if (asset == "castles") rig.apply(forts, frame)
            camera.position=Position(framing[0]+sin(elapsed*.45f)*framing[3]*.012f,
                framing[1]+(if(asset=="castles") .86f else 0f),framing[2]+framing[3])
            camera.lookAt(Position(framing[0],framing[1],framing[2]))
        },
    )
}

private class CircuitCastleRig(engine: Engine, asset: FilamentAsset) {
    private val tm = engine.transformManager
    private val soldierNames=(-1..1).filter{it!=0}.flatMap{side->(0..3).map{"Soldier${side}_$it"}}
    private val joints=soldierNames.associateWith { n -> listOf(n.replace("Soldier","Leg")+"_1",n.replace("Soldier","Leg")+"_-1",n.replace("Soldier","Spear")) }
    private val names = (0..2).flatMap { slot -> listOf("Wall$slot") + (-1..1).map { "Flag${slot}_$it" } } + soldierNames + joints.values.flatten()
    private val instances = names.mapNotNull { name ->
        val entity = asset.getFirstEntityByName(name)
        if (entity == 0) null else name to entity
    }.toMap()
    // Filament instance handles can move when another component is destroyed. Cache entities only.
    private val rest = instances.mapValues { (_, entity) -> tm.getTransform(tm.getInstance(entity), FloatArray(16)) }
    private val matrix = FloatArray(16)
    private val owner = IntArray(3) { -2 }
    private val changed = LongArray(3)
    private val motion=Array(3){CastleMotionTimeline()}
    fun apply(castles: List<CircuitCastle>, frame: Long) {
        var strike=0f
        var targetX=0f
        castles.forEach { castle ->
            if(castle.slot !in 0..2)return@forEach
            val visual=motion[castle.slot].sample(castle,frame)
            if(visual.impact>strike){strike=visual.impact;targetX=(castle.slot-1)*1.9f}
            if (owner[castle.slot] != castle.owner) { owner[castle.slot] = castle.owner; changed[castle.slot] = frame }
            for (owner in -1..1) {
                val name = "Flag${castle.slot}_$owner"
                val id = tm.getInstance(instances[name] ?: continue)
                rest.getValue(name).copyInto(matrix)
                if (owner != castle.owner) { matrix[0] = 0f; matrix[5] = 0f; matrix[10] = 0f }
                else {
                    val rise = ((frame - changed[castle.slot]) / 550_000_000f).coerceIn(0f, 1f)
                    matrix[5] *= rise
                    matrix[13] -= (1f-rise)*.22f
                    val wave = sin((frame % 8_000_000_000L) / 1_000_000_000f * 3f) * .12f
                    matrix[0] *= kotlin.math.cos(wave)
                    matrix[2] = -rest.getValue(name)[0] * sin(wave)
                    matrix[8] = rest.getValue(name)[10] * sin(wave)
                    matrix[10] *= kotlin.math.cos(wave)
                }
                tm.setTransform(id, matrix)
            }
            val name = "Wall${castle.slot}"
            instances[name]?.let { entity ->
                val id=tm.getInstance(entity)
                rest.getValue(name).copyInto(matrix)
                matrix[5] *= .25f + .75f * visual.wallHealth / 100f
                matrix[12] += visual.impact * .041f * sin((frame % 1_000_000_000L)*.00000007f)
                tm.setTransform(id, matrix)
            }
        }
        soldierNames.forEach { name ->
            val entity=instances[name] ?: return@forEach
            val id=tm.getInstance(entity)
            val base=rest.getValue(name)
            base.copyInto(matrix)
            val phase=(frame%4_000_000_000L)/1_000_000_000f * 6.283185f + base[12]*2.8f
            val step=sin(phase)
            val advance=sin(strike*3.141593f)
            matrix[12]+=(targetX-base[12]).coerceIn(-1.2f,1.2f)*.31f*advance
            matrix[13]+=.013f*kotlin.math.abs(step)+.022f*advance
            matrix[14]+=.046f*step
            val turn=if(base[12]<0f) .44f else -.44f
            matrix[0]=kotlin.math.cos(turn);matrix[2]=-sin(turn)
            matrix[8]=sin(turn);matrix[10]=matrix[0]
            tm.setTransform(id,matrix)
            fun rotateChild(key:String,angle:Float) {
                val child=instances[key] ?: return
                rest.getValue(key).copyInto(matrix)
                matrix[5]=kotlin.math.cos(angle);matrix[6]=sin(angle)
                matrix[9]=-matrix[6];matrix[10]=matrix[5]
                tm.setTransform(tm.getInstance(child),matrix)
            }
            val bone=joints.getValue(name)
            rotateChild(bone[0],step*.33f)
            rotateChild(bone[1],-step*.33f)
            rotateChild(bone[2],.16f+.09f*step+.97f*advance)
        }
    }
}

@Composable private fun CircuitCompatibleStage(asset: String, castles: List<CircuitCastle>, event: Long, reduceMotion: Boolean) {
    // Low-end renderer also reacts exactly once to a confirmed press event.
    // A resumed frame or theme recomposition cannot replay an old strike.
    val cycle = remember { androidx.compose.animation.core.Animatable(0f) }
    val castleMotion=remember(reduceMotion) { Array(3){CastleMotionTimeline()} }
    var castleFrames by remember { mutableStateOf<Map<Int,CastleMotionFrame>>(emptyMap()) }
    LaunchedEffect(asset,castles,reduceMotion) {
        if(asset=="castles" && !reduceMotion) {
            val start=withFrameNanos{it}
            fun render(now:Long) { castleFrames=castles.filter{it.slot in 0..2}.associate { it.slot to castleMotion[it.slot].sample(it,now) } }
            render(start)
            // Stop invalidating the canvas after the finite damage/rebuild envelope.
            var frame:Long
            do { frame=withFrameNanos{it};render(frame) } while(frame-start<1_050_000_000L)
        } else castleFrames=emptyMap()
    }
    var consumed by remember { mutableLongStateOf(event) }
    LaunchedEffect(asset,event,reduceMotion) {
        if (asset != "press" || event <= 0L || event == consumed || reduceMotion) {
            consumed=event
            cycle.snapTo(0f)
        } else {
            consumed=event
            cycle.snapTo(0f)
            cycle.animateTo(1f,androidx.compose.animation.core.tween(180))
            cycle.animateTo(0f,androidx.compose.animation.core.tween(420))
        }
    }
    if(asset=="castles") {
        // Both layers come from the same fortress mesh, rendered once offline for low-memory GPUs.
        val field=ImageBitmap.imageResource(R.drawable.siege_garrison)
        val gate=ImageBitmap.imageResource(R.drawable.siege_gate)
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w=minOf(size.width,size.height*2.5f)
            val h=w*.4f
            val left=(size.width-w)/2f
            val top=(size.height-h)/2f
            val scale=w/1200f
            for (slot in 0..2) {
                val castle=castles.firstOrNull { it.slot==slot }
                val health=castleFrames[slot]?.wallHealth ?: (castle?.health?:100).toFloat()
                val centerX=left+w*(.5f+(slot-1)*1.9f/6.05f)
                val gateHeight=(178*scale*(.25f+.75f*health/100f)).toInt().coerceAtLeast(1)
                drawImage(gate,srcOffset=IntOffset(492,219),srcSize=IntSize(216,178),
                    dstOffset=IntOffset((centerX-108*scale).toInt(),(top+397*scale).toInt()-gateHeight),
                    dstSize=IntSize((216*scale).toInt().coerceAtLeast(1),gateHeight))
                val flag=when(castle?.owner){0->CircuitBlue;1->CircuitRed;else->CircuitGold}
                val y=top+73f*scale
                val banner=androidx.compose.ui.graphics.Path().apply {
                    moveTo(centerX,y);lineTo(centerX+83*scale,y+6*scale)
                    lineTo(centerX+67*scale,y+26*scale);lineTo(centerX+83*scale,y+49*scale)
                    lineTo(centerX,y+44*scale);close()
                }
                drawPath(banner,flag)
            }
            drawImage(field,dstOffset=IntOffset(left.toInt(),top.toInt()),
                dstSize=IntSize(w.toInt().coerceAtLeast(1),h.toInt().coerceAtLeast(1)))
        }
        return
    }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val u = minOf(w/360f,h/164f)
        val ox = (w-360f*u)*.5f
        val oy = (h-164f*u)*.5f
        fun point(x:Float,y:Float) = Offset(ox+x*u,oy+y*u)
        fun block(x:Float,y:Float,width:Float,height:Float,top:Color,bottom:Color,r:Float=3f) {
            drawRoundRect(Brush.verticalGradient(listOf(top,bottom),oy+y*u,oy+(y+height)*u),
                point(x,y),Size(width*u,height*u),CornerRadius(r*u))
        }
        val steel = Color(0xFF5C8696)
        val shadow = Color(0xFF0A1C2F)
        val brass = Color(0xFF985C20)
        val ivory = Color(0xFFFFF1C5)
        run {
            val strike=cycle.value.coerceIn(0f,1f)
            val travel=11f*strike
            val woodLight=Color(0xFFAE7845)
            val woodDark=Color(0xFF42271B)
            val brassLight=Color(0xFFFFDCA0)
            val frameLight=Color(0xFF7498A9)
            fun polygon(color:Color,vararg pairs:Pair<Float,Float>) {
                val path=androidx.compose.ui.graphics.Path()
                pairs.forEachIndexed { i,(x,y)->val p=point(x,y);if(i==0)path.moveTo(p.x,p.y)else path.lineTo(p.x,p.y) }
                path.close();drawPath(path,color)
            }
            fun rivet(x:Float,y:Float,r:Float=3f) {
                drawCircle(shadow,r*u,point(x+.5f,y+1f))
                drawCircle(brassLight,(r-.5f)*u,point(x,y))
                drawCircle(brass,(r*.46f)*u,point(x+.35f,y+.35f))
                drawLine(ivory,point(x-r*.36f,y-r*.37f),point(x,y-r*.56f),.6f*u)
            }
            // Perspective base slab and contact shadow, then the warm oak feed bed.
            drawOval(Brush.radialGradient(listOf(Color.Black.copy(.48f),Color.Transparent),point(180f,145f),136f*u),
                point(48f,130f),Size(264f*u,26f*u))
            polygon(Color(0xFF273A43),61f to 127f,78f to 116f,314f to 116f,299f to 127f)
            polygon(shadow,299f to 127f,314f to 116f,314f to 135f,299f to 146f)
            block(61f,127f,238f,19f,frameLight,shadow,4f)
            block(67f,130f,226f,3f,steel,shadow,1f)
            polygon(woodLight,75f to 116f,89f to 107f,300f to 107f,285f to 116f)
            block(75f,116f,210f,10f,woodLight,woodDark)
            for (i in 0..3) drawLine(woodDark.copy(.27f),point(78f,118f+i*1.7f),point(282f,118.4f+i*1.7f),.5f*u)
            for (x in listOf(79f,264f)) {
                block(x,37f,17f,88f,brassLight,brass)
                block(x+2f,39f,4f,78f,ivory,woodLight,1.2f)
                block(x-3f,98f,23f,21f,steel,shadow)
                block(x-1f,100f,19f,3f,frameLight,steel,1f)
                rivet(x+8f,111f,3f)
            }
            // Upper casting with separate bevels, inset control panel, and drive fasteners.
            polygon(Color(0xFF9DB9C2),61f to 19f,77f to 11f,312f to 11f,299f to 19f)
            polygon(shadow,299f to 19f,312f to 11f,312f to 43f,299f to 52f)
            block(61f,19f,238f,33f,frameLight,shadow,5f)
            block(67f,22f,226f,3f,CircuitBlue,Color(0xFF317878),1.2f)
            block(108f,29f,144f,16f,shadow,Color(0xFF263D49),4f)
            for(x in listOf(78f,282f)) rivet(x,37f,4f)
            for(i in 0..6) {
                val glow=if(strike>.2f)CircuitGold else if(i%2==0)CircuitBlue else brassLight
                drawCircle(glow.copy(.22f),4.3f*u,point(138f+i*14f,37f))
                drawCircle(glow,2.5f*u,point(138f+i*14f,37f))
            }
            // A single confirmed word compresses the piston and platen on this lightweight rig.
            for(x in listOf(122f,225f)) {
                block(x-3f,52f,19f,13f,steel,shadow,2f)
                block(x,62f,13f,13f+travel,ivory,brass)
                block(x+2f,64f,3f,7f+travel,Color.White,brassLight,1f)
            }
            val y=70f+travel
            polygon(brassLight,103f to y,112f to y-5f,266f to y-5f,257f to y)
            block(103f,y,154f,15f,brassLight,brass,3f)
            block(107f,y+2f,146f,2.2f,ivory,brassLight,1f)
            block(110f,y+15f,140f,4f,CircuitBlue,steel,1.2f)
            for(i in 0..6) {
                val x=103f+i*22f
                block(x,97f+strike*.8f,20f,21f-strike*.8f,ivory,Color(0xFFB68A50),2.5f)
                block(x+3f,99f,14f,2f,Color.White,ivory,1f)
                drawLine(brass.copy(.52f),point(x+3f,115f),point(x+17f,115f),1.1f*u)
            }
        }
    }
}

@Composable private fun BattlementDust(fort:CircuitCastle) {
    var old by remember { mutableStateOf(fort) }
    val pulse=remember { androidx.compose.animation.core.Animatable(1f) }
    var repair by remember { mutableStateOf(false) }
    LaunchedEffect(fort.owner,fort.health,fort.captures) {
        if(old==fort) return@LaunchedEffect
        val captured=old.owner!=fort.owner || old.captures!=fort.captures
        repair=!captured && old.health<fort.health
        old=fort
        pulse.snapTo(0f)
        pulse.animateTo(1f,androidx.compose.animation.core.tween(if(captured) 885 else 540,
            easing=androidx.compose.animation.core.LinearEasing))
    }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val t=pulse.value
        if(t>=1f)return@Canvas
        val u=minOf(size.width/6.25f,size.height/2.25f)
        val cx=center.x+(fort.slot-1)*1.90f*u
        val cy=center.y+.33f*u
        val tint=if(repair) Color(0xFF84FFDC) else Color(0xFFFFAB47)
        val radius=u*(.18f+.54f*t)
        val p=Offset(cx,cy)
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha=.83f*(1-t)),Color.Transparent),p,radius),radius,p)
        for(i in 0..24) {
            val speed=.55f+(i%7)*.18f
            val x=cx+u*sin(i*2.4f)*(.09f+t*.67f)
            val y=cy+u*(if(repair) -speed*t else t*(1.86f*t-speed))
            if(y<cy+u*.28f) drawCircle((if(i%3==0 && !repair) Color(0xFF5A3927) else tint).copy(alpha=1-t),
                u*(.013f+.005f*(i%4)),Offset(x,y))
        }
    }
}
