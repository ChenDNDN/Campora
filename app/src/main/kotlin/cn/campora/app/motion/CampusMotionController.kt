package cn.campora.app.motion

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import cn.campora.app.design.*
import cn.campora.app.feature.home.*

/** Immutable screen identity; the actual stack is committed only after a
 * predictive back gesture completes. The same leg drives every visual slot. */
internal enum class CampusPagePlane { Main, Settings, Scanner }
internal data class CampusMainPage(val route:String,val depth:Int)
internal data class CampusMotionScene(val tab:String,val page:CampusMainPage,
    val settings:List<String>?=null,val scanner:Boolean=false) {
    val plane:CampusPagePlane get()=when { scanner -> CampusPagePlane.Scanner; settings!=null -> CampusPagePlane.Settings; else -> CampusPagePlane.Main }
    val depth:Int get()=page.depth+(settings?.size ?: 0)+(if(scanner) 1 else 0)
    val mainRoot:Boolean get()=CampusNavigationPolicy.showsMainChrome(tab,page.route)
    val bottom:Boolean get()=mainRoot && settings==null && !scanner
    val header:CampusHeaderScene get()=CampusHeaderScene.resolve(mainRoot,settings!=null,settings?.lastOrNull().orEmpty(),scanner)
    fun back(previousMain:CampusMainPage?):CampusMotionScene?=when {
        scanner -> copy(scanner=false)
        settings!=null -> copy(settings=settings.dropLast(1).takeIf { it.isNotEmpty() })
        previousMain!=null -> copy(page=previousMain)
        else -> null
    }
}
internal data class CampusMotionLeg(val from:CampusMotionScene,val to:CampusMotionScene,val predictive:Boolean=false) {
    val forward:Boolean get()=when {
        from.scanner!=to.scanner -> to.scanner
        from.settings?.lastOrNull()=="切换学校" && to.settings?.lastOrNull()=="学校" -> false
        to.settings?.lastOrNull()=="切换学校" && from.settings?.lastOrNull()=="学校" -> true
        from.depth!=to.depth -> to.depth>from.depth
        // Equal-depth replacements also have a deterministic inverse direction.
        else -> to.toString()>=from.toString()
    }
    val scannerFade:Boolean get()=from.scanner!=to.scanner
    fun fractionFor(fromValue:Float,toValue:Float,p:Float)=fromValue+(toValue-fromValue)*p.coerceIn(0f,1f)
    fun pageOffset(upper:Boolean,p:Float):Float {
        if(scannerFade) return 0f
        return if(upper) (if(forward) 1f-p else p) else (if(forward) -p else p-1f)
    }
    /** One canonical 42% push handoff, sampled backwards for pop (58%).
     * Predictive back only changes how the fraction is driven, never the visuals. */
    fun contentAlpha(source:Boolean,p:Float):Float =
        if(forward) {
            if(source) PageMotion.outgoingAlpha(p) else PageMotion.incomingAlpha(p)
        } else {
            if(source) PageMotion.incomingAlpha(1f-p) else PageMotion.outgoingAlpha(1f-p)
        }
    fun pageAlpha(upper:Boolean,p:Float):Float = contentAlpha(upper!=forward,p)
    fun planeAlpha(plane:CampusPagePlane,p:Float):Float {
        if(from.plane==to.plane) return if(plane==from.plane) 1f else 0f
        if(scannerFade) {
            // Scanner is a stationary cover: keep the actual backing screen
            // fully rendered until the cover reaches its opaque endpoint.
            val backing=if(from.scanner) to.plane else from.plane
            return when(plane) {
                CampusPagePlane.Scanner -> if(to.scanner) p.coerceIn(0f,1f) else 1f-p.coerceIn(0f,1f)
                backing -> 1f
                else -> 0f
            }
        }
        return when(plane) {
            from.plane -> contentAlpha(true,p)
            to.plane -> contentAlpha(false,p)
            else -> 0f
        }
    }
    /** Width-normalized displacement. Scanner never moves, even on gestures. */
    fun planeOffset(plane:CampusPagePlane,p:Float):Float {
        if(scannerFade || from.plane==to.plane || (plane!=from.plane && plane!=to.plane)) return 0f
        return when(plane) {
            from.plane -> PageMotion.distance*(if(forward) -p else p)
            else -> PageMotion.distance*(if(forward) 1f-p else p-1f)
        }
    }

}
internal class CampusMotionController(initial:CampusMotionScene) {
    var settled by mutableStateOf(initial)
        private set
    var leg by mutableStateOf<CampusMotionLeg?>(null)
        private set
    val progress=Animatable(0f)
    var gesturing by mutableStateOf(false)
        private set
    val busy:Boolean get()=leg!=null
    val from:CampusMotionScene get()=leg?.from ?: settled
    val to:CampusMotionScene get()=leg?.to ?: settled
    val fraction:Float get()=if(leg==null) 1f else progress.value.coerceIn(0f,1f)
    fun value(project:(CampusMotionScene)->Float):Float {
        val a=project(from);val b=project(to)
        return a+(b-a)*fraction
    }
    fun planeAlpha(plane:CampusPagePlane):Float =
        leg?.planeAlpha(plane,fraction) ?: if(settled.plane==plane) 1f else 0f
    fun planeOffset(plane:CampusPagePlane):Float = leg?.planeOffset(plane,fraction) ?: 0f
    fun contentVisibility(project:(CampusMotionScene)->Boolean):Float {
        val a=project(from);val b=project(to)
        if(a==b) return if(a) 1f else 0f
        val activeLeg=leg ?: return if(b) 1f else 0f
        if(activeLeg.scannerFade) return 1f // underlying bottom bar is part of the stationary backing
        return activeLeg.contentAlpha(a,fraction)
    }
    private var generation=0
    private var lastVelocity=0f
    private suspend fun springTo(target:Float,initialVelocity:Float=lastVelocity) {
        progress.animateTo(target,PageMotion.scalar(),initialVelocity=initialVelocity.coerceIn(-4f,4f)) {
            lastVelocity=velocity
        }
    }
    private suspend fun settleActiveLeg(target:Float,initialVelocity:Float=lastVelocity) {
        if(leg?.scannerFade==true) {
            val remaining=PageMotion.scannerRemainingDurationMs(progress.value,target)
            progress.animateTo(target,PageMotion.routeSpec(scanner=true,remainingFraction=remaining/PageMotion.scannerDurationMs.toFloat())) {
                lastVelocity=velocity
            }
        } else {
            springTo(target,initialVelocity)
        }
    }

    private suspend fun finish(target:CampusMotionScene) {
        settled=target
        leg=null
        lastVelocity=0f
        progress.snapTo(0f)
    }

    suspend fun moveTo(target:CampusMotionScene) {
        val token=++generation
        gesturing=false
        val current=leg
        if(current!=null) {
            if(target==current.from) {
                settleActiveLeg(0f)
                if(generation==token) finish(target)
                return
            }
            // A third destination waits for the in-flight pair to reach its
            // endpoint; do not discard visible layers mid-frame.
            settleActiveLeg(1f)
            if(generation!=token) return
            finish(current.to)
        }
        if(settled==target) return
        if(settled.tab!=target.tab && settled.settings==null && target.settings==null &&
            !settled.scanner && !target.scanner) {
            finish(target)
            return
        }
        progress.snapTo(0f)
        val next=CampusMotionLeg(settled,target)
        leg=next
        progress.animateTo(1f,PageMotion.routeSpec(scanner=next.scannerFade)) {
            lastVelocity=velocity
        }
        if(generation==token) finish(target)
    }

    suspend fun beginPreview(target:CampusMotionScene):Int? {
        if(busy || settled==target) return null
        val token=++generation
        progress.snapTo(0f)
        leg=CampusMotionLeg(settled,target,predictive=true)
        gesturing=true
        return token
    }
    suspend fun seek(token:Int,fraction:Float) {
        if(token==generation && gesturing) progress.snapTo(fraction.coerceIn(0f,1f))
    }
    suspend fun complete(token:Int,velocity:Float,commit:()->Unit) {
        if(token!=generation) return
        val destination=leg?.to ?: return
        gesturing=false
        settleActiveLeg(1f,velocity)
        if(token==generation) {
            finish(destination)
            commit()
        }
    }
    suspend fun cancel(token:Int,velocity:Float) {
        if(token!=generation) return
        val source=leg?.from ?: return
        gesturing=false
        settleActiveLeg(0f,velocity)
        if(token==generation) finish(source)
    }
}

@OptIn(androidx.activity.ExperimentalActivityApi::class)
@Composable internal fun CampusPredictiveBack(enabled:Boolean,motion:CampusMotionController,
    target:CampusMotionScene?,commit:()->Unit) {
    val latestTarget by rememberUpdatedState(target)
    val latestCommit by rememberUpdatedState(commit)
    PredictiveBackHandler(enabled=enabled) { events ->
        val destination=latestTarget ?: return@PredictiveBackHandler
        val token=motion.beginPreview(destination) ?: return@PredictiveBackHandler
        var previous=0f
        var previousTime=0L
        var velocity=0f
        try {
            events.collect { event ->
                val now=System.nanoTime()
                if(previousTime>0L && now>previousTime) {
                    velocity=((event.progress-previous)*1_000_000_000f/(now-previousTime)).coerceIn(-4f,4f)
                }
                previous=event.progress;previousTime=now
                motion.seek(token,PageMotion.previewFraction(event.progress))
            }
            if(System.nanoTime()-previousTime>120_000_000L) velocity=0f
            motion.complete(token,velocity) { latestCommit() }
        } catch(cancelled:CancellationException) {
            withContext(NonCancellable) { motion.cancel(token,velocity) }
            throw cancelled
        }
    }
}

/** The two real destination compositions share one progress. Stable keys
 * preserve the current screen on reversal. Gesture and ordinary navigation
 * sample the same mirrored fade-through; scanner uses stationary cover planes. */
@Composable internal fun <T:Any> CampusMotionLayers(motion:CampusMotionController,
    current:T,source:T?,destination:T?,modifier:Modifier=Modifier,content:@Composable (T)->Unit) {
    val stateHolder=rememberSaveableStateHolder()
    val a=source ?: destination ?: current
    val b=destination ?: source ?: current
    val moving=motion.leg!=null && a!=b
    val forward=motion.leg?.forward ?: true
    val pages=if(moving) listOf(a,b) else listOf(a)
    val backdrop=MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().clipToBounds()) {
        pages.forEach { page ->
            key(page) {
                val upper=moving && (if(forward) page==b else page==a)
                Box(Modifier.fillMaxSize().zIndex(if(upper) 1f else 0f)
                    .graphicsLayer {
                        val p=motion.fraction
                        translationX=if(!moving) 0f else size.width*PageMotion.distance*(motion.leg?.pageOffset(upper,p) ?: 0f)
                        alpha=if(!moving) 1f else motion.leg?.pageAlpha(upper,p) ?: 1f
                    }.background(backdrop).then(if(moving && page!=current) Modifier.clearAndSetSemantics { } else Modifier)) {
                    stateHolder.SaveableStateProvider(page.toString()) { content(page) }
                }
            }
        }
    }
}

internal class CampusRouteStack(initial:List<String>) {
    var routes by mutableStateOf(initial)
        private set
    val page:CampusMainPage get()=CampusMainPage(routes.last(),routes.size)
    val previous:CampusMainPage? get()=routes.getOrNull(routes.lastIndex-1)?.let { CampusMainPage(it,routes.size-1) }
    fun navigate(route:String) { if(route!=routes.last()) routes=routes+route }
    fun popBackStack():Boolean {
        if(routes.size<=1) return false
        routes=routes.dropLast(1)
        return true
    }
    fun reset(root:String) { routes=listOf(root) }
}
@Composable internal fun rememberCampusRouteStack(root:String):CampusRouteStack =
    rememberSaveable(root,saver=Saver<CampusRouteStack,ArrayList<String>>(save={ArrayList(it.routes)},restore={CampusRouteStack(it)})) {
        CampusRouteStack(listOf(root))
    }

internal class CampusRouteGraph {
    val pages=linkedMapOf<String, @Composable () -> Unit>()
    fun campusPage(route:String,content:@Composable ()->Unit) { pages[route]=content }
}

@Composable internal fun CampusRouteHost(tab:String,stack:CampusRouteStack,motion:CampusMotionController,
    graph:CampusRouteGraph.()->Unit) {
    val pages=CampusRouteGraph().apply(graph).pages
    val source=motion.from.takeIf { it.tab==tab }?.page
    val destination=motion.to.takeIf { it.tab==tab }?.page
    CampusMotionLayers(motion,stack.page,source,destination) { page ->
        val body=pages[page.route] ?: pages.getValue(tab)
        val scope=LocalScrollScope.current
        CompositionLocalProvider(LocalScrollRoute provides "$scope/${page.route}") {
            LocalPageFrame.current(page.route) { body() }
        }
    }
}
