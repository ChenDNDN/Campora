package cn.campora.app.design

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.flow.collect

internal val LocalCampusHaptics = staticCompositionLocalOf { true }

/** One system-respecting light haptic on each real button press, never on scroll or release. */
@Composable internal fun rememberCampusPressSource(): MutableInteractionSource {
    val source=remember { MutableInteractionSource() }
    val enabled by rememberUpdatedState(LocalCampusHaptics.current)
    val view by rememberUpdatedState(LocalView.current)
    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            if(interaction is PressInteraction.Press && enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
    }
    return source
}

@Composable internal fun Modifier.campusClickable(
    enabled:Boolean=true,role:Role?=null,onClick:()->Unit
):Modifier = clickable(
    interactionSource=rememberCampusPressSource(),indication=LocalIndication.current,
    enabled=enabled,role=role,onClick=onClick
)


@Composable internal fun rememberCampusTapFeedback():()->Unit {
    val enabled by rememberUpdatedState(LocalCampusHaptics.current)
    val view by rememberUpdatedState(LocalView.current)
    return remember { { if(enabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);Unit } }
}

@Composable internal fun rememberCampusTickFeedback():()->Unit {
    val enabled by rememberUpdatedState(LocalCampusHaptics.current)
    val view by rememberUpdatedState(LocalView.current)
    return remember { { if(enabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);Unit } }
}

@Composable internal fun rememberCampusLongPressFeedback():()->Unit {
    val enabled by rememberUpdatedState(LocalCampusHaptics.current)
    val view by rememberUpdatedState(LocalView.current)
    return remember { { if(enabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);Unit } }
}

/** The profile header has haptics and accessibility but no visual press layer. */
@Composable internal fun Modifier.campusProfileClickable(onClick:()->Unit):Modifier = clickable(
    interactionSource=rememberCampusPressSource(),indication=null,role=Role.Button,onClick=onClick
)
