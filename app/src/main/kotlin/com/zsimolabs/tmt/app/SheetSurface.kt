package com.zsimolabs.tmt.app

import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import android.graphics.Typeface
import android.os.Build
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zsimolabs.tmt.core.SheetPoint
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSheet
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where the sheet is on the surface: as large as fits, in the middle, a
 * little inside the edges. A place on the sheet is counted in widths of the
 * sheet, down as well as across.
 */
class SheetPlace(val rect: Rect) {
    fun onScreen(x: Double, y: Double) = Offset(rect.left + (x * rect.width).toFloat(), rect.top + (y * rect.width).toFloat())
    fun onSheet(x: Float, y: Float) = SheetPoint(((x - rect.left) / rect.width).toDouble(), ((y - rect.top) / rect.width).toDouble())

    companion object {
        /** Nothing when the surface has no room. */
        fun of(width: Float, height: Float, inset: Float, aspectRatio: Double): SheetPlace? {
            val areaWidth = width - 2 * inset
            val areaHeight = height - 2 * inset
            if (areaWidth <= 0 || areaHeight <= 0) return null
            val sheetWidth = min(areaWidth, areaHeight * aspectRatio.toFloat())
            val sheetHeight = sheetWidth / aspectRatio.toFloat()
            return SheetPlace(Rect(Offset(width / 2 - sheetWidth / 2, height / 2 - sheetHeight / 2), Size(sheetWidth, sheetHeight)))
        }
    }
}

/** The line as drawn so far, kept between frames: only the new points are added. */
private class DrawnLine {
    val path = Path()
    private var count = 0
    private var stroke = 0

    fun follow(points: List<TrailRun.PathPoint>, place: SheetPlace): Path {
        for (index in count until points.size) {
            val point = points[index]
            val at = place.onScreen(point.x, point.y)
            if (point.stroke != stroke) {
                stroke = point.stroke
                path.moveTo(at.x, at.y)
            } else {
                path.lineTo(at.x, at.y)
            }
        }
        count = points.size
        return path
    }
}

/**
 * One sheet: the paper, the circles and the line, and the touches on them.
 * A new sheet needs a new surface: call it inside `key(sheet index)`.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SheetSurface(sheet: TrailSheet, session: SessionModel, strings: Strings, modifier: Modifier = Modifier) {
    val tokens = LocalTokens.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val feedback = remember { AndroidFeedback(context, view, session.settings) }
    val controller = remember {
        SheetController(sheet, session.settings, session.pencilSeen, feedback, AndroidFrames(), MainThreadScheduler()).also {
            it.onUpdate = session::update
            it.onPencil = { session.pencilSeen = true }
            it.onFinished = { run -> session.complete(run) }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            controller.dispose()
            feedback.release()
        }
    }

    // The system's back gesture from the edge is kept off the sheet, as far as Android allows.
    BoxWithConstraints(modifier.fillMaxSize().systemGestureExclusion().testTag("sheet")) {
        val place = SheetPlace.of(
            constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), with(density) { 8.dp.toPx() }, sheet.aspectRatio,
        ) ?: return@BoxWithConstraints
        SideEffect { session.sheetWidthDp = place.rect.width.toDouble() / density.density }
        val line = remember(place.rect) { DrawnLine() }
        val labels = remember(place.rect) { LabelPaint((sheet.radius * place.rect.width * 0.95).toFloat()) }

        Canvas(
            Modifier.fillMaxSize().pointerInteropFilter { event ->
                touch(event, controller, place)
                true
            },
        ) {
            controller.version // read, so that a change draws the sheet again
            sheet(controller, place, line, labels, tokens)
            controller.drawn()
        }

        // Every circle is something a screen reader can find and, when
        // answering by touching, activate. At least the 48 dp a control
        // should offer: circles are at least one and a half diameters apart,
        // so the frames do not overlap.
        val side = max(with(density) { 48.dp.toPx() }, (sheet.circleDiameter * place.rect.width).toFloat())
        val reached = controller.reached
        val mistake = controller.mistakeIndex
        for ((index, target) in sheet.targets.withIndex()) {
            val centre = place.onScreen(target.x, target.y)
            Box(
                Modifier.offset { IntOffset((centre.x - side / 2).roundToInt(), (centre.y - side / 2).roundToInt()) }
                    .size(with(density) { side.toDp() })
                    .semantics {
                        contentDescription = Strings.fill(strings.circle, "label" to target.label)
                        // A reached circle says so by its state, and so does a wrong
                        // one for as long as it is shown as wrong. (Drawing also has
                        // the words "Go back to …" above the sheet, which are said.)
                        if (index == mistake) {
                            stateDescription = strings.wrongCircle
                            liveRegion = LiveRegionMode.Assertive
                        } else if (index < reached) {
                            stateDescription = strings.reached
                        }
                        role = Role.Button
                        if (session.settings.input == TrailInput.TAP) {
                            onClick { controller.activate(index) }
                        }
                    }
                    .testTag("circle-${index + 1}"),
            )
        }
    }
}

/** Tells the controller what a touch event says: every touch arrives, and the controller lets one through at a time. */
private fun touch(event: MotionEvent, controller: SheetController, place: SheetPlace) {
    when (event.actionMasked) {
        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
            val index = event.actionIndex
            controller.down(
                event.getPointerId(index), Device.tool(event.getToolType(index)),
                place.onSheet(event.getX(index), event.getY(index)), Device.time(event),
            )
        }
        MotionEvent.ACTION_MOVE -> for (index in 0 until event.pointerCount) {
            // Every sample the system collected since the last event, not only the latest.
            val samples = (0 until event.historySize).map { sample ->
                SheetController.Sample(
                    place.onSheet(event.getHistoricalX(index, sample), event.getHistoricalY(index, sample)),
                    Device.time(event, sample),
                )
            } + SheetController.Sample(place.onSheet(event.getX(index), event.getY(index)), Device.time(event))
            controller.moved(event.getPointerId(index), samples)
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> controller.up(event.getPointerId(event.actionIndex), Device.time(event))
        MotionEvent.ACTION_CANCEL -> controller.cancelled(Device.time(event))
    }
}

/**
 * The labels in the circles: the system's font, semibold, as high as the
 * iOS app's. A capital I is drawn with bars when the font gives it none,
 * so that it cannot be taken for the digit 1.
 */
class LabelPaint(size: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        textAlign = Paint.Align.CENTER
        typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false) else Typeface.DEFAULT_BOLD
    }
    private val capital = AndroidRect().also { paint.getTextBounds("H", 0, 1, it) }
    private val stem = AndroidRect().also { paint.getTextBounds("I", 0, 1, it) }

    /** The font's own I is a plain stroke. */
    private val plainI = stem.width() < capital.height() * 0.3f

    fun draw(scope: DrawScope, label: String, centre: Offset, colour: Int) {
        paint.color = colour
        val canvas = scope.drawContext.canvas.nativeCanvas
        // In the middle of the circle by the height of a capital, which numbers share.
        val baseline = centre.y + capital.height() / 2f
        canvas.drawText(label, centre.x, baseline, paint)
        if (label == "I" && plainI) {
            val bar = stem.width() * 0.85f
            val half = capital.height() * 0.28f
            canvas.drawRect(centre.x - half, baseline - capital.height(), centre.x + half, baseline - capital.height() + bar, paint)
            canvas.drawRect(centre.x - half, baseline - bar, centre.x + half, baseline, paint)
        }
    }
}

private fun DrawScope.sheet(controller: SheetController, place: SheetPlace, line: DrawnLine, labels: LabelPaint, tokens: Tokens) {
    val run = controller.run
    val sheet = run.sheet
    val rect = place.rect
    val radius = (sheet.radius * rect.width).toFloat()
    val page = Color(tokens.instrumentPage)
    val ink = Color(tokens.instrumentInk)
    val error = Color(tokens.instrumentError)

    val corner = CornerRadius(12.dp.toPx())
    drawRoundRect(page, rect.topLeft, rect.size, corner)
    drawRoundRect(Color(tokens.instrumentOutline), rect.topLeft, rect.size, corner, style = Stroke(1.dp.toPx()))

    // The line: what was drawn, or straight lines between the circles touched.
    val path = when (run.input) {
        TrailInput.DRAW -> line.follow(run.path, place)
        TrailInput.TAP -> Path().apply {
            for ((index, target) in sheet.targets.take(run.nextIndex).withIndex()) {
                val at = place.onScreen(target.x, target.y)
                if (index == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
            }
        }
    }
    clipPath(Path().apply { addRoundRect(RoundRect(rect, corner)) }) {
        drawPath(
            path, Color(tokens.instrumentLine),
            style = Stroke(max(3.dp.toPx(), rect.width * 0.012f), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    val mistake = controller.mistakeIndex
    for ((index, target) in sheet.targets.withIndex()) {
        val centre = place.onScreen(target.x, target.y)
        val isMistake = index == mistake
        val fill = when {
            isMistake -> error
            index < run.nextIndex && controller.marksReached -> Color(tokens.instrumentReached)
            else -> page
        }
        val circle = radius - 1.dp.toPx()
        drawCircle(fill, circle, centre)
        // The circle to come back to stands out.
        if (run.needsReturn && index == run.nextIndex - 1) {
            drawCircle(Color(tokens.instrumentReturn), circle, centre, style = Stroke(tokens.returnOutline.dp.toPx()))
        } else {
            drawCircle(ink, circle, centre, style = Stroke(tokens.circleOutline.dp.toPx()))
        }
        labels.draw(this, target.label, centre, (if (isMistake) Color(tokens.instrumentOnError) else ink).toArgb())
    }

    // A cross as well as the colour: red alone says nothing to someone who
    // does not see it as red.
    if (mistake != null && mistake in sheet.targets.indices) {
        val target = sheet.targets[mistake]
        val centre = place.onScreen(target.x, target.y)
        val badge = max(9.dp.toPx(), radius * 0.4f)
        val middle = Offset(centre.x + radius * 0.72f, centre.y - radius * 0.72f)
        drawCircle(page, badge, middle)
        drawCircle(error, badge, middle, style = Stroke(2.dp.toPx()))
        val arm = badge * 0.42f
        val width = max(2.5.dp.toPx(), badge * 0.26f)
        drawLine(error, Offset(middle.x - arm, middle.y - arm), Offset(middle.x + arm, middle.y + arm), width, StrokeCap.Round)
        drawLine(error, Offset(middle.x + arm, middle.y - arm), Offset(middle.x - arm, middle.y + arm), width, StrokeCap.Round)
    }
}
