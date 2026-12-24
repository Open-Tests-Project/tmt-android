package com.zsimolabs.tmt.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LayoutTest {
    private fun JsonObject.number(name: String) = getValue(name).jsonPrimitive.double

    /**
     * The shared vectors: sheets worked out by the Python reference of the
     * shared repository. Exactly equal, not nearly: the method uses only
     * operations that give the same double everywhere.
     */
    @Test
    fun theGeneratorReproducesTheReferenceImplementation() {
        val vectors = Json.parseToJsonElement(resource("layout-vectors.json")).jsonObject
        assertEquals(SheetGenerator.NAME, vectors.getValue("generator").jsonPrimitive.content)
        val cases = vectors.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.size >= 15)
        assertTrue(cases.count { it["trailLengthFrom"]?.jsonPrimitive?.doubleOrNull != null } >= 6)
        for (vector in cases) {
            val name = "seed ${vector.getValue("seed")} sheet ${vector.getValue("sheet")}"
            val seed = SheetGenerator.sheetSeed(vector.getValue("seed").jsonPrimitive.long, vector.getValue("sheet").jsonPrimitive.int)
            assertEquals(vector.getValue("generatorSeed").jsonPrimitive.content, java.lang.Long.toUnsignedString(seed), name)
            val from = vector["trailLengthFrom"]?.jsonPrimitive?.doubleOrNull
            val to = vector["trailLengthTo"]?.jsonPrimitive?.doubleOrNull
            val made = SheetGenerator.points(
                seed, vector.getValue("count").jsonPrimitive.int, vector.number("aspectRatio"),
                vector.number("circleDiameter"), if (from != null && to != null) from..to else null,
            )
            val expected = vector.getValue("points").jsonArray.map { SheetPoint(it.jsonObject.number("x"), it.jsonObject.number("y")) }
            assertEquals(expected, made.points, name)
            assertEquals(vector.getValue("attempts").jsonPrimitive.int, made.attempts, name)
            assertEquals(vector.number("trailLength"), SheetGenerator.trailLength(made.points), name)
            assertEquals(
                vector.getValue("nearTrail").jsonPrimitive.int,
                SheetGenerator.nearTrail(made.points, vector.number("circleDiameter")), name,
            )
        }
    }

    /**
     * The bundled tests ask for trails of nearly one length, so that the
     * sheets of two parts, two sessions or two people differ little in
     * what is best known to change the time.
     */
    @Test
    fun theTimedSheetsOfABundledTestHaveTrailsOfNearlyOneLength() {
        for (id in TrailDefinition.bundledIds) {
            val definition = TrailDefinition.bundled(id)
            val band = checkNotNull(definition.parts[0].trailLength)
            assertTrue(definition.parts.all { it.trailLength == band })
            // No wider than five per cent of its middle.
            assertTrue((band.to - band.from) / ((band.to + band.from) / 2) <= 0.05)
            for (seed in 0L until 40) {
                val plan = TrailPlan.create(definition, "en", seed)
                for (sheet in plan.sheets.filter { !it.isPractice }) {
                    assertTrue(sheet.trailLength >= band.from && sheet.trailLength <= band.to)
                    assertEquals(band, sheet.trailLengthBand)
                    assertEquals(SheetGenerator.trailLength(sheet.targets.map { it.point }), sheet.trailLength)
                }
                assertTrue(plan.sheets.filter { it.isPractice }.all { it.trailLengthBand == null })
            }
        }
    }

    @Test
    fun theMeasuresOfASheetAreWhatTheySay() {
        // Four circles on a line, 0.2 apart.
        val line = listOf(0.1, 0.3, 0.5, 0.7).map { SheetPoint(it, 0.5) }
        assertTrue(Math.abs(SheetGenerator.trailLength(line) - 0.6) < 1e-12)
        assertEquals(0.0, SheetGenerator.trailLength(emptyList()))
        assertEquals(0.0, SheetGenerator.trailLength(listOf(line[0])))
        // With circles of 0.1, "near" is within 0.15 of a line: no circle is near a line it does not end.
        assertEquals(0, SheetGenerator.nearTrail(line, 0.1))
        // With circles of 0.14, "near" is within 0.21: each inner line has
        // one other circle near it on each side that exists.
        assertEquals(4, SheetGenerator.nearTrail(line, 0.14))
        // A fifth circle, last on the trail, 0.1 above the middle of the
        // second line. It is near each of the three lines: 3. The new line
        // that leads to it has the second circle 0.14 from its end and the
        // third 0.06 from it: 2.
        assertEquals(3 + 2, SheetGenerator.nearTrail(line + SheetPoint(0.4, 0.4), 0.1))
    }

    @Test
    fun aBandThatNoSheetMeetsIsRefused() {
        val none = assertFailsWith<SheetGeneratorException> { SheetGenerator.points(1, 8, 0.75, 0.1, 20.0..21.0) }
        assertEquals(SheetGeneratorException.Reason.NO_SHEET_FOUND, none.reason)
        // So is a band that is the wrong way round, which could hold no sheet.
        val backwards = assertFailsWith<SheetGeneratorException> {
            TrailSheet.make(
                "A", false, listOf("1", "2", "3"), 1, 0, TrailDefinition.SheetRules(0.75, 0.1),
                TrailDefinition.LengthBand(3.0, 2.0),
            )
        }
        assertEquals(SheetGeneratorException.Reason.NO_SHEET_FOUND, backwards.reason)
    }

    /** The promises a sheet makes, checked on many sheets. */
    @Test
    fun everySheetKeepsItsPromises() {
        for ((count, aspectRatio, diameter) in listOf(Triple(25, 0.75, 0.1), Triple(8, 0.75, 0.1), Triple(25, 0.6, 0.11), Triple(25, 1.0, 0.08))) {
            val radius = diameter / 2
            val height = 1 / aspectRatio
            val margin = radius + 0.02
            for (seed in 0L until 60) {
                val points = SheetGenerator.points(SheetGenerator.sheetSeed(seed, 1), count, aspectRatio, diameter).points
                assertEquals(count, points.size)
                for (point in points) {
                    assertTrue(point.x >= margin && point.x <= 1 - margin)
                    assertTrue(point.y >= margin && point.y <= height - margin)
                }
                // Circles apart: at least one and a half diameters between centres.
                for (i in 0 until count) for (j in i + 1 until count) {
                    assertTrue(Math.sqrt(points[i].squaredDistance(points[j])) >= 3 * radius - 1e-12)
                }
                // No two lines of the trail cross, and each keeps clear of the other circles.
                for (i in 0 until count - 1) {
                    for (j in i + 2 until count - 1) {
                        assertTrue(!SheetGenerator.cross(points[i], points[i + 1], points[j], points[j + 1]))
                    }
                    for (k in 0 until count) {
                        if (k == i || k == i + 1) continue
                        assertTrue(Math.sqrt(SheetGenerator.squaredDistance(points[k], points[i], points[i + 1])) >= 1.5 * radius - 1e-12)
                    }
                }
                // Spread over the sheet.
                val quarters = IntArray(4)
                for (point in points) quarters[(if (point.x >= 0.5) 1 else 0) + (if (point.y >= height / 2) 2 else 0)] += 1
                assertTrue(quarters.min() >= count / 8)
            }
        }
    }

    @Test
    fun theSameSeedGivesTheSameSheetAndAnotherSheetDiffers() {
        val rules = TrailDefinition.SheetRules(0.75, 0.1)
        val labels = (1..25).map { it.toString() }
        val first = TrailSheet.make("A", false, labels, 7, 1, rules)
        val again = TrailSheet.make("A", false, labels, 7, 1, rules)
        val other = TrailSheet.make("A", false, labels, 7, 3, rules)
        val otherSeed = TrailSheet.make("A", false, labels, 8, 1, rules)
        assertEquals(first, again)
        assertNotEquals(first.targets, other.targets)
        assertNotEquals(first.targets, otherSeed.targets)
        assertEquals("untangle-2", first.generator)
        assertEquals(labels, first.targets.map { it.label })
        assertTrue(first.trailLength > 2 && first.trailLength < 12)
        assertNull(first.trailLengthBand)
        // The band is part of what makes the sheet: the same seed with a band gives another sheet.
        val band = TrailDefinition.LengthBand(5.95, 6.25)
        val banded = TrailSheet.make("A", false, labels, 7, 1, rules, band)
        assertEquals(band, banded.trailLengthBand)
        assertTrue(banded.trailLength >= 5.95 && banded.trailLength <= 6.25)
        // The largest seed a session may have, and no larger.
        assertEquals(25, TrailSheet.make("A", false, labels, 4_294_967_295, 0, rules).targets.size)
        assertFailsWith<IllegalArgumentException> { TrailSheet.make("A", false, labels, 4_294_967_296, 0, rules) }
        assertFailsWith<IllegalArgumentException> { TrailSheet.make("A", false, labels, -1, 0, rules) }
    }

    @Test
    fun impossibleSheetsAreRefused() {
        fun reason(count: Int, diameter: Double) =
            assertFailsWith<SheetGeneratorException> { SheetGenerator.points(1, count, 0.75, diameter) }.reason
        assertEquals(SheetGeneratorException.Reason.NO_SHEET_FOUND, reason(80, 0.2))
        assertEquals(SheetGeneratorException.Reason.CIRCLES_DO_NOT_FIT, reason(1, 0.1))
        assertEquals(SheetGeneratorException.Reason.CIRCLES_DO_NOT_FIT, reason(5, 0.97))
    }
}
