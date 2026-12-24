package com.zsimolabs.tmt.core

/**
 * One thing that keeps a file from being used as a test.
 *
 * The [code] and the [values] are the same on every platform: the shared
 * cases (`definition-cases.json`) list, for many files, the codes and values
 * an app must find. The [sentence] is this core's own wording, in English,
 * the one the iOS core gives.
 */
data class Problem(
    val code: Code,
    val sentence: String,
    /** Where the problem is: a part, a series, a language, a label, a text. */
    val values: Map<String, Any> = emptyMap(),
) {
    /** The codes of the shared cases; [id] is how a code is written there. */
    enum class Code(val id: String) {
        // The file as a whole
        UNREADABLE("unreadable"),
        NOT_A_TRAIL_DEFINITION("notATrailDefinition"),
        UNSUPPORTED_VERSION("unsupportedVersion"),

        // Identity, languages and texts
        MISSING_ID("missingID"),
        MISSING_VERSION("missingVersion"),
        DEFAULT_LANGUAGE_WITHOUT_TEXTS("defaultLanguageWithoutTexts"),
        MISSING_NAME("missingName"),
        MISSING_PART_TEXTS("missingPartTexts"),
        EMPTY_TEXT("emptyText"),

        // Parts, series and labels
        NO_PARTS("noParts"),
        REPEATED_PART("repeatedPart"),
        PART_WITHOUT_SERIES("partWithoutSeries"),
        UNKNOWN_SERIES("unknownSeries"),
        SERIES_NEEDS_NUMBERS_OR_LABELS("seriesNeedsNumbersOrLabels"),
        SERIES_TOO_SHORT("seriesTooShort"),
        TOO_FEW_TARGETS("tooFewTargets"),
        PRACTICE_OUT_OF_RANGE("practiceOutOfRange"),
        REPEATED_LABEL("repeatedLabel"),
        LABEL_TOO_LONG("labelTooLong"),
        TIME_LIMIT_OUT_OF_RANGE("timeLimitOutOfRange"),
        TRAIL_LENGTH_OUT_OF_ORDER("trailLengthOutOfOrder"),

        // The sheet
        SHEET_SHAPE_OUT_OF_RANGE("sheetShapeOutOfRange"),
        CIRCLE_SIZE_OUT_OF_RANGE("circleSizeOutOfRange"),
        REACH_MARGIN_OUT_OF_RANGE("reachMarginOutOfRange"),
        SHEET_CANNOT_BE_MADE("sheetCannotBeMade"),
        TRAIL_LENGTH_CANNOT_BE_MET("trailLengthCannotBeMet"),
    }

    internal companion object {
        fun unreadable(detail: String) = Problem(Code.UNREADABLE, "The file could not be read: $detail")

        fun notATrailDefinition(format: String) = Problem(
            Code.NOT_A_TRAIL_DEFINITION, "This is not a trail-making test file (its format is \"$format\").",
            mapOf("format" to format),
        )

        fun unsupportedVersion(version: Int) = Problem(
            Code.UNSUPPORTED_VERSION,
            "The file uses version $version of the format; this app reads version ${TrailDefinition.CURRENT_FORMAT_VERSION}.",
            mapOf("version" to version),
        )

        val missingId = Problem(Code.MISSING_ID, "The test has no id.")
        val missingVersion = Problem(Code.MISSING_VERSION, "The test has no version.")
        val noParts = Problem(Code.NO_PARTS, "The test has no parts.")

        fun repeatedPart(part: String) = Problem(Code.REPEATED_PART, "Two parts have the id \"$part\".", mapOf("part" to part))

        fun defaultLanguageWithoutTexts(language: String) = Problem(
            Code.DEFAULT_LANGUAGE_WITHOUT_TEXTS, "The default language \"$language\" has no texts.", mapOf("language" to language),
        )

        fun missingName(language: String) =
            Problem(Code.MISSING_NAME, "The test has no name in \"$language\".", mapOf("language" to language))

        fun partWithoutSeries(part: String) =
            Problem(Code.PART_WITHOUT_SERIES, "Part $part names no series.", mapOf("part" to part))

        fun unknownSeries(part: String, series: String) = Problem(
            Code.UNKNOWN_SERIES, "Part $part uses the series \"$series\", which the file does not define.",
            mapOf("part" to part, "series" to series),
        )

        fun seriesNeedsNumbersOrLabels(series: String) = Problem(
            Code.SERIES_NEEDS_NUMBERS_OR_LABELS,
            "The series \"$series\" needs either numbersFrom or labels, not both and not neither.",
            mapOf("series" to series),
        )

        fun seriesTooShort(part: String, series: String, language: String, needed: Int) = Problem(
            Code.SERIES_TOO_SHORT,
            "Part $part needs $needed labels from the series \"$series\" in \"$language\", and it has fewer.",
            mapOf("part" to part, "series" to series, "language" to language, "needed" to needed),
        )

        fun tooFewTargets(part: String) =
            Problem(Code.TOO_FEW_TARGETS, "Part $part needs at least 2 circles.", mapOf("part" to part))

        fun practiceOutOfRange(part: String) = Problem(
            Code.PRACTICE_OUT_OF_RANGE,
            "The practice of part $part needs 0 circles (no practice) or between 2 and the number of circles of the part.",
            mapOf("part" to part),
        )

        fun repeatedLabel(part: String, language: String, label: String) = Problem(
            Code.REPEATED_LABEL, "In part $part, the label \"$label\" appears twice in \"$language\".",
            mapOf("part" to part, "language" to language, "label" to label),
        )

        fun labelTooLong(part: String, language: String, label: String) = Problem(
            Code.LABEL_TOO_LONG, "In part $part, the label \"$label\" in \"$language\" is empty or longer than 3 characters.",
            mapOf("part" to part, "language" to language, "label" to label),
        )

        fun missingPartTexts(part: String, language: String) = Problem(
            Code.MISSING_PART_TEXTS, "Part $part has no texts in \"$language\".", mapOf("part" to part, "language" to language),
        )

        fun emptyText(language: String, text: String) = Problem(
            Code.EMPTY_TEXT, "The text \"$text\" is empty in \"$language\".", mapOf("language" to language, "text" to text),
        )

        val sheetShapeOutOfRange =
            Problem(Code.SHEET_SHAPE_OUT_OF_RANGE, "The sheet's aspectRatio must be between 0.5 and 2.")
        val circleSizeOutOfRange =
            Problem(Code.CIRCLE_SIZE_OUT_OF_RANGE, "The sheet's circleDiameter must be between 0.04 and 0.2 of its width.")
        val reachMarginOutOfRange = Problem(
            Code.REACH_MARGIN_OUT_OF_RANGE, "The sheet's reachMargin must be between 0 and 0.2 of a circle's diameter.",
        )

        fun timeLimitOutOfRange(part: String) = Problem(
            Code.TIME_LIMIT_OUT_OF_RANGE, "The timeLimitSeconds of part $part must be at least 1.", mapOf("part" to part),
        )

        fun trailLengthOutOfOrder(part: String) = Problem(
            Code.TRAIL_LENGTH_OUT_OF_ORDER,
            "The trailLength of part $part needs a positive \"from\" that is not larger than its \"to\".",
            mapOf("part" to part),
        )

        fun sheetCannotBeMade(part: String, targets: Int) = Problem(
            Code.SHEET_CANNOT_BE_MADE,
            "A sheet with $targets circles of this size cannot be made (part $part): use fewer or smaller circles.",
            mapOf("part" to part, "targets" to targets),
        )

        fun trailLengthCannotBeMet(part: String) = Problem(
            Code.TRAIL_LENGTH_CANNOT_BE_MET,
            "No sheet of part $part has a trail inside its trailLength band, or too few have: widen the band or " +
                "move it (reference_layout.py survey, in the shared repository, prints the lengths of many sheets).",
            mapOf("part" to part),
        )
    }
}

/**
 * Why a file cannot be used as a test: every problem found, each with the
 * code of the shared cases and a sentence for the researcher who wrote the
 * file.
 */
class TrailFileException(val problems: List<Problem>) : Exception(problems.joinToString(" ") { it.sentence }) {
    val messages: List<String> get() = problems.map { it.sentence }
}
