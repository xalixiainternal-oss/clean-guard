package com.cleanguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.tweenSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Animasi angka dari 0 saat pertama tampil, lalu mengikuti nilai target dengan halus. */
@Composable
fun animatedFloatFromZero(target: Float, durationMillis: Int = 900): Float {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val v by animateFloatAsState(
        if (started) target else 0f,
        LocalMotion.current.tweenSpec(durationMillis),
        label = "floatFromZero",
    )
    return v
}

@Composable
fun animatedIntFromZero(target: Int, durationMillis: Int = 900): Int {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val v by animateIntAsState(
        if (started) target else 0,
        LocalMotion.current.tweenSpec(durationMillis),
        label = "intFromZero",
    )
    return v
}
