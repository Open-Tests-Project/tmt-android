@file:UseSerializers(StrictInt::class, StrictLong::class, StrictDouble::class, StrictBoolean::class)

package com.zsimolabs.tmt.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.security.MessageDigest
import java.text.BreakIterator
import java.util.Locale

/**
 * A complete trail-making test as data: the `open-tests/trail-definition`
 * format, version 1, described in `SPEC.md`.
 *
 * A test has one or more parts. Each part is a sheet of circles to connect
 * in order; the order comes from one series (1, 2, 3 …) or from several
 * taken in turn (1, A, 2, B …). The sheets themselves are not in the file:
 * they are generated (see [SheetGenerator]) from the rules in [sheet].
 */
@Serializable
data class TrailDefinition(
    val format: String,
    val formatVersion: Int,
    val id: String,
    /** Changes when a test that has already collected data changes. */
    val version: String,
    /** The test's name in each language. */
    val name: Map<String, String>,
    /** The licence of the texts in this file. */
    val license: String,
    val sources: List<String>,
    /** Used when none of the participant's languages is available. */
    val defaultLanguage: String,
    /** The series the parts draw their labels from, by name. */
    val series: Map<String, Series>,
    val parts: List<Part>,
    val sheet: SheetRules,
    /** What the participant reads, in each language. */
    val texts: Map<String, Texts>,
) {
    /**
     * An ordered list of labels: counting numbers, or labels written out
     * for each language (letters differ between alphabets).
     */
    @Serializable
    data class Series(
        /** The series is the numbers from this one upwards. */
        val numbersFrom: Long? = null,
        /** The labels in order, by language. The key `"*"` serves every language that has no list of its own. */
        val labels: Map<String, List<String>>? = null,
    ) {
        /** The first [count] labels, or null when the series is shorter. */
        internal fun labels(count: Int, language: String): List<String>? {
            if (numbersFrom != null) return (0 until count).map { (numbersFrom + it).toString() }
            val list = labels?.get(language) ?: labels?.get("*") ?: return null
            return if (list.size >= count) list.take(count) else null
        }
    }

    @Serializable
    data class Part(
        val id: String,
        /** Names of the series to take labels from, in turn. */
        val series: List<String>,
        /** Circles on the sheet. */
        val targets: Int,
        /** Circles on the practice sheet shown before it; 0 for no practice. */
        val practiceTargets: Int,
        /**
         * When given, every timed sheet of the part has a trail whose
         * length is inside this band. Parts that are to be compared (A and
         * B) should have the same band.
         */
        val trailLength: LengthBand? = null,
        /**
         * When given, the timed sheet of the part ends this many seconds
         * after it appeared, finished or not. Practice sheets have no limit.
         */
        val timeLimitSeconds: Double? = null,
    )

    /**
     * The shortest and the longest trail a sheet may have, both included,
     * in units of the sheet's width. The length is that of the straight
     * lines from the first circle to the last.
     */
    @Serializable
    data class LengthBand(val from: Double, val to: Double) {
        /** Nothing when the band is the wrong way round: it holds no sheet. */
        internal val range: ClosedFloatingPointRange<Double>? get() = if (from <= to) from..to else null
    }

    @Serializable
    data class SheetRules(
        /** The sheet's width divided by its height. The sheet keeps this shape on every device. */
        val aspectRatio: Double,
        /** A circle's diameter, in units of the sheet's width. */
        val circleDiameter: Double,
        /**
         * How far outside its edge the circle that is due is still reached,
         * in units of the circle's diameter; nothing when absent. A touch
         * or a line that stops just short of the circle then counts. A
         * wrong circle is a mistake only when the circle itself is entered.
         */
        val reachMargin: Double? = null,
    )

    @Serializable
    data class Texts(
        /** One sentence about the test, for lists of tests. */
        val about: String? = null,
        /** How to answer by touching each circle, and what happens on a mistake. */
        val howToTap: String,
        /** How to answer by drawing a line, and what happens on a mistake. */
        val howToDraw: String,
        /** By part id. */
        val parts: Map<String, PartTexts>,
        /** Shown when the last sheet is done. */
        val finished: String,
    )

    /**
     * Instructions of one part. `{sequence}` is replaced by the first
     * labels of the sheet ("1, A, 2, B, 3, C"), `{first}` and `{last}` by
     * its first and last label: see [fill].
     */
    @Serializable
    data class PartTexts(
        val title: String,
        /** Before the practice sheet. */
        val practice: String,
        /** Before the sheet that is timed. */
        val trial: String,
    )

    // region Labels

    /** The languages the test has texts in, in the order of their codes. */
    val languages: List<String> get() = texts.keys.sorted()

    /**
     * The best language for the participant: the first of [preferred] that
     * the test has (comparing the language code only), else the default.
     */
    fun language(preferred: List<String>): String {
        for (candidate in preferred) {
            val code = candidate.split('-', '_').firstOrNull { it.isNotEmpty() } ?: candidate
            if (candidate in texts) return candidate
            if (code in texts) return code
        }
        return defaultLanguage
    }

    fun displayName(language: String): String = name[language] ?: name[defaultLanguage] ?: id

    /**
     * The labels of a sheet in trail order: the part's series taken in
     * turn. Throws [TrailFileException] when a series is missing or too short.
     */
    @Throws(TrailFileException::class)
    fun labels(part: Part, count: Int, language: String): List<String> {
        if (part.series.isEmpty()) throw TrailFileException(listOf(Problem.partWithoutSeries(part.id)))
        val lists = part.series.mapIndexed { turn, name ->
            val series = series[name] ?: throw TrailFileException(listOf(Problem.unknownSeries(part.id, name)))
            // The series that come first in the turn may need one label more.
            val needed = maxOf(0, count - turn + part.series.size - 1) / part.series.size
            series.labels(needed, language)
                ?: throw TrailFileException(listOf(Problem.seriesTooShort(part.id, name, language, needed)))
        }
        return (0 until count).map { lists[it % lists.size][it / lists.size] }
    }

    // endregion

    // region Checking

    /**
     * Everything that is wrong, in the order a reader would fix it. Empty
     * for a test that can be run. The shared cases say, for many files,
     * what has to be found.
     */
    fun problems(): List<Problem> {
        val found = mutableListOf<Problem>()
        if (id.all(::isSpace)) found += Problem.missingId
        if (version.all(::isSpace)) found += Problem.missingVersion
        if (defaultLanguage !in texts) found += Problem.defaultLanguageWithoutTexts(defaultLanguage)
        if (!(sheet.aspectRatio >= 0.5 && sheet.aspectRatio <= 2.0)) found += Problem.sheetShapeOutOfRange
        if (!(sheet.circleDiameter >= 0.04 && sheet.circleDiameter <= 0.2)) found += Problem.circleSizeOutOfRange
        val sheetIsSound = Problem.sheetShapeOutOfRange !in found && Problem.circleSizeOutOfRange !in found
        // Circles are at least one and a half diameters apart, so up to 0.2
        // the margins of two circles in a row cannot meet.
        sheet.reachMargin?.let { if (!(it >= 0.0 && it <= 0.2)) found += Problem.reachMarginOutOfRange }

        for ((name, series) in series.toSortedMap()) {
            if ((series.numbersFrom == null) == (series.labels == null)) found += Problem.seriesNeedsNumbersOrLabels(name)
        }
        if (parts.isEmpty()) found += Problem.noParts
        val seen = mutableSetOf<String>()
        for (part in parts) if (!seen.add(part.id)) found += Problem.repeatedPart(part.id)

        for (language in languages) {
            val text = texts.getValue(language)
            if (name[language].orEmpty().all(::isSpace)) found += Problem.missingName(language)
            for ((key, value) in listOf("howToTap" to text.howToTap, "howToDraw" to text.howToDraw, "finished" to text.finished)) {
                if (value.all(::isSpaceOrLineBreak)) found += Problem.emptyText(language, key)
            }
        }

        for (part in parts) {
            if (part.targets < 2) found += Problem.tooFewTargets(part.id)
            if (part.practiceTargets != 0 && part.practiceTargets !in 2..maxOf(2, part.targets)) {
                found += Problem.practiceOutOfRange(part.id)
            }
            for (language in languages) {
                val partTexts = texts.getValue(language).parts[part.id]
                if (partTexts == null) {
                    found += Problem.missingPartTexts(part.id, language)
                    continue
                }
                val needed = if (part.practiceTargets == 0) listOf("title" to partTexts.title, "trial" to partTexts.trial)
                else listOf("title" to partTexts.title, "practice" to partTexts.practice, "trial" to partTexts.trial)
                for ((key, value) in needed) {
                    if (value.all(::isSpaceOrLineBreak)) found += Problem.emptyText(language, "${part.id}.$key")
                }
                if (part.targets < 2) continue
                try {
                    val used = mutableSetOf<String>()
                    for (label in labels(part, part.targets, language)) {
                        if (label.isEmpty() || characters(label) > 3) found += Problem.labelTooLong(part.id, language, label)
                        if (!used.add(label)) found += Problem.repeatedLabel(part.id, language, label)
                    }
                } catch (problem: TrailFileException) {
                    for (one in problem.problems) if (one !in found) found += one
                }
            }
            part.timeLimitSeconds?.let { if (!(it >= 1)) found += Problem.timeLimitOutOfRange(part.id) }
            var bandIsSound = true
            part.trailLength?.let { band ->
                if (!(band.from > 0 && band.from <= band.to)) {
                    found += Problem.trailLengthOutOfOrder(part.id)
                    bandIsSound = false
                }
            }
            // One sheet of each size is made, to learn now and not in front
            // of a participant that the circles do not fit; and three
            // sheets inside the band, to learn the same about the band.
            if (sheetIsSound && part.targets >= 2) {
                var fits = true
                for (count in sortedSetOf(part.targets, part.practiceTargets)) {
                    if (count < 2) continue
                    if (!canBeMade(sheet = 0, count = count, band = null)) {
                        found += Problem.sheetCannotBeMade(part.id, count)
                        if (count == part.targets) fits = false
                    }
                }
                val band = part.trailLength
                if (fits && bandIsSound && band != null) {
                    if (!(0 until 3).all { canBeMade(sheet = it, count = part.targets, band = band.range) }) {
                        found += Problem.trailLengthCannotBeMet(part.id)
                    }
                }
            }
        }
        return found
    }

    /** Whether the generator finds this sheet of session seed 0. */
    private fun canBeMade(sheet: Int, count: Int, band: ClosedFloatingPointRange<Double>?): Boolean = try {
        SheetGenerator.points(SheetGenerator.sheetSeed(0, sheet), count, this.sheet.aspectRatio, this.sheet.circleDiameter, band)
        true
    } catch (_: SheetGeneratorException) {
        false
    }

    // endregion

    /** The definition as a JSON document. */
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FORMAT = "open-tests/trail-definition"
        const val CURRENT_FORMAT_VERSION = 1

        /**
         * The full test, with 25 circles on each sheet, and the short form
         * with 13 larger ones for small screens. They are two tests: their
         * times cannot be compared.
         */
        val bundledIds = listOf("trail-making", "trail-making-short")

        internal val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            prettyPrint = true
        }

        /** One of the tests that come with the app. */
        fun bundled(id: String): TrailDefinition {
            val stream = TrailDefinition::class.java.getResourceAsStream("/trail-definitions/$id.json")
                ?: throw TrailFileException(listOf(Problem.unreadable("no bundled test \"$id\"")))
            return load(stream.use { it.readBytes() })
        }

        /**
         * Reads a definition and checks it completely. Throws
         * [TrailFileException] with everything that is wrong with it. A
         * file that cannot be read at all, or is of another kind or
         * version, has that one problem.
         */
        @Throws(TrailFileException::class)
        fun load(bytes: ByteArray): TrailDefinition {
            val top = try {
                Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true))
            } catch (_: SerializationException) {
                fail(Problem.unreadable("it is not a JSON object"))
            } catch (_: CharacterCodingException) {
                fail(Problem.unreadable("it is not a JSON object"))
            }
            if (top !is JsonObject) fail(Problem.unreadable("it is not a JSON object"))

            // The two values that say what the file is. Either may be
            // missing; one of the wrong kind makes the file unreadable.
            val format = when (val value = top["format"]) {
                null, JsonNull -> null
                is JsonPrimitive -> if (value.isString) value.content else fail(Problem.unreadable("it is not a JSON object"))
                else -> fail(Problem.unreadable("it is not a JSON object"))
            }
            val version = when (val value = top["formatVersion"]) {
                null, JsonNull -> null
                is JsonPrimitive -> value.takeIf { !it.isString && it.booleanOrNull == null }?.doubleOrNull
                    ?.takeIf { it == Math.rint(it) && Math.abs(it) <= Int.MAX_VALUE }?.toInt()
                    ?: fail(Problem.unreadable("it is not a JSON object"))
                else -> fail(Problem.unreadable("it is not a JSON object"))
            }
            if (format != FORMAT) fail(Problem.notATrailDefinition(format.orEmpty()))
            if (version != CURRENT_FORMAT_VERSION) fail(Problem.unsupportedVersion(version ?: 0))

            val definition = try {
                json.decodeFromJsonElement(serializer(), top)
            } catch (error: SerializationException) {
                fail(Problem.unreadable(error.message.orEmpty().lineSequence().first()))
            } catch (error: IllegalArgumentException) {
                fail(Problem.unreadable(error.message.orEmpty().lineSequence().first()))
            }
            val problems = definition.problems()
            if (problems.isNotEmpty()) throw TrailFileException(problems)
            return definition
        }

        @Throws(TrailFileException::class)
        fun load(text: String): TrailDefinition = load(text.encodeToByteArray())

        /** SHA-256 of a file in lowercase hexadecimal: what `shasum -a 256` prints, and what a session saves. */
        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /**
         * The instruction text with its placeholders filled in.
         * `{sequence}` is the start of the trail: up to six labels, and
         * never the last two, so that "… and so on, up to …" still has
         * somewhere to go.
         */
        fun fill(text: String, labels: List<String>): String {
            val shown = minOf(6, maxOf(2, labels.size - 2))
            return text.replace("{sequence}", labels.take(shown).joinToString(", "))
                .replace("{first}", labels.firstOrNull().orEmpty())
                .replace("{last}", labels.lastOrNull().orEmpty())
        }

        private fun fail(problem: Problem): Nothing = throw TrailFileException(listOf(problem))

        /**
         * A tab, a space of any width or a zero-width space: what the iOS core
         * takes away before it asks whether an id or a name is empty.
         */
        private fun isSpace(character: Char): Boolean =
            character == '\t' || character == '\u200B' || Character.getType(character) == Character.SPACE_SEPARATOR.toInt()

        /** The same, and the line breaks: for the texts. */
        private fun isSpaceOrLineBreak(character: Char): Boolean =
            isSpace(character) || character in "\n\u000B\u000C\r\u0085\u2028\u2029"

        /**
         * The characters of a label as a reader counts them: a letter with
         * an accent written as a separate sign is one, however many code
         * points it takes.
         */
        internal fun characters(text: String): Int {
            val breaks = BreakIterator.getCharacterInstance(Locale.ROOT)
            breaks.setText(text)
            var count = 0
            while (breaks.next() != BreakIterator.DONE) count += 1
            return count
        }
    }
}
