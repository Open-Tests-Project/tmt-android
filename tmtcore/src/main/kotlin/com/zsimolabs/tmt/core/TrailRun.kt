@file:UseSerializers(StrictInt::class, StrictDouble::class, StrictBoolean::class)

package com.zsimolabs.tmt.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** How the participant answers. */
@Serializable
enum class TrailInput(val id: String) {
    /** Touching each circle. */
    @SerialName("tap") TAP("tap"),

    /** Drawing a line through the circles. */
    @SerialName("draw") DRAW("draw"),
}

/** What touched the screen. The four words are those of the shared format. */
@Serializable
enum class TrailTool(val id: String) {
    /** A finger, or a stylus without electronics: the screen cannot tell them apart. */
    @SerialName("finger") FINGER("finger"),

    /** A stylus the screen can tell from a finger: what Android reports as a stylus, Apple Pencil on iOS. */
    @SerialName("pencil") PENCIL("pencil"),

    /** The pointer of a mouse or trackpad. */
    @SerialName("pointer") POINTER("pointer"),

    /** The circle was activated through an assistive technology such as a screen reader. */
    @SerialName("assistive") ASSISTIVE("assistive"),
}

/**
 * One sheet being worked on: it takes the touches, decides what each one
 * means, and keeps everything that will be saved. The rules are those of
 * `SPEC.md`, "What a touch means".
 *
 * The app passes positions in sheet units (see [SheetPoint]) and the
 * system's own time stamp of each touch, in seconds on one clock. Times are
 * stored in milliseconds since the sheet appeared.
 *
 * **Tapping.** A touch inside the next circle reaches it. A touch inside a
 * circle further along the trail is a mistake; the participant goes on by
 * touching the right one. A touch on a circle already reached, or outside
 * every circle, changes nothing (the latter is counted as a miss).
 *
 * **Drawing.** The line reaches the next circle by entering it. Entering a
 * circle further along the trail is a mistake, and after a mistake the line
 * must come back to the last correct circle before it can go on. The finger
 * may be lifted: the line goes on from a touch inside the last correct
 * circle, or within one circle diameter of where the finger was lifted. A
 * stroke that starts anywhere else reaches nothing. Before the first circle
 * is reached, a stroke may start anywhere.
 *
 * **The margin.** The circle that is due is reached a little outside its
 * edge, by the sheet's `reachMargin`, and so is the circle the line has to
 * come back to. A mistake needs the wrong circle itself to be entered.
 *
 * **The time limit.** A sheet with a limit ends when the limit has passed
 * since it appeared. Nothing that happens later counts, by the time stamps
 * of the touches and not by when the app noticed.
 */
class TrailRun(val sheet: TrailSheet, val input: TrailInput) {
    sealed interface Outcome {
        /** Nothing changed. */
        data object None : Outcome

        /** The circle with this index was reached. */
        data class Reached(val index: Int) : Outcome

        /** The last circle was reached: the sheet is done. */
        data object Finished : Outcome

        /** The circle with this index was touched or entered out of turn. */
        data class Mistake(val index: Int) : Outcome

        /**
         * Drawing only: this stroke cannot reach anything, because it did
         * not start from the last correct circle or from where the finger
         * was lifted.
         */
        data object Detached : Outcome

        /** The sheet's time limit has passed: the sheet is over, unfinished. */
        data object TimeRanOut : Outcome
    }

    @Serializable
    data class Mistake(
        val ms: Double,
        /** Index of the circle touched or entered out of turn. */
        val target: Int,
        /** Index of the circle that was due. */
        val expected: Int,
    )

    @Serializable
    data class Tap(
        val ms: Double,
        val x: Double,
        val y: Double,
        /** Index of the circle touched, if any. The circle that was due counts as touched within its margin. */
        val target: Int? = null,
        val tool: TrailTool,
    )

    @Serializable
    data class PathPoint(
        /** Strokes count from 1; a new stroke begins each time the finger touches down. */
        val stroke: Int,
        val ms: Double,
        val x: Double,
        val y: Double,
    )

    /** The sheet was taken from the participant while its clock ran on (see `SPEC.md`, "Interruptions"). */
    @Serializable
    data class Interruption(val kind: Kind, val fromMs: Double, val toMs: Double) {
        @Serializable
        enum class Kind(val id: String) {
            /** The question "Stop the test?" was open, and the answer was to go on. */
            @SerialName("stop-question") STOP_QUESTION("stop-question"),

            /** The app was not in front. */
            @SerialName("app-inactive") APP_INACTIVE("app-inactive"),
        }
    }

    /** When the sheet appeared, on the clock of the touches. */
    var onset: Double? = null
        private set

    private val reached = mutableListOf<Double>()
    private val mistaken = mutableListOf<Mistake>()
    private val tapped = mutableListOf<Tap>()
    private val drawn = mutableListOf<PathPoint>()
    private val lifted = mutableListOf<Double>()
    private val strokeToolsUsed = mutableListOf<TrailTool>()
    private val interruptedTimes = mutableListOf<Interruption>()

    /** For each circle reached so far, when. */
    val reachedMs: List<Double> get() = reached.toList()
    val mistakes: List<Mistake> get() = mistaken.toList()
    val taps: List<Tap> get() = tapped.toList()
    val path: List<PathPoint> get() = drawn.toList()

    /** Drawing: when the finger was lifted after the first circle and before the last. */
    val liftsMs: List<Double> get() = lifted.toList()

    /** Drawing: what drew each stroke, in order (stroke 1 first). */
    val strokeTools: List<TrailTool> get() = strokeToolsUsed.toList()

    /** The times the sheet was interrupted, in the order they were told. */
    val interruptions: List<Interruption> get() = interruptedTimes.toList()

    /** The time limit passed before the last circle was reached. */
    var timedOut = false
        private set

    // Drawing state.
    private var stroke = 0
    private var lastPoint: SheetPoint? = null
    private var lastTime = 0.0
    private var attached = false
    private var mustReturn = false
    private var liftPoint: SheetPoint? = null

    /** Index of the circle that is due next. */
    val nextIndex: Int get() = reached.size
    val isFinished: Boolean get() = reached.size == sheet.targets.size

    /** Finished, or out of time: nothing more can happen on the sheet. */
    val isOver: Boolean get() = isFinished || timedOut

    /**
     * Drawing: whether the line has to come back to the last correct circle
     * before it can go on: after a mistake, until it has, and during a
     * stroke that started somewhere it could not go on from.
     */
    val needsReturn: Boolean
        get() {
            if (input != TrailInput.DRAW || nextIndex == 0 || isOver) return false
            return mustReturn || (lastPoint != null && !attached)
        }

    /** The run as it stands, apart from this one: what happens to one does not reach the other. */
    fun copy(): TrailRun {
        val other = TrailRun(sheet, input)
        other.onset = onset
        other.reached += reached
        other.mistaken += mistaken
        other.tapped += tapped
        other.drawn += drawn
        other.lifted += lifted
        other.strokeToolsUsed += strokeToolsUsed
        other.interruptedTimes += interruptedTimes
        other.timedOut = timedOut
        other.stroke = stroke
        other.lastPoint = lastPoint
        other.lastTime = lastTime
        other.attached = attached
        other.mustReturn = mustReturn
        other.liftPoint = liftPoint
        return other
    }

    /** The sheet is on screen. Call once, with the time of the frame that showed it. */
    fun appeared(time: Double) {
        if (onset == null) onset = time
    }

    private fun ms(time: Double): Double = tenth((time - (onset ?: time)) * 1000)

    private fun reach(time: Double): Outcome {
        reached += ms(time)
        return if (isFinished) Outcome.Finished else Outcome.Reached(reached.size - 1)
    }

    // region Time limit

    /**
     * The sheet's time limit has passed. The app calls this when its own
     * clock says so and no touch has said it first. Returns whether this
     * ended the sheet.
     */
    fun timeRanOut(): Boolean {
        if (isOver) return false
        timedOut = true
        lastPoint = null
        liftPoint = null
        attached = false
        return true
    }

    /** Ends the sheet when [time] is at or past its limit. */
    private fun runsOut(time: Double): Boolean {
        val limit = sheet.timeLimitSeconds ?: return false
        val onset = onset ?: return false
        if (!(time - onset >= limit)) return false
        return timeRanOut()
    }

    // endregion

    // region Interruptions

    /**
     * The sheet was interrupted from [start] to [end], on the clock of the
     * touches. The clock does not stop for it. Only what lies inside the
     * sheet's own time is kept: from its appearance to its last circle or
     * to the end of its time limit, when one of those has come.
     */
    fun interrupted(kind: Interruption.Kind, start: Double, end: Double) {
        if (onset == null) return
        val from = maxOf(0.0, ms(start))
        var to = ms(end)
        val limit = sheet.timeLimitSeconds
        if (isFinished && reached.isNotEmpty()) {
            to = minOf(to, reached.last())
        } else if (timedOut && limit != null) {
            to = minOf(to, limit * 1000)
        }
        if (!(to > from)) return
        interruptedTimes += Interruption(kind, from, to)
    }

    // endregion

    // region The margin

    /** The circle that is due and the one to come back to are met at the margin; every other circle at its edge. */
    private fun meetingRadius(index: Int): Double =
        if (index == nextIndex || index == nextIndex - 1) sheet.reachRadius else sheet.radius

    /**
     * The circle a point is in. In the margin of the circle that is due,
     * or of the one to come back to, it is in that circle.
     */
    private fun circle(point: SheetPoint, returning: Boolean): Int? {
        sheet.target(point)?.let { return it }
        if (sheet.reaches(point, nextIndex)) return nextIndex
        if (returning && sheet.reaches(point, nextIndex - 1)) return nextIndex - 1
        return null
    }

    // endregion

    // region Tapping

    fun tap(point: SheetPoint, time: Double, tool: TrailTool = TrailTool.FINGER): Outcome {
        if (input != TrailInput.TAP || isOver) return Outcome.None
        if (onset == null) onset = time
        if (runsOut(time)) return Outcome.TimeRanOut
        val hit = circle(point, returning = false)
        tapped += Tap(ms(time), point.x, point.y, hit, tool)
        if (hit == null) return Outcome.None
        if (hit == nextIndex) return reach(time)
        if (hit < nextIndex) return Outcome.None
        mistaken += Mistake(ms(time), hit, nextIndex)
        return Outcome.Mistake(hit)
    }

    // endregion

    // region Drawing

    /** The finger touched down. Returns what the touch itself did. */
    fun strokeBegan(point: SheetPoint, time: Double, tool: TrailTool = TrailTool.FINGER): Outcome {
        if (input != TrailInput.DRAW || isOver) return Outcome.None
        if (onset == null) onset = time
        if (runsOut(time)) return Outcome.TimeRanOut
        stroke += 1
        strokeToolsUsed += tool
        drawn += PathPoint(stroke, ms(time), point.x, point.y)
        lastPoint = point
        lastTime = time
        val hit = circle(point, returning = true)
        val lift = liftPoint

        if (nextIndex == 0) {
            attached = true
        } else if (hit == nextIndex - 1) {
            attached = true
            mustReturn = false
        } else if (!mustReturn && lift != null &&
            lift.squaredDistance(point) <= sheet.circleDiameter * sheet.circleDiameter
        ) {
            attached = true
        } else {
            attached = false
        }
        liftPoint = null
        if (!attached || mustReturn) return Outcome.Detached
        if (hit == null) return Outcome.None
        return enter(hit, time)
    }

    /**
     * The finger moved. A fast move can pass through more than one circle
     * between two samples, so every circle the straight line from the last
     * position enters is handled, in the order it is met.
     */
    fun strokeMoved(point: SheetPoint, time: Double): List<Outcome> {
        val start = lastPoint
        if (input != TrailInput.DRAW || isOver || start == null) return emptyList()
        if (runsOut(time)) return listOf(Outcome.TimeRanOut)
        drawn += PathPoint(stroke, ms(time), point.x, point.y)
        val startTime = lastTime
        lastPoint = point
        lastTime = time

        // The line is followed from one circle met to the next, because
        // reaching a circle changes which circle is met at its margin. A
        // straight line enters a circle once at most.
        val outcomes = mutableListOf<Outcome>()
        var from: SheetPoint = start
        var fromTime = startTime
        val met = mutableSetOf<Int>()
        while (!isFinished) {
            var firstT = 0.0
            var firstIndex = -1
            for ((index, target) in sheet.targets.withIndex()) {
                if (index in met) continue
                val t = entry(target.point, meetingRadius(index), from, point) ?: continue
                if (firstIndex < 0 || t < firstT) {
                    firstT = t
                    firstIndex = index
                }
            }
            if (firstIndex < 0) break
            met += firstIndex
            val moment = fromTime + firstT * (time - fromTime)
            from = SheetPoint(from.x + firstT * (point.x - from.x), from.y + firstT * (point.y - from.y))
            fromTime = moment
            if (nextIndex > 0 && firstIndex == nextIndex - 1) {
                // Back in the last correct circle: the line may go on.
                attached = true
                mustReturn = false
                continue
            }
            if (!attached || mustReturn) continue
            val outcome = enter(firstIndex, moment)
            if (outcome != Outcome.None) outcomes += outcome
        }
        return outcomes
    }

    /** The finger was lifted (or the touch was cancelled). */
    fun strokeEnded(time: Double) {
        val point = lastPoint
        if (input != TrailInput.DRAW || point == null) return
        if (nextIndex > 0 && !isOver) lifted += ms(time)
        liftPoint = if (attached && !mustReturn) point else null
        lastPoint = null
        attached = false
    }

    private fun enter(index: Int, time: Double): Outcome {
        if (index == nextIndex) return reach(time)
        if (index < nextIndex) return Outcome.None
        mistaken += Mistake(ms(time), index, nextIndex)
        if (nextIndex > 0) mustReturn = true
        return Outcome.Mistake(index)
    }

    // endregion

    // region Result

    /** What one sheet gave. */
    @Serializable
    data class Result(
        val completed: Boolean,
        /** The sheet's time limit passed before the last circle. The limit itself is in the sheet; it is never given as a time taken. */
        val timedOut: Boolean,
        /** Circles reached: all of them on a completed sheet. */
        val reached: Int,
        /**
         * From the sheet's appearance to the last circle. This is the time
         * that corresponds to the paper test, where the clock starts at
         * "begin". Missing when the sheet was not completed.
         */
        val totalMs: Double? = null,
        /** From the sheet's appearance to the first circle. */
        val firstTargetMs: Double? = null,
        /** From the first circle to the last. */
        val fromFirstMs: Double? = null,
        val mistakes: Int,
        /** Drawing: times the finger was lifted between the first and the last circle. */
        val lifts: Int,
        /** Tapping: touches outside every circle. */
        val misses: Int,
        /** Times the sheet was interrupted, and for how long in all. Time that two interruptions share is counted once. */
        val interruptions: Int,
        val interruptedMs: Double,
        /** The straight lines from the first circle to the last, in sheet widths. */
        val trailLength: Double,
        /** Drawing: the length of the line that was drawn, in sheet widths. */
        val pathLength: Double? = null,
        /** What touched the screen on this sheet, in the order of first use. */
        val tools: List<TrailTool>,
    )

    val result: Result
        get() {
            var pathLength: Double? = null
            if (input == TrailInput.DRAW) {
                var total = 0.0
                for (index in 0 until drawn.size - 1) {
                    val a = drawn[index]
                    val b = drawn[index + 1]
                    if (a.stroke == b.stroke) total += Math.sqrt(SheetPoint(a.x, a.y).squaredDistance(SheetPoint(b.x, b.y)))
                }
                pathLength = total
            }
            val first = reached.firstOrNull()
            val last = if (isFinished) reached.lastOrNull() else null
            val tools = (if (input == TrailInput.DRAW) strokeToolsUsed else tapped.map { it.tool }).distinct()
            // The length of the interruptions put together.
            var interruptedFor = 0.0
            var covered = Double.NEGATIVE_INFINITY
            for (interruption in interruptedTimes.sortedBy { it.fromMs }) {
                if (!(interruption.toMs > covered)) continue
                interruptedFor += interruption.toMs - maxOf(interruption.fromMs, covered)
                covered = interruption.toMs
            }
            return Result(
                completed = isFinished, timedOut = timedOut, reached = reached.size, totalMs = last,
                firstTargetMs = first,
                fromFirstMs = if (last != null && first != null) tenth(last - first) else null,
                mistakes = mistaken.size, lifts = lifted.size, misses = tapped.count { it.target == null },
                interruptions = interruptedTimes.size, interruptedMs = tenth(interruptedFor),
                trailLength = sheet.trailLength, pathLength = pathLength, tools = tools,
            )
        }

    // endregion

    companion object {
        /**
         * Where along the line from [a] to [b] (0 at [a], 1 at [b]) it
         * enters the circle, or null when it does not, or when [a] is
         * already inside.
         */
        internal fun entry(centre: SheetPoint, radius: Double, a: SheetPoint, b: SheetPoint): Double? {
            val fx = a.x - centre.x
            val fy = a.y - centre.y
            val c = fx * fx + fy * fy - radius * radius
            if (!(c > 0)) return null
            val dx = b.x - a.x
            val dy = b.y - a.y
            val aa = dx * dx + dy * dy
            if (!(aa > 0)) return null
            val half = fx * dx + fy * dy
            val discriminant = half * half - aa * c
            if (!(discriminant >= 0)) return null
            val t = (-half - Math.sqrt(discriminant)) / aa
            return if (t >= 0.0 && t <= 1.0) t else null
        }
    }
}
