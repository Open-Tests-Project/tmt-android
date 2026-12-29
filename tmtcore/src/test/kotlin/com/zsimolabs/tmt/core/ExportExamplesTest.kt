package com.zsimolabs.tmt.core

import com.zsimolabs.tmt.core.TrailRun.Interruption
import com.zsimolabs.tmt.core.TrailRun.Outcome
import com.zsimolabs.tmt.core.TrailSessionRecord.Display
import com.zsimolabs.tmt.core.TrailSessionRecord.Settings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.io.File
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The shared examples of the export: four saved sessions
 * (`trail-making/export/sessions.json` in the shared repository) and the
 * two tables every app must write from them, byte for byte
 * (`sessions.csv`, `targets.csv`). The sessions were made on iOS by the
 * touches scripted below, so these tests also hold this engine to what the
 * examples say it records: the same touches must give the same sessions,
 * to the last digit.
 *
 * To write the three files as this core makes them:
 *     TMT_WRITE_EXAMPLES=/some/folder ./gradlew test
 */
class ExportExamplesTest {
    private fun at(seconds: Double) = moment(1_800_000_000 + seconds)

    /**
     * [window] is the size of the app's window, when the session says it; then [textScale] is the text size setting.
     * [measurementVersion] is the app's measurement version, for the sessions that have one.
     */
    private fun environment(
        model: String, system: String, hz: Double?, window: Pair<Double, Double>? = null, textScale: Double? = null,
        measurementVersion: Int? = null,
    ) = RunEnvironment(
        app = "tmt", appVersion = "1.0", appBuild = "1", measurementVersion = measurementVersion,
        deviceModel = model, system = system,
        systemVersion = "27.0", displayHz = hz, onsetClock = "frame", responseClock = "touch",
        windowWidth = window?.first, windowHeight = window?.second, textScale = textScale,
    )

    /** Taps every circle of a sheet in order, [step] seconds apart, from [onset]. */
    private fun tapped(sheet: TrailSheet, onset: Double, step: Double, upTo: Int? = null): TrailRun {
        val run = TrailRun(sheet, TrailInput.TAP)
        run.appeared(onset)
        for ((index, target) in sheet.targets.take(upTo ?: sheet.targets.size).withIndex()) {
            run.tap(target.point, onset + step * (index + 1).toDouble())
        }
        return run
    }

    /**
     * P01: the 25-circle test, tapped with a finger on a tablet. In part B
     * one touch lands on no circle and one on a circle out of turn, and the
     * sheet is interrupted twice: the question about stopping is answered
     * with "no" (30.0 to 33.2 s), and before it is answered a system
     * message takes the app from the front (32.0 to 41.0 s). Together they
     * last 11 s. The session lasted 265.650 s, which the sessions table
     * writes as 265.7.
     */
    private fun tappedOnATablet(): TrailSessionRecord {
        val definition = TrailDefinition.bundled("trail-making")
        val runs = TrailPlan.create(definition, "en", 2026).sheets.map { sheet ->
            if (sheet.partId != "B" || sheet.isPractice) return@map tapped(sheet, 10.0, if (sheet.partId == "A") 1.25 else 2.0)
            val run = TrailRun(sheet, TrailInput.TAP)
            run.appeared(10.0)
            var time = 10.0
            for ((index, target) in sheet.targets.withIndex()) {
                if (index == 4) {
                    time += 0.75
                    // Just outside the due circle's margin: on no circle.
                    val beside = SheetPoint(target.x + sheet.reachRadius * 1.25, target.y)
                    check(sheet.target(beside) == null && !sheet.reaches(beside, index))
                    check(run.tap(beside, time) == Outcome.None)
                }
                if (index == 9) {
                    time += 1.25
                    check(run.tap(sheet.targets[12].point, time) == Outcome.Mistake(12))
                }
                time += if (index == 11) 14.0 else 2.5
                run.tap(target.point, time)
            }
            run.interrupted(Interruption.Kind.STOP_QUESTION, 10 + 30.0, 10 + 33.2)
            run.interrupted(Interruption.Kind.APP_INACTIVE, 10 + 32.0, 10 + 41.0)
            run
        }
        return TrailSessionRecord.of(
            runs = runs, participant = "P01", startedAt = at(0.0), finishedAt = at(265.650),
            test = TrailSessionRecord.Test(definition.id, definition.version, definition.displayName("en"), "en"),
            settings = Settings(
                input = TrailInput.TAP, seed = 2026, seedFixed = true, marksReached = true, soundOnMistake = false,
                soundOnReached = false, vibrationOnMistake = false, resultShown = false, countdownSeconds = 3,
            ),
            display = Display.of(700.0, 0.1, 0.75, 132.0, Display.DensityBasis.DEVICE_TYPE),
            environment = environment("iPad16,3", "iPadOS", 120.0, window = 834.0 to 1210.0, textScale = 1.0, measurementVersion = 1),
            id = UUID.fromString("00000000-0000-4000-8000-000000000001"),
            handUsed = TrailSessionRecord.Hand.LEFT, writingHand = TrailSessionRecord.WritingHand.RIGHT,
            timePoint = "before",
        )
    }

    /**
     * Draws a line from where it is to each of these circles in turn, one
     * move each, [step] seconds apart, and requires each move to reach its
     * circle. Gives the time of the last move.
     */
    private fun draw(run: TrailRun, indices: IntRange, from: Double, step: Double): Double {
        var time = from
        for (index in indices) {
            time += step
            val outcomes = run.strokeMoved(run.sheet.targets[index].point, time)
            check(outcomes == listOf(if (index == run.sheet.targets.size - 1) Outcome.Finished else Outcome.Reached(index)))
        }
        return time
    }

    /**
     * K-07, "pilot": the 25-circle test in Italian, drawn. Part A: the
     * finger is lifted after the tenth circle and an Apple Pencil goes on.
     * Part B: the line enters a wrong circle, comes back and goes on; after
     * fifteen circles a call takes the app from the front, and the five
     * minutes end during it. The interruption is kept up to the end of the
     * sheet's time. Its time point is "after"; the session is from before
     * the apps saved their measurement version.
     */
    private fun drawnUntilTheTimeRanOut(): TrailSessionRecord {
        val definition = TrailDefinition.bundled("trail-making")
        val runs = TrailPlan.create(definition, "it", 77).sheets.map { sheet ->
            val run = TrailRun(sheet, TrailInput.DRAW)
            run.appeared(20.0)
            var time = 21.5
            val last = sheet.targets.size - 1
            check(run.strokeBegan(sheet.targets[0].point, time) == Outcome.Reached(0))
            if (sheet.isPractice) {
                time = draw(run, 1..last, time, 0.9)
                run.strokeEnded(time + 0.1)
            } else if (sheet.partId == "A") {
                time = draw(run, 1..9, time, 1.1)
                run.strokeEnded(time + 0.2)
                time += 1.6
                check(run.strokeBegan(sheet.targets[9].point, time, TrailTool.PENCIL) == Outcome.None)
                time = draw(run, 10..last, time, 1.1)
                run.strokeEnded(time + 0.1)
            } else {
                time = draw(run, 1..5, time, 2.4)
                // A straight line to a later circle that meets no other on its way.
                val wrong = (7..last).first { index ->
                    run.copy().strokeMoved(sheet.targets[index].point, time + 1) == listOf(Outcome.Mistake(index))
                }
                time += 1
                check(run.strokeMoved(sheet.targets[wrong].point, time) == listOf(Outcome.Mistake(wrong)))
                check(run.needsReturn)
                time += 1.3
                check(run.strokeMoved(sheet.targets[5].point, time).isEmpty() && !run.needsReturn)
                time = draw(run, 6..14, time, 2.4)
                run.strokeEnded(time + 0.3)
                check(time + 0.3 < 20 + 41 && run.timeRanOut())
                run.interrupted(Interruption.Kind.APP_INACTIVE, 20 + 41.0, 20 + 330.0)
            }
            run
        }
        return TrailSessionRecord.of(
            runs = runs, participant = "K-07, \"pilot\"", startedAt = at(5400.25), finishedAt = at(5400.25 + 412),
            test = TrailSessionRecord.Test(definition.id, definition.version, definition.displayName("it"), "it"),
            settings = Settings(
                input = TrailInput.DRAW, seed = 77, seedFixed = false, marksReached = true, soundOnMistake = true,
                soundOnReached = false, vibrationOnMistake = true, resultShown = true, countdownSeconds = 3,
            ),
            // 620.45 is there for the rounding: a computer holds a little
            // less than it, and the tables write it from its short text,
            // half to the even digit, as 620.4. C would write 620.5.
            display = Display.of(620.45, 0.1, 0.75, 163.0, Display.DensityBasis.KNOWN_MODEL),
            environment = environment("iPad16,1", "iPadOS", 60.0),
            id = UUID.fromString("00000000-0000-4000-8000-000000000002"),
            timePoint = "after",
        )
    }

    /**
     * No participant code: the short form on a phone, stopped by the
     * researcher during the practice of part B. Part B has no timed sheet,
     * so the session has one part. The screen's density and its refresh
     * rate are not known.
     */
    private fun stoppedOnAPhone(): TrailSessionRecord {
        val definition = TrailDefinition.bundled("trail-making-short")
        val sheets = TrailPlan.create(definition, "en", 4_000_000_000).sheets
        val runs = listOf(tapped(sheets[0], 5.0, 1.5), tapped(sheets[1], 5.0, 1.7), tapped(sheets[2], 5.0, 2.1, upTo = 3))
        return TrailSessionRecord.of(
            runs = runs, participant = "", startedAt = at(93_600.0), finishedAt = at(93_600 + 95.3),
            test = TrailSessionRecord.Test(
                definition.id, definition.version, definition.displayName("en"), "en",
                "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
            ),
            settings = Settings(
                input = TrailInput.TAP, seed = 4_000_000_000, seedFixed = false, marksReached = false,
                soundOnMistake = true, soundOnReached = true, vibrationOnMistake = false, resultShown = true,
                countdownSeconds = 0,
            ),
            display = Display.of(370.0, 0.19, 0.55),
            environment = environment("iPhone17,3", "iOS", null),
            id = UUID.fromString("00000000-0000-4000-8000-000000000003"),
        )
    }

    /** Π-01: a researcher's own test, the short form with Greek letters, tapped to the end on a phone. */
    private fun aTestInAnotherAlphabet(): TrailSessionRecord {
        val greek = listOf("α", "β", "γ", "δ", "ε", "ζ", "η", "θ", "ι", "κ", "λ", "μ")
        val definition = TrailDefinition.bundled("trail-making-short").let {
            it.copy(
                id = "trail-making-short-el", version = "0.1.0",
                name = mapOf("en" to "Trail making, short form, Greek letters"),
                series = it.series + ("letters" to TrailDefinition.Series(labels = mapOf("*" to greek))),
                texts = it.texts - "it",
            )
        }
        check(definition.problems().isEmpty())
        val runs = TrailPlan.create(definition, "en", 31).sheets.map { tapped(it, 8.0, if (it.partId == "A") 1.4 else 2.3) }
        return TrailSessionRecord.of(
            runs = runs, participant = "Π-01", startedAt = at(93_900.0), finishedAt = at(93_900 + 120.049),
            test = TrailSessionRecord.Test(
                definition.id, definition.version, definition.displayName("en"), "en",
                "2c26b46b68ffc68ff99b453c1d30413413422d706483bfa0f98a5e886266e7ae",
            ),
            settings = Settings(
                input = TrailInput.TAP, seed = 31, seedFixed = true, marksReached = true, soundOnMistake = false,
                soundOnReached = false, vibrationOnMistake = false, resultShown = false, countdownSeconds = 3,
            ),
            display = Display.of(370.0, 0.19, 0.55, 153.33, Display.DensityBasis.DEVICE_TYPE),
            environment = environment("iPhone17,3", "iOS", 120.0, window = 402.0 to 874.0, textScale = 1.35, measurementVersion = 2),
            id = UUID.fromString("00000000-0000-4000-8000-000000000004"),
        )
    }

    /** The four example sessions, not in the order they were run. */
    private fun exampleSessions() =
        listOf(stoppedOnAPhone(), tappedOnATablet(), aTestInAnotherAlphabet(), drawnUntilTheTimeRanOut())

    private fun shared() = TrailSessionRecord.loadAll(resource("export/sessions.json"))

    @Test
    fun theEngineRecordsWhatTheSharedExamplesSay() {
        val examples = shared()
        val made = exampleSessions().sortedBy { it.startedAt }
        assertEquals(listOf("P01", "K-07, \"pilot\"", "", "Π-01"), examples.map { it.participant })
        // Sheet by sheet first, so that a difference says where it is.
        for ((example, mine) in examples.zip(made)) {
            for ((one, other) in example.sheets.zip(mine.sheets)) {
                val where = "${example.participant}, sheet ${one.sheet.sheetIndex}"
                assertEquals(one.sheet, other.sheet, where)
                assertEquals(one.reachedMs, other.reachedMs, where)
                assertEquals(one, other, where)
            }
            assertEquals(example, mine, example.participant)
        }
        assertEquals(examples, made)

        // What the examples are there to show.
        val drawn = examples[1]
        assertTrue(drawn.tools == listOf(TrailTool.FINGER, TrailTool.PENCIL) && drawn.sheets[1].strokeTools == drawn.tools)
        assertTrue(drawn.sheets[1].liftsMs.size == 1 && drawn.sheets[3].mistakes.size == 1)
        assertTrue(drawn.summary.parts[1].timedOut && drawn.summary.parts[1].reached == 15)
        assertTrue(drawn.summary.parts[1].totalMs == null && drawn.summary.differenceMs == null)
        assertTrue(examples[0].sheets[3].result.misses == 1 && examples[0].sheets[3].result.mistakes == 1)
        assertEquals(
            listOf(Interruption.Kind.STOP_QUESTION, Interruption.Kind.APP_INACTIVE),
            examples[0].sheets[3].interruptions.map { it.kind },
        )
        assertTrue(examples[0].sheets[3].result.interruptions == 2 && examples[0].summary.parts[1].interruptedMs == 11000.0)
        assertEquals(listOf(Interruption(Interruption.Kind.APP_INACTIVE, 41000.0, 300_000.0)), drawn.sheets[3].interruptions)
        assertTrue(drawn.summary.parts[1].interruptedMs == 259_000.0 && drawn.summary.parts[0].interruptedMs == 0.0)
        assertTrue(examples[2].summary.parts.map { it.id } == listOf("A") && examples[2].sheets.size == 3)
        assertTrue(examples[2].display.circleDiameterMm == null && examples[2].environment.displayHz == null)
        assertEquals("α", examples[3].sheets[3].sheet.targets[1].label)
        assertEquals(listOf("before", "after", null, null), examples.map { it.timePoint })
        assertEquals(listOf(1, null, null, 2), examples.map { it.environment.measurementVersion })
    }

    @Test
    fun theSharedExamplesGiveTheSharedTables() {
        val examples = shared()
        // Whatever order the sessions come in, the tables are the same.
        for (records in listOf(examples, examples.reversed())) {
            assertEquals(resource("export/sessions.csv"), TrailSessionRecord.sessionsCsv(records))
            assertEquals(resource("export/targets.csv"), TrailSessionRecord.targetsCsv(records))
        }
    }

    /** A JSON value with every number as the double it reads as, so that 1500 and 1500.0 are the same. */
    private fun values(element: JsonElement): Any? = when (element) {
        is JsonObject -> element.mapValues { values(it.value) }
        is JsonArray -> element.map(::values)
        is JsonPrimitive -> if (element.isString) element.content else element.doubleOrNull ?: element.content
    }

    @Test
    fun theSessionsFileThisCoreWritesHoldsWhatTheSharedOneHolds() {
        // Not byte for byte: another platform may order the fields and
        // write the numbers in its own way. The same values, read back.
        val file = resource("export/sessions.json")
        val written = TrailSessionRecord.jsonArray(TrailSessionRecord.loadAll(file).reversed())
        assertEquals(values(Json.parseToJsonElement(file)), values(Json.parseToJsonElement(written)))
    }

    @Test
    fun theExamplesCanBeWrittenAgain() {
        val folder = System.getenv("TMT_WRITE_EXAMPLES")?.takeIf { it.isNotEmpty() } ?: return
        val directory = File(folder)
        directory.mkdirs()
        val records = exampleSessions()
        File(directory, "sessions.json").writeText(TrailSessionRecord.jsonArray(records))
        File(directory, "sessions.csv").writeText(TrailSessionRecord.sessionsCsv(records))
        File(directory, "targets.csv").writeText(TrailSessionRecord.targetsCsv(records))
    }
}
