package cn.campora.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.supportsLiquidGlassShaders
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.glass.render.ProvideGlassMaterialContext
import io.github.neoruaa.glasmio.glass.render.rememberGlassMaterialContext
import io.github.neoruaa.glasmio.glass.render.sampleBackdropLuminance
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
        val glassAccent=CampusPalette.glassNavigationAccent(dark)
        GlasmioTheme(
            isDark=dark,
            colorScheme=glasmioColorScheme(isDark=dark,accent=glassAccent),
            colors=defaultGlassColors(isDark=dark,accent=glassAccent),
            // A little less face fill than Regular (0.5) keeps the refracted edges visible.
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

private val GlassBarGap = 8.dp

/** Draw behind the platter, outside the page recording. The lens still samples the
 * original pixels and the edge adds no touch target or second full-screen blur. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun BoxScope.GlassScrollEdge() {
    val bottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val background = MaterialTheme.colorScheme.background
    val edge = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        .height(bottom + GlassBarGap + NavigationBarSurfaceHeight + 24.dp)
    Box(
        if (supportsLiquidGlassShaders()) {
            edge.progressiveBlurBackdrop(
                backdrop = LocalGlassBackdrop.current,
                active = true,
                alpha = { 1f },
                maxRadius = 6.dp,
                bottomEdge = true
            )
        } else {
            // A uniform blur on API 31–32 would leave a hard seam across the page.
            edge.background(Brush.verticalGradient(listOf(
                background.copy(alpha = 0f), background.copy(alpha = .48f)
            )))
        }
    )
}

/** Keep Glasmio's original moving lens, gesture recognition, transforms,
 * physics, and selected-content sampling plane. Only palette and glyphs
 * are supplied by the app; neither glyph shape nor tint is route-driven here. */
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
    // Only one luminance probe owns this surface. Let the nested bar inherit its
    // hysteresis and spring, including when the backing is opposite to the app theme.
    val material = rememberGlassMaterialContext()
    val backdrop = LocalGlassBackdrop.current
    val probe = material.luminanceState
    val sample = remember(backdrop, probe) {
        if (probe == null) Modifier else Modifier.sampleBackdropLuminance(backdrop, probe)
    }
    val navigationColors = material.colors.copy(
        content = CampusPalette.glassTabContent(material.darkFraction),
        accent = material.colors.content
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        GlassScrollEdge()
        // Stable insets prevent a jump when the scanner hides the system bars.
        Box(
            Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility.union(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
            )).padding(horizontal = 16.dp, vertical = GlassBarGap).widthIn(max = 480.dp)
        ) {
            ProvideGlassMaterialContext(material) {
                CompositionLocalProvider(
                    LocalCampusHaptics provides false,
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
                            modifier = sample.onGloballyPositioned { onBounds(it.boundsInRoot()) }
                        )
                    }
                }
            }
        }
    }
}
