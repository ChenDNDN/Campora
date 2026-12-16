package cn.campora.app.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.*
import io.github.neoruaa.glasmio.ui.*

internal enum class CampusDesignTheme(val id:String,val label:String) {
    CLASSIC("classic","经典"), LIQUID_GLASS("liquid_glass","Liquid Glass");
    companion object {
        fun fromId(id:String?)=when(id) {
            "glass","liquid_glass" -> LIQUID_GLASS
            else -> CLASSIC
        }
    }
}
internal val LocalCampusDesign=staticCompositionLocalOf { CampusDesignTheme.CLASSIC }
internal val LocalCampusDark=staticCompositionLocalOf { false }

/** Only the home tab bar samples the real page. Keep app Material3 styles. */
@Composable internal fun CampusPageLayers(modifier:Modifier,glassNavigation:Boolean=false,
    sampled:@Composable BoxScope.()->Unit,overlay:@Composable BoxScope.()->Unit) {
    if(!glassNavigation) {
        Box(modifier) { sampled();overlay() }
    } else {
        val colors=MaterialTheme.colorScheme
        val shapes=MaterialTheme.shapes
        val typography=MaterialTheme.typography
        val dark=LocalCampusDark.current
        val glassAccent=CampusPalette.accent(dark)
        GlasmioTheme(
            isDark=dark,
            colorScheme=glasmioColorScheme(isDark=dark,accent=glassAccent),
            colors=defaultGlassColors(isDark=dark,accent=glassAccent),
            appearance=glassBarAppearance
        ) {
            GlasmioBackdropHost(modifier=modifier,sampledContent={
                MaterialTheme(colorScheme=colors,shapes=shapes,typography=typography) {
                    Box(Modifier.fillMaxSize().background(colors.background)) { sampled() }
                }
            },overlayContent={
                MaterialTheme(colorScheme=colors,shapes=shapes,typography=typography) { overlay() }
            })
        }
    }
}

// Subtle clear-frosted diffusion (0.18f) preserves crisp refraction and specular rim
// while keeping unselected tab glyphs legible over dense scrolling timetables.
internal val glassBarAppearance = GlassAppearance(
    adaptiveColorScheme = false,
    glassDiffusion = 0.18f
)

internal fun glassBarColors(dark: Boolean) =
    defaultGlassColors(isDark = dark, accent = CampusPalette.glassNavigationAccent(dark))

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusGlasmioBottomBar(route:String,onBounds:(Rect)->Unit,onSelect:(String)->Unit) {
    val items=remember { listOf(
        GlasmioTabItem("home","首页",SfSymbol.House),
        GlasmioTabItem("schedule","日常",SfSymbol.SquareStack),
        GlasmioTabItem("services","功能",SfSymbol.Ellipsis),
        GlasmioTabItem("my","我的",SfSymbol.PersonFilled)
    ) }
    val feedback=rememberCampusTapFeedback()
    val expanded=remember { mutableFloatStateOf(0f) }
    val homeTab = ClassicTabVectors.get("home")
    val scheduleTab = ClassicTabVectors.get("schedule")
    val servicesTab = ClassicTabVectors.get("services")
    val myTab = ClassicTabVectors.get("my")
    val resolver=remember(homeTab, scheduleTab, servicesTab, myTab) { GlasmioIconResolver { name ->
        when(name) {
            "house","house.fill" -> homeTab
            "square.stack","square.stack.fill" -> scheduleTab
            "ellipsis" -> servicesTab
            "person","person.fill" -> myTab
            else -> null
        }
    } }
    val dark = LocalCampusDark.current
    val navigationColors = remember(dark) { glassBarColors(dark) }
    // Render every route in the lens source. The lens decides which pixels
    // are visible, even before a drag commits a new route.
    val lensIcon: @Composable (GlasmioTabItem<*>, Modifier) -> Unit = { item, slot ->
        BottomGlyph(
            route = item.key as String,
            selected = true,
            color = CampusPalette.ink(dark),
            cutout = CampusPalette.selected(CampusPalette.background(dark)),
            modifier = slot
        )
    }
    // Floating Liquid Glass island with generous 24dp side breathing room and 368dp max width.
    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility.union(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
            ))
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        CompositionLocalProvider(
            LocalCampusHaptics provides false,
            LocalGlassColors provides navigationColors,
            LocalNavigationLensIcon provides lensIcon
        ) {
            GlasmioIconProvider(resolver = resolver) {
                GlasmioNavigationBar(
                    items = items,
                    selectedKey = route,
                    onSelected = { feedback(); onSelect(it) },
                    onReselect = { feedback(); onSelect(it) },
                    onExpand = {},
                    compactProgress = expanded,
                    compactSize = 44.dp,
                    modifier = Modifier.widthIn(max = 368.dp).fillMaxWidth()
                        .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                )
            }
        }
    }
}
