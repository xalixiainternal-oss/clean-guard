package com.cleanguard.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.tweenSpec
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.NeoTokens
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NeoProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LocalNeoColors.current.green,
    height: Dp = 20.dp,
) {
    val c = LocalNeoColors.current
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), LocalMotion.current.tweenSpec(600), label = "progress")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .neoBox(c.surface, radius = 8.dp, shadowOffset = 3.dp)
            .drawBehind {
                val bw = NeoTokens.Border.toPx()
                val w = (size.width - 2 * bw) * p
                if (w > 1f) {
                    drawRoundRect(
                        color,
                        topLeft = Offset(bw, bw),
                        size = Size(w, size.height - 2 * bw),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            }
    )
}

data class DonutSegment(val value: Float, val color: Color)

@Composable
fun NeoDonutChart(
    segments: List<DonutSegment>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 26.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = LocalNeoColors.current
    val intro = remember { Animatable(0f) }
    val motion = LocalMotion.current
    LaunchedEffect(Unit) { intro.animateTo(1f, motion.tweenSpec(900)) }
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val sw = strokeWidth.toPx()
            val bw = NeoTokens.Border.toPx()
            val inset = sw / 2 + bw
            val tl = Offset(inset, inset)
            val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
            drawArc(c.ink, 0f, 360f, false, tl, sz, style = Stroke(sw + 2 * bw))
            drawArc(c.muted, 0f, 360f, false, tl, sz, style = Stroke(sw))
            val total = segments.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.0001f)
            var start = -90f
            segments.forEach { s ->
                val sweep = 360f * (s.value / total) * intro.value
                if (sweep > 0f) drawArc(s.color, start, sweep, false, tl, sz, style = Stroke(sw))
                if (sweep > 1.5f) drawArc(c.ink, start - 0.8f, 1.6f, false, tl, sz, style = Stroke(sw))
                start += sweep
            }
        }
        content()
    }
}

@Composable
fun NeoGaugeChart(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LocalNeoColors.current.green,
    ticks: Int = 20,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = LocalNeoColors.current
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), LocalMotion.current.tweenSpec(900), label = "gauge")
    Box(modifier.aspectRatio(2f), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 34.dp.toPx()
            val bw = NeoTokens.Border.toPx()
            val inset = sw / 2 + bw + 16.dp.toPx()
            val d = size.width - 2 * inset
            val tl = Offset(inset, inset)
            val sz = Size(d, d)
            drawArc(c.ink, 180f, 180f, false, tl, sz, style = Stroke(sw + 2 * bw))
            drawArc(c.muted, 180f, 180f, false, tl, sz, style = Stroke(sw))
            if (p > 0f) drawArc(color, 180f, 180f * p, false, tl, sz, style = Stroke(sw))
            val cx = size.width / 2
            val cy = size.height
            val r1 = d / 2 + sw / 2 + bw + 3.dp.toPx()
            for (i in 0..ticks) {
                val a = Math.toRadians(180.0 + 180.0 * i / ticks)
                val len = if (i % 5 == 0) 10.dp.toPx() else 6.dp.toPx()
                drawLine(
                    c.ink,
                    Offset(cx + (r1 * cos(a)).toFloat(), cy + (r1 * sin(a)).toFloat()),
                    Offset(cx + ((r1 + len) * cos(a)).toFloat(), cy + ((r1 + len) * sin(a)).toFloat()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        content()
    }
}

@Composable
fun NeoBarChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = LocalNeoColors.current.sky,
) {
    val c = LocalNeoColors.current
    val intro = remember { Animatable(0f) }
    val motion = LocalMotion.current
    LaunchedEffect(values) {
        intro.snapTo(0f)
        intro.animateTo(1f, motion.tweenSpec(700))
    }
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val gap = 8.dp.toPx()
        val bw = 2.dp.toPx()
        val barW = (size.width - gap * (values.size - 1)) / values.size
        val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        values.forEachIndexed { i, v ->
            val h = (v / max) * size.height * intro.value
            if (h > 2f) {
                val tl = Offset(i * (barW + gap), size.height - h)
                drawRoundRect(color, tl, Size(barW, h), CornerRadius(4.dp.toPx()))
                drawRoundRect(c.ink, tl + Offset(bw / 2, bw / 2), Size(barW - bw, h - bw), CornerRadius(4.dp.toPx()), style = Stroke(bw))
            }
        }
    }
}
