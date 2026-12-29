package com.zsimolabs.tmt.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A session of the standard test in which every circle is tapped one
 * second after the one before, with one mistake in part B. Part B can stop
 * after 20 circles: left there, or tried again with the pencil after its
 * five minutes.
 */
fun session(
    seed: Long = 5,
    participant: String = "P01",
    start: Double = 1_800_000_000.0,
    finishPartB: Boolean = true,
    partBRunsOutOfTime: Boolean = false,
    handUsed: TrailSessionRecord.Hand? = null,
    writingHand: TrailSessionRecord.WritingHand? = null,
    timePoint: String? = null,
): TrailSessionRecord {
    val definition = standard()
    val runs = TrailPlan.create(definition, "en", seed).sheets.map { sheet ->
        val run = TrailRun(sheet, TrailInput.TAP)
        run.appeared(50.0)
        var time = 50.0
        for ((index, target) in sheet.targets.withIndex()) {
            if (sheet.partId == "B" && !sheet.isPractice) {
                if (index == 3) {
                    time += 0.5
                    run.tap(sheet.targets[6].point, time)
                }
                if (index == 20 && partBRunsOutOfTime) {
                    run.tap(target.point, 50 + 300.5, TrailTool.PENCIL)
                    break
                }
                if (index == 20 && !finishPartB) break
            }
            time += if (sheet.partId == "B") 2.0 else 1.0
            run.tap(target.point, time)
        }
        run
    }
    return TrailSessionRecord.of(
        runs = runs, participant = participant, startedAt = moment(start), finishedAt = moment(start + 200),
        test = TrailSessionRecord.Test(definition.id, definition.version, definition.displayName("en"), "en"),
        settings = TrailSessionRecord.Settings(
            input = TrailInput.TAP, seed = seed, seedFixed = true, marksReached = true, soundOnMistake = false,
            soundOnReached = false, vibrationOnMistake = false, resultShown = false, countdownSeconds = 3,
        ),
        display = TrailSessionRecord.Display.of(700.0, 0.1, 0.75, 132.0, TrailSessionRecord.Display.DensityBasis.DEVICE_TYPE),
        environment = testEnvironment, handUsed = handUsed, writingHand = writingHand, timePoint = timePoint,
    )
}

class RecordTest {
    @Test
    fun theHandsAreSavedWhenTheResearcherRecordedThem() {
        val record = session(handUsed = TrailSessionRecord.Hand.LEFT, writingHand = TrailSessionRecord.WritingHand.BOTH)
        val (first, second) = named(csvRows(TrailSessionRecord.sessionsCsv(listOf(record, session(participant = "P02", start = 1_800_000_500.0)))))
        assertTrue(first["hand_used"] == "left" && first["writing_hand"] == "both")
        assertTrue(second["hand_used"] == "" && second["writing_hand"] == "")
        val read = TrailSessionRecord.load(record.toJson())
        assertTrue(read.handUsed == TrailSessionRecord.Hand.LEFT && read.writingHand == TrailSessionRecord.WritingHand.BOTH)
        assertNull(TrailSessionRecord.load(session().toJson()).handUsed)
    }

    @Test
    fun theTimePointIsSavedWithoutSpacesAroundItAndLeftOutWhenEmpty() {
        val labelled = session(timePoint = "  before \n")
        assertEquals("before", labelled.timePoint)
        assertTrue(labelled.toJson().contains("\"timePoint\": \"before\""))
        assertEquals(labelled, TrailSessionRecord.load(labelled.toJson()))
        // A space inside the label is part of it.
        assertEquals("week 2", session(timePoint = " week 2").timePoint)

        // No label, an empty one, one of spaces only: nothing in the file.
        for (none in listOf(null, "", "   ")) {
            val record = session(timePoint = none)
            assertNull(record.timePoint)
            assertTrue(!record.toJson().contains("timePoint"))
        }
        // Written as null it is not there.
        assertNull(TrailSessionRecord.load(labelled.toJson().replace("\"timePoint\": \"before\"", "\"timePoint\": null")).timePoint)

        // Both tables end with it: the sessions table before the measurement version, the targets table with nothing after.
        val both = listOf(labelled, session(participant = "P02", start = 1_800_000_500.0))
        val (first, second) = named(csvRows(TrailSessionRecord.sessionsCsv(both)))
        assertEquals(listOf("before", ""), listOf(first["time_point"], second["time_point"]))
        assertEquals(listOf("test_file_sha256", "time_point", "measurement_version"), TrailSessionRecord.sessionColumns.takeLast(3))
        assertEquals("time_point", TrailSessionRecord.targetColumns.last())
        val circles = named(csvRows(TrailSessionRecord.targetsCsv(both)))
        assertEquals(setOf("before"), circles.filter { it["participant"] == "P01" }.map { it.getValue("time_point") }.toSet())
        assertEquals(setOf(""), circles.filter { it["participant"] == "P02" }.map { it.getValue("time_point") }.toSet())
    }

    @Test
    fun theMeasurementVersionIsSavedAndIsTheLastColumnOfTheSessionsTable() {
        fun column(record: TrailSessionRecord) = named(csvRows(TrailSessionRecord.sessionsCsv(listOf(record))))[0]["measurement_version"]

        // A session saved before the apps wrote it has none: nothing in the file, an empty column.
        val earlier = session()
        assertNull(earlier.environment.measurementVersion)
        assertTrue(!earlier.toJson().contains("measurementVersion"))
        assertEquals("", column(earlier))

        val measured = earlier.copy(environment = testEnvironment.copy(measurementVersion = MEASUREMENT_VERSION))
        val text = measured.toJson()
        assertTrue(text.contains("\"measurementVersion\": $MEASUREMENT_VERSION"))
        val read = TrailSessionRecord.load(text)
        assertEquals(measured, read)
        assertEquals(MEASUREMENT_VERSION.toString(), column(read))
        assertEquals("measurement_version", TrailSessionRecord.sessionColumns.last())
        assertEquals("12", column(earlier.copy(environment = testEnvironment.copy(measurementVersion = 12))))

        // Written as null it is not there; 3.0 is the whole number 3; text, a number with a fraction and one below 1 are not read.
        val line = "\"measurementVersion\": $MEASUREMENT_VERSION"
        assertEquals(earlier, TrailSessionRecord.load(text.replace(line, "\"measurementVersion\": null")))
        assertEquals(3, TrailSessionRecord.load(text.replace(line, "\"measurementVersion\": 3.0")).environment.measurementVersion)
        for (wrong in listOf("\"1\"", "1.5", "true", "0", "-1")) {
            assertFailsWith<TrailSessionRecordException.Unreadable>(wrong) {
                TrailSessionRecord.load(text.replace(line, "\"measurementVersion\": $wrong"))
            }
        }
    }

    @Test
    fun theSummaryGivesBothPartsTheirDifferenceAndTheirRatio() {
        val record = session()
        assertEquals(4, record.sheets.size)
        assertEquals(listOf("A", "B"), record.summary.parts.map { it.id })
        assertEquals(25_000.0, record.summary.parts[0].totalMs)
        assertEquals(50_500.0, record.summary.parts[1].totalMs)
        assertEquals(1, record.summary.parts[1].mistakes)
        assertEquals(25_500.0, record.summary.differenceMs)
        assertEquals(2.02, record.summary.ratio)
        assertTrue(Math.abs(record.display.sheetHeightPoints - 933.333) < 0.001)
        assertEquals(70.0, record.display.circleDiameterPoints)
        // 132 points to the inch: 70 points are 13.5 mm.
        assertTrue(record.display.circleDiameterMm == 13.5 && record.display.sheetWidthMm == 134.7)
        assertEquals(record.sheets[1].sheet.trailLength, record.summary.parts[0].trailLength)
        assertEquals(record.sheets[3].sheet.nearTrail, record.summary.parts[1].nearTrail)
    }

    @Test
    fun aTestWithThreePartsHasNoDifferenceAndTheTablesShowItsFirstTwo() {
        // The standard test with a third part, a copy of part A.
        val standard = file("trail-making").jsonObject
        val third = JsonObject(standard.getValue("parts").jsonArray[0].jsonObject + ("id" to JsonPrimitive("C")))
        fun texts(language: String) = standard.getValue("texts").jsonObject.getValue(language).jsonObject.getValue("parts").jsonObject.getValue("A")
        val definition = TrailDefinition.load(
            file("trail-making", "/parts/2" to third, "/texts/en/parts/C" to texts("en"), "/texts/it/parts/C" to texts("it")).toString(),
        )
        val runs = TrailPlan.create(definition, "en", 9).sheets.map { sheet ->
            val run = TrailRun(sheet, TrailInput.TAP)
            run.appeared(0.0)
            for ((index, target) in sheet.targets.withIndex()) run.tap(target.point, index + 1.0)
            run
        }
        val record = session().let {
            TrailSessionRecord.of(runs, "P03", it.startedAt, it.finishedAt, it.test, it.settings, it.display, it.environment)
        }
        assertEquals(listOf("A", "B", "C"), record.summary.parts.map { it.id })
        assertTrue(record.summary.parts.all { it.completed && it.totalMs != null })
        // The difference and the ratio are for a test of exactly two parts.
        assertTrue(record.summary.differenceMs == null && record.summary.ratio == null)
        val row = named(csvRows(TrailSessionRecord.sessionsCsv(listOf(record)))).single()
        assertTrue(row["part_1"] == "A" && row["part_2"] == "B" && row["difference_ms"] == "" && row["ratio"] == "")
        assertEquals(TrailSessionRecord.sessionColumns.size, row.size)
        // The targets table has every part.
        val circles = named(csvRows(TrailSessionRecord.targetsCsv(listOf(record))))
        assertEquals(3 * (8 + 25), circles.size)
        assertEquals(25, circles.count { it["part"] == "C" && it["practice"] == "0" })
        assertEquals(record, TrailSessionRecord.load(record.toJson()))
    }

    @Test
    fun withoutAKnownDensityThereAreNoMillimetres() {
        val display = TrailSessionRecord.Display.of(700.0, 0.1, 0.75)
        assertTrue(display.pointsPerInch == null && display.densityBasis == null)
        assertTrue(display.circleDiameterMm == null && display.sheetWidthMm == null && display.sheetHeightMm == null)
        // A density without where it comes from, or one that is no density, gives none either.
        assertNull(TrailSessionRecord.Display.of(700.0, 0.1, 0.75, 132.0).sheetWidthMm)
        assertNull(TrailSessionRecord.Display.of(700.0, 0.1, 0.75, 0.0, TrailSessionRecord.Display.DensityBasis.KNOWN_MODEL).sheetWidthMm)
    }

    @Test
    fun anUnfinishedPartHasNoTimeAndNoDifference() {
        val record = session(finishPartB = false)
        val (partA, partB) = record.summary.parts
        assertTrue(!partB.completed && partB.totalMs == null)
        assertTrue(record.summary.differenceMs == null && record.summary.ratio == null)
        assertEquals(20, record.sheets[3].reachedMs.size)
        assertTrue(partB.reached == 20 && partB.targets == 25 && !partB.timedOut)
        assertTrue(partA.reached == 25 && partA.completed)
    }

    @Test
    fun aPartThatRanOutOfTimeSaysSoAndHasNoTime() {
        val record = session(partBRunsOutOfTime = true)
        val part = record.summary.parts[1]
        assertTrue(part.timedOut && !part.completed && part.reached == 20 && part.timeLimitSeconds == 300.0)
        assertTrue(part.totalMs == null && record.summary.differenceMs == null)
        // The touch that came too late is not in the data.
        assertTrue(record.sheets[3].taps.size == 21 && record.sheets[3].result.tools == listOf(TrailTool.FINGER))
        val row = named(csvRows(TrailSessionRecord.sessionsCsv(listOf(record)))).single()
        assertTrue(row["part_2_completed"] == "0" && row["part_2_timed_out"] == "1" && row["part_2_reached"] == "20")
        assertTrue(row["part_2_total_ms"] == "" && row["part_2_time_limit_s"] == "300")
        assertTrue(row["part_1_completed"] == "1" && row["part_1_timed_out"] == "0" && row["part_1_reached"] == "25")
    }

    @Test
    fun aRecordReadsBackUnchanged() {
        val record = session()
        val text = record.toJson()
        assertEquals(record, TrailSessionRecord.load(text))
        for (part in listOf(
            "\"format\": \"open-tests/trail-session\"", "\"startedAt\": \"2027-01-15T08:00:00.000Z\"",
            "\"generator\": \"untangle-2\"", "\"trailLengthBand\": {", "\"densityBasis\": \"device-type\"",
            "\"tool\": \"finger\"", "\"reachMargin\": 0.1", "\"timeLimitSeconds\": 300.0", "\"countdownSeconds\": 3",
            "\"partID\": \"A\"", "\"id\": \"${record.id.toString().uppercase()}\"",
        )) assertTrue(text.contains(part), part)
        // What is not known is left out, not written as null.
        assertTrue(!text.contains("null") && !text.contains("fileSHA256") && !text.contains("handUsed"))

        val both = listOf(session(participant = "P02", start = 1_800_000_500.0), record)
        val all = TrailSessionRecord.loadAll(TrailSessionRecord.jsonArray(both))
        assertEquals(listOf("P01", "P02"), all.map { it.participant })   // oldest first
    }

    @Test
    fun recordsOfAnotherFormatAreRefused() {
        val later = session().copy(formatVersion = 2).toJson()
        fun refused(read: () -> Any) = assertFailsWith<TrailSessionRecordException.UnsupportedFormat> { read() }
            .let { "${it.format} ${it.version}" }
        assertEquals("open-tests/trail-session 2", refused { TrailSessionRecord.load(later) })
        assertEquals("open-tests/trail-session 2", refused { TrailSessionRecord.loadAll("[$later]") })
        // A saved session of another test is named, though nothing else in it could be read here.
        assertEquals("open-tests/iat-session 1", refused { TrailSessionRecord.load("""{"format":"open-tests/iat-session","formatVersion":1}""") })
        for (text in listOf("[]", "hello", "{}", """{"format":"open-tests/trail-session"}""", """{"format":"open-tests/trail-session","formatVersion":1}""")) {
            assertFailsWith<TrailSessionRecordException.Unreadable>(text) { TrailSessionRecord.load(text) }
        }
        assertFailsWith<TrailSessionRecordException.Unreadable> { TrailSessionRecord.loadAll(session().toJson()) }
        // A value of the wrong kind is not read as if it were right.
        val record = session().toJson()
        assertFailsWith<TrailSessionRecordException.Unreadable> {
            TrailSessionRecord.load(record.replace("\"countdownSeconds\": 3", "\"countdownSeconds\": \"3\""))
        }
        assertFailsWith<TrailSessionRecordException.Unreadable> {
            TrailSessionRecord.load(record.replace("\"seedFixed\": true", "\"seedFixed\": 1"))
        }
    }

    @Test
    fun aNumberThatIsNotASeedIsRefused() {
        val saved = session()
        val record = Json.parseToJsonElement(saved.toJson())
        fun read(path: String, seed: Long) =
            TrailSessionRecord.load(changedAt(record, pointerSteps(path), JsonPrimitive(seed)).toString())
        for (path in listOf("/settings/seed", "/sheets/0/sheet/seed")) {
            assertEquals(saved.id, read(path, 0).id)
            assertEquals(saved.id, read(path, 4_294_967_295).id)
            for (wrong in listOf(-1L, 4_294_967_296L)) {
                assertFailsWith<TrailSessionRecordException.Unreadable>("$path $wrong") { read(path, wrong) }
            }
        }
    }

    @Test
    fun theSessionsFileHasOneRowPerSession() {
        val table = csvRows(TrailSessionRecord.sessionsCsv(listOf(session(participant = "P02", start = 1_800_000_500.0), session())))
        assertEquals(3, table.size)
        assertEquals(TrailSessionRecord.sessionColumns, table[0])
        assertTrue(table.all { it.size == TrailSessionRecord.sessionColumns.size })
        val row = named(table)[0]
        assertEquals("P01", row["participant"])
        assertTrue(row["input"] == "tap" && row["tools"] == "finger")
        assertTrue(row["countdown_s"] == "3" && row["reach_margin"] == "0.100")
        assertTrue(row["part_1_targets"] == "25" && row["part_1_reached"] == "25" && row["part_1_time_limit_s"] == "300")
        assertTrue(row["seed"] == "5" && row["seed_fixed"] == "1")
        assertTrue(row["part_1"] == "A" && row["part_1_total_ms"] == "25000.0" && row["part_1_mistakes"] == "0")
        assertTrue(row["part_2"] == "B" && row["part_2_total_ms"] == "50500.0" && row["part_2_mistakes"] == "1")
        assertTrue(row["difference_ms"] == "25500.0" && row["ratio"] == "2.0200")
        assertTrue(row["circle_diameter_pt"] == "70.0" && row["display_hz"] == "120")
        assertTrue(row["circle_diameter_mm"] == "13.5" && row["sheet_width_mm"] == "134.7" && row["sheet_height_mm"] == "179.6")
        assertEquals("device-type", row["density_basis"])
        assertTrue(row.getValue("part_1_trail_length").toDouble() in 5.95..6.25 && row.getValue("part_2_trail_length").toDouble() in 5.95..6.25)
        assertTrue(row.getValue("part_1_near_trail").toInt() >= 0 && row.getValue("part_2_near_trail").toInt() >= 0)
        assertEquals("", row["test_file_sha256"])
        assertEquals("iPad16,3", row["device_model"])
        assertEquals("200.0", row["duration_s"])
    }

    @Test
    fun theSizeOfTheWindowAndOfTheTextAreSavedWhenTheAppGivesThem() {
        fun row(record: TrailSessionRecord) = named(csvRows(TrailSessionRecord.sessionsCsv(listOf(record))))[0]
        fun sizes(row: Map<String, String>) = listOf(row["window_width"], row["window_height"], row["text_scale"])

        // A session saved before the apps wrote them has none: nothing in the file, empty columns.
        val earlier = session()
        assertTrue(listOf("windowWidth", "windowHeight", "textScale").none { earlier.toJson().contains(it) })
        assertEquals(listOf<String?>("", "", ""), sizes(row(earlier)))

        // A Pixel 9 is 1080 by 2424 pixels at 2.625 pixels to the dp: the table gives one decimal, and two for the text.
        val seen = earlier.copy(environment = testEnvironment.copy(
            windowWidth = 1080 / 2.625, windowHeight = 2424 / 2.625, textScale = 1.15,
        ))
        val read = TrailSessionRecord.load(seen.toJson())
        assertEquals(seen, read)
        assertEquals(411.42857142857144, read.environment.windowWidth)
        assertEquals(listOf<String?>("411.4", "923.4", "1.15"), sizes(row(read)))
        val columns = TrailSessionRecord.sessionColumns
        assertEquals(
            listOf("app_build", "window_width", "window_height", "text_scale", "test_file_sha256"),
            columns.subList(columns.indexOf("app_build"), columns.indexOf("app_build") + 5),
        )

        // Exactly between two digits the even one is written, as everywhere in the tables.
        val between = seen.copy(environment = testEnvironment.copy(windowWidth = 402.25, windowHeight = 873.75, textScale = 1.125))
        assertEquals(listOf<String?>("402.2", "873.8", "1.12"), sizes(row(between)))

        // Written as null they are not there; a width alone is read as it is; a size that is text is not read.
        val text = seen.toJson()
        assertTrue(text.contains("\"textScale\": 1.15"), "the text scale as it is written")
        assertEquals(earlier, TrailSessionRecord.load(
            text.replace(Regex("\"(windowWidth|windowHeight|textScale)\": [0-9.]+"), "\"$1\": null"),
        ))
        val alone = TrailSessionRecord.load(text.replace(Regex(",\\s*\"windowHeight\": [0-9.]+"), ""))
        assertEquals(listOf<String?>("411.4", "", "1.15"), sizes(row(alone)))
        assertFailsWith<TrailSessionRecordException.Unreadable> {
            TrailSessionRecord.load(text.replace("\"textScale\": 1.15", "\"textScale\": \"large\""))
        }
    }

    @Test
    fun theTargetsFileHasOneRowPerCircle() {
        val record = session(finishPartB = false)
        val table = csvRows(TrailSessionRecord.targetsCsv(listOf(record)))
        assertEquals(TrailSessionRecord.targetColumns, table[0])
        assertEquals(1 + 8 + 25 + 8 + 25, table.size)
        assertTrue(table.all { it.size == TrailSessionRecord.targetColumns.size })
        val rows = named(table)

        val first = rows[0]
        assertTrue(first["part"] == "A" && first["practice"] == "1" && first["position"] == "1" && first["label"] == "1")
        assertTrue(first["distance"] == "" && first["reached_ms"] == "1000.0" && first["segment_ms"] == "1000.0")
        assertTrue(first.getValue("trail_length").toDouble() > 1 && first.getValue("near_trail").toInt() >= 0)
        assertEquals("1000.0", rows[1]["segment_ms"])
        assertTrue(rows[1].getValue("distance").toDouble() > 0.15)

        val partB = rows.filter { it["part"] == "B" && it["practice"] == "0" }
        assertEquals(25, partB.size)
        assertEquals("A", partB[1]["label"])
        // The mistake was made while the fourth circle was due, and cost half a second.
        assertTrue(partB[3]["mistakes_before"] == "1" && partB[3]["segment_ms"] == "2500.0")
        assertEquals(1, partB.count { it["mistakes_before"] == "1" })
        // The part stopped after 20 circles: the rest have no times.
        assertTrue(partB[19]["reached_ms"] != "" && partB[20]["reached_ms"] == "" && partB[20]["segment_ms"] == "")
        assertTrue(partB[24]["x"] != "")
    }

    @Test
    fun sessionsAreKeptInTheArchive() {
        val directory = Files.createTempDirectory("tmt-archive").toFile()
        try {
            val archive = SessionArchive(directory)
            assertTrue(archive.loadAll().isEmpty())
            val older = session()
            val newer = session(participant = "P02", start = 1_800_000_500.0)
            archive.save(older)
            archive.save(newer)
            val stray = File(directory, "stray.json")
            stray.writeText("not a record")
            assertEquals(listOf(newer, older), archive.loadAll())
            assertTrue(File(directory, older.id.toString().uppercase() + ".json").isFile)
            archive.delete(older.id)
            archive.delete(UUID.randomUUID())   // none with this id: nothing happens
            assertEquals(listOf("P02"), archive.loadAll().map { it.participant })
            archive.deleteAll()
            assertTrue(archive.loadAll().isEmpty())
            // A file that is not a record is left alone.
            assertEquals(listOf("stray.json"), directory.list()!!.toList())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun aDrawnSessionKeepsItsPath() {
        val sheet = TrailPlan.create(standard(), "en", 3).sheets[0]
        val run = TrailRun(sheet, TrailInput.DRAW)
        run.appeared(0.0)
        run.strokeBegan(sheet.targets[0].point, 1.0)
        for ((index, target) in sheet.targets.withIndex().drop(1)) run.strokeMoved(target.point, 1.0 + index)
        run.strokeEnded(9.0)
        val entry = TrailSessionRecord.Sheet.of(run)
        assertTrue(entry.path.size == 8 && entry.taps.isEmpty())
        assertTrue(entry.strokeTools == listOf(TrailTool.FINGER) && entry.result.tools == listOf(TrailTool.FINGER))
        assertTrue(entry.result.completed && entry.result.pathLength != null)
        val record = session().let { it.copy(sheets = listOf(entry)) }
        assertEquals(entry, TrailSessionRecord.load(record.toJson()).sheets.single())
    }
}
