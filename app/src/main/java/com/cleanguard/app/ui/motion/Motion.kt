package com.cleanguard.app.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Mode animasi yang berlaku (sudah digabung dengan "Remove animations" sistem). */
val LocalMotion = compositionLocalOf { MotionSetting.FULL }

/** Mati = tanpa transisi; Hemat = tween pendek tanpa pantulan; Penuh = spesifikasi asli. */

fun <T> MotionSetting.tweenSpec(millis: Int, easing: Easing = FastOutSlowInEasing): TweenSpec<T> = when (this) {
    MotionSetting.OFF -> tween(0)
    MotionSetting.SAVER -> tween(millis / 2, easing = easing)
    MotionSetting.FULL -> tween(millis, easing = easing)
}

fun <T> MotionSetting.springSpec(
    damping: Float = Spring.DampingRatioMediumBouncy,
    stiffness: Float = Spring.StiffnessMedium,
): FiniteAnimationSpec<T> = when (this) {
    MotionSetting.OFF -> tween(0)
    MotionSetting.SAVER -> tween(120, easing = FastOutSlowInEasing)
    MotionSetting.FULL -> spring(damping, stiffness)
}

/** Item daftar muncul memudar dari bawah dengan jeda kecil per baris (maks 8 baris); tidak diulang saat di-scroll kembali. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val motion = LocalMotion.current
    if (motion == MotionSetting.OFF) return this
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!shown) delay(minOf(index, 8) * 30L)
        shown = true
    }
    val p by animateFloatAsState(if (shown) 1f else 0f, motion.tweenSpec(260), label = "stagger")
    val shift = with(LocalDensity.current) { 20.dp.toPx() }
    return this.graphicsLayer {
        alpha = p
        translationY = (1f - p) * shift
    }
}

/**
 * Geser horizontal yang mengikuti jari langsung; lepas melewati ambang memicu aksi, lalu kembali dengan spring.
 * Hanya arah yang punya aksi yang bisa digeser.
 */
fun Modifier.swipeToAct(
    onSwipeRight: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
    threshold: Dp = 88.dp,
): Modifier = composed {
    val motion = LocalMotion.current
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val right by rememberUpdatedState(onSwipeRight)
    val left by rememberUpdatedState(onSwipeLeft)
    val limit = with(LocalDensity.current) { threshold.toPx() }
    this
        .offset { IntOffset(offset.value.roundToInt(), 0) }
        .pointerInput(onSwipeRight != null, onSwipeLeft != null) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val o = offset.value
                    scope.launch {
                        when {
                            o >= limit && right != null -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); right?.invoke() }
                            o <= -limit && left != null -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); left?.invoke() }
                        }
                        offset.animateTo(0f, motion.springSpec())
                    }
                },
                onDragCancel = { scope.launch { offset.animateTo(0f, motion.springSpec()) } },
            ) { change, dx ->
                change.consume()
                val next = offset.value + dx * 0.7f
                val min = if (left != null) -limit * 1.5f else 0f
                val max = if (right != null) limit * 1.5f else 0f
                scope.launch { offset.snapTo(next.coerceIn(min, max)) }
            }
        }
}
