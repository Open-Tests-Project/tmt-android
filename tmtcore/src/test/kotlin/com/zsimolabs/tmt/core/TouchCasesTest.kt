package com.zsimolabs.tmt.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The shared cases of touches: sheets with scripted touches, each with what
 * an app answers to every touch and what a saved session then holds for the
 * sheet. The file comes from the shared repository
 * (`trail-making/cases/touch-cases.json`) and is the same for every
 * platform; what it expects was worked out by a reference written apart
 * from the apps. Numbers have to be the same, not nearly the same.
 */
class TouchCasesTest {
    private val shared = Json.parseToJsonElement(resource("touch-cases.json")).jsonObject
    private val cases = shared.getValue("cases").jsonArray.map { it.jsonObject }
    private val json = Json { explicitNulls = false }

    private fun name(case: JsonObject) = case.getValue("name").jsonPrimitive.content
    private fun events(case: JsonObject) = case.getValue("events").jsonArray.map { it.jsonObject }
    private fun number(element: JsonElement) = element.jsonPrimitive.double
    private fun point(element: JsonElement) = element.jsonArray.let { SheetPoint(number(it[0]), number(it[1])) }

    /** The sheet a case gives by its circles. */
    private fun sheet(case: JsonObject): TrailSheet {
        val given = case.getValue("sheet").jsonObject
        return TrailSheet.manual(
            partId = "A", isPractice = false, seed = 0, sheetIndex = 0,
            aspectRatio = number(given.getValue("aspectRatio")),
            circleDiameter = number(given.getValue("circleDiameter")),
            reachMargin = given["reachMargin"]?.let(::number) ?: 0.0,
            timeLimitSeconds = given["timeLimitSeconds"]?.let(::number),
            targets = given.getValue("circles").jsonArray.mapIndexed { index, circle ->
                point(circle).let { TrailSheet.Target("${index + 1}", it.x, it.y) }
            },
        )
    }

    /** An outcome in the words of the shared file. */
    private fun word(outcome: TrailRun.Outcome): String = when (outcome) {
        TrailRun.Outcome.None -> "none"
        is TrailRun.Outcome.Reached -> "reached ${outcome.index}"
        TrailRun.Outcome.Finished -> "finished"
        is TrailRun.Outcome.Mistake -> "mistake ${outcome.index}"
        TrailRun.Outcome.Detached -> "detached"
        TrailRun.Outcome.TimeRanOut -> "timeRanOut"
    }

    private fun tool(event: JsonObject): TrailTool {
        val id = event["tool"]?.jsonPrimitive?.content ?: return TrailTool.FINGER
        return TrailTool.entries.first { it.id == id }
    }

    /**
     * JSON with every number as a number, so that 5 and 5.0 are the same
     * and two ways of writing one number do not differ.
     */
    private fun plain(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonObject -> element.mapValues { plain(it.value) }
        is JsonArray -> element.map { plain(it) }
        is JsonPrimitive -> when {
            element.isString -> element.content
            element.content == "true" || element.content == "false" -> element.boolean
            else -> element.double
        }
    }

    /** Plays a case and lists where this core differs from it. */
    private fun differences(case: JsonObject): List<String> {
        val differences = mutableListOf<String>()
        val run = TrailRun(sheet(case), TrailInput.entries.first { it.id == case.getValue("input").jsonPrimitive.content })
        events(case).forEachIndexed { index, event ->
            val at = event["at"]?.let(::number)
            val gave: Any? = when {
                "appeared" in event -> null.also { run.appeared(number(event.getValue("appeared"))) }
                "tap" in event -> word(run.tap(point(event.getValue("tap")), at!!, tool(event)))
                "down" in event -> word(run.strokeBegan(point(event.getValue("down")), at!!, tool(event)))
                "move" in event -> run.strokeMoved(point(event.getValue("move")), at!!).map(::word)
                "up" in event -> null.also { run.strokeEnded(number(event.getValue("up"))) }
                "interrupted" in event -> null.also {
                    val kind = event.getValue("interrupted").jsonPrimitive.content
                    run.interrupted(
                        TrailRun.Interruption.Kind.entries.first { it.id == kind },
                        number(event.getValue("from")), number(event.getValue("to")),
                    )
                }
                "limitPassed" in event -> if (run.timeRanOut()) "timeRanOut" else "none"
                else -> error("an event this test does not know: $event")
            }
            val gives = event["gives"]?.let(::plain)
            if (gave != gives) differences += "${name(case)}, event ${index + 1}: gives $gives, this core gave $gave"
            val goBack = event["goBack"]?.jsonPrimitive?.boolean
            if (goBack != null && goBack != run.needsReturn) {
                differences += "${name(case)}, event ${index + 1}: goBack $goBack, this core says ${run.needsReturn}"
            }
        }
        val saved = json.encodeToJsonElement(TrailSessionRecord.Sheet.serializer(), TrailSessionRecord.Sheet.of(run)).jsonObject
        val saves = case.getValue("saves").jsonObject
        for (key in saves.keys + (saved.keys - "sheet")) {
            val expected = saves[key]?.let(::plain)
            val found = saved[key]?.let(::plain)
            if (expected != found) differences += "${name(case)}, $key: saves $expected, this core saved $found"
        }
        return differences
    }

    @Test
    fun everySharedCaseGivesAndSavesWhatItSays() {
        assertEquals(42, cases.size)
        assertEquals(334, cases.sumOf { events(it).size })
        assertEquals(emptyList(), cases.flatMap(::differences))
    }

    @Test
    fun theSharedCasesMeetEveryAnswerAndBothWaysOfAnswering() {
        // A case that is drawn says after every event whether the line has to go back; one that is tapped never does.
        for (case in cases) {
            val drawn = case.getValue("input").jsonPrimitive.content == "draw"
            assertEquals(drawn, events(case).all { "goBack" in it }, name(case))
            assertEquals(!drawn, events(case).none { "goBack" in it }, name(case))
        }
        assertEquals(setOf("tap", "draw"), cases.map { it.getValue("input").jsonPrimitive.content }.toSet())
        val given = cases.flatMap(::events).flatMap { event ->
            when (val gives = event["gives"]) {
                null -> emptyList()
                is JsonArray -> gives.map { it.jsonPrimitive.content }
                else -> listOf(gives.jsonPrimitive.content)
            }
        }.map { it.substringBefore(' ') }.toSet()
        assertEquals(setOf("none", "reached", "finished", "mistake", "detached", "timeRanOut"), given)
        assertEquals(true, cases.flatMap(::events).any { it["goBack"]?.jsonPrimitive?.boolean == true })
    }
}
