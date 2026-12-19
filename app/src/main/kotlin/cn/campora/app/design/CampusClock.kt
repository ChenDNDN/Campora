package cn.campora.app.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Shared business timezone clock utilities that stay paused in background and recalibrate on resume. */
internal object CampusClock {
    val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    fun now(): ZonedDateTime = ZonedDateTime.now(zone)
    fun today(): LocalDate = now().toLocalDate()

    /** Milliseconds until the next midnight rollover in Asia/Shanghai (plus 50ms cushion). */
    fun millisUntilNextMidnight(from: ZonedDateTime = now()): Long {
        val nextMidnight = from.toLocalDate().plusDays(1).atStartOfDay(zone)
        return Duration.between(from, nextMidnight).toMillis().coerceAtLeast(1_000L) + 50L
    }

    /** Milliseconds until the next wall-clock minute boundary (plus 50ms cushion). */
    fun millisUntilNextMinute(from: ZonedDateTime = now()): Long {
        val nextMinute = from.truncatedTo(java.time.temporal.ChronoUnit.MINUTES).plusMinutes(1)
        return Duration.between(from, nextMinute).toMillis().coerceAtLeast(1_000L) + 50L
    }
}

/** Lifecycle-aware current [LocalDate] that updates immediately on resume and rolls over at midnight. */
@Composable internal fun rememberCampusToday(): State<LocalDate> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var resumeTick by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; resumeTick++ }
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return produceState(initialValue = CampusClock.today(), resumed, resumeTick) {
        val current = CampusClock.now()
        value = current.toLocalDate()
        while (resumed) {
            delay(CampusClock.millisUntilNextMidnight(CampusClock.now()))
            value = CampusClock.today()
        }
    }
}

/** Lifecycle-aware [ZonedDateTime] aligned to minute boundaries (or custom interval). Pauses when backgrounded. */
@Composable internal fun rememberCampusMinuteClock(): State<ZonedDateTime> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var resumeTick by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; resumeTick++ }
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return produceState(initialValue = CampusClock.now(), resumed, resumeTick) {
        value = CampusClock.now()
        while (resumed) {
            delay(CampusClock.millisUntilNextMinute(CampusClock.now()))
            value = CampusClock.now()
        }
    }
}
