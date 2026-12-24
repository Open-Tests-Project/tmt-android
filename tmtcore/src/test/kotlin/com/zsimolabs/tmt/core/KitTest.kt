package com.zsimolabs.tmt.core

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KitTest {
    @Test
    fun theGeneratorGivesKnownValues() {
        // SplitMix64 with seed 0: the published first outputs.
        val generator = SeededGenerator(0)
        assertEquals(0xE220_A839_7B1D_CDAFuL, generator.next().toULong())
        assertEquals(0x6E78_9E6A_A1B9_65F4uL, generator.next().toULong())
        assertEquals(0x06C4_5D18_8009_454FuL, generator.next().toULong())
    }

    @Test
    fun unitStaysBelowOneAndIndexStaysInRange() {
        val generator = SeededGenerator(42)
        repeat(10_000) {
            val value = generator.unit()
            assertTrue(value >= 0 && value < 1)
            assertTrue(generator.index(7) in 0 until 7)
        }
    }

    @Test
    fun aHalfIsRoundedAwayFromZero() {
        assertEquals(3.0, rounded(2.5))
        assertEquals(-3.0, rounded(-2.5))
        assertEquals(2.0, rounded(2.4999))
        assertEquals(-2.0, rounded(-2.4999))
        // The largest number below a half: adding a half to it gives 1.
        assertEquals(0.0, rounded(0.49999999999999994))
        assertEquals(4503599627370497.0, rounded(4503599627370497.0))
        assertEquals(1500.0, tenth(1500.04))
        assertEquals(0.3, tenth(0.25))
        assertEquals(-0.3, tenth(-0.25))
    }

    @Test
    fun timestampsReadBackToTheMillisecond() {
        val time = moment(1_800_000_000.123_4)
        assertEquals("2027-01-15T08:00:00.123Z", Timestamp.text(time))
        assertEquals(time, Timestamp.parse("2027-01-15T08:00:00.123Z"))
        assertEquals(moment(1_800_000_000.0), Timestamp.parse("2027-01-15T08:00:00Z"))
        assertFailsWith<kotlinx.serialization.SerializationException> { Timestamp.parse("yesterday") }
    }

    @Test
    fun aLengthOfTimeIsWorkedOutInWholeMilliseconds() {
        fun seconds(start: Double, length: Double) = Timestamp.seconds(moment(start), moment(start + length))
        assertEquals("200.0", seconds(1_800_000_000.0, 200.0))
        assertEquals("0.0", seconds(1_800_000_000.0, 0.0))
        assertEquals("0.0", seconds(1_800_000_000.0, 0.049))
        assertEquals("0.1", seconds(1_800_000_000.0, 0.05))
        // Half a tenth rounds up, wherever the session lies in time.
        assertEquals("265.7", seconds(1_800_000_000.0, 265.65))
        assertEquals("265.7", seconds(1_800_820_096.753, 265.65))
        assertEquals("1332.4", seconds(1_800_967_900.366, 1332.35))
        assertEquals("120.0", seconds(1_800_000_000.0, 120.049))
        // A clock set back during a session.
        assertEquals("-0.3", seconds(1_800_000_000.0, -0.3))
        assertEquals("0.0", seconds(1_800_000_000.0, -0.04))
        assertEquals("-12.3", seconds(1_800_000_000.0, -12.34))
        assertEquals("-12.4", seconds(1_800_000_000.0, -12.36))
    }

    @Test
    fun csvQuotesOnlyWhatNeedsIt() {
        val text = Tables.csv(listOf(listOf("a", "b,c", "say \"hi\""), listOf("1", "two\nlines", "")))
        assertEquals("a,\"b,c\",\"say \"\"hi\"\"\"\n1,\"two\nlines\",\n", text)
        assertEquals("1234.5", Tables.number(1234.5, 1))
        assertEquals("", Tables.number(null, 1))
        assertEquals("1", Tables.flag(true))
    }

    @Test
    fun aNumberIsRoundedFromItsShortTextAndAHalfToTheEvenDigit() {
        // The examples of the shared description.
        assertEquals("620.4", Tables.fixed(620.45, 1))
        assertEquals("620.6", Tables.fixed(620.55, 1))
        assertEquals("300", Tables.fixed(300.0, 0))
        assertEquals("0", Tables.fixed(0.5, 0))
        assertEquals("2", Tables.fixed(1.5, 0))
        assertEquals("0.100", Tables.fixed(0.1, 3))
        assertEquals("2.0200", Tables.fixed(2.02, 4))
        // A negative number that rounds to zero keeps its sign.
        assertEquals("-0.0", Tables.fixed(-0.04, 1))
        assertEquals("-0.0", Tables.fixed(-0.0, 1))
        assertEquals("0.3333", Tables.fixed(1.0 / 3.0, 4))
        assertEquals("123456789012.3", Tables.fixed(123456789012.34, 1))
    }

    @Test
    fun aFileIsWrittenWhole() {
        val directory = Files.createTempDirectory("tmt-kit").toFile()
        try {
            val file = File(File(directory, "deeper"), "one.json")
            writeWhole(file, "first".encodeToByteArray())
            writeWhole(file, "second".encodeToByteArray())
            assertEquals("second", file.readText())
            assertEquals(listOf("one.json"), file.parentFile.list()!!.toList())
            assertEquals(listOf(file), jsonFiles(file.parentFile))
            assertTrue(jsonFiles(File(directory, "none")).isEmpty())
        } finally {
            directory.deleteRecursively()
        }
    }
}
