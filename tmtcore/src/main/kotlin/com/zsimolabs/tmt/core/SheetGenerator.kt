package com.zsimolabs.tmt.core

import kotlinx.serialization.Serializable

/**
 * A position on a sheet, in units of the sheet's width: `x` runs from 0 to
 * 1 and `y` from 0 (top) to 1 / aspect ratio (bottom).
 */
@Serializable
data class SheetPoint(
    @Serializable(with = StrictDouble::class) val x: Double,
    @Serializable(with = StrictDouble::class) val y: Double,
) {
    internal fun squaredDistance(other: SheetPoint): Double {
        val dx = x - other.x
        val dy = y - other.y
        return dx * dx + dy * dy
    }
}

/** Why a sheet could not be made. */
class SheetGeneratorException(val reason: Reason) : Exception(reason.sentence) {
    enum class Reason(val sentence: String) {
        CIRCLES_DO_NOT_FIT("the circles are too large for the sheet"),
        NO_SHEET_FOUND("no sheet could be made: too many circles for their size"),
    }
}

/**
 * Makes the sheets: where the circles are, and in which order the trail
 * visits them.
 *
 * The printed sheets of the classic test are not copied. Every sheet is
 * new, and the same seed always gives the same sheet, so a study can give
 * everyone the same one or a different one at each session.
 *
 * The method, `untangle-2`, is the one of the shared description
 * (`SPEC.md`, "Sheets"):
 * 1. Throw the circles: random points, each kept when its centre is at
 *    least one and a half diameters from those already kept. The order in
 *    which they are kept is the first trail.
 * 2. Start again unless each quarter of the sheet holds at least an eighth
 *    of the circles (rounded down).
 * 3. Untangle: while two lines of the trail cross, reverse the stretch of
 *    trail between them. Every reversal shortens the trail, so this ends.
 * 4. Start again unless every line passes at least three quarters of a
 *    diameter from the centre of each circle it does not join.
 * 5. When the test asks for a trail of a given length, start again unless
 *    the trail's length is inside that band.
 *
 * It gives up after 20,000 sheets, or after 50 in a row whose circles could
 * not even be placed.
 *
 * Only additions, multiplications, divisions, square roots and comparisons
 * of doubles are used, each written in the order the iOS core and the
 * Python reference write it, so the result is the same on every platform.
 * The tests require exactly the numbers of the shared vectors.
 */
object SheetGenerator {
    /** Saved with every sheet. A change to the method gets a new name. */
    const val NAME = "untangle-2"

    internal const val MAXIMUM_THROWS = 4000
    internal const val MAXIMUM_ATTEMPTS = 20000

    /** "Near the trail" means a centre within this many diameters of a line. */
    const val NEAR_TRAIL_DIAMETERS = 1.5

    /** Attempts in a row whose circles could not even be placed: the sheet is too crowded. */
    internal const val MAXIMUM_CROWDED = 50

    private val SHEET_STEP = 0xD6E8_FEB8_6659_FD93uL.toLong()

    /** The circles of a sheet in trail order, and how many sheets were tried to find it. */
    data class Made(val points: List<SheetPoint>, val attempts: Int)

    /**
     * The generator seed of one sheet of a session. A session has one seed,
     * from 0 to 4,294,967,295; its sheets (practice and trial of each part)
     * count from 0. The result is 64 bits in a Long.
     */
    fun sheetSeed(seed: Long, sheet: Int): Long {
        val mixed = seed xor ((sheet + 1).toLong() * SHEET_STEP)
        return SeededGenerator(mixed).next()
    }

    /**
     * The centres of [count] circles in trail order.
     *
     * [aspectRatio] is the sheet's width divided by its height, and
     * [circleDiameter] is in units of the sheet's width. With a
     * [trailLength], only a sheet whose trail length is from its first
     * value to its second, both included, is accepted.
     */
    @Throws(SheetGeneratorException::class)
    fun points(
        seed: Long,
        count: Int,
        aspectRatio: Double,
        circleDiameter: Double,
        trailLength: ClosedFloatingPointRange<Double>? = null,
    ): Made {
        val generator = SeededGenerator(seed)
        val height = 1.0 / aspectRatio
        val radius = circleDiameter / 2.0
        val margin = radius + 0.02
        val spacing2 = (3.0 * radius) * (3.0 * radius)
        val clearance2 = (1.5 * radius) * (1.5 * radius)
        val spanX = 1.0 - 2.0 * margin
        val spanY = height - 2.0 * margin
        val perQuarter = count / 8
        if (!(count >= 2 && spanX > 0 && spanY > 0)) {
            throw SheetGeneratorException(SheetGeneratorException.Reason.CIRCLES_DO_NOT_FIT)
        }

        var crowded = 0
        attempts@ for (attempt in 1..MAXIMUM_ATTEMPTS) {
            // 1. Throw the circles.
            val points = ArrayList<SheetPoint>(count)
            var throwsMade = 0
            while (points.size < count && throwsMade < MAXIMUM_THROWS) {
                throwsMade += 1
                val x = margin + generator.unit() * spanX
                val y = margin + generator.unit() * spanY
                val point = SheetPoint(x, y)
                if (points.none { point.squaredDistance(it) < spacing2 }) points.add(point)
            }
            if (points.size != count) {
                crowded += 1
                if (crowded == MAXIMUM_CROWDED) break
                continue
            }
            crowded = 0

            // 2. Each quarter of the sheet holds its share.
            val quarters = IntArray(4)
            for (point in points) {
                quarters[(if (point.x >= 0.5) 1 else 0) + (if (point.y >= height / 2.0) 2 else 0)] += 1
            }
            if (quarters.min() < perQuarter) continue

            // 3. Untangle.
            var changed = true
            while (changed) {
                changed = false
                for (i in 0 until count - 1) {
                    var j = i + 2
                    while (j < count - 1) {
                        if (cross(points[i], points[i + 1], points[j], points[j + 1])) {
                            points.subList(i + 1, j + 1).reverse()
                            changed = true
                        }
                        j += 1
                    }
                }
            }

            // 4. Every line keeps clear of the circles it does not join.
            for (i in 0 until count - 1) {
                for (k in 0 until count) {
                    if (k == i || k == i + 1) continue
                    if (squaredDistance(points[k], points[i], points[i + 1]) < clearance2) continue@attempts
                }
            }

            // 5. The trail is as long as the test asks.
            if (trailLength != null) {
                val length = trailLength(points)
                if (!(length >= trailLength.start && length <= trailLength.endInclusive)) continue
            }
            return Made(points, attempt)
        }
        throw SheetGeneratorException(SheetGeneratorException.Reason.NO_SHEET_FOUND)
    }

    /**
     * The length of the straight lines from the first circle to the last,
     * added in order, in units of the sheet's width.
     */
    fun trailLength(points: List<SheetPoint>): Double {
        var total = 0.0
        for (i in 0 until maxOf(0, points.size - 1)) {
            total += Math.sqrt(points[i].squaredDistance(points[i + 1]))
        }
        return total
    }

    /**
     * How crowded the trail is: for every line of the trail, the circles
     * other than its two ends whose centre is within one and a half
     * diameters of the line, added over the lines. A circle near two lines
     * counts twice.
     */
    fun nearTrail(points: List<SheetPoint>, circleDiameter: Double): Int {
        val near2 = (NEAR_TRAIL_DIAMETERS * circleDiameter) * (NEAR_TRAIL_DIAMETERS * circleDiameter)
        var total = 0
        for (i in 0 until maxOf(0, points.size - 1)) {
            for (k in points.indices) {
                if (k == i || k == i + 1) continue
                if (squaredDistance(points[k], points[i], points[i + 1]) < near2) total += 1
            }
        }
        return total
    }

    /** The square of the distance from [p] to the line that joins [a] and [b]. */
    internal fun squaredDistance(p: SheetPoint, a: SheetPoint, b: SheetPoint): Double {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val length2 = abx * abx + aby * aby
        var t = ((p.x - a.x) * abx + (p.y - a.y) * aby) / length2
        if (t < 0.0) t = 0.0 else if (t > 1.0) t = 1.0
        val qx = a.x + t * abx
        val qy = a.y + t * aby
        val dx = p.x - qx
        val dy = p.y - qy
        return dx * dx + dy * dy
    }

    private fun turn(o: SheetPoint, a: SheetPoint, b: SheetPoint): Double =
        (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

    /** Whether the lines a–b and c–d cross at a point inside both. */
    internal fun cross(a: SheetPoint, b: SheetPoint, c: SheetPoint, d: SheetPoint): Boolean {
        val d1 = turn(a, b, c)
        val d2 = turn(a, b, d)
        val d3 = turn(c, d, a)
        val d4 = turn(c, d, b)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }
}
