package com.zsimolabs.tmt.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.tmt.core.SheetPoint
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSessionRecord
import com.zsimolabs.tmt.core.TrailSheet
import com.zsimolabs.tmt.core.TrailTool
import kotlin.math.roundToLong

/**
 * The frames of the screen, while a sheet waits to appear. [frameNanos] is
 * the time of the frame being made now, on the clock of `System.nanoTime()`.
 */
interface FrameSource {
    val frameNanos: Long
    fun start()
    fun stop()
}

/** Runs [block] on the main thread after a while. The value returned calls it off. */
fun interface Scheduler {
    fun after(milliseconds: Long, block: () -> Unit): () -> Unit
}

/** What a participant hears and feels, when the settings ask for it. */
interface SheetFeedback {
    fun reached()
    fun mistake()
}

/**
 * Which touches count: one at a time, and once a stylus has been used in
 * the session only the stylus, because the hand that holds it rests on the
 * screen.
 */
class TouchGate(pencilSeen: Boolean = false) {
    enum class Decision {
        IGNORE,
        BEGIN,

        /** A stylus came down while a finger was counting: the finger's stroke ends here and the stylus's begins. */
        REPLACE,
    }

    var pencilSeen: Boolean = pencilSeen
        private set
    var active: TrailTool? = null
        private set

    fun began(tool: TrailTool): Decision {
        if (tool == TrailTool.PENCIL) {
            pencilSeen = true
            if (active != null && active != TrailTool.PENCIL) {
                active = TrailTool.PENCIL
                return Decision.REPLACE
            }
        } else if (pencilSeen) {
            return Decision.IGNORE
        }
        if (active != null) return Decision.IGNORE
        active = tool
        return Decision.BEGIN
    }

    fun ended() {
        active = null
    }
}

/**
 * One sheet on screen: takes the touches, tells the core's [TrailRun] where
 * and when each happened, and keeps what the screen has to show. It is the
 * logic of the iOS app's `SheetSurface`; the drawing is in `SheetSurface.kt`.
 *
 * Timing, on one clock (that of `System.nanoTime()`), in seconds:
 * - onset: the time of the frame in which the sheet was first drawn, as the
 *   system gives it (see [AndroidFrames]); resolution: one frame;
 * - touches: the time of every touch sample, the ones the system batched
 *   between two events included.
 * [Device.environment] records the same in every saved session.
 */
class SheetController(
    sheet: TrailSheet,
    private val settings: TrailSessionRecord.Settings,
    pencilSeen: Boolean,
    private val feedback: SheetFeedback,
    private val frames: FrameSource,
    private val scheduler: Scheduler,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    /** One place a touch was at, and when. */
    class Sample(val point: SheetPoint, val time: Double)

    val run = TrailRun(sheet, settings.input)
    val marksReached: Boolean get() = settings.marksReached

    /** After every touch that changed the run. */
    var onUpdate: (TrailRun) -> Unit = {}

    /** A moment after the sheet is over: its last circle was reached, or its time ran out. */
    var onFinished: (TrailRun) -> Unit = {}

    /** When a stylus touched the sheet for the first time. */
    var onPencil: () -> Unit = {}

    /** Changes whenever the sheet has to be drawn again. */
    var version: Int by mutableIntStateOf(0)
        private set

    /** The circle shown as a mistake, if any. */
    var mistakeIndex: Int? by mutableStateOf(null)
        private set

    /** How many circles have been reached. */
    var reached: Int by mutableIntStateOf(0)
        private set

    var isOver = false
        private set

    private val gate = TouchGate(pencilSeen)
    private var activePointer: Int? = null
    private var mistakeToken = 0
    private val pending = mutableListOf<() -> Unit>()
    private var disposed = false

    init {
        frames.start()
    }

    private fun later(milliseconds: Long, block: () -> Unit) {
        pending += scheduler.after(milliseconds) { if (!disposed) block() }
    }

    /** The sheet has gone: the test was stopped, or the next page is showing. */
    fun dispose() {
        disposed = true
        frames.stop()
        pending.forEach { it() }
        pending.clear()
    }

    // Time

    /**
     * Called while the sheet is being drawn. The first drawing is the
     * sheet's appearance, at the time of that frame. A frame time that is
     * old (the frames were not running) gives way to the time now.
     */
    fun drawn() {
        if (run.onset != null || disposed) return
        val now = nanoTime()
        val at = frames.frameNanos.takeIf { now - it < STALE_NANOS } ?: now
        run.appeared(at / 1e9)
        frames.stop()
        startTimeLimit(now)
    }

    /**
     * The sheet ends when its limit has passed since it appeared, also when
     * nobody is touching it. A touch that comes after the limit ends it
     * too, by its own time (see [TrailRun]).
     */
    private fun startTimeLimit(now: Long) {
        val limit = run.sheet.timeLimitSeconds ?: return
        val onset = run.onset ?: return
        val remaining = ((onset + limit - now / 1e9) * 1000).roundToLong().coerceAtLeast(0)
        later(remaining) { if (run.timeRanOut()) handle(listOf(TrailRun.Outcome.TimeRanOut)) }
    }

    // Touches

    /** A finger, a stylus or a mouse button came down. [pointer] is the system's number for it. */
    fun down(pointer: Int, tool: TrailTool, point: SheetPoint, time: Double) {
        if (isOver || disposed) return
        val decision = gate.began(tool)
        if (tool == TrailTool.PENCIL) onPencil()
        if (decision == TouchGate.Decision.IGNORE) return
        if (decision == TouchGate.Decision.REPLACE) run.strokeEnded(time)
        activePointer = pointer
        handle(
            listOf(
                when (run.input) {
                    TrailInput.TAP -> run.tap(point, time, tool)
                    TrailInput.DRAW -> run.strokeBegan(point, time, tool)
                },
            ),
        )
    }

    /** The touch that counts moved: every sample the system collected since the last event, in order. */
    fun moved(pointer: Int, samples: List<Sample>) {
        if (pointer != activePointer || run.input != TrailInput.DRAW || isOver) return
        handle(samples.flatMap { run.strokeMoved(it.point, it.time) })
    }

    /** A touch was lifted, or the system took it away. */
    fun up(pointer: Int, time: Double) {
        if (pointer != activePointer) return
        run.strokeEnded(time)
        activePointer = null
        gate.ended()
        handle(emptyList())
    }

    /** The system took every touch away. */
    fun cancelled(time: Double) {
        activePointer?.let { up(it, time) }
    }

    /**
     * A screen reader activated the circle with this index. Counts only
     * when answering by touching: a line cannot be drawn this way.
     */
    fun activate(index: Int): Boolean {
        if (run.input != TrailInput.TAP || isOver || disposed) return false
        handle(listOf(run.tap(run.sheet.targets[index].point, nanoTime() / 1e9, TrailTool.ASSISTIVE)))
        return true
    }

    private fun handle(outcomes: List<TrailRun.Outcome>) {
        if (isOver) return
        var finished = false
        for (outcome in outcomes) {
            when (outcome) {
                is TrailRun.Outcome.Reached -> {
                    mistakeIndex = null
                    feedback.reached()
                }
                TrailRun.Outcome.Finished -> {
                    mistakeIndex = null
                    feedback.reached()
                    finished = true
                }
                is TrailRun.Outcome.Mistake -> {
                    showMistake(outcome.index)
                    feedback.mistake()
                }
                TrailRun.Outcome.TimeRanOut -> {
                    mistakeIndex = null
                    finished = true
                }
                TrailRun.Outcome.None, TrailRun.Outcome.Detached -> Unit
            }
        }
        if (finished) {
            isOver = true
            activePointer = null
            gate.ended()
        }
        if (run.input == TrailInput.DRAW && mistakeIndex != null && !run.needsReturn) mistakeIndex = null
        version++
        reached = run.nextIndex
        onUpdate(run)
        // A moment to see the last circle reached, or to read that the time is up, then on.
        if (finished) later(if (run.timedOut) TIMED_OUT_PAUSE_MS else FINISHED_PAUSE_MS) { onFinished(run) }
    }

    private fun showMistake(index: Int) {
        mistakeIndex = index
        mistakeToken++
        if (run.input != TrailInput.TAP) return // drawing: red until the line is back
        val token = mistakeToken
        later(MISTAKE_SHOWN_MS) {
            if (mistakeToken == token) {
                mistakeIndex = null
                version++
            }
        }
    }

    companion object {
        /** A frame time older than this is not the frame being drawn. */
        const val STALE_NANOS = 100_000_000L
        const val MISTAKE_SHOWN_MS = 700L
        const val FINISHED_PAUSE_MS = 700L
        const val TIMED_OUT_PAUSE_MS = 2000L
    }
}
