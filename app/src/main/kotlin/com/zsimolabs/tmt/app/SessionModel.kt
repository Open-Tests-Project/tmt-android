package com.zsimolabs.tmt.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.tmt.core.MEASUREMENT_VERSION
import com.zsimolabs.tmt.core.RunEnvironment
import com.zsimolabs.tmt.core.SheetGeneratorException
import com.zsimolabs.tmt.core.TrailDefinition
import com.zsimolabs.tmt.core.TrailFileException
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailPlan
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSessionRecord
import java.time.Instant

/**
 * One session from the first instructions to the end: which page is
 * showing, and the sheets that have been worked on. It is the iOS app's
 * `SessionModel`, written again.
 *
 * Times are in seconds on the clock of the touches, that of
 * `System.nanoTime()`.
 */
class SessionModel @Throws(TrailFileException::class, SheetGeneratorException::class) constructor(
    val definition: TrailDefinition,
    val language: String,
    participant: String,
    val handUsed: TrailSessionRecord.Hand? = null,
    val writingHand: TrailSessionRecord.WritingHand? = null,
    /** The researcher's label for when in a study the session takes place, when there is one. */
    val timePoint: String? = null,
    val settings: TrailSessionRecord.Settings,
    private val now: () -> Instant = Instant::now,
    private val uptime: () -> Double = { System.nanoTime() / 1e9 },
) {
    sealed interface Step {
        /** The text before the sheet with this index. */
        data class Instructions(val index: Int) : Step

        /** The seconds counted down before the sheet with this index appears. */
        data class Countdown(val index: Int) : Step
        data class Sheet(val index: Int) : Step
        data object Finished : Step
    }

    class Page(
        val title: String,
        val isPractice: Boolean,
        /** How to answer; shown before the first sheet of each part. */
        val how: String?,
        /** The sheet's first labels, for the moving example that goes with [how]. */
        val example: List<String>?,
        val text: String,
    )

    val participant: String = participant.trim()
    val plan: TrailPlan = TrailPlan.create(definition, language, settings.seed)
    val startedAt: Instant = now()
    val texts: TrailDefinition.Texts get() = definition.texts.getValue(language)

    var step: Step by mutableStateOf(Step.Instructions(0))
        private set
    var finishedAt: Instant? by mutableStateOf(null)
        private set

    /** Drawing: the label of the circle the line has to come back to, if any. */
    var returnLabel: String? by mutableStateOf(null)
        private set

    /** The sheet that is showing has run out of time. */
    var timeIsUp: Boolean by mutableStateOf(false)
        private set

    /** The sheets that are over, in the order they were shown. */
    var runs: List<TrailRun> = emptyList()
        private set

    /**
     * A stylus has been used in this session. From then on only the stylus
     * counts: the hand that holds it rests on the screen.
     */
    var pencilSeen = false

    /** The width of the sheet on screen, in dp, once it has been laid out. */
    var sheetWidthDp = 0.0

    /** The sheet being worked on, as it stands; kept for a session that is stopped. */
    private var current: TrailRun? = null

    /** What interrupted the sheet that is showing: what is over, and what is going on now with when it began. */
    private class Interrupted(val kind: TrailRun.Interruption.Kind, val from: Double, val to: Double)
    private val interruptions = mutableListOf<Interrupted>()
    private val ongoing = mutableMapOf<TrailRun.Interruption.Kind, Double>()

    /** The last interruption that ended is the question about stopping that was asked last (see [stop]). */
    private var lastEndedIsTheStopQuestion = false

    fun page(index: Int): Page {
        val sheet = plan.sheets[index]
        val part = texts.parts.getValue(sheet.partId)
        val labels = sheet.targets.map { it.label }
        val firstOfPart = index == 0 || plan.sheets[index - 1].partId != sheet.partId
        return Page(
            title = part.title, isPractice = sheet.isPractice,
            how = if (firstOfPart) (if (settings.input == TrailInput.TAP) texts.howToTap else texts.howToDraw) else null,
            example = if (firstOfPart) labels.take(3) else null,
            text = TrailDefinition.fill(if (sheet.isPractice) part.practice else part.trial, labels),
        )
    }

    /** The participant read the instructions: count down, when the session does, and then show the sheet. */
    fun begin() {
        val index = (step as? Step.Instructions)?.index ?: return
        if (settings.countdownSeconds > 0) step = Step.Countdown(index) else showSheet()
    }

    /** Shows the sheet the instructions or the countdown were for. */
    fun showSheet() {
        val index = when (val step = step) {
            is Step.Instructions -> step.index
            is Step.Countdown -> step.index
            else -> return
        }
        current = null
        returnLabel = null
        timeIsUp = false
        forgetInterruptions()
        step = Step.Sheet(index)
    }

    // Interruptions

    /**
     * Something took the sheet from the participant: the question about
     * stopping came up, or the app is no longer in front. The sheet's clock
     * runs on; the interruption is saved with the sheet. Nothing is noted
     * between sheets, where no clock runs.
     */
    fun interruptionBegan(kind: TrailRun.Interruption.Kind, time: Double = uptime()) {
        if (kind == TrailRun.Interruption.Kind.STOP_QUESTION) lastEndedIsTheStopQuestion = false
        if (step !is Step.Sheet || kind in ongoing) return
        ongoing[kind] = time
    }

    /** The sheet is back: the question was answered with "no", or the app is in front again. */
    fun interruptionEnded(kind: TrailRun.Interruption.Kind, time: Double = uptime()) {
        val from = ongoing.remove(kind) ?: return
        interruptions += Interrupted(kind, from, time)
        lastEndedIsTheStopQuestion = kind == TrailRun.Interruption.Kind.STOP_QUESTION
    }

    private fun forgetInterruptions() {
        interruptions.clear()
        ongoing.clear()
        lastEndedIsTheStopQuestion = false
    }

    /**
     * The run with the sheet's interruptions written into it. One that is
     * still going on when the sheet ends is kept up to that moment.
     */
    private fun withInterruptions(run: TrailRun, endingAt: Double): TrailRun {
        val copy = run.copy()
        for (interruption in interruptions) copy.interrupted(interruption.kind, interruption.from, interruption.to)
        for ((kind, from) in ongoing.entries.sortedBy { it.value }) copy.interrupted(kind, from, endingAt)
        forgetInterruptions()
        return copy
    }

    /** The sheet changed: a circle was reached, a mistake was made, the line moved. */
    fun update(run: TrailRun) {
        current = run
        returnLabel = if (run.needsReturn) run.sheet.targets[run.nextIndex - 1].label else null
        timeIsUp = run.timedOut
    }

    /** The sheet is over: its last circle was reached, or its time ran out. */
    fun complete(run: TrailRun, time: Double = uptime()) {
        val index = (step as? Step.Sheet)?.index ?: return
        if (run.sheet.sheetIndex != index) return
        runs = runs + withInterruptions(run, time)
        current = null
        returnLabel = null
        timeIsUp = false
        if (index + 1 < plan.sheets.size) step = Step.Instructions(index + 1) else finish()
    }

    /**
     * The test was stopped. A sheet that was being worked on is kept as it
     * stands. The question that led here is not an interruption of the
     * sheet: it is how the session ended. It is taken out whether the
     * screen has already said that the question closed or not.
     */
    fun stop(time: Double = uptime()) {
        if (step == Step.Finished) return
        if (ongoing.remove(TrailRun.Interruption.Kind.STOP_QUESTION) == null && lastEndedIsTheStopQuestion &&
            interruptions.lastOrNull()?.kind == TrailRun.Interruption.Kind.STOP_QUESTION
        ) {
            interruptions.removeAt(interruptions.lastIndex)
        }
        current?.let { runs = runs + withInterruptions(it, time) }
        current = null
        returnLabel = null
        finish()
    }

    private fun finish() {
        finishedAt = now()
        step = Step.Finished
    }

    /** Whether anything was done that is worth saving. */
    val hasData: Boolean get() = runs.isNotEmpty()

    /**
     * The session as it is saved. It carries this app's measurement
     * version, whatever [environment] says: the number is of the code that
     * ran the session.
     *
     * @param environment the device as it was when the session started.
     * @param dpPerInch how many dp of this screen make an inch, as the
     *   device itself says, for the sizes in millimetres.
     */
    fun record(environment: RunEnvironment, dpPerInch: Double? = null): TrailSessionRecord = TrailSessionRecord.of(
        runs = runs, participant = participant,
        startedAt = startedAt, finishedAt = finishedAt ?: now(),
        test = TrailSessionRecord.Test(definition.id, definition.version, definition.displayName(language), language),
        settings = settings,
        display = TrailSessionRecord.Display.of(
            sheetWidthPoints = sheetWidthDp, circleDiameter = definition.sheet.circleDiameter,
            aspectRatio = definition.sheet.aspectRatio, pointsPerInch = dpPerInch,
            densityBasis = dpPerInch?.let { TrailSessionRecord.Display.DensityBasis.DEVICE_TYPE },
        ),
        environment = environment.copy(measurementVersion = MEASUREMENT_VERSION),
        handUsed = handUsed, writingHand = writingHand, timePoint = timePoint,
    )
}
