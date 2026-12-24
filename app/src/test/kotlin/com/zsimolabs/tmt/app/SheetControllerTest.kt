package com.zsimolabs.tmt.app

import com.zsimolabs.tmt.core.SheetPoint
import com.zsimolabs.tmt.core.TrailDefinition
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailPlan
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSessionRecord
import com.zsimolabs.tmt.core.TrailSheet
import com.zsimolabs.tmt.core.TrailTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One sheet with a clock, frames and sounds a test moves and counts by hand. */
class SheetControllerTest {
    private var clock = 10_000_000_000L
    private val waiting = mutableListOf<Pair<Long, () -> Unit>>()

    private val frames = object : FrameSource {
        var running = false
        override var frameNanos = 0L
        override fun start() { running = true }
        override fun stop() { running = false }
    }
    private val scheduler = Scheduler { milliseconds, block ->
        val entry = (clock + milliseconds * 1_000_000) to block
        waiting += entry
        return@Scheduler { waiting -= entry }
    }
    private val feedback = object : SheetFeedback {
        var reached = 0
        var mistakes = 0
        override fun reached() { reached++ }
        override fun mistake() { mistakes++ }
    }

    private val plan = TrailPlan.create(TrailDefinition.bundled("trail-making-short"), "en", seed = 11)

    /** The practice sheet of the first part of the short form: six circles, 1 to 6, and no time limit. */
    private val sheet: TrailSheet = plan.sheets[0]

    /** The sheet that follows it: thirteen circles, and five minutes. */
    private val timed: TrailSheet = plan.sheets[1]
    private val updates = mutableListOf<Int>()
    private var finished: TrailRun? = null
    private var pencils = 0

    private fun controller(input: TrailInput, pencilSeen: Boolean = false, sheet: TrailSheet = this.sheet): SheetController {
        val settings = TrailSessionRecord.Settings(
            input = input, seed = 11, seedFixed = false, marksReached = true, soundOnMistake = false, soundOnReached = false,
            vibrationOnMistake = false, resultShown = true, countdownSeconds = 0,
        )
        return SheetController(sheet, settings, pencilSeen, feedback, frames, scheduler, nanoTime = { clock }).also {
            it.onUpdate = { run -> updates += run.nextIndex }
            it.onFinished = { run -> finished = run }
            it.onPencil = { pencils++ }
        }
    }

    /** Lets [milliseconds] pass and runs what was waiting for them. */
    private fun pass(milliseconds: Long) {
        clock += milliseconds * 1_000_000
        for (entry in waiting.toList().sortedBy { it.first }) {
            if (entry.first <= clock && entry in waiting) {
                waiting -= entry
                entry.second()
            }
        }
    }

    private val now: Double get() = clock / 1e9
    private fun centre(index: Int): SheetPoint = sheet.targets[index].point

    /** The first frame: the sheet appears at the time of that frame. */
    private fun SheetController.appear() {
        frames.frameNanos = clock + 4_000_000
        drawn()
    }

    /** A circle that the straight line from the first circle reaches without entering the second. */
    private fun wrongFromFirst(): Int = (2 until sheet.targets.size).first { candidate ->
        TrailRun(sheet, TrailInput.DRAW).let { probe ->
            probe.appeared(0.0)
            probe.strokeBegan(centre(0), 1.0)
            probe.strokeMoved(centre(candidate), 2.0).firstOrNull { it != TrailRun.Outcome.None } is TrailRun.Outcome.Mistake
        }
    }

    // Which touches count

    @Test
    fun `one touch counts at a time`() {
        val gate = TouchGate()
        assertEquals(TouchGate.Decision.BEGIN, gate.began(TrailTool.FINGER))
        assertEquals(TouchGate.Decision.IGNORE, gate.began(TrailTool.FINGER))
        gate.ended()
        assertEquals(TouchGate.Decision.BEGIN, gate.began(TrailTool.POINTER))
    }

    @Test
    fun `a stylus takes over from the hand, and from then on only the stylus counts`() {
        val gate = TouchGate()
        assertEquals(TouchGate.Decision.BEGIN, gate.began(TrailTool.FINGER))
        assertEquals(TouchGate.Decision.REPLACE, gate.began(TrailTool.PENCIL))
        assertEquals(TrailTool.PENCIL, gate.active)
        gate.ended()
        assertEquals(TouchGate.Decision.IGNORE, gate.began(TrailTool.FINGER))
        assertEquals(TouchGate.Decision.BEGIN, gate.began(TrailTool.PENCIL))
        assertEquals(TouchGate.Decision.IGNORE, gate.began(TrailTool.PENCIL))
        // A session in which a stylus was already used starts that way.
        assertEquals(TouchGate.Decision.IGNORE, TouchGate(pencilSeen = true).began(TrailTool.FINGER))
    }

    // Time

    @Test
    fun `the sheet appears at the time of the frame that first drew it`() {
        val controller = controller(TrailInput.TAP)
        assertTrue(frames.running, "the frames run until the sheet has appeared")
        assertNull(controller.run.onset)
        controller.appear()
        assertEquals((clock + 4_000_000) / 1e9, controller.run.onset)
        assertFalse(frames.running)
        // Later drawings change nothing.
        pass(500)
        controller.drawn()
        assertEquals((clock - 500_000_000 + 4_000_000) / 1e9, controller.run.onset)
    }

    @Test
    fun `a frame time that is old gives way to the time now`() {
        val controller = controller(TrailInput.TAP)
        frames.frameNanos = clock - 2_000_000_000
        controller.drawn()
        assertEquals(now, controller.run.onset)
    }

    @Test
    fun `a sheet nobody touches ends at its time limit, and goes on two seconds later`() {
        assertNull(sheet.timeLimitSeconds, "a practice sheet has no limit")
        assertEquals(300.0, timed.timeLimitSeconds)
        val controller = controller(TrailInput.DRAW, sheet = timed)
        controller.appear()
        pass(299_000)
        assertFalse(controller.isOver)
        pass(1_100)
        assertTrue(controller.isOver)
        assertTrue(controller.run.timedOut)
        assertNull(finished)
        pass(1_900)
        assertNull(finished)
        pass(200)
        assertNotNull(finished)
        // Touches after the end do nothing.
        controller.down(0, TrailTool.FINGER, timed.targets[0].point, now)
        assertEquals(0, controller.run.nextIndex)
    }

    // Touching

    @Test
    fun `touching the circles in order finishes the sheet, and the next page comes a moment later`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        for (index in sheet.targets.indices) {
            pass(400)
            controller.down(index, TrailTool.FINGER, centre(index), now)
            controller.up(index, now + 0.05)
        }
        assertTrue(controller.run.isFinished)
        assertTrue(controller.isOver)
        assertEquals(6, controller.reached)
        assertEquals(6, feedback.reached)
        assertEquals(0, feedback.mistakes)
        assertEquals(6, updates.last())
        assertNull(finished)
        pass(699)
        assertNull(finished)
        pass(2)
        assertEquals(controller.run, finished)
        assertEquals(listOf(TrailTool.FINGER), controller.run.result.tools)
    }

    @Test
    fun `a wrong circle touched is shown as wrong for a moment`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(0), now)
        controller.up(0, now)
        val before = controller.version
        pass(300)
        controller.down(0, TrailTool.FINGER, centre(3), now)
        controller.up(0, now)
        assertEquals(3, controller.mistakeIndex)
        assertEquals(1, feedback.mistakes)
        assertEquals(1, controller.run.nextIndex)
        pass(699)
        assertEquals(3, controller.mistakeIndex)
        pass(2)
        assertNull(controller.mistakeIndex)
        assertTrue(controller.version > before, "the sheet is drawn again")
    }

    @Test
    fun `a second wrong circle keeps its own time on screen`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(3), now)
        controller.up(0, now)
        pass(500)
        controller.down(0, TrailTool.FINGER, centre(4), now)
        controller.up(0, now)
        pass(300) // the first one's time is up, the second one's is not
        assertEquals(4, controller.mistakeIndex)
        pass(401)
        assertNull(controller.mistakeIndex)
    }

    @Test
    fun `the right circle takes the red away at once`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(3), now)
        controller.up(0, now)
        controller.down(0, TrailTool.FINGER, centre(0), now + 0.1)
        assertNull(controller.mistakeIndex)
        assertEquals(1, controller.reached)
    }

    @Test
    fun `a second finger does nothing while the first is down`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(0), now)
        controller.down(1, TrailTool.FINGER, centre(1), now + 0.1)
        assertEquals(1, controller.run.nextIndex)
        controller.up(1, now + 0.2) // not the touch that counts
        controller.down(2, TrailTool.FINGER, centre(1), now + 0.3)
        assertEquals(1, controller.run.nextIndex)
        controller.up(0, now + 0.4)
        controller.down(3, TrailTool.FINGER, centre(1), now + 0.5)
        assertEquals(2, controller.run.nextIndex)
    }

    @Test
    fun `a screen reader can touch a circle, and that is saved as assistive`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        assertTrue(controller.activate(0))
        assertEquals(1, controller.run.nextIndex)
        assertEquals(TrailTool.ASSISTIVE, controller.run.taps.single().tool)
        assertFalse(controller(TrailInput.DRAW).activate(0), "a line cannot be drawn this way")
    }

    // Drawing

    @Test
    fun `one line through the circles in order finishes the sheet, with every sample the system gave`() {
        val controller = controller(TrailInput.DRAW)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(0), now)
        for (index in 1 until sheet.targets.size) {
            val from = centre(index - 1)
            val to = centre(index)
            // Two samples in one event: half way, and there.
            val half = SheetPoint((from.x + to.x) / 2, (from.y + to.y) / 2)
            controller.moved(0, listOf(SheetController.Sample(half, now + 0.1), SheetController.Sample(to, now + 0.2)))
            pass(200)
        }
        assertTrue(controller.run.isFinished, "reached ${controller.run.nextIndex} of ${sheet.targets.size}")
        assertEquals(1 + 2 * (sheet.targets.size - 1), controller.run.path.size)
        controller.up(0, now)
        pass(701)
        assertNotNull(finished)
    }

    @Test
    fun `a line that enters a wrong circle keeps it red until the line is back`() {
        val wrong = wrongFromFirst()
        val controller = controller(TrailInput.DRAW)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(0), now)
        controller.moved(0, listOf(SheetController.Sample(centre(wrong), now + 0.3)))
        assertNotNull(controller.mistakeIndex)
        assertTrue(controller.run.needsReturn)
        assertEquals(1, feedback.mistakes)
        pass(5_000)
        assertNotNull(controller.mistakeIndex, "drawing: no time limit on the red")
        controller.moved(0, listOf(SheetController.Sample(centre(0), now)))
        assertFalse(controller.run.needsReturn)
        assertNull(controller.mistakeIndex)
        assertEquals(1, controller.run.nextIndex)
    }

    @Test
    fun `moves of a touch that does not count are left out`() {
        val controller = controller(TrailInput.DRAW)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(0), now)
        controller.moved(7, listOf(SheetController.Sample(centre(1), now + 0.1)))
        assertEquals(1, controller.run.nextIndex)
        assertEquals(1, controller.run.path.size)
    }

    @Test
    fun `a stylus that lands after the hand ends the hand's stroke and starts its own`() {
        val controller = controller(TrailInput.DRAW)
        controller.appear()
        controller.down(0, TrailTool.FINGER, SheetPoint(0.5, 0.9), now) // the hand, away from the circles
        controller.down(1, TrailTool.PENCIL, centre(0), now + 0.05)
        assertEquals(1, pencils)
        assertEquals(1, controller.run.nextIndex)
        // The hand moves and lifts: neither counts.
        controller.moved(0, listOf(SheetController.Sample(SheetPoint(0.5, 0.8), now + 0.1)))
        controller.up(0, now + 0.2)
        controller.moved(1, listOf(SheetController.Sample(centre(1), now + 0.3)))
        assertEquals(2, controller.run.nextIndex)
        assertEquals(listOf(TrailTool.FINGER, TrailTool.PENCIL), controller.run.strokeTools)
        controller.up(1, now + 0.4)
        // From now on a finger is not taken.
        controller.down(2, TrailTool.FINGER, centre(1), now + 0.5)
        assertEquals(2, controller.run.strokeTools.size)
    }

    @Test
    fun `a touch the system takes away ends the stroke`() {
        val controller = controller(TrailInput.DRAW)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(0), now)
        controller.cancelled(now + 0.2)
        assertEquals(1, controller.run.liftsMs.size)
        controller.down(1, TrailTool.FINGER, centre(0), now + 0.4)
        assertEquals(2, controller.run.strokeTools.size)
    }

    @Test
    fun `a sheet that has gone does nothing more`() {
        val controller = controller(TrailInput.TAP)
        controller.appear()
        controller.down(0, TrailTool.FINGER, centre(3), now)
        controller.dispose()
        assertTrue(waiting.isEmpty(), "nothing is left waiting")
        controller.down(1, TrailTool.FINGER, centre(0), now)
        assertEquals(0, controller.run.nextIndex)
        // Nor does its time limit end it.
        val limited = controller(TrailInput.TAP, sheet = timed)
        limited.appear()
        limited.dispose()
        pass(301_000)
        assertFalse(limited.run.timedOut)
        assertNull(finished)
    }
}
