package com.zsimolabs.tmt.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TokensTest {
    /** The file the app carries, a copy of the shared repository's. */
    private val file = File("src/main/assets/design/open-tests.tokens.json").readText()

    @Test
    fun `every name the app reads is in the file it carries`() {
        // Reading the file gives every value the app uses, or stops at the first that is missing.
        val tokens = Tokens(file)
        assertEquals(0xFF, tokens.instrumentInk ushr 24, "the ink is opaque")
        assertEquals(2f, tokens.circleOutline)
        assertEquals(5f, tokens.returnOutline)
    }

    @Test
    fun `the app's own colour is trail making's, not another project's`() {
        val tokens = Tokens(file)
        assertEquals(tokens.colour("project.trail-making.accent.light"), tokens.accent.light)
        assertEquals(tokens.colour("project.trail-making.accent.dark"), tokens.accent.dark)
    }

    @Test
    fun `a name that is not there says so`() {
        val problem = assertFailsWith<IllegalStateException> { Tokens(file).colour("interface.accent.light") }
        assertEquals("the tokens file has no “interface.accent.light”", problem.message)
    }

    @Test
    fun `the icon is drawn in the colours the tokens give it`() {
        // Resources cannot read the tokens file, so the drawings have the values written in them.
        val tokens = Tokens(file)
        fun hex(name: String) = "%06x".format(tokens.colour(name) and 0xFFFFFF)
        fun colours(drawing: String, kind: String) = Regex("""$kind="#([0-9a-fA-F]{6})"""")
            .findAll(File("src/main/res/drawable/$drawing.xml").readText()).map { it.groupValues[1].lowercase() }.toList()
        assertEquals(
            listOf(hex("project.trail-making.icon.band"), "ffffff", hex("project.trail-making.icon.field")),
            colours("ic_launcher_background", "fillColor"),
        )
        assertEquals(listOf(hex("project.trail-making.icon.trail")), colours("ic_launcher_foreground", "strokeColor"))
        assertEquals(setOf("ffffff", hex("project.trail-making.icon.field")), colours("ic_launcher_foreground", "fillColor").toSet())
    }
}
