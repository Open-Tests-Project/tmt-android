package com.zsimolabs.tmt.core

import com.zsimolabs.tmt.core.TrailRun.Interruption
import com.zsimolabs.tmt.core.TrailRun.Interruption.Kind.APP_INACTIVE
import com.zsimolabs.tmt.core.TrailRun.Interruption.Kind.STOP_QUESTION
import com.zsimolabs.tmt.core.TrailRun.Outcome
import com.zsimolabs.tmt.core.TrailRun.Outcome.Detached
import com.zsimolabs.tmt.core.TrailRun.Outcome.Finished
import com.zsimolabs.tmt.core.TrailRun.Outcome.None
import com.zsimolabs.tmt.core.TrailRun.Outcome.Reached
import com.zsimolabs.tmt.core.TrailRun.Outcome.TimeRanOut
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How touches are judged: the rules of `SPEC.md`, "What a touch means". */
class RunTest {
    private fun wrong(index: Int): Outcome = Outcome.Mistake(index)
    private fun none() = emptyList<Outcome>()
    private fun near(expected: Double, found: Double, within: Double) =
        assertTrue(Math.abs(found - expected) < within, "expected about $expected, found $found")

    // region Tapping

    @Test
    fun tappingTheCirclesInOrderFinishesTheSheet() {
        val run = square()
        run.appeared(100.0)
        assertEquals(Reached(0), run.tap(run.centre(0), 101.5))
        assertEquals(1, run.nextIndex)
        assertEquals(Reached(1), run.tap(at(0.83, 0.22), 102.0))   // inside, off centre
        assertEquals(Reached(2), run.tap(run.centre(2), 103.0))
        assertEquals(Reached(3), run.tap(run.centre(3), 104.0))
        assertFalse(run.isFinished)
        assertEquals(Finished, run.tap(run.centre(4), 105.25))
        assertTrue(run.isFinished)
        assertEquals(listOf(1500.0, 2000.0, 3000.0, 4000.0, 5250.0), run.reachedMs)

        val result = run.result
        assertTrue(result.completed)
        assertEquals(5250.0, result.totalMs)
        assertEquals(1500.0, result.firstTargetMs)
        assertEquals(3750.0, result.fromFirstMs)
        assertTrue(result.mistakes == 0 && result.misses == 0 && result.lifts == 0)
        assertNull(result.pathLength)
        near(0.6 * 3 + Math.sqrt(0.18), result.trailLength, 1e-12)

        // Nothing counts after the end.
        assertEquals(None, run.tap(run.centre(0), 106.0))
        assertEquals(5, run.taps.size)
    }

    @Test
    fun aTapOutOfTurnIsAMistakeAndCostsOnlyTime() {
        val run = square()
        run.appeared(0.0)
        assertEquals(Reached(0), run.tap(run.centre(0), 1.0))
        assertEquals(wrong(2), run.tap(run.centre(2), 2.0))
        assertEquals(1, run.nextIndex)
        assertEquals(Reached(1), run.tap(run.centre(1), 3.0))
        assertEquals(listOf(TrailRun.Mistake(2000.0, 2, 1)), run.mistakes)
        // A circle already reached, and the empty sheet, change nothing.
        assertEquals(None, run.tap(run.centre(0), 3.5))
        assertEquals(None, run.tap(at(0.5, 0.2), 4.0))
        assertEquals(1, run.mistakes.size)
        assertEquals(1, run.result.misses)
        assertFalse(run.result.completed)
        assertNull(run.result.totalMs)
        assertEquals(listOf(0, 2, 1, 0, null), run.taps.map { it.target })
    }

    @Test
    fun aCircleIsHitUpToItsEdge() {
        val run = square()
        assertEquals(0, run.sheet.target(at(0.25, 0.2)))
        assertNull(run.sheet.target(at(0.2501, 0.2)))
        assertEquals(4, run.sheet.target(at(0.5, 0.5)))
    }

    @Test
    fun drawingInputIgnoresTapsAndTheOtherWayRound() {
        val drawing = square(TrailInput.DRAW)
        assertEquals(None, drawing.tap(drawing.centre(0), 1.0))
        val tapping = square()
        assertEquals(None, tapping.strokeBegan(tapping.centre(0), 1.0))
        assertEquals(none(), tapping.strokeMoved(tapping.centre(1), 2.0))
        assertTrue(tapping.nextIndex == 0 && drawing.nextIndex == 0)
    }

    // endregion

    // region Drawing

    @Test
    fun oneLineThroughAllCirclesFinishesTheSheet() {
        val run = square(TrailInput.DRAW)
        run.appeared(10.0)
        assertEquals(Reached(0), run.strokeBegan(run.centre(0), 11.0))
        assertEquals(none(), run.strokeMoved(at(0.5, 0.2), 11.5))
        assertEquals(listOf(Reached(1)), run.strokeMoved(run.centre(1), 12.0))
        assertEquals(listOf(Reached(2)), run.strokeMoved(run.centre(2), 13.0))
        assertEquals(listOf(Reached(3)), run.strokeMoved(run.centre(3), 14.0))
        assertEquals(listOf(Finished), run.strokeMoved(run.centre(4), 15.0))
        run.strokeEnded(15.2)

        // A circle is reached when the line enters it, between two samples:
        // from (0.5, 0.2) at 11.5 s to the centre at 12 s, the edge is met
        // 5/6 of the way.
        near(1500 + 500 * (0.25 / 0.3), run.reachedMs[1], 0.06)
        assertEquals(1000.0, run.reachedMs[0])
        val result = run.result
        assertTrue(result.completed && result.mistakes == 0 && result.lifts == 0)
        near(result.trailLength, result.pathLength!!, 1e-12)
        assertTrue(run.path.size == 6 && run.path.all { it.stroke == 1 })
    }

    @Test
    fun aFastLineThroughTwoCirclesReachesBothInOrder() {
        val run = square(TrailInput.DRAW)
        run.appeared(0.0)
        assertEquals(None, run.strokeBegan(at(0.05, 0.2), 1.0))
        // One sample to the far side: it passes circle 1 and then circle 2.
        assertEquals(listOf(Reached(0), Reached(1)), run.strokeMoved(at(0.95, 0.2), 2.0))
        assertTrue(run.reachedMs[0] < run.reachedMs[1])
    }

    @Test
    fun enteringACircleOutOfTurnMeansGoingBack() {
        val run = square(TrailInput.DRAW)
        run.appeared(0.0)
        assertEquals(Reached(0), run.strokeBegan(run.centre(0), 1.0))
        // Straight to circle 5 in the middle, which is not due.
        assertEquals(listOf(wrong(4)), run.strokeMoved(run.centre(4), 2.0))
        assertTrue(run.needsReturn)
        // Going on to circle 2 from there does not count.
        assertEquals(none(), run.strokeMoved(run.centre(1), 3.0))
        assertEquals(1, run.nextIndex)
        // Back to circle 1, then to circle 2: now it does.
        assertEquals(none(), run.strokeMoved(run.centre(0), 4.0))
        assertFalse(run.needsReturn)
        assertEquals(listOf(Reached(1)), run.strokeMoved(run.centre(1), 5.0))
        assertEquals(1, run.mistakes.size)
        assertTrue(run.mistakes[0].target == 4 && run.mistakes[0].expected == 1)
    }

    @Test
    fun afterAMistakeLiftingDoesNotHelp() {
        val run = square(TrailInput.DRAW)
        run.appeared(0.0)
        run.strokeBegan(run.centre(0), 1.0)
        assertEquals(listOf(wrong(4)), run.strokeMoved(run.centre(4), 2.0))
        run.strokeEnded(2.1)
        assertTrue(run.needsReturn)   // also while the finger is up
        // A new stroke where the finger was lifted is not attached to the trail.
        assertEquals(Detached, run.strokeBegan(run.centre(4), 3.0))
        assertEquals(none(), run.strokeMoved(run.centre(1), 4.0))
        run.strokeEnded(4.1)
        // A new stroke from the last correct circle is.
        assertEquals(None, run.strokeBegan(run.centre(0), 5.0))
        assertFalse(run.needsReturn)
        assertEquals(listOf(Reached(1)), run.strokeMoved(run.centre(1), 6.0))
        assertEquals(listOf(2100.0, 4100.0), run.liftsMs)
    }

    @Test
    fun theFingerMayBeLiftedAndTheLineGoesOnFromThere() {
        val run = square(TrailInput.DRAW)
        run.appeared(0.0)
        run.strokeBegan(run.centre(0), 1.0)
        run.strokeMoved(at(0.5, 0.2), 2.0)
        run.strokeEnded(2.5)
        // Within one circle diameter of where it was lifted.
        assertEquals(None, run.strokeBegan(at(0.55, 0.26), 3.0))
        assertEquals(listOf(Reached(1)), run.strokeMoved(run.centre(1), 4.0))
        run.strokeEnded(4.5)
        // Too far from where it was lifted, and not in the last correct circle.
        assertEquals(Detached, run.strokeBegan(at(0.8, 0.5), 5.0))
        assertTrue(run.needsReturn)
        assertEquals(none(), run.strokeMoved(run.centre(2), 6.0))
        // The same stroke comes back through circle 2 (the last correct one) and goes on.
        assertEquals(none(), run.strokeMoved(run.centre(1), 7.0))
        assertEquals(listOf(Reached(2)), run.strokeMoved(run.centre(2), 8.0))
        assertEquals(2, run.result.lifts)
        assertEquals(3, run.path.maxOf { it.stroke })
        // The drawn length counts every stroke, not the gaps between strokes.
        near(0.3 + Math.sqrt(0.0625 + 0.0036) + 0.3 + 0.6 + 0.6, run.result.pathLength!!, 1e-9)
    }

    @Test
    fun beforeTheFirstCircleAStrokeMayStartAnywhere() {
        val run = square(TrailInput.DRAW)
        run.appeared(0.0)
        // A first touch that is lifted again before any circle.
        assertEquals(None, run.strokeBegan(at(0.5, 0.8), 0.4))
        run.strokeEnded(0.6)
        assertEquals(None, run.strokeBegan(at(0.5, 0.9), 1.0))
        // Entering circle 4 first is a mistake, but there is nowhere to go back to.
        assertEquals(listOf(wrong(3)), run.strokeMoved(run.centre(3), 2.0))
        assertFalse(run.needsReturn)
        assertEquals(listOf(Reached(0)), run.strokeMoved(run.centre(0), 3.0))
        run.strokeEnded(3.1)
        assertTrue(run.mistakes.size == 1 && run.mistakes[0].target == 3 && run.mistakes[0].expected == 0)
        // The line met the circle's edge 0.05 before the end of a move of length √0.1.
        near(1000 + 1000 * (1 - 0.05 / Math.sqrt(0.1)), run.mistakes[0].ms, 0.06)
        // A lift before the first circle is not counted; this one came after it.
        assertEquals(listOf(3100.0), run.liftsMs)
    }

    @Test
    fun theGeometryOfEnteringACircle() {
        val centre = at(0.5, 0.5)
        near(0.75, TrailRun.entry(centre, 0.1, at(0.1, 0.5), at(0.5, 0.5))!!, 1e-12)
        assertNull(TrailRun.entry(centre, 0.1, at(0.1, 0.5), at(0.3, 0.5)))   // stops short
        assertNull(TrailRun.entry(centre, 0.1, at(0.1, 0.7), at(0.9, 0.7)))   // passes by
        assertNull(TrailRun.entry(centre, 0.1, at(0.5, 0.5), at(0.9, 0.5)))   // starts inside
        assertNull(TrailRun.entry(centre, 0.1, at(0.7, 0.5), at(0.9, 0.5)))   // moves away
        assertNull(TrailRun.entry(centre, 0.1, at(0.3, 0.3), at(0.3, 0.3)))   // no movement
    }

    // endregion

    // region The margin

    @Test
    fun aTouchJustOutsideTheCircleThatIsDueReachesIt() {
        // A margin of 0.2 of the diameter: the circle of radius 0.05 is reached up to 0.07.
        val run = square(reachMargin = 0.2)
        run.appeared(0.0)
        assertEquals(Reached(0), run.tap(at(0.269, 0.2), 1.0))
        assertEquals(0, run.taps[0].target)
        // Outside the margin: a touch on the empty sheet.
        assertEquals(None, run.tap(at(0.729, 0.2), 2.0))
        assertNull(run.taps[1].target)
        // The margin belongs only to the circle that is due: next to a
        // circle further along the trail it is no mistake, and next to one
        // already reached it is nothing.
        assertEquals(None, run.tap(at(0.8, 0.735), 3.0))
        assertEquals(None, run.tap(at(0.2, 0.265), 4.0))
        assertTrue(run.mistakes.isEmpty() && run.result.misses == 3)
        // A mistake needs the wrong circle itself.
        assertEquals(wrong(2), run.tap(at(0.8, 0.752), 5.0))
        assertEquals(Reached(1), run.tap(at(0.735, 0.2), 6.0))
    }

    @Test
    fun aLineIsMetAtTheMarginOfTheCircleThatIsDue() {
        val run = square(TrailInput.DRAW, reachMargin = 0.2)
        run.appeared(0.0)
        assertEquals(Reached(0), run.strokeBegan(run.centre(0), 1.0))
        // From the centre of circle 1 towards circle 2, stopping short of
        // its edge (0.75) but inside its margin (0.73): reached, where the
        // margin begins.
        assertEquals(listOf(Reached(1)), run.strokeMoved(at(0.74, 0.2), 2.0))
        near(1000 + 1000 * (0.53 / 0.54), run.reachedMs[1], 0.06)
        // The next sample starts inside the margin of circle 2, which is
        // now the one to come back to: nothing happens, and the line goes
        // on to circle 3.
        assertEquals(none(), run.strokeMoved(at(0.8, 0.5), 3.0))
        // Passing through the margin of circle 5, which is not due, is no mistake…
        assertEquals(none(), run.strokeMoved(at(0.565, 0.5), 4.0))
        assertTrue(run.mistakes.isEmpty() && !run.needsReturn)
        // …entering it is, and then the margin of circle 2 is enough to be back.
        assertEquals(listOf(wrong(4)), run.strokeMoved(at(0.54, 0.5), 5.0))
        assertTrue(run.needsReturn)
        assertEquals(none(), run.strokeMoved(at(0.8, 0.265), 6.0))
        assertFalse(run.needsReturn)
        assertEquals(listOf(Reached(2)), run.strokeMoved(at(0.8, 0.735), 7.0))
    }

    @Test
    fun oneFastMoveMeetsTwoCirclesAtTheirMargins() {
        val run = square(TrailInput.DRAW, reachMargin = 0.2)
        run.appeared(0.0)
        assertEquals(None, run.strokeBegan(at(0.05, 0.2), 1.0))
        // One sample that ends in the margin of circle 2 without entering it.
        assertEquals(listOf(Reached(0), Reached(1)), run.strokeMoved(at(0.74, 0.2), 2.0))
        near(1000 + 1000 * (0.08 / 0.69), run.reachedMs[0], 0.06)
        near(1000 + 1000 * (0.68 / 0.69), run.reachedMs[1], 0.06)
    }

    @Test
    fun aStrokeMayStartInTheMarginOfTheLastCorrectCircle() {
        val run = square(TrailInput.DRAW, reachMargin = 0.2)
        run.appeared(0.0)
        run.strokeBegan(run.centre(0), 1.0)
        run.strokeMoved(at(0.5, 0.2), 2.0)
        run.strokeEnded(2.1)
        assertEquals(None, run.strokeBegan(at(0.2, 0.135), 3.0))   // in the margin of circle 1
        assertFalse(run.needsReturn)
        run.strokeEnded(3.1)
        // Outside it, and more than a diameter from where the line was lifted.
        assertEquals(Detached, run.strokeBegan(at(0.2, 0.28), 4.0))
    }

    // endregion

    // region The time limit

    @Test
    fun aSheetEndsWhenItsTimeIsUp() {
        val run = square(timeLimit = 10.0)
        run.appeared(100.0)
        assertEquals(Reached(0), run.tap(run.centre(0), 101.0))
        assertEquals(Reached(1), run.tap(run.centre(1), 109.999))
        // A touch at the limit or after it ends the sheet and does not count.
        assertEquals(TimeRanOut, run.tap(run.centre(2), 110.0))
        assertTrue(run.timedOut && run.isOver && !run.isFinished)
        assertEquals(None, run.tap(run.centre(2), 111.0))
        assertEquals(2, run.taps.size)
        val result = run.result
        assertTrue(!result.completed && result.timedOut && result.reached == 2)
        assertNull(result.totalMs)   // never the limit in place of a time
        assertFalse(run.timeRanOut())   // already over
    }

    @Test
    fun theAppsClockEndsASheetNobodyIsTouching() {
        val run = square(TrailInput.DRAW, timeLimit = 10.0)
        run.appeared(0.0)
        assertEquals(Reached(0), run.strokeBegan(run.centre(0), 1.0))
        assertEquals(none(), run.strokeMoved(at(0.5, 0.2), 2.0))
        assertTrue(run.timeRanOut())
        assertTrue(run.timedOut && !run.needsReturn)
        // The finger is still down: what it does now changes nothing.
        assertEquals(none(), run.strokeMoved(run.centre(1), 10.5))
        run.strokeEnded(11.0)
        assertEquals(None, run.strokeBegan(run.centre(1), 12.0))
        assertTrue(run.nextIndex == 1 && run.path.size == 2 && run.liftsMs.isEmpty())
    }

    @Test
    fun aLineThatIsStillMovingAtTheLimitStops() {
        val run = square(TrailInput.DRAW, timeLimit = 10.0)
        run.appeared(0.0)
        run.strokeBegan(run.centre(0), 9.0)
        assertEquals(listOf(TimeRanOut), run.strokeMoved(run.centre(1), 10.2))
        assertTrue(run.result.reached == 1 && run.path.size == 1)
    }

    @Test
    fun aFinishedSheetDoesNotRunOutOfTime() {
        val run = square(timeLimit = 10.0)
        run.appeared(0.0)
        for (index in 0 until 5) run.tap(run.centre(index), (index + 1).toDouble())
        assertTrue(run.isFinished)
        assertFalse(run.timeRanOut())
        assertTrue(!run.timedOut && run.result.completed && run.result.reached == 5)
    }

    // endregion

    // region The tool

    @Test
    fun whatTouchedTheScreenIsKept() {
        val tapping = square()
        tapping.appeared(0.0)
        tapping.tap(tapping.centre(0), 1.0, TrailTool.PENCIL)
        tapping.tap(at(0.5, 0.9), 2.0)
        tapping.tap(tapping.centre(1), 3.0, TrailTool.PENCIL)
        assertEquals(listOf(TrailTool.PENCIL, TrailTool.FINGER, TrailTool.PENCIL), tapping.taps.map { it.tool })
        assertEquals(listOf(TrailTool.PENCIL, TrailTool.FINGER), tapping.result.tools)

        val drawing = square(TrailInput.DRAW)
        drawing.appeared(0.0)
        drawing.strokeBegan(at(0.5, 0.9), 1.0)   // the hand, resting
        drawing.strokeEnded(1.2)
        drawing.strokeBegan(drawing.centre(0), 2.0, TrailTool.PENCIL)
        drawing.strokeMoved(drawing.centre(1), 3.0)
        assertEquals(listOf(TrailTool.FINGER, TrailTool.PENCIL), drawing.strokeTools)
        assertEquals(listOf(TrailTool.FINGER, TrailTool.PENCIL), drawing.result.tools)
        assertTrue(square().result.tools.isEmpty())
    }

    @Test
    fun aLineStraightAlongAGeneratedTrailMakesNoMistakes() {
        // The generator promises that a straight line from one circle to
        // the next touches no other circle. The engine and the generator
        // must agree on that.
        val definition = standard()
        for (seed in 0L until 25) {
            for (sheet in TrailPlan.create(definition, "en", seed).sheets) {
                val run = TrailRun(sheet, TrailInput.DRAW)
                run.appeared(0.0)
                run.strokeBegan(sheet.targets[0].point, 0.5)
                for ((index, target) in sheet.targets.withIndex().drop(1)) run.strokeMoved(target.point, 0.5 + index)
                assertTrue(run.isFinished)
                assertTrue(run.mistakes.isEmpty(), "seed $seed sheet ${sheet.sheetIndex}")
            }
        }
    }

    @Test
    fun aCopyOfARunGoesItsOwnWay() {
        val run = square(TrailInput.DRAW)
        run.appeared(0.0)
        run.strokeBegan(run.centre(0), 1.0)
        val other = run.copy()
        assertEquals(listOf(wrong(4)), other.strokeMoved(other.centre(4), 2.0))
        assertTrue(other.needsReturn && !run.needsReturn)
        assertTrue(run.mistakes.isEmpty() && run.path.size == 1 && other.path.size == 2)
        // The one it was taken from goes on as if the other had never been.
        assertEquals(listOf(Reached(1)), run.strokeMoved(run.centre(1), 2.0))
        assertEquals(1, other.nextIndex)
    }

    // endregion

    // region Interruptions

    @Test
    fun anInterruptionIsSavedAndTheClockRunsOn() {
        val run = square()
        run.appeared(100.0)
        assertEquals(Reached(0), run.tap(run.centre(0), 101.0))
        run.interrupted(STOP_QUESTION, 102.0, 103.5)
        for (index in 1..4) run.tap(run.centre(index), 104.0 + index)
        assertTrue(run.isFinished)
        assertEquals(listOf(Interruption(STOP_QUESTION, 2000.0, 3500.0)), run.interruptions)
        val result = run.result
        assertTrue(result.interruptions == 1 && result.interruptedMs == 1500.0)
        assertEquals(8000.0, result.totalMs)   // nothing is taken out of the time
    }

    @Test
    fun timeThatTwoInterruptionsShareIsCountedOnce() {
        val run = square()
        run.appeared(0.0)
        run.interrupted(STOP_QUESTION, 30.0, 33.2)
        run.interrupted(APP_INACTIVE, 32.0, 41.0)
        run.interrupted(APP_INACTIVE, 50.0, 50.5)
        run.interrupted(STOP_QUESTION, 35.0, 36.0)   // inside the second
        assertTrue(run.result.interruptions == 4 && run.result.interruptedMs == 11500.0)
        assertEquals(0.0, square().result.interruptedMs)
    }

    @Test
    fun onlyWhatLiesInsideTheSheetsTimeIsKept() {
        // Before the sheet appeared nothing can interrupt it.
        val early = square()
        early.interrupted(APP_INACTIVE, 1.0, 2.0)
        assertTrue(early.interruptions.isEmpty())
        early.appeared(10.0)
        early.interrupted(APP_INACTIVE, 9.0, 12.0)
        early.interrupted(APP_INACTIVE, 15.0, 15.0)
        early.interrupted(APP_INACTIVE, 16.0, 14.0)
        assertEquals(listOf(Interruption(APP_INACTIVE, 0.0, 2000.0)), early.interruptions)

        // The time ran out during an interruption: it ends with the sheet's time.
        val late = square(timeLimit = 10.0)
        late.appeared(100.0)
        assertTrue(late.timeRanOut())
        late.interrupted(APP_INACTIVE, 104.0, 130.0)
        late.interrupted(STOP_QUESTION, 111.0, 112.0)   // after the sheet was over
        assertEquals(listOf(Interruption(APP_INACTIVE, 4000.0, 10000.0)), late.interruptions)

        // The same after the last circle.
        val done = square()
        done.appeared(0.0)
        for (index in 0..4) done.tap(done.centre(index), (index + 1).toDouble())
        done.interrupted(STOP_QUESTION, 4.5, 6.0)
        done.interrupted(STOP_QUESTION, 5.2, 6.0)
        assertEquals(listOf(Interruption(STOP_QUESTION, 4500.0, 5000.0)), done.interruptions)
    }

    // endregion
}
