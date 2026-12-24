package com.zsimolabs.tmt.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The shared cases: test files every app must refuse, each with what is
 * wrong with it, and files every app must accept. The file comes from the
 * shared repository (`trail-making/cases/definition-cases.json`) and is the
 * same for every platform.
 */
class DefinitionCasesTest {
    private val shared = Json.parseToJsonElement(resource("definition-cases.json")).jsonObject
    private val cases = shared.getValue("cases").jsonArray.map { it.jsonObject }
    private val codes = shared.getValue("codes").jsonObject.keys

    private fun problems(case: JsonObject) = case.getValue("problems").jsonArray.map { it.jsonObject }

    /** The file the case describes. */
    private fun file(case: JsonObject): String {
        case["text"]?.let { return it.jsonPrimitive.content }
        var document: JsonElement = Json.parseToJsonElement(resource("trail-definitions/${case.getValue("base").jsonPrimitive.content}.json"))
        for (change in case["changes"]?.jsonArray.orEmpty()) document = changed(document, change.jsonObject)
        return document.toString()
    }

    /** What the case expects, one line for each problem, sorted. */
    private fun expected(case: JsonObject): List<String> = problems(case).map { problem ->
        val code = problem.getValue("code").jsonPrimitive.content
        // How an app words what it could not read is its own.
        line(code, if (code == "unreadable") emptyMap() else problem.filterKeys { it != "code" })
    }.sorted()

    /** Everything this core finds wrong with a file, in the same lines. */
    private fun found(file: String): List<String> = try {
        TrailDefinition.load(file)
        emptyList()
    } catch (refused: TrailFileException) {
        refused.problems.map { if (it.code == Problem.Code.UNREADABLE) it.code.id else it.line }.sorted()
    }

    @Test
    fun everySharedCaseIsRefusedOrAcceptedAsItSays() {
        assertEquals(47, cases.size)
        assertEquals(10, cases.count { problems(it).isEmpty() })
        val wrong = cases.mapNotNull { case ->
            val expected = expected(case)
            val found = found(file(case))
            if (found == expected) null else "${case.getValue("name").jsonPrimitive.content}: expected $expected, found $found"
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun theSharedCasesAndTheCoreKnowTheSameProblems() {
        // A problem added to the core without a shared code, or a code no
        // app can give, is noticed here.
        assertEquals(codes, Problem.Code.entries.map { it.id }.toSet())
        // Every code is met by at least one case.
        val met = cases.flatMap { case -> problems(case).map { it.getValue("code").jsonPrimitive.content } }.toSet()
        assertEquals(codes, met)
    }

    @Test
    fun everyProblemTheCoreCanGiveHasTheValuesOfItsCode() {
        // The values a code carries are named in its description in the shared file.
        val all = listOf(
            Problem.unreadable(""), Problem.notATrailDefinition(""), Problem.unsupportedVersion(0), Problem.missingId,
            Problem.missingVersion, Problem.noParts, Problem.repeatedPart(""), Problem.defaultLanguageWithoutTexts(""),
            Problem.missingName(""), Problem.partWithoutSeries(""), Problem.unknownSeries("", ""),
            Problem.seriesNeedsNumbersOrLabels(""), Problem.seriesTooShort("", "", "", 0), Problem.tooFewTargets(""),
            Problem.practiceOutOfRange(""), Problem.repeatedLabel("", "", ""), Problem.labelTooLong("", "", ""),
            Problem.missingPartTexts("", ""), Problem.emptyText("", ""), Problem.sheetShapeOutOfRange,
            Problem.circleSizeOutOfRange, Problem.reachMarginOutOfRange, Problem.timeLimitOutOfRange(""),
            Problem.trailLengthOutOfOrder(""), Problem.sheetCannotBeMade("", 0), Problem.trailLengthCannotBeMet(""),
        )
        assertEquals(Problem.Code.entries.toSet(), all.map { it.code }.toSet())
        for (problem in all) {
            if (problem.code == Problem.Code.UNREADABLE) continue
            val inCases = cases.flatMap(::problems).filter { it.getValue("code").jsonPrimitive.content == problem.code.id }
            assertTrue(inCases.isNotEmpty(), problem.code.id)
            for (expected in inCases) assertEquals(expected.keys - "code", problem.values.keys, problem.code.id)
        }
    }
}
