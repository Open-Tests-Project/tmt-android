package com.zsimolabs.tmt.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DefinitionTest {
    private fun text(value: String) = JsonPrimitive(value)
    private fun number(value: Number) = JsonPrimitive(value)
    private fun list(vararg values: String) = JsonArray(values.map(::JsonPrimitive))
    private fun band(from: Double, to: Double) = JsonObject(mapOf("from" to number(from), "to" to number(to)))

    /** What is found in the 25-circle test after these changes, each problem as a line. */
    private fun problems(vararg changes: Pair<String, JsonElement?>): List<String> =
        unchecked(file("trail-making", *changes)).problems().map { it.line }

    @Test
    fun theBundledTestsAreSound() {
        for (id in TrailDefinition.bundledIds) {
            val definition = TrailDefinition.bundled(id)
            assertTrue(definition.problems().isEmpty())
            assertEquals(id, definition.id)
        }
        val definition = standard()
        assertEquals(listOf("en", "it"), definition.languages)
        assertEquals(listOf("A", "B"), definition.parts.map { it.id })
        assertEquals(listOf(25, 25), definition.parts.map { it.targets })
    }

    @Test
    fun theShortFormIsATestOfItsOwn() {
        val short = TrailDefinition.bundled("trail-making-short")
        val full = standard()
        assertNotEquals(full.id, short.id)
        assertNotEquals(full.displayName("en"), short.displayName("en"))
        assertEquals(listOf(13, 13), short.parts.map { it.targets })
        assertEquals(listOf(6, 6), short.parts.map { it.practiceTargets })
        // Larger circles on a narrower sheet.
        assertTrue(short.sheet.circleDiameter > 1.8 * full.sheet.circleDiameter)
        assertTrue(short.sheet.aspectRatio < full.sheet.aspectRatio)
        assertEquals(listOf("6", "F", "7"), short.labels(short.parts[1], 13, "en").takeLast(3))
        // The same instructions, with the short sheets' own labels.
        assertEquals(full.texts.getValue("en").parts, short.texts.getValue("en").parts)
        val practice = short.labels(short.parts[1], 6, "en")
        assertTrue(
            TrailDefinition.fill(short.texts.getValue("en").parts.getValue("B").practice, practice)
                .contains("1, A, 2, B and so on, up to C."),
        )
        assertEquals(listOf(6, 13, 6, 13), TrailPlan.create(short, "it", 11).sheets.map { it.targets.size })
    }

    @Test
    fun partATakesNumbersAndPartBTakesNumbersAndLettersInTurn() {
        val definition = standard()
        val (a, b) = definition.parts
        assertEquals((1..25).map { it.toString() }, definition.labels(a, 25, "en"))
        val english = definition.labels(b, 25, "en")
        assertEquals(listOf("1", "A", "2", "B", "3", "C"), english.take(6))
        assertEquals(listOf("K", "12", "L", "13"), english.takeLast(4))
        assertEquals(25, english.size)
        // The Italian alphabet has no J and K.
        assertEquals(listOf("L", "11", "M", "12", "N", "13"), definition.labels(b, 25, "it").takeLast(6))
        assertEquals(listOf("1", "A", "2", "B", "3", "C", "4", "D"), definition.labels(b, 8, "it"))
    }

    @Test
    fun instructionsNameTheSheetsOwnLabels() {
        val definition = standard()
        val labels = definition.labels(definition.parts[1], 8, "en")
        val text = TrailDefinition.fill(definition.texts.getValue("en").parts.getValue("B").practice, labels)
        assertTrue(text.contains("1, A, 2, B, 3, C and so on, up to D."))
        assertTrue(!text.contains("{"))
        // A short sheet names fewer labels, never its last two.
        assertEquals("1, 2 … 4", TrailDefinition.fill("{sequence} … {last}", listOf("1", "2", "3", "4")))
        assertEquals("1, 2 … 2", TrailDefinition.fill("{sequence} … {last}", listOf("1", "2")))
        assertEquals("1 to 4", TrailDefinition.fill("{first} to {last}", listOf("1", "2", "3", "4")))
    }

    @Test
    fun theParticipantsLanguageIsChosen() {
        val definition = standard()
        assertEquals("it", definition.language(listOf("it-IT", "en")))
        assertEquals("it", definition.language(listOf("it_IT")))
        assertEquals("en", definition.language(listOf("fr-FR", "de")))
        assertEquals("en", definition.language(emptyList()))
        assertEquals("Trail Making Test", definition.displayName("it"))
        assertEquals("Trail Making Test", definition.displayName("fr"))
    }

    @Test
    fun aDefinitionSurvivesWritingAndReading() {
        for (id in TrailDefinition.bundledIds) {
            val definition = TrailDefinition.bundled(id)
            assertEquals(definition, TrailDefinition.load(definition.toJson()))
        }
    }

    @Test
    fun everyMistakeInAFileIsNamed() {
        assertEquals(listOf("missingID"), problems("/id" to text(" ")))
        assertEquals(listOf("missingVersion"), problems("/version" to text("")))
        assertEquals(listOf("noParts"), problems("/parts" to JsonArray(emptyList())))
        assertTrue("repeatedPart part=A" in problems("/parts/1/id" to text("A")))
        assertEquals(listOf("defaultLanguageWithoutTexts language=fr"), problems("/defaultLanguage" to text("fr")))
        assertEquals(listOf("missingName language=it"), problems("/name/it" to null))
        assertEquals(listOf("unknownSeries part=A series=digits"), problems("/parts/0/series" to list("digits")))
        assertEquals(listOf("partWithoutSeries part=A"), problems("/parts/0/series" to list()))
        assertTrue(
            "repeatedLabel label=1 language=en part=B" in
                problems("/series/letters" to JsonObject(mapOf("numbersFrom" to number(1)))),
        )
        assertEquals(
            listOf("seriesNeedsNumbersOrLabels series=numbers"),
            problems("/series/numbers/labels" to JsonObject(mapOf("*" to list("1")))),
        )
        // 27 circles in part B need 13 letters; the alphabets in the file have 12.
        assertEquals(
            listOf(
                "seriesTooShort language=en needed=13 part=B series=letters",
                "seriesTooShort language=it needed=13 part=B series=letters",
            ),
            problems("/parts/1/targets" to number(27)),
        )
        assertEquals(listOf("tooFewTargets part=A"), problems("/parts/0/targets" to number(1), "/parts/0/practiceTargets" to number(0)))
        assertEquals(listOf("practiceOutOfRange part=A"), problems("/parts/0/practiceTargets" to number(1)))
        assertEquals(listOf("practiceOutOfRange part=A"), problems("/parts/0/practiceTargets" to number(26)))
        assertTrue("repeatedLabel label=A language=en part=B" in problems("/series/letters/labels/en/2" to text("A")))
        assertEquals(listOf("labelTooLong label=Alpha language=en part=B"), problems("/series/letters/labels/en/0" to text("Alpha")))
        assertEquals(listOf("missingPartTexts language=it part=B"), problems("/texts/it/parts/B" to null))
        assertEquals(listOf("emptyText language=en text=howToDraw"), problems("/texts/en/howToDraw" to text(" ")))
        assertEquals(listOf("emptyText language=en text=finished"), problems("/texts/en/finished" to text("\n \u2028")))
        assertEquals(listOf("emptyText language=en text=A.trial"), problems("/texts/en/parts/A/trial" to text("")))
        assertEquals(listOf("sheetShapeOutOfRange"), problems("/sheet/aspectRatio" to number(3)))
        assertEquals(listOf("circleSizeOutOfRange"), problems("/sheet/circleDiameter" to number(0.5)))
        assertEquals(
            listOf("sheetCannotBeMade part=A targets=25", "sheetCannotBeMade part=B targets=25"),
            problems("/sheet/circleDiameter" to number(0.2)),
        )
        assertEquals(listOf("trailLengthOutOfOrder part=A"), problems("/parts/0/trailLength" to band(6.3, 6.1)))
        assertEquals(listOf("trailLengthOutOfOrder part=A"), problems("/parts/0/trailLength" to band(0.0, 6.1)))
        assertEquals(listOf("trailLengthCannotBeMet part=B"), problems("/parts/1/trailLength" to band(12.0, 13.0)))
        assertEquals(listOf("reachMarginOutOfRange"), problems("/sheet/reachMargin" to number(0.3)))
        assertEquals(listOf("reachMarginOutOfRange"), problems("/sheet/reachMargin" to number(-0.1)))
        assertEquals(listOf("timeLimitOutOfRange part=B"), problems("/parts/1/timeLimitSeconds" to number(0)))
        // A part with one circle is said to have too few, and nothing more
        // is said about its practice sheet or about sheets that were never tried.
        assertEquals(listOf("tooFewTargets part=A"), problems("/parts/0/targets" to number(1), "/parts/0/practiceTargets" to number(2)))
        // Neither a margin nor a time limit is required.
        assertTrue(problems("/sheet/reachMargin" to null, "/parts/0/timeLimitSeconds" to JsonNull).isEmpty())
        // A band is not required.
        assertTrue(problems("/parts/0/trailLength" to null, "/parts/1/trailLength" to null).isEmpty())
        // A part without practice needs no practice text.
        assertTrue(problems("/parts/0/practiceTargets" to number(0), "/texts/en/parts/A/practice" to text("")).isEmpty())
        // Every problem has a sentence for the researcher.
        val several = unchecked(file("trail-making", "/parts/1/targets" to number(27), "/sheet/aspectRatio" to number(3), "/id" to text("")))
        assertEquals(4, several.problems().size)
        assertTrue(several.problems().all { it.sentence.isNotBlank() })
    }

    @Test
    fun aSpaceThatIsNotAnOrdinarySpaceIsStillASpace() {
        // A no-break space and an ideographic space, and a tab.
        assertEquals(listOf("missingID"), problems("/id" to text("\u00A0\u3000\t")))
        // A line break is not a space for an id, and it is for a text.
        assertTrue(problems("/id" to text("\n")).isEmpty())
        assertEquals(listOf("emptyText language=it text=B.title"), problems("/texts/it/parts/B/title" to text("\r\n\t")))
    }

    @Test
    fun aLabelIsCountedAsAReaderCountsIt() {
        assertEquals(3, TrailDefinition.characters("abc"))
        assertEquals(3, TrailDefinition.characters("a\u0301b\u0301c\u0301"))
        assertEquals(0, TrailDefinition.characters(""))
        assertEquals(4, TrailDefinition.characters("a\u0301bcd"))
        assertTrue(problems("/series/letters/labels/en/0" to text("a\u0301b\u0301c\u0301")).isEmpty())
    }

    @Test
    fun filesThatAreNotTestsAreRefusedInWords() {
        fun refused(text: String): Problem = assertFailsWith<TrailFileException> { TrailDefinition.load(text) }.problems.single()
        assertEquals(Problem.unreadable("it is not a JSON object"), refused("hello"))
        assertEquals(Problem.unreadable("it is not a JSON object"), refused("[]"))
        assertEquals(Problem.notATrailDefinition("open-tests/iat-definition"), refused("""{"format":"open-tests/iat-definition","formatVersion":1}"""))
        assertEquals(Problem.notATrailDefinition(""), refused("{}"))
        assertEquals(Problem.unsupportedVersion(2), refused("""{"format":"open-tests/trail-definition","formatVersion":2}"""))
        assertEquals(Problem.unsupportedVersion(0), refused("""{"format":"open-tests/trail-definition"}"""))
        // A version written as a text is not a version.
        assertEquals(Problem.Code.UNREADABLE, refused("""{"format":"open-tests/trail-definition","formatVersion":"1"}""").code)
        val bare = refused("""{"format":"open-tests/trail-definition","formatVersion":1}""")
        assertEquals(Problem.Code.UNREADABLE, bare.code)
        assertTrue(bare.sentence.startsWith("The file could not be read: "))
        // A file that is not text in UTF-8.
        val bytes = assertFailsWith<TrailFileException> { TrailDefinition.load(byteArrayOf(0x7B, 0xFF.toByte(), 0x7D)) }
        assertEquals(Problem.Code.UNREADABLE, bytes.problems.single().code)
        // A file that can be read and is wrong is refused with everything that is wrong.
        val broken = file("trail-making", "/parts/0/series" to list("digits"), "/version" to text(""))
        val problems = assertFailsWith<TrailFileException> { TrailDefinition.load(broken.toString()) }.problems
        assertEquals(listOf("missingVersion", "unknownSeries part=A series=digits"), problems.map { it.line })
    }

    @Test
    fun aValueOfTheWrongKindMakesTheFileUnreadable() {
        fun code(vararg changes: Pair<String, JsonElement?>): String = try {
            TrailDefinition.load(file("trail-making", *changes).toString())
            "accepted"
        } catch (refused: TrailFileException) {
            refused.problems.joinToString(" ") { it.code.id }
        }
        assertEquals("unreadable", code("/parts/0/targets" to text("25")))
        assertEquals("unreadable", code("/parts/0/targets" to number(25.5)))
        assertEquals("accepted", code("/parts/0/targets" to number(25.0)))
        assertEquals("unreadable", code("/id" to number(7)))
        assertEquals("unreadable", code("/sheet/aspectRatio" to text("0.75")))
        assertEquals("unreadable", code("/sheet/aspectRatio" to JsonNull))
        assertEquals("unreadable", code("/license" to null))
        assertEquals("unreadable", code("/sources" to text("none")))
        assertEquals("accepted", code("/texts/en/about" to null))
        // A number larger than an Int holds is still read: what is wrong with it is said in words.
        assertTrue(code("/series/numbers/numbersFrom" to number(5_000_000_000)).startsWith("labelTooLong labelTooLong"))
        assertEquals("accepted", code("/series/numbers/numbersFrom" to number(100.0)))
    }

    @Test
    fun aPlanHasPracticeAndTrialSheetsForEachPart() {
        val definition = standard()
        val plan = TrailPlan.create(definition, "it", 2026)
        assertEquals(listOf("A", "A", "B", "B"), plan.sheets.map { it.partId })
        assertEquals(listOf(true, false, true, false), plan.sheets.map { it.isPractice })
        assertEquals(listOf(8, 25, 8, 25), plan.sheets.map { it.targets.size })
        assertEquals(listOf(0, 1, 2, 3), plan.sheets.map { it.sheetIndex })
        assertEquals(listOf("N", "13"), plan.sheets[3].targets.takeLast(2).map { it.label })
        assertEquals(plan, TrailPlan.create(definition, "it", 2026))
        assertNotEquals(plan, TrailPlan.create(definition, "it", 2027))

        // The timed sheets carry the part's time limit, the practice sheets
        // none; every sheet carries the margin.
        assertEquals(listOf(null, 300.0, null, 300.0), plan.sheets.map { it.timeLimitSeconds })
        assertTrue(plan.sheets.all { it.reachMargin == 0.1 && Math.abs(it.reachRadius - 0.06) < 1e-12 })

        val withoutPractice = unchecked(file("trail-making", "/parts/0/practiceTargets" to number(0)))
        assertEquals(listOf(false, true, false), TrailPlan.create(withoutPractice, "en", 1).sheets.map { it.isPractice })
        // A session draws its own seed when none is given.
        val drawn = TrailPlan.create(definition, "en")
        assertTrue(drawn.seed in 0..TrailSheet.MAXIMUM_SEED)
        assertEquals(drawn, TrailPlan.create(definition, "en", drawn.seed))
    }
}
