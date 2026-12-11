package com.campus.assistant

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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

/** Glasmio owns its own interactions. Bridge only app-owned successful actions
 * to the same system-respecting haptic preference; never wrap the tab bar. */
@Composable internal fun rememberCampusGlassHaptic():()->Unit {
    val enabled by rememberUpdatedState(LocalCampusHaptics.current)
    val view by rememberUpdatedState(LocalView.current)
    return remember { { if(enabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);Unit } }
}

/** Observe a preference-row tap without consuming it or buzzing for scrolling. */
@Composable internal fun Modifier.campusGlassTapFeedback():Modifier {
    val tap=rememberCampusGlassHaptic()
    return this.then(Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
            var valid=true
            while(true) {
                val event=awaitPointerEvent(PointerEventPass.Initial)
                val change=event.changes.firstOrNull { it.id==down.id } ?: break
                if(event.changes.count { it.pressed }>1 || (change.position-down.position).getDistance()>viewConfiguration.touchSlop) valid=false
                if(!change.pressed) { if(valid) tap();break }
            }
        }
    })
}
