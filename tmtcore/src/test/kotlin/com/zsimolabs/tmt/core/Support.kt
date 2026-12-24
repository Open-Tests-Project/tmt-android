package com.zsimolabs.tmt.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant

/** The text of a file in the tests' resources, or in those of the core. */
fun resource(path: String): String =
    checkNotNull(object {}.javaClass.getResourceAsStream("/$path")) { "no resource $path" }
        .use { it.readBytes().decodeToString() }

/** The steps of a JSON Pointer (RFC 6901). */
fun pointerSteps(pointer: String): List<String> =
    pointer.split('/').drop(1).map { it.replace("~1", "/").replace("~0", "~") }

/** Puts [new] at the path, or removes what is there when [new] is null. */
fun changedAt(document: JsonElement, path: List<String>, new: JsonElement?): JsonElement {
    val step = path[0]
    val rest = path.drop(1)
    if (document is JsonArray) {
        val items = document.toMutableList()
        val index = step.toInt()
        when {
            rest.isNotEmpty() -> items[index] = changedAt(items[index], rest, new)
            new == null -> items.removeAt(index)
            index == items.size -> items += new
            else -> items[index] = new
        }
        return JsonArray(items)
    }
    val members = document.jsonObject.toMutableMap()
    when {
        rest.isNotEmpty() -> members[step] = changedAt(members.getValue(step), rest, new)
        new == null -> members.remove(step)
        else -> members[step] = new
    }
    return JsonObject(members)
}

/** One change of a shared case: `set` with `to`, or `remove`, each at a JSON Pointer. */
fun changed(document: JsonElement, change: JsonObject): JsonElement {
    val set = change["set"]
    return if (set != null) changedAt(document, pointerSteps(set.jsonPrimitive.content), change.getValue("to"))
    else changedAt(document, pointerSteps(change.getValue("remove").jsonPrimitive.content), null)
}

/** A bundled test file with values put at JSON Pointers; a null value removes what is there. */
fun file(base: String = "trail-making", vararg changes: Pair<String, JsonElement?>): JsonElement =
    changes.fold(Json.parseToJsonElement(resource("trail-definitions/$base.json"))) { document, (pointer, value) ->
        changedAt(document, pointerSteps(pointer), value)
    }

/** The file read as a definition without being checked, so that [TrailDefinition.problems] can be asked. */
fun unchecked(document: JsonElement): TrailDefinition =
    TrailDefinition.json.decodeFromJsonElement(TrailDefinition.serializer(), document)

/** A value as it stands in a problem: "13" for 13, the text for a text. */
fun word(value: Any): String = when (value) {
    is JsonPrimitive -> if (value.isString) value.content
    else value.doubleOrNull?.takeIf { it == Math.rint(it) }?.toLong()?.toString() ?: value.content
    else -> value.toString()
}

/** A problem as one line: its code, then its values by name. */
fun line(code: String, values: Map<String, Any>): String =
    (listOf(code) + values.toSortedMap().map { "${it.key}=${word(it.value)}" }).joinToString(" ")

val Problem.line: String get() = line(code.id, values)

/** The rows of a table in CSV, each a list of its fields. */
fun csvRows(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var index = 0
    while (index < text.length) {
        val character = text[index]
        when {
            quoted && character == '"' && text.getOrNull(index + 1) == '"' -> { field.append('"'); index++ }
            character == '"' -> quoted = !quoted
            !quoted && character == ',' -> { row += field.toString(); field.clear() }
            !quoted && character == '\n' -> { row += field.toString(); field.clear(); rows += row; row = mutableListOf() }
            else -> field.append(character)
        }
        index++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) rows += row + field.toString()
    return rows
}

/** The rows of a table after the header, each as its fields by column. */
fun named(table: List<List<String>>): List<Map<String, String>> = table.drop(1).map { table[0].zip(it).toMap() }

fun standard(): TrailDefinition = TrailDefinition.bundled("trail-making")

fun at(x: Double, y: Double) = SheetPoint(x, y)

fun TrailRun.centre(index: Int): SheetPoint = sheet.targets[index].point

/**
 * Five circles with known places on a square sheet: the corners of a
 * square in trail order, and the fifth in the middle.
 *
 *     1 . . 2
 *     . . 5 .      (5 is at the centre)
 *     4 . . 3
 */
fun square(input: TrailInput = TrailInput.TAP, reachMargin: Double = 0.0, timeLimit: Double? = null): TrailRun {
    val places = listOf(Triple("1", 0.2, 0.2), Triple("2", 0.8, 0.2), Triple("3", 0.8, 0.8), Triple("4", 0.2, 0.8), Triple("5", 0.5, 0.5))
    val sheet = TrailSheet.manual(
        partId = "A", isPractice = false, seed = 0, sheetIndex = 0, aspectRatio = 1.0, circleDiameter = 0.1,
        reachMargin = reachMargin, timeLimitSeconds = timeLimit,
        targets = places.map { TrailSheet.Target(it.first, it.second, it.third) },
    )
    return TrailRun(sheet, input)
}

/** A moment given in seconds since 1970, to the nearest millisecond. */
fun moment(seconds: Double): Instant = Instant.ofEpochMilli(Math.round(seconds * 1000))

val testEnvironment = RunEnvironment(
    app = "tmt", appVersion = "1.0", appBuild = "1", deviceModel = "iPad16,3", system = "iPadOS",
    systemVersion = "27.0", displayHz = 120.0, onsetClock = "frame", responseClock = "touch",
)
