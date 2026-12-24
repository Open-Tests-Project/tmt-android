package com.zsimolabs.tmt.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zsimolabs.tmt.core.TrailInput
import kotlin.math.min

/**
 * Where the example stands at one moment of its loop.
 *
 * @param phase from 0 at the start of the loop to 1 at its end.
 * @param circles how many circles the example has (two or more).
 */
class DemoFrame(phase: Double, circles: Int, input: TrailInput) {
    /** The finger's place along the trail: 0 at the first circle, 1 at the second, and so on up to the last. */
    val progress: Double

    /** How many circles have been reached. */
    val reached: Int

    /** Whether the finger is on the screen. Always, when drawing; when touching, only while it is on a circle. */
    val fingerDown: Boolean

    init {
        val steps = maxOf(1, circles - 1).toDouble()
        // A short wait on the first circle, the way along the trail, and a
        // longer rest at the end, so that the finished trail can be seen.
        val along = ((phase - START) / (END - START)).coerceIn(0.0, 1.0)
        progress = along * steps
        val started = phase >= START / 2
        reached = if (started) min(circles, (progress + 1e-9).toInt() + 1) else 0
        fingerDown = when (input) {
            TrailInput.DRAW -> started
            TrailInput.TAP -> {
                // On a circle for the first and last fifth of each step.
                val within = progress - Math.floor(progress)
                started && (within < 0.2 || within > 0.8 || along >= 1)
            }
        }
    }

    companion object {
        private const val START = 0.12
        private const val END = 0.72

        /** The example as it ends: everything connected. Shown without motion. */
        fun finished(circles: Int, input: TrailInput) = DemoFrame(1.0, circles, input)
    }
}

/** Whether the device asks apps to do without motion: its animations are switched off. */
@Composable
private fun reducesMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * A small moving picture of how to answer: a finger draws through the first
 * labels of the sheet to come, or touches them one after the other.
 *
 * @param labels the first labels of the sheet: two or three.
 * @param description what the picture shows, in words.
 */
@Composable
fun Demo(labels: List<String>, input: TrailInput, description: String, modifier: Modifier = Modifier) {
    val tokens = LocalTokens.current
    val still = reducesMotion()
    var nanos by remember { mutableLongStateOf(0L) }
    // The labels' font is made once for a size, not at every frame.
    val fonts = remember { mutableMapOf<Float, LabelPaint>() }
    if (!still) {
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            while (true) nanos = withFrameNanos { it } - start
        }
    }
    Canvas(
        modifier.widthIn(max = 420.dp).fillMaxWidth().height(170.dp)
            .semantics {
                contentDescription = description
                role = Role.Image
            }
            .testTag("demo"),
    ) {
        val frame = if (still) {
            DemoFrame.finished(labels.size, input)
        } else {
            DemoFrame((nanos % PERIOD_NANOS).toDouble() / PERIOD_NANOS, labels.size, input)
        }
        val page = Color(tokens.instrumentPage)
        val ink = Color(tokens.instrumentInk)
        val corner = CornerRadius(12.dp.toPx())
        drawRoundRect(page, cornerRadius = corner)
        drawRoundRect(Color(tokens.instrumentOutline), cornerRadius = corner, style = Stroke(1.dp.toPx()))

        val centres = PLACES.take(labels.size).map { Offset(it.x * size.width, it.y * size.height) }
        if (centres.size < 2) return@Canvas
        val radius = min(size.height * 0.2f, 32.dp.toPx())

        // The finger's place along the trail.
        val segment = min(centres.size - 2, frame.progress.toInt())
        val within = (frame.progress - segment).toFloat()
        val finger = centres[segment] + (centres[segment + 1] - centres[segment]) * within

        // The line: as far as the finger when drawing, from circle to circle when touching.
        if (frame.reached > 0) {
            val line = Path().apply {
                moveTo(centres[0].x, centres[0].y)
                for (centre in centres.take(frame.reached).drop(1)) lineTo(centre.x, centre.y)
                if (input == TrailInput.DRAW && frame.reached < centres.size) lineTo(finger.x, finger.y)
            }
            drawPath(line, Color(tokens.instrumentLine), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val text = fonts.getOrPut(radius) { LabelPaint(radius * 0.95f) }
        for ((index, centre) in centres.withIndex()) {
            drawCircle(if (index < frame.reached) Color(tokens.instrumentReached) else page, radius, centre)
            drawCircle(ink, radius, centre, style = Stroke(tokens.circleOutline.dp.toPx()))
            text.draw(this, labels[index], centre, ink.toArgb())
        }

        // The finger: a grey disc where it touches, light enough for the
        // label under it to stay readable; a ring when it is lifted.
        if (still) return@Canvas
        if (frame.fingerDown) drawCircle(ink.copy(alpha = 0.22f), radius * 0.6f, finger)
        drawCircle(ink.copy(alpha = 0.4f), radius * 0.6f, finger, style = Stroke(2.dp.toPx()))
    }
}

private const val PERIOD_NANOS = 4_500_000_000L
private val PLACES = listOf(Offset(0.16f, 0.68f), Offset(0.5f, 0.3f), Offset(0.84f, 0.66f))
