package com.zsimolabs.tmt.app

import com.zsimolabs.tmt.core.TrailInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DrawingTest {
    // Where the sheet is

    @Test
    fun `the sheet is as large as fits, in the middle, a little inside the edges`() {
        // A tall surface: the width decides.
        val tall = assertNotNull(SheetPlace.of(1080f, 2200f, inset = 21f, aspectRatio = 0.75)).rect
        assertEquals(1038f, tall.width)
        assertEquals(1384f, tall.height)
        assertEquals(21f, tall.left)
        assertEquals((2200f - 1384f) / 2, tall.top)
        // A wide one: the height decides.
        val wide = assertNotNull(SheetPlace.of(2200f, 1080f, inset = 21f, aspectRatio = 0.75)).rect
        assertEquals(1038f, wide.height)
        assertEquals(778.5f, wide.width)
        assertEquals(1100f, wide.center.x)
        assertNull(SheetPlace.of(40f, 2000f, inset = 21f, aspectRatio = 0.75), "no room at all")
    }

    @Test
    fun `a place on the sheet is counted in widths of the sheet, down as well as across`() {
        val place = assertNotNull(SheetPlace.of(1080f, 2200f, inset = 40f, aspectRatio = 0.5))
        val corner = place.onScreen(1.0, 2.0)
        assertEquals(place.rect.right, corner.x)
        assertEquals(place.rect.bottom, corner.y)
        val back = place.onSheet(place.rect.left + 250f, place.rect.top + 500f)
        assertEquals(0.25, back.x, 1e-6)
        assertEquals(0.5, back.y, 1e-6)
    }

    // The moving example

    @Test
    fun `the example waits on the first circle, goes along the trail and rests at the end`() {
        val start = DemoFrame(0.0, 3, TrailInput.DRAW)
        assertEquals(0, start.reached)
        assertFalse(start.fingerDown)
        val waiting = DemoFrame(0.1, 3, TrailInput.DRAW)
        assertEquals(1, waiting.reached)
        assertEquals(0.0, waiting.progress)
        assertTrue(waiting.fingerDown)
        val half = DemoFrame(0.42, 3, TrailInput.DRAW)
        assertEquals(1.0, half.progress, 1e-9)
        assertEquals(2, half.reached)
        val resting = DemoFrame(0.9, 3, TrailInput.DRAW)
        assertEquals(2.0, resting.progress)
        assertEquals(3, resting.reached)
        assertEquals(3, DemoFrame.finished(3, TrailInput.TAP).reached)
    }

    @Test
    fun `when touching, the finger of the example is down only on a circle`() {
        // A quarter of the way from the first circle to the second: in the air.
        val between = DemoFrame(0.12 + 0.6 * 0.125, 3, TrailInput.TAP)
        assertEquals(0.25, between.progress, 1e-9)
        assertFalse(between.fingerDown)
        assertTrue(DemoFrame(0.12 + 0.6 * 0.125, 3, TrailInput.DRAW).fingerDown)
        assertTrue(DemoFrame(0.12 + 0.6 * 0.45, 3, TrailInput.TAP).fingerDown, "arriving on the second circle")
        assertTrue(DemoFrame(0.95, 3, TrailInput.TAP).fingerDown, "resting on the last one")
    }
}
