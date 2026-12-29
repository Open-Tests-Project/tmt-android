package com.zsimolabs.tmt.app

import com.zsimolabs.tmt.core.TrailDefinition
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSessionRecord
import com.zsimolabs.tmt.core.TrailTool
import java.nio.file.Files
import java.time.Instant
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionModelTest {
    private var uptime = 100.0

    private fun settings(input: TrailInput = TrailInput.DRAW, countdown: Boolean = true) =
        ResearchModel(Preferences(), Files.createTempDirectory("tmt-session").toFile()).also {
            it.input = input
            it.countdown = countdown
        }.settingsForNextSession(Random(3))

    private fun session(input: TrailInput = TrailInput.DRAW, countdown: Boolean = true, participant: String = " P01 ") = SessionModel(
        TrailDefinition.bundled(AppModel.SHORT_TEST), "en", participant, settings = settings(input, countdown),
        now = { Instant.parse("2026-12-24T10:00:00Z").plusMillis(((uptime - 100) * 1000).toLong()) }, uptime = { uptime },
    )

    /** The sheet that is showing, with its first circles touched. */
    private fun worked(session: SessionModel, circles: Int): TrailRun {
        val sheet = session.plan.sheets[(session.step as SessionModel.Step.Sheet).index]
        val run = TrailRun(sheet, TrailInput.TAP)
        run.appeared(uptime)
        for (target in sheet.targets.take(circles)) {
            uptime += 1
            run.tap(target.point, uptime, TrailTool.FINGER)
        }
        session.update(run)
        return run
    }

    @Test
    fun `a session goes from instructions to countdown to sheet, for a practice and a sheet of each part`() {
        val session = session()
        assertEquals(listOf("A" to true, "A" to false, "B" to true, "B" to false), session.plan.sheets.map { it.partId to it.isPractice })
        assertEquals(SessionModel.Step.Instructions(0), session.step)
        session.begin()
        assertEquals(SessionModel.Step.Countdown(0), session.step)
        session.begin() // only the instructions begin
        session.showSheet()
        assertEquals(SessionModel.Step.Sheet(0), session.step)
        session.complete(worked(session, 6))
        assertEquals(SessionModel.Step.Instructions(1), session.step)
        assertNull(session.finishedAt)
    }

    @Test
    fun `without a countdown the sheet follows the instructions`() {
        val session = session(countdown = false)
        session.begin()
        assertEquals(SessionModel.Step.Sheet(0), session.step)
    }

    @Test
    fun `how to answer and the example come before the first sheet of each part only`() {
        val drawing = session(TrailInput.DRAW)
        val first = drawing.page(0)
        assertEquals(drawing.texts.howToDraw, first.how)
        assertEquals(listOf("1", "2", "3"), first.example)
        assertTrue(first.isPractice)
        assertTrue("1, 2, 3" in first.text, first.text)
        assertNull(drawing.page(1).how)
        assertNull(drawing.page(1).example)
        assertEquals(listOf("1", "A", "2"), drawing.page(2).example)
        assertEquals(drawing.texts.howToTap, session(TrailInput.TAP).page(0).how)
    }

    @Test
    fun `a session that runs to its end is finished with every sheet, and saved with what the device said at its start`() {
        val session = finishedSession(" P01 ")
        assertEquals(SessionModel.Step.Finished, session.step)
        assertEquals(4, session.runs.size)
        session.sheetWidthDp = 360.0
        val record = session.record(testEnvironment, dpPerInch = 160.0)
        assertEquals("P01", record.participant)
        assertEquals("trail-making-short", record.test.id)
        assertEquals("Trail Making Test, short form", record.test.name)
        assertEquals(listOf("A", "B"), record.summary.parts.map { it.id })
        assertTrue(record.summary.parts.all { it.completed && it.mistakes == 0 })
        assertEquals(360.0, record.display.sheetWidthPoints)
        assertEquals(TrailSessionRecord.Display.DensityBasis.DEVICE_TYPE, record.display.densityBasis)
        // 360 dp at 160 dp to the inch are 2.25 inches; a circle is 0.19 of that.
        assertEquals(10.9, record.display.circleDiameterMm)
        assertEquals(411.0, record.environment.windowWidth)
        // Without a density the sizes in millimetres are left out, and so is the basis.
        assertNull(session.record(testEnvironment).display.densityBasis)
        assertNull(session.record(testEnvironment).display.circleDiameterMm)
    }

    @Test
    fun `the words above the sheet follow the run`() {
        val session = session(TrailInput.DRAW, countdown = false)
        session.begin()
        val sheet = session.plan.sheets[0]
        val run = TrailRun(sheet, TrailInput.DRAW)
        run.appeared(uptime)
        run.strokeBegan(sheet.targets[0].point, uptime + 1, TrailTool.FINGER)
        run.strokeEnded(uptime + 1.5)
        session.update(run)
        assertNull(session.returnLabel)
        // The finger comes down again far from where it was lifted: the line has to go back to circle 1.
        run.strokeBegan(sheet.targets.last().point, uptime + 2, TrailTool.FINGER)
        session.update(run)
        assertEquals("1", session.returnLabel)
        run.strokeEnded(uptime + 2.5)
        session.update(run)
        assertNull(session.returnLabel)
        assertFalse(session.timeIsUp)
        // The words go with the sheet.
        run.strokeBegan(sheet.targets.last().point, uptime + 3, TrailTool.FINGER)
        session.update(run)
        session.complete(run)
        assertNull(session.returnLabel)
    }

    @Test
    fun `stopping before the first sheet leaves nothing to save`() {
        val session = session()
        session.stop()
        assertEquals(SessionModel.Step.Finished, session.step)
        assertFalse(session.hasData)
        assertNotNull(session.finishedAt)
    }

    @Test
    fun `a sheet that was being worked on is kept when the test is stopped, without the question that stopped it`() {
        val session = session(countdown = false)
        session.begin()
        worked(session, 3)
        // The question is asked and answered with "no": that is an interruption of the sheet.
        uptime += 1
        session.interruptionBegan(TrailRun.Interruption.Kind.STOP_QUESTION)
        uptime += 2
        session.interruptionEnded(TrailRun.Interruption.Kind.STOP_QUESTION)
        // Asked again, and this time the answer is "yes": that is how the session ended.
        uptime += 1
        session.interruptionBegan(TrailRun.Interruption.Kind.STOP_QUESTION)
        uptime += 2
        session.stop()
        session.interruptionEnded(TrailRun.Interruption.Kind.STOP_QUESTION)
        assertTrue(session.hasData)
        val kept = session.runs.single()
        assertEquals(3, kept.nextIndex)
        assertFalse(kept.isFinished)
        assertEquals(listOf(TrailRun.Interruption(TrailRun.Interruption.Kind.STOP_QUESTION, 4000.0, 6000.0)), kept.interruptions)
        val record = session.record(testEnvironment)
        assertEquals(1, record.sheets.size)
        assertEquals(1, record.sheets[0].result.interruptions)
    }

    @Test
    fun `the question closed by the screen before the stop is taken out all the same`() {
        val session = session(countdown = false)
        session.begin()
        worked(session, 2)
        session.interruptionBegan(TrailRun.Interruption.Kind.STOP_QUESTION)
        uptime += 2
        session.interruptionEnded(TrailRun.Interruption.Kind.STOP_QUESTION)
        session.stop()
        assertTrue(session.runs.single().interruptions.isEmpty())
    }

    @Test
    fun `the app going out of sight is saved with the sheet, and one still going on ends with the sheet`() {
        val session = session(countdown = false)
        session.begin()
        val run = worked(session, 2)
        uptime += 1
        session.interruptionBegan(TrailRun.Interruption.Kind.APP_INACTIVE)
        session.interruptionBegan(TrailRun.Interruption.Kind.APP_INACTIVE) // said twice, counted once
        uptime += 5
        session.interruptionEnded(TrailRun.Interruption.Kind.APP_INACTIVE)
        val sheet = run.sheet
        for (target in sheet.targets.drop(2)) {
            uptime += 1
            run.tap(target.point, uptime, TrailTool.FINGER)
        }
        assertTrue(run.isFinished)
        session.complete(run)
        assertEquals(listOf(TrailRun.Interruption(TrailRun.Interruption.Kind.APP_INACTIVE, 3000.0, 8000.0)), session.runs.single().interruptions)
        // Between sheets no clock runs: nothing is noted.
        session.interruptionBegan(TrailRun.Interruption.Kind.APP_INACTIVE)
        session.interruptionEnded(TrailRun.Interruption.Kind.APP_INACTIVE)
        session.begin()
        session.complete(worked(session, session.plan.sheets[1].targets.size))
        assertTrue(session.runs[1].interruptions.isEmpty())
    }
}
