package com.zsimolabs.tmt.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID

/**
 * A small, fast generator that starts from a seed (SplitMix64), so that
 * tests and research replications can rebuild exactly the same session.
 *
 * [unit] is defined here and not taken from a library, so that a seed gives
 * the same values on every platform: the iOS core has the same few lines,
 * and `reference_layout.py` in the shared repository writes them in Python.
 */
class SeededGenerator(seed: Long) {
    private var state = seed

    /** The next 64 bits. A Long holds them; read as unsigned they are the values of the other platforms. */
    fun next(): Long {
        state += GOLDEN
        var z = state
        z = (z xor (z ushr 30)) * FIRST
        z = (z xor (z ushr 27)) * SECOND
        return z xor (z ushr 31)
    }

    /** A number from 0 up to, but not including, 1: the top 53 bits of the next value. */
    fun unit(): Double = (next() ushr 11).toDouble() * (1.0 / 9_007_199_254_740_992.0)

    /** An index from 0 up to, but not including, [count]: [unit] times [count], rounded down. */
    fun index(count: Int): Int = minOf((unit() * count.toDouble()).toInt(), count - 1)

    private companion object {
        val GOLDEN = 0x9E37_79B9_7F4A_7C15uL.toLong()
        val FIRST = 0xBF58_476D_1CE4_E5B9uL.toLong()
        val SECOND = 0x94D0_49BB_1331_11EBuL.toLong()
    }
}

/**
 * Rounds to the nearest whole number, and a half away from zero: 2.5 is 3
 * and -2.5 is -3, as on the other platforms. (`Math.round` takes -2.5 to
 * -2, and `Math.rint` takes 2.5 to 2.)
 */
internal fun rounded(value: Double): Double {
    if (value.isNaN() || value.isInfinite()) return value
    val whole = if (value < 0) Math.ceil(value) else Math.floor(value)
    // The part after the point is held exactly, so this comparison is too.
    return if (Math.abs(value - whole) >= 0.5) whole + (if (value < 0) -1.0 else 1.0) else whole
}

/** Rounds to one decimal, as every saved time is. */
internal fun tenth(value: Double): Double = rounded(value * 10) / 10

/**
 * Writing tables for R, Python, SPSS or a spreadsheet: UTF-8, separated by
 * commas, a header row, a dot before the decimals whatever the device's
 * region.
 */
internal object Tables {
    /**
     * RFC 4180: fields with a comma, a quote or a line break are quoted,
     * and quotes inside them doubled.
     */
    fun csv(rows: List<List<String>>): String =
        rows.joinToString("\n", postfix = "\n") { row ->
            row.joinToString(",") { field ->
                if (field.none { it == ',' || it == '"' || it in LINE_BREAKS }) field
                else "\"" + field.replace("\"", "\"\"") + "\""
            }
        }

    private const val LINE_BREAKS = "\n\r\u000B\u000C\u0085\u2028\u2029"

    fun flag(value: Boolean): String = if (value) "1" else "0"

    /** A fixed number of decimals; empty for a value that is not there. */
    fun number(value: Double?, decimals: Int): String = value?.let { fixed(it, decimals) } ?: ""

    /**
     * A fixed number of decimals with a dot.
     *
     * The rule is the one of the shared description, which is what the iOS
     * app writes: take the shortest decimal text that reads back as the
     * same number (620.45, not the 620.4500000000000455 the number holds),
     * round it to the nearest, and when it lies exactly between two, to the
     * even digit: 620.45 is 620.4 and 620.55 is 620.6. A negative number
     * that rounds to zero keeps its sign. (`String.format` rounds halves
     * upwards, and C rounds from the exact value; each would differ from
     * iOS for some numbers that end in a 5.)
     */
    fun fixed(value: Double, decimals: Int): String {
        if (value.isNaN()) return "nan"
        if (value.isInfinite()) return if (value > 0) "inf" else "-inf"
        val text = shortest(value).setScale(decimals, RoundingMode.HALF_EVEN).toPlainString()
        val negative = value < 0 || (value == 0.0 && 1.0 / value < 0)
        return if (negative && !text.startsWith("-")) "-$text" else text
    }

    /**
     * The decimal number with the fewest digits that reads back as [value].
     * Found by trying, so that it does not depend on how a version of Java
     * or Android writes a number as text.
     */
    fun shortest(value: Double): BigDecimal {
        if (value == 0.0) return BigDecimal.ZERO
        val exact = BigDecimal(value)
        for (digits in 1..16) {
            val candidate = exact.round(MathContext(digits, RoundingMode.HALF_EVEN))
            if (candidate.toString().toDouble() == value) return candidate
        }
        return exact.round(MathContext(17, RoundingMode.HALF_EVEN))
    }
}

/** ISO 8601 in UTC with milliseconds, for example `2027-01-15T08:00:00.000Z`. */
internal object Timestamp {
    private val pattern = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

    /** The time to the nearest millisecond, so that it reads back unchanged. */
    fun rounded(time: Instant): Instant {
        val millis = Math.addExact(
            Math.multiplyExact(time.epochSecond, 1000L),
            Math.floorDiv(time.nano + 500_000L, 1_000_000L),
        )
        return Instant.ofEpochMilli(millis)
    }

    fun text(time: Instant): String = pattern.format(rounded(time))

    /** Reads a time with or without a fraction of a second. */
    fun parse(text: String): Instant = try {
        rounded(Instant.parse(text))
    } catch (_: DateTimeParseException) {
        throw SerializationException("not an ISO 8601 date: $text")
    }

    /**
     * The time from one moment to another in seconds with one decimal,
     * worked out in whole milliseconds so that it is the same everywhere:
     * half a tenth rounds up (265.650 s is "265.7").
     */
    fun seconds(start: Instant, end: Instant): String {
        val tenths = Math.floorDiv(rounded(end).toEpochMilli() - rounded(start).toEpochMilli() + 50, 100L)
        val size = Math.abs(tenths)
        return (if (tenths < 0) "-" else "") + "${size / 10}.${size % 10}"
    }
}

internal object TimestampSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("com.zsimolabs.tmt.core.Timestamp", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(Timestamp.text(value))
    override fun deserialize(decoder: Decoder): Instant = Timestamp.parse(decoder.decodeString())
}

/** A session's id is written in capitals, as the iOS app writes it; any case is read. */
internal object SessionIdSerializer : KSerializer<UUID> {
    override val descriptor = PrimitiveSerialDescriptor("com.zsimolabs.tmt.core.SessionId", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: UUID) = encoder.encodeString(idText(value))
    override fun deserialize(decoder: Decoder): UUID {
        val text = decoder.decodeString()
        // UUID.fromString takes shortened groups; a session id has all 36 characters.
        if (text.length != 36) throw SerializationException("not a session id: $text")
        return try {
            UUID.fromString(text)
        } catch (_: IllegalArgumentException) {
            throw SerializationException("not a session id: $text")
        }
    }
}

/** The id as the iOS app writes it: in capitals. */
internal fun idText(id: UUID): String = id.toString().uppercase()
