package cn.campora.app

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
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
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
            appearance=GlassAppearance(adaptiveColorScheme=true, glassDiffusion=0.42f)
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

// Use the app's appearance for both the glass body and foreground. The lens
// still samples the page directly, including while dragging across the tabs.
internal fun glassBarAppearance(dark: Boolean) = GlassAppearance(
    adaptiveColorScheme = false,
    glassDiffusion = if (dark) .50f else .20f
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
    val resolver=remember { GlasmioIconResolver { name ->
        when(name) {
            "house","house.fill" -> ClassicTabVectors.get("home")
            "square.stack","square.stack.fill" -> ClassicTabVectors.get("schedule")
            "ellipsis" -> ClassicTabVectors.get("services")
            "person","person.fill" -> ClassicTabVectors.get("my")
            else -> null
        }
    } }
    val dark = LocalCampusDark.current
    val navigationColors = remember(dark) { glassBarColors(dark) }
    val appearance = remember(dark) { glassBarAppearance(dark) }
    // No full-width backdrop or fade. Keep the capsule anchored when the scanner hides the bars.
    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility.union(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
            ))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        CompositionLocalProvider(
            LocalCampusHaptics provides false,
            LocalGlassAppearance provides appearance,
            LocalGlassColors provides navigationColors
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
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                        .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                )
            }
        }
    }
}
