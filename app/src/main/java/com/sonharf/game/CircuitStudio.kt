package com.sonharf.game

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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

/** One lightweight real 3D scene at a time. Clips animate eyes, mouth, hands and body.
 * Low-RAM devices retain the established compatible mascot. No gameplay depends on a renderer.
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
    val foreground = rememberAppForeground()
    var aspect by remember { mutableFloatStateOf(1f) }
    Box(modifier.onSizeChanged { aspect=it.width.toFloat()/it.height.coerceAtLeast(1) }.background(Brush.radialGradient(listOf(Color(0xFF18495A), CircuitInk)))
        .semantics { contentDescription = when(asset) {
            "castles" -> sh("Üç boyutlu üç kale savaş alanı", "Three-dimensional three-castle battlefield")
            "press" -> sh("Üç boyutlu mekanik harf presi", "Three-dimensional mechanical letter press")
            else -> sh("Obi üç boyutlu maskot", "Obi three-dimensional mascot")
        } }) {
        if (!foreground) return@Box
        if (lowRam) {
            if (asset == "obi") Image(rememberArtPainter(R.drawable.obi_royal_library, ArtCache.HERO_MAX_WIDTH_PX), null, Modifier.fillMaxSize())
            else CircuitCompatibleStage(asset, castles)
        } else CircuitLiveModel(asset, emotion, event, castles, aspect.coerceAtLeast(.2f))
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
    val framing = remember(model, aspect, emotion=="Win") {
        val bounds=model.asset.boundingBox
        val center=bounds.center
        val half=bounds.halfExtent
        val extraTop=if(asset=="obi" && emotion=="Win") .85f else .15f
        // Filament's 28 mm lens uses a 24 mm vertical sensor. Include depth so even
        // the nearest corner fits; the coronation has its own authored motion envelope.
        val distance=(maxOf(half[1]+extraTop*.5f,half[0]/aspect)*(28f/12f)+half[2])*1.18f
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
    val face = remember(model) { CircuitObiRig(engine, model.asset) }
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
            face.restore()
            chosen?.let { index ->
                val duration = model.animator.getAnimationDuration(index).coerceAtLeast(.001f)
                model.animator.applyAnimation(index, elapsed % duration)
                model.animator.updateBoneMatrices()
            }
            if (asset == "castles") rig.apply(forts, frame)
            if (asset == "obi") face.express(elapsed, mood)
            camera.position=Position(framing[0]+sin(elapsed*.45f)*framing[3]*.012f,
                framing[1],framing[2]+framing[3])
            camera.lookAt(Position(framing[0],framing[1],framing[2]))
        },
    )
}

private class CircuitCastleRig(engine: Engine, asset: FilamentAsset) {
    private val tm = engine.transformManager
    private val names = (0..2).flatMap { slot -> listOf("Wall$slot") + (-1..1).map { "Flag${slot}_$it" } }
    private val instances = names.mapNotNull { name ->
        val entity = asset.getFirstEntityByName(name)
        if (entity == 0) null else name to entity
    }.toMap()
    // Filament instance handles can move when another component is destroyed. Cache entities only.
    private val rest = instances.mapValues { (_, entity) -> tm.getTransform(tm.getInstance(entity), FloatArray(16)) }
    private val matrix = FloatArray(16)
    private val owner = IntArray(3) { -2 }
    private val changed = LongArray(3)
    fun apply(castles: List<CircuitCastle>, frame: Long) {
        castles.forEach { castle ->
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
                matrix[13] -= (1f - castle.health / 100f) * .28f
                tm.setTransform(id, matrix)
            }
        }
    }
}

@Composable private fun CircuitCompatibleStage(asset: String, castles: List<CircuitCastle>) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        if (asset == "castles") (0..2).forEach { slot ->
            val fort = castles.firstOrNull { it.slot == slot }
            val x = size.width * (slot + .5f) / 3
            val h = size.height * .34f
            val color = when(fort?.owner) { 0 -> CircuitBlue; 1 -> CircuitRed; else -> CircuitGold }
            drawRoundRect(Color(0xFFB5C4CA), androidx.compose.ui.geometry.Offset(x-size.width*.11f, size.height*.5f),
                androidx.compose.ui.geometry.Size(size.width*.22f,h), androidx.compose.ui.geometry.CornerRadius(8f))
            drawLine(color, androidx.compose.ui.geometry.Offset(x,size.height*.3f), androidx.compose.ui.geometry.Offset(x,size.height*.6f),5f)
            drawRect(color, androidx.compose.ui.geometry.Offset(x,size.height*.3f), androidx.compose.ui.geometry.Size(size.width*.08f,h*.24f))
        } else {
            drawRoundRect(CircuitGold, androidx.compose.ui.geometry.Offset(size.width*.16f,size.height*.3f),
                androidx.compose.ui.geometry.Size(size.width*.68f,size.height*.15f), androidx.compose.ui.geometry.CornerRadius(8f))
            drawLine(CircuitBlue, androidx.compose.ui.geometry.Offset(size.width*.23f,size.height*.45f), androidx.compose.ui.geometry.Offset(size.width*.23f,size.height*.78f),9f)
            drawLine(CircuitBlue, androidx.compose.ui.geometry.Offset(size.width*.77f,size.height*.45f), androidx.compose.ui.geometry.Offset(size.width*.77f,size.height*.78f),9f)
        }
    }
}

/** Small rigid facial rig, layered after the authored clips without accumulating transforms. */
private class CircuitObiRig(engine: Engine, asset: FilamentAsset) {
    private val tm=engine.transformManager
    private val nodes=listOf("Eye-1","Eye1","Brow-1","Brow1","Crown").mapNotNull { name ->
        val entity=asset.getFirstEntityByName(name)
        if(entity==0)null else name to entity
    }.toMap()
    private val rest=nodes.mapValues { (_,entity)->tm.getTransform(tm.getInstance(entity),FloatArray(16)) }
    private val matrix=FloatArray(16)
    fun restore() { rest.forEach { (name,pose)->tm.setTransform(tm.getInstance(nodes.getValue(name)),pose) } }
    fun express(time:Float,mood:String) {
        nodes.forEach { (name,entity) ->
            val id=tm.getInstance(entity)
            tm.getTransform(id,matrix)
            when {
                name.startsWith("Eye") -> { matrix[12] += sin(time*.9f)*.014f;matrix[13] += sin(time*1.3f)*.005f }
                name.startsWith("Brow") && mood=="Surprise" -> matrix[13] += .045f
                name=="Crown" && mood=="Win" -> matrix[13] += .65f*(1f-time/.85f).coerceIn(0f,1f)
            }
            tm.setTransform(id,matrix)
        }
    }
}
