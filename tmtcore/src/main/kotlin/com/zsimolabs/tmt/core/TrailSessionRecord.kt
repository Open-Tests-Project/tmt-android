@file:UseSerializers(
    StrictInt::class, StrictLong::class, StrictDouble::class, StrictBoolean::class,
    SessionIdSerializer::class, TimestampSerializer::class,
)

package com.zsimolabs.tmt.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.time.Instant
import java.util.UUID

/**
 * Where a session ran and how its times were measured. The app fills this
 * in; the core only stores it.
 */
@Serializable
data class RunEnvironment(
    val app: String,
    val appVersion: String,
    val appBuild: String,
    /**
     * The app's measurement version ([MEASUREMENT_VERSION] for a session
     * this app runs): a whole number from 1, raised only when a change
     * touches what is measured. Missing in records written before the apps
     * saved it.
     */
    val measurementVersion: Int? = null,
    /** The hardware's own name for the model. */
    val deviceModel: String,
    val system: String,
    val systemVersion: String,
    /**
     * The refresh rate the app's frames actually ran at, in Hz, when
     * known. One frame at this rate is the resolution of what was timed by
     * the display.
     */
    val displayHz: Double? = null,
    /** How the moment something appeared on screen was timestamped, in words. */
    val onsetClock: String,
    /** How touches were timestamped, in words. */
    val responseClock: String,
    /**
     * The size of the app's window when the session started, in dp (points
     * on iOS): a size of the layout, not millimetres. Both or neither.
     * Missing in records written before the apps saved it.
     */
    val windowWidth: Double? = null,
    val windowHeight: Double? = null,
    /**
     * The system's text size setting when the session started, as the
     * factor it applies to ordinary body text: 1 when untouched, to two
     * decimals. Larger text may be scaled by less.
     */
    val textScale: Double? = null,
) {
    init {
        require(measurementVersion == null || measurementVersion >= 1) { "a measurement version is a whole number from 1" }
    }
}

/** Why a file is not a saved session this core reads. */
sealed class TrailSessionRecordException(message: String) : Exception(message) {
    /** A saved session of another format, or of a version this core does not read. */
    class UnsupportedFormat(val format: String, val version: Int) :
        TrailSessionRecordException("unsupported session format $format version $version")

    /** Not JSON, or a value is missing or of the wrong kind. */
    class Unreadable(detail: String) : TrailSessionRecordException(detail)
}

/**
 * A finished session as research data: who took which test, on what
 * device, every sheet with its circles, and every touch with its time.
 *
 * This is the `open-tests/trail-session` format, version 1, the one the
 * iOS app writes (`SPEC.md`, "What is saved"). A record is self-contained:
 * it carries the sheets as they were shown, so the times and the path can
 * be analysed without the test definition or the generator.
 *
 * The shared repository holds saved sessions with the two tables they must
 * give (`trail-making/export`); the tests hold this code to them.
 */
@Serializable
data class TrailSessionRecord(
    val format: String,
    val formatVersion: Int,
    val id: UUID,
    /** The participant code the researcher typed. May be empty. */
    val participant: String,
    /**
     * The researcher's label for when in a study the session took place
     * ("before", "after", "2"). Without spaces around it, and left out when
     * there is none.
     */
    val timePoint: String? = null,
    /**
     * The hand the participant answered with and the hand they write with,
     * when the researcher recorded them. Whether the test was taken with
     * the writing hand follows from the two.
     */
    val handUsed: Hand? = null,
    val writingHand: WritingHand? = null,
    /**
     * Wall-clock times, kept to the millisecond. They place the session in
     * the day; the times of the touches come from another clock, one that
     * is never set back.
     */
    val startedAt: Instant,
    val finishedAt: Instant,
    val test: Test,
    val settings: Settings,
    /** Every sheet that was shown, practice sheets included, in order. */
    val sheets: List<Sheet>,
    val summary: Summary,
    val display: Display,
    val environment: RunEnvironment,
) {
    @Serializable
    enum class Hand(val id: String) {
        @SerialName("left") LEFT("left"),
        @SerialName("right") RIGHT("right"),
    }

    @Serializable
    enum class WritingHand(val id: String) {
        @SerialName("left") LEFT("left"),
        @SerialName("right") RIGHT("right"),

        /** Writes with either hand. */
        @SerialName("both") BOTH("both"),
    }

    @Serializable
    data class Test(
        val id: String,
        val version: String,
        val name: String,
        val language: String,
        /** SHA-256 of the file the test was loaded from, in lowercase hexadecimal, when known. */
        @SerialName("fileSHA256") val fileSha256: String? = null,
    )

    /**
     * How the session was run. Sessions run with different settings should
     * not be pooled without thought, so every record says which it had.
     */
    @Serializable
    data class Settings(
        val input: TrailInput,
        val seed: Long,
        /** Whether the study fixed the seed (everyone gets the same sheets) or the session drew its own. */
        val seedFixed: Boolean,
        /** Circles already reached change colour. */
        val marksReached: Boolean,
        val soundOnMistake: Boolean,
        val soundOnReached: Boolean,
        val vibrationOnMistake: Boolean,
        /** Whether the participant saw the result at the end. */
        val resultShown: Boolean,
        /** Seconds counted down on screen before each sheet appeared; 0 for none. */
        val countdownSeconds: Int,
    ) {
        init {
            require(seed in 0..TrailSheet.MAXIMUM_SEED) { "a seed is from 0 to ${TrailSheet.MAXIMUM_SEED}" }
        }
    }

    @Serializable
    data class Sheet(
        val sheet: TrailSheet,
        val result: TrailRun.Result,
        /** For each circle reached, in trail order, when (ms since the sheet appeared). */
        val reachedMs: List<Double>,
        val mistakes: List<TrailRun.Mistake>,
        val liftsMs: List<Double>,
        val taps: List<TrailRun.Tap>,
        val interruptions: List<TrailRun.Interruption>,
        val path: List<TrailRun.PathPoint>,
        /** Drawing: what drew each stroke of `path`, stroke 1 first. */
        val strokeTools: List<TrailTool>,
    ) {
        companion object {
            fun of(run: TrailRun) = Sheet(
                sheet = run.sheet, result = run.result, reachedMs = run.reachedMs, mistakes = run.mistakes,
                liftsMs = run.liftsMs, taps = run.taps, interruptions = run.interruptions, path = run.path,
                strokeTools = run.strokeTools,
            )
        }
    }

    /** The times of the sheets that count (not the practice ones). */
    @Serializable
    data class Summary(
        val parts: List<Part>,
        /**
         * For a test with two parts, both completed: the second part's
         * time minus the first's (B − A), and divided by it (B / A).
         */
        val differenceMs: Double? = null,
        val ratio: Double? = null,
    ) {
        @Serializable
        data class Part(
            val id: String,
            val completed: Boolean,
            /** The sheet's time limit passed before the last circle. */
            val timedOut: Boolean,
            /** Circles reached, of [targets]. */
            val reached: Int,
            val targets: Int,
            /** The sheet's time limit, when it had one. */
            val timeLimitSeconds: Double? = null,
            val totalMs: Double? = null,
            val mistakes: Int,
            /** For how long the sheet was interrupted, in all. It is part of [totalMs], not taken out of it. */
            val interruptedMs: Double,
            /** The sheet's trail length, in sheet widths, and how crowded its trail is: what to adjust for when sheets differ. */
            val trailLength: Double,
            val nearTrail: Int,
        )
    }

    /**
     * The size of the sheet on the screen and of one circle, and in
     * millimetres when the screen's density is known. The fields named in
     * points hold dp on Android and points on iOS: the names are the same
     * on both, by the shared description.
     */
    @Serializable
    data class Display(
        val sheetWidthPoints: Double,
        val sheetHeightPoints: Double,
        val circleDiameterPoints: Double,
        /** How many dp (points on iOS) make an inch on the screen as it was set up. */
        val pointsPerInch: Double? = null,
        val densityBasis: DensityBasis? = null,
        val sheetWidthMm: Double? = null,
        val sheetHeightMm: Double? = null,
        val circleDiameterMm: Double? = null,
    ) {
        /** Where the screen's density comes from. The two words are those of the shared format. */
        @Serializable
        enum class DensityBasis(val id: String) {
            /** Looked up for this device model. */
            @SerialName("known-model") KNOWN_MODEL("known-model"),

            /**
             * On Android: the density the device itself reports, usually
             * right and on some models not. On iOS: the usual density of
             * this kind of device, which a new kind of device may not have.
             */
            @SerialName("device-type") DEVICE_TYPE("device-type"),
        }

        companion object {
            /**
             * The sizes that follow from the sheet's width on the screen.
             * Millimetres are given only with a density and its basis.
             */
            fun of(
                sheetWidthPoints: Double,
                circleDiameter: Double,
                aspectRatio: Double,
                pointsPerInch: Double? = null,
                densityBasis: DensityBasis? = null,
            ): Display {
                val height = sheetWidthPoints / aspectRatio
                val circle = sheetWidthPoints * circleDiameter
                if (pointsPerInch == null || !(pointsPerInch > 0) || densityBasis == null) {
                    return Display(sheetWidthPoints, height, circle)
                }
                fun millimetres(points: Double) = tenth(points / pointsPerInch * 25.4)
                return Display(
                    sheetWidthPoints, height, circle, pointsPerInch, densityBasis,
                    millimetres(sheetWidthPoints), millimetres(height), millimetres(circle),
                )
            }
        }
    }

    /** What touched the screen during the session, in the order of first use. */
    val tools: List<TrailTool> get() = sheets.flatMap { it.result.tools }.distinct()

    /** The record as a JSON document (times in ISO 8601, UTC, with milliseconds). */
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FORMAT = "open-tests/trail-session"
        const val CURRENT_FORMAT_VERSION = 1

        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            prettyPrint = true
        }

        /** Builds the record from the runs of a session, in the order they were shown. */
        fun of(
            runs: List<TrailRun>,
            participant: String,
            startedAt: Instant,
            finishedAt: Instant,
            test: Test,
            settings: Settings,
            display: Display,
            environment: RunEnvironment,
            id: UUID = UUID.randomUUID(),
            handUsed: Hand? = null,
            writingHand: WritingHand? = null,
            timePoint: String? = null,
        ): TrailSessionRecord {
            val sheets = runs.map(Sheet::of)
            val parts = sheets.filter { !it.sheet.isPractice }.map {
                Summary.Part(
                    id = it.sheet.partId, completed = it.result.completed, timedOut = it.result.timedOut,
                    reached = it.result.reached, targets = it.sheet.targets.size,
                    timeLimitSeconds = it.sheet.timeLimitSeconds, totalMs = it.result.totalMs,
                    mistakes = it.result.mistakes, interruptedMs = it.result.interruptedMs,
                    trailLength = it.sheet.trailLength, nearTrail = it.sheet.nearTrail,
                )
            }
            var difference: Double? = null
            var ratio: Double? = null
            if (parts.size == 2) {
                val first = parts[0].totalMs
                val second = parts[1].totalMs
                if (first != null && second != null && first > 0) {
                    difference = tenth(second - first)
                    ratio = second / first
                }
            }
            return TrailSessionRecord(
                format = FORMAT, formatVersion = CURRENT_FORMAT_VERSION, id = id, participant = participant,
                timePoint = timePoint?.trim()?.ifEmpty { null },
                handUsed = handUsed, writingHand = writingHand,
                startedAt = Timestamp.rounded(startedAt), finishedAt = Timestamp.rounded(finishedAt),
                test = test, settings = settings, sheets = sheets,
                summary = Summary(parts, difference, ratio), display = display, environment = environment,
            )
        }

        // region JSON

        /** Reads one record. Throws [TrailSessionRecordException] for a file that is not one this version reads. */
        @Throws(TrailSessionRecordException::class)
        fun load(text: String): TrailSessionRecord {
            val top = parsed(text)
            checkFormat(top)
            return decode { json.decodeFromJsonElement(serializer(), top) }
        }

        /** Reads an array written by [jsonArray]. */
        @Throws(TrailSessionRecordException::class)
        fun loadAll(text: String): List<TrailSessionRecord> {
            val top = parsed(text) as? JsonArray ?: throw TrailSessionRecordException.Unreadable("not a list of saved sessions")
            top.forEach(::checkFormat)
            return decode { json.decodeFromJsonElement(ListSerializer(serializer()), top) }
        }

        /** Several records as one JSON array, oldest first. */
        fun jsonArray(records: List<TrailSessionRecord>): String =
            json.encodeToString(ListSerializer(serializer()), oldestFirst(records))

        private fun parsed(text: String): JsonElement = decode { Json.parseToJsonElement(text) }

        /** The two values that say what the file is come first: another format is named, not called unreadable. */
        private fun checkFormat(element: JsonElement) {
            val top = element as? JsonObject ?: throw TrailSessionRecordException.Unreadable("not a saved session")
            val format = (top["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val version = (top["formatVersion"] as? JsonPrimitive)?.takeIf { !it.isString && it.booleanOrNull == null }
                ?.doubleOrNull?.takeIf { it == Math.rint(it) && Math.abs(it) <= Int.MAX_VALUE }?.toInt()
            if (format == null || version == null) {
                throw TrailSessionRecordException.Unreadable("a saved session says its format and the version of it")
            }
            if (format != FORMAT || version != CURRENT_FORMAT_VERSION) {
                throw TrailSessionRecordException.UnsupportedFormat(format, version)
            }
        }

        private fun <T> decode(read: () -> T): T = try {
            read()
        } catch (problem: SerializationException) {
            throw TrailSessionRecordException.Unreadable(problem.message ?: "not a saved session")
        } catch (problem: IllegalArgumentException) {
            throw TrailSessionRecordException.Unreadable(problem.message ?: "not a saved session")
        }

        private fun oldestFirst(records: List<TrailSessionRecord>) = records.sortedBy { it.startedAt }

        // endregion

        // region Tables

        val sessionColumns = listOf(
            "session_id", "participant", "test_id", "test_version", "language", "started_at", "finished_at",
            "duration_s", "input", "tools", "hand_used", "writing_hand", "seed", "seed_fixed",
            "part_1", "part_1_completed", "part_1_timed_out", "part_1_reached", "part_1_targets", "part_1_time_limit_s",
            "part_1_total_ms", "part_1_mistakes", "part_1_interrupted_ms", "part_1_trail_length",
            "part_1_near_trail",
            "part_2", "part_2_completed", "part_2_timed_out", "part_2_reached", "part_2_targets", "part_2_time_limit_s",
            "part_2_total_ms", "part_2_mistakes", "part_2_interrupted_ms", "part_2_trail_length",
            "part_2_near_trail",
            "difference_ms", "ratio",
            "marks_reached", "sound_on_mistake", "sound_on_reached", "vibration_on_mistake", "result_shown",
            "countdown_s", "reach_margin",
            "sheet_width_pt", "sheet_height_pt", "circle_diameter_pt",
            "sheet_width_mm", "sheet_height_mm", "circle_diameter_mm", "density_basis",
            "device_model", "system", "system_version", "display_hz", "app_version", "app_build",
            "window_width", "window_height", "text_scale",
            "test_file_sha256", "time_point", "measurement_version",
        )

        val targetColumns = listOf(
            "session_id", "participant", "test_id", "test_version", "language", "started_at", "input",
            "part", "practice", "sheet", "generator", "seed", "trail_length", "near_trail",
            "position", "label", "x", "y", "distance",
            "reached_ms", "segment_ms", "mistakes_before", "time_point",
        )

        /**
         * One row per session, oldest first: the sessions table of
         * `SPEC.md`, "The two tables", which says what each column holds.
         * The columns `part_1…` and `part_2…` hold the first two parts of
         * the test; a part that was not completed has an empty time, never
         * the time limit.
         */
        fun sessionsCsv(records: List<TrailSessionRecord>): String {
            val rows = mutableListOf(sessionColumns)
            for (record in oldestFirst(records)) {
                val settings = record.settings
                val environment = record.environment
                val row = mutableListOf(
                    idText(record.id), record.participant, record.test.id, record.test.version,
                    record.test.language, Timestamp.text(record.startedAt), Timestamp.text(record.finishedAt),
                    Timestamp.seconds(record.startedAt, record.finishedAt), settings.input.id,
                    record.tools.joinToString(" ") { it.id },
                    record.handUsed?.id.orEmpty(), record.writingHand?.id.orEmpty(),
                    settings.seed.toString(), Tables.flag(settings.seedFixed),
                )
                for (index in 0 until 2) {
                    val part = record.summary.parts.getOrNull(index)
                    if (part == null) {
                        row += List(11) { "" }
                        continue
                    }
                    row += listOf(
                        part.id, Tables.flag(part.completed), Tables.flag(part.timedOut), part.reached.toString(),
                        part.targets.toString(), Tables.number(part.timeLimitSeconds, 0),
                        Tables.number(part.totalMs, 1), part.mistakes.toString(),
                        Tables.number(part.interruptedMs, 1),
                        Tables.number(part.trailLength, 4), part.nearTrail.toString(),
                    )
                }
                row += listOf(
                    Tables.number(record.summary.differenceMs, 1), Tables.number(record.summary.ratio, 4),
                    Tables.flag(settings.marksReached), Tables.flag(settings.soundOnMistake),
                    Tables.flag(settings.soundOnReached), Tables.flag(settings.vibrationOnMistake),
                    Tables.flag(settings.resultShown), settings.countdownSeconds.toString(),
                    Tables.number(record.sheets.firstOrNull()?.sheet?.reachMargin, 3),
                    Tables.number(record.display.sheetWidthPoints, 1),
                    Tables.number(record.display.sheetHeightPoints, 1),
                    Tables.number(record.display.circleDiameterPoints, 1),
                    Tables.number(record.display.sheetWidthMm, 1),
                    Tables.number(record.display.sheetHeightMm, 1),
                    Tables.number(record.display.circleDiameterMm, 1),
                    record.display.densityBasis?.id.orEmpty(),
                    environment.deviceModel, environment.system, environment.systemVersion,
                    Tables.number(environment.displayHz, 0), environment.appVersion, environment.appBuild,
                    Tables.number(environment.windowWidth, 1), Tables.number(environment.windowHeight, 1),
                    Tables.number(environment.textScale, 2),
                    record.test.fileSha256.orEmpty(), record.timePoint.orEmpty(),
                    environment.measurementVersion?.toString().orEmpty(),
                )
                rows += row
            }
            return Tables.csv(rows)
        }

        /**
         * One row per circle of every sheet, practice sheets included: the
         * targets table of `SPEC.md`. `segment_ms` is the time since the
         * circle before (for the first circle, since the sheet appeared);
         * `distance` is the straight line from the circle before, in sheet
         * widths; `mistakes_before` counts the mistakes made while this
         * circle was the one due. A circle that was not reached has empty
         * times.
         */
        fun targetsCsv(records: List<TrailSessionRecord>): String {
            val rows = mutableListOf(targetColumns)
            for (record in oldestFirst(records)) {
                for (entry in record.sheets) {
                    val sheet = entry.sheet
                    for ((index, target) in sheet.targets.withIndex()) {
                        val reached = entry.reachedMs.getOrNull(index)
                        val previous = if (index == 0) 0.0 else entry.reachedMs.getOrNull(index - 1)
                        val segment = if (reached != null && previous != null) reached - previous else null
                        val distance = if (index == 0) null
                        else Math.sqrt(target.point.squaredDistance(sheet.targets[index - 1].point))
                        rows += listOf(
                            idText(record.id), record.participant, record.test.id, record.test.version,
                            record.test.language, Timestamp.text(record.startedAt), record.settings.input.id,
                            sheet.partId, Tables.flag(sheet.isPractice), sheet.sheetIndex.toString(), sheet.generator,
                            sheet.seed.toString(), Tables.number(sheet.trailLength, 4), sheet.nearTrail.toString(),
                            (index + 1).toString(), target.label, Tables.number(target.x, 4),
                            Tables.number(target.y, 4), Tables.number(distance, 4),
                            Tables.number(reached, 1), Tables.number(segment, 1),
                            entry.mistakes.count { it.expected == index }.toString(),
                            record.timePoint.orEmpty(),
                        )
                    }
                }
            }
            return Tables.csv(rows)
        }

        // endregion
    }
}
