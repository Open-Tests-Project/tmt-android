@file:UseSerializers(StrictInt::class, StrictLong::class, StrictDouble::class, StrictBoolean::class)

package com.zsimolabs.tmt.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlin.random.Random

/** One sheet of a session: the circles, their labels and where they are. */
@Serializable
data class TrailSheet(
    @SerialName("partID") val partId: String,
    val isPractice: Boolean,
    /** The method that made the sheet ([SheetGenerator.NAME]). */
    val generator: String,
    /**
     * The session's seed, from 0 to 4,294,967,295, and this sheet's number
     * in the session, from 0. Together with the rules below they rebuild
     * the sheet.
     */
    val seed: Long,
    val sheetIndex: Int,
    val aspectRatio: Double,
    val circleDiameter: Double,
    /**
     * How far outside its edge the circle that is due is still reached, in
     * units of the circle's diameter (see [TrailRun]).
     */
    val reachMargin: Double,
    /** The sheet ends this many seconds after it appeared, when the test sets a limit. */
    val timeLimitSeconds: Double? = null,
    /** The band the trail's length had to fall in, when the test set one. */
    val trailLengthBand: TrailDefinition.LengthBand? = null,
    /** In trail order. */
    val targets: List<Target>,
    /** The length of the straight lines from the first circle to the last, in units of the sheet's width. */
    val trailLength: Double,
    /** How crowded the trail is (see [SheetGenerator.nearTrail]). */
    val nearTrail: Int,
) {
    init {
        // Also when a saved sheet is read: a number that is not a seed makes the session unreadable.
        require(seed in 0..MAXIMUM_SEED) { "a seed is from 0 to $MAXIMUM_SEED" }
    }

    @Serializable
    data class Target(
        val label: String,
        /** The centre, in units of the sheet's width (see [SheetPoint]). */
        val x: Double,
        val y: Double,
    ) {
        val point: SheetPoint get() = SheetPoint(x, y)
    }

    val radius: Double get() = circleDiameter / 2

    /** The radius within which the circle that is due is reached. */
    val reachRadius: Double get() = circleDiameter * (0.5 + reachMargin)
    val height: Double get() = 1 / aspectRatio

    /** The index of the circle that contains the point, if any. */
    fun target(point: SheetPoint): Int? {
        val radius2 = radius * radius
        return targets.indexOfFirst { it.point.squaredDistance(point) <= radius2 }.takeIf { it >= 0 }
    }

    /** Whether the point is in the circle with this index or within its margin. */
    fun reaches(point: SheetPoint, index: Int): Boolean =
        index in targets.indices && targets[index].point.squaredDistance(point) <= reachRadius * reachRadius

    companion object {
        /** The largest seed a session may have. */
        const val MAXIMUM_SEED = 4_294_967_295L

        /** Makes the sheet for these labels. */
        @Throws(SheetGeneratorException::class)
        fun make(
            partId: String,
            isPractice: Boolean,
            labels: List<String>,
            seed: Long,
            sheetIndex: Int,
            rules: TrailDefinition.SheetRules,
            trailLength: TrailDefinition.LengthBand? = null,
            timeLimitSeconds: Double? = null,
        ): TrailSheet {
            require(seed in 0..MAXIMUM_SEED) { "a seed is from 0 to $MAXIMUM_SEED" }
            // A band that is the wrong way round holds no sheet.
            if (trailLength != null && trailLength.range == null) {
                throw SheetGeneratorException(SheetGeneratorException.Reason.NO_SHEET_FOUND)
            }
            val points = SheetGenerator.points(
                SheetGenerator.sheetSeed(seed, sheetIndex), labels.size, rules.aspectRatio, rules.circleDiameter,
                trailLength?.range,
            ).points
            return TrailSheet(
                partId = partId, isPractice = isPractice, generator = SheetGenerator.NAME, seed = seed,
                sheetIndex = sheetIndex, aspectRatio = rules.aspectRatio, circleDiameter = rules.circleDiameter,
                reachMargin = rules.reachMargin ?: 0.0, timeLimitSeconds = timeLimitSeconds,
                trailLengthBand = trailLength,
                targets = labels.zip(points) { label, point -> Target(label, point.x, point.y) },
                trailLength = SheetGenerator.trailLength(points),
                nearTrail = SheetGenerator.nearTrail(points, rules.circleDiameter),
            )
        }

        /** A sheet with given positions, for tests. */
        internal fun manual(
            partId: String,
            isPractice: Boolean,
            seed: Long,
            sheetIndex: Int,
            aspectRatio: Double,
            circleDiameter: Double,
            reachMargin: Double = 0.0,
            timeLimitSeconds: Double? = null,
            targets: List<Target>,
        ) = TrailSheet(
            partId = partId, isPractice = isPractice, generator = "manual", seed = seed, sheetIndex = sheetIndex,
            aspectRatio = aspectRatio, circleDiameter = circleDiameter, reachMargin = reachMargin,
            timeLimitSeconds = timeLimitSeconds, trailLengthBand = null, targets = targets,
            trailLength = SheetGenerator.trailLength(targets.map { it.point }),
            nearTrail = SheetGenerator.nearTrail(targets.map { it.point }, circleDiameter),
        )
    }
}

/**
 * The sheets of one session, in the order they are shown: for each part its
 * practice sheet, when it has one, and then the sheet that is timed.
 */
data class TrailPlan(val language: String, val seed: Long, val sheets: List<TrailSheet>) {
    companion object {
        /**
         * The same [seed] gives the same sheets. Pass a fixed one to give
         * every participant the same sheets, or leave it out for new sheets
         * at every session.
         */
        @Throws(TrailFileException::class, SheetGeneratorException::class)
        fun create(
            definition: TrailDefinition,
            language: String,
            seed: Long = Random.nextLong(0, TrailSheet.MAXIMUM_SEED + 1),
        ): TrailPlan {
            val sheets = mutableListOf<TrailSheet>()
            for (part in definition.parts) {
                for ((count, isPractice) in listOf(part.practiceTargets to true, part.targets to false)) {
                    if (count <= 0) continue
                    val labels = definition.labels(part, count, language)
                    // Practice sheets are not timed: their trails may be of
                    // any length, and they last as long as the participant needs.
                    sheets += TrailSheet.make(
                        partId = part.id, isPractice = isPractice, labels = labels, seed = seed,
                        sheetIndex = sheets.size, rules = definition.sheet,
                        trailLength = if (isPractice) null else part.trailLength,
                        timeLimitSeconds = if (isPractice) null else part.timeLimitSeconds,
                    )
                }
            }
            return TrailPlan(language, seed, sheets)
        }
    }
}
