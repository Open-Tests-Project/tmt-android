package com.zsimolabs.tmt.app

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.tmt.core.SessionArchive
import com.zsimolabs.tmt.core.SessionExport
import com.zsimolabs.tmt.core.SessionSelection
import com.zsimolabs.tmt.core.TrailDefinition
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailSessionRecord
import com.zsimolabs.tmt.core.TrailSheet
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.random.Random

/** The tests the app can give, the one selected, and the language it speaks. */
class AppModel(
    private val preferences: SharedPreferences,
    private val preferredLanguages: List<String>,
    /** A tablet, or a phone unfolded: a screen with room for the 25 circles. */
    largeScreen: Boolean,
    builtIn: List<TrailDefinition> = TrailDefinition.bundledIds.map(TrailDefinition::bundled),
) {
    /** The full test and its short form, in this order. */
    val tests: List<TrailDefinition> = builtIn

    /**
     * A phone starts with the short form, whose circles are large enough
     * for it; a larger screen with the full test. The choice made in the
     * settings is remembered.
     */
    var definition: TrailDefinition by mutableStateOf(
        tests.firstOrNull { it.id == preferences.getString(SELECTED_TEST, null) }
            ?: tests.firstOrNull { it.id == if (largeScreen) FULL_TEST else SHORT_TEST }
            ?: tests.first(),
    )
        private set

    /** A language of the selected test, such as "en" or "it". */
    val language: String get() = definition.language(preferredLanguages)
    val texts: TrailDefinition.Texts get() = definition.texts.getValue(language)
    val strings: Strings get() = Strings.of(language)

    /** Chooses the test to give. An id the app does not have is ignored. */
    fun select(id: String) {
        val chosen = tests.firstOrNull { it.id == id } ?: return
        definition = chosen
        preferences.edit().putString(SELECTED_TEST, id).apply()
    }

    companion object {
        const val SELECTED_TEST = "testID"
        const val FULL_TEST = "trail-making"
        const val SHORT_TEST = "trail-making-short"
    }
}

/** Where an export is written to be shared, in the app's cache. */
fun exportsFolder(context: android.content.Context) = File(context.cacheDir, "exports")

/**
 * Removes the exports written to share. An export holds saved sessions, so
 * it goes when the app starts and before the next one is written. It is left
 * alone when sessions are deleted in the app: the app it was shared with may
 * still be reading it, and a researcher deletes right after an export.
 */
fun emptyExports(folder: File) {
    folder.listFiles()?.forEach { it.delete() }
}

/**
 * How a session is answered, for every session, and research mode: the
 * settings a researcher chooses and the sessions saved on this device. With
 * research mode off the app saves nothing.
 */
class ResearchModel(private val preferences: SharedPreferences, directory: File) {
    private val archive = SessionArchive(directory)

    private fun flag(key: String, default: Boolean = false) = Flag(key, mutableStateOf(preferences.getBoolean(key, default)))

    private inner class Flag(val key: String, val state: androidx.compose.runtime.MutableState<Boolean>) {
        var value: Boolean
            get() = state.value
            set(new) {
                state.value = new
                preferences.edit().putBoolean(key, new).apply()
            }
    }

    private val marksReachedFlag = flag(MARKS_REACHED, default = true)
    private val soundOnReachedFlag = flag(SOUND_ON_REACHED)
    private val soundOnMistakeFlag = flag(SOUND_ON_MISTAKE)
    private val vibrationOnMistakeFlag = flag(VIBRATION_ON_MISTAKE)
    private val countdownFlag = flag(COUNTDOWN, default = true)
    private val enabledFlag = flag(ENABLED)
    private val showsResultFlag = flag(SHOWS_RESULT)
    private val sameSheetsFlag = flag(SAME_SHEETS)
    private val recordsHandFlag = flag(RECORDS_HAND)
    private var inputSetting by mutableStateOf(
        TrailInput.entries.firstOrNull { it.id == preferences.getString(INPUT, null) } ?: TrailInput.DRAW,
    )
    private var seedSetting by mutableStateOf(preferences.getLong(SEED, 0).coerceIn(0, TrailSheet.MAXIMUM_SEED))
    private var timePointSetting by mutableStateOf(preferences.getString(TIME_POINT, "").orEmpty())

    // How to answer, for every session.

    /** One line through the circles, or one touch on each. */
    var input: TrailInput
        get() = inputSetting
        set(value) {
            inputSetting = value
            preferences.edit().putString(INPUT, value.id).apply()
        }
    var marksReached: Boolean by marksReachedFlag::value
    var soundOnReached: Boolean by soundOnReachedFlag::value
    var soundOnMistake: Boolean by soundOnMistakeFlag::value
    var vibrationOnMistake: Boolean by vibrationOnMistakeFlag::value

    /**
     * Whether a few seconds are counted down between the instructions and
     * each sheet, so that the participant is looking when the clock starts.
     */
    var countdown: Boolean by countdownFlag::value

    // Research mode.

    /** Saves every session on the device. */
    var isEnabled: Boolean by enabledFlag::value

    /** Whether a participant sees the result at the end, in research mode. */
    var showsResultToParticipant: Boolean by showsResultFlag::value

    /** Whether every session shows the sheets made from [seed]. */
    var sameSheets: Boolean by sameSheetsFlag::value

    /** The study's sheet number, from 0 to [TrailSheet.MAXIMUM_SEED]. */
    var seed: Long
        get() = seedSetting
        set(value) {
            seedSetting = value.coerceIn(0, TrailSheet.MAXIMUM_SEED)
            preferences.edit().putLong(SEED, seedSetting).apply()
        }

    /** Whether the start screen asks which hand the participant uses and which they write with. */
    var recordsHand: Boolean by recordsHandFlag::value

    /**
     * The researcher's label for when in a study the sessions take place
     * ("before", "after", "2"), as it was typed. Empty for none.
     */
    var timePoint: String
        get() = timePointSetting
        set(value) {
            timePointSetting = value
            preferences.edit().putString(TIME_POINT, value).apply()
        }

    /** The time point the next session is saved with, when there is one: without spaces around it, and only in research mode. */
    val currentTimePoint: String? get() = timePoint.trim().takeIf { isEnabled && it.isNotEmpty() }

    /** Newest first. */
    var sessions: List<TrailSessionRecord> by mutableStateOf(archive.loadAll())
        private set

    /** Whether the result screen shows the times. Always, outside research mode. */
    val showsResult: Boolean get() = !isEnabled || showsResultToParticipant

    /** Whether the start screen asks for the hands. */
    val asksForHand: Boolean get() = isEnabled && recordsHand

    /**
     * The settings of the next session. Outside research mode, and when the
     * study does not fix the sheets, the session draws its own sheet number.
     */
    fun settingsForNextSession(random: Random = Random.Default): TrailSessionRecord.Settings {
        val fixed = isEnabled && sameSheets
        return TrailSessionRecord.Settings(
            input = input,
            seed = if (fixed) seed else random.nextLong(0, TrailSheet.MAXIMUM_SEED + 1),
            seedFixed = fixed,
            marksReached = marksReached, soundOnMistake = soundOnMistake, soundOnReached = soundOnReached,
            vibrationOnMistake = vibrationOnMistake, resultShown = showsResult,
            countdownSeconds = if (countdown) COUNTDOWN_SECONDS else 0,
        )
    }

    /** Saves a session. Does nothing outside research mode. Says whether it was written. */
    fun save(record: TrailSessionRecord): Boolean {
        if (!isEnabled) return false
        return try {
            archive.save(record)
            sessions = archive.loadAll()
            true
        } catch (_: IOException) {
            false
        }
    }

    fun delete(id: UUID) {
        try {
            archive.delete(id)
        } catch (_: IOException) {
            // It stays in the list, which is read again below.
        }
        sessions = archive.loadAll()
    }

    fun deleteAll() {
        try {
            archive.deleteAll()
        } catch (_: IOException) {
            // What could not be deleted stays in the list.
        }
        sessions = archive.loadAll()
    }

    /**
     * The saved sessions [selection] holds as one zip, written into [folder],
     * which is emptied of earlier exports first. Nothing when it holds none.
     */
    @Throws(IOException::class)
    fun export(
        folder: File,
        app: SessionExport.App,
        selection: SessionSelection = SessionSelection(),
        now: ZonedDateTime = ZonedDateTime.now(),
    ): File? {
        val export = SessionExport.of(sessions, selection, app, now) ?: return null
        emptyExports(folder)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("no folder for the export")
        return File(folder, export.name).also { it.writeBytes(export.zip) }
    }

    companion object {
        const val INPUT = "input"
        const val MARKS_REACHED = "marksReached"
        const val SOUND_ON_REACHED = "soundOnReached"
        const val SOUND_ON_MISTAKE = "soundOnMistake"
        const val VIBRATION_ON_MISTAKE = "vibrationOnMistake"
        const val COUNTDOWN = "countdown"
        const val ENABLED = "researchMode"
        const val SHOWS_RESULT = "researchShowsResult"
        const val SAME_SHEETS = "researchSameSheets"
        const val RECORDS_HAND = "researchRecordsHand"
        const val SEED = "researchSeed"
        const val TIME_POINT = "researchTimePoint"

        /** How long the countdown lasts, in seconds. */
        const val COUNTDOWN_SECONDS = 3
    }
}

/**
 * What a researcher chooses on the export page: which tests, which time
 * points, which days. Untouched, it asks for every saved session.
 *
 * A day is a day of the device's calendar: the choice of days becomes two
 * instants, the start of the first day and the start of the day after the
 * last, so that a session counts by the instant it started.
 */
class ExportChoices(private val saved: List<TrailSessionRecord>, private val zone: ZoneId = ZoneId.systemDefault()) {
    /** One thing that can be switched off, with how many saved sessions have it. */
    class Row(val id: String, val name: String, val sessions: Int)

    /** The tests of the saved sessions, in the order of the newest session of each. */
    val tests: List<Row> = saved.groupBy { it.test.id }.map { (id, records) -> Row(id, records.first().test.name, records.size) }

    /** The time points of the saved sessions, by name; a session with none counts as one, "", which comes first. */
    val timePoints: List<Row> = saved.groupBy { it.timePoint.orEmpty() }
        .map { (label, records) -> Row(label, label, records.size) }.sortedBy { it.id }

    /** The day of the oldest and of the newest saved session. */
    val firstDay: LocalDate? = saved.minOfOrNull { it.startedAt }?.atZone(zone)?.toLocalDate()
    val lastDay: LocalDate? = saved.maxOfOrNull { it.startedAt }?.atZone(zone)?.toLocalDate()

    var testsOff: Set<String> by mutableStateOf(emptySet())
    var timePointsOff: Set<String> by mutableStateOf(emptySet())
    var onlySomeDays: Boolean by mutableStateOf(false)
    var from: LocalDate? by mutableStateOf(firstDay)
    var to: LocalDate? by mutableStateOf(lastDay)

    /** A choice of tests is offered only when there is more than one, and so for time points. */
    val offersTests: Boolean get() = tests.size > 1
    val offersTimePoints: Boolean get() = timePoints.size > 1

    /** The choices as the selection an export records. Nothing switched off leaves that part out. */
    val selection: SessionSelection
        get() {
            val first = listOfNotNull(from, to).minOrNull()
            val last = listOfNotNull(from, to).maxOrNull()
            val days = onlySomeDays && first != null && last != null
            return SessionSelection(
                tests = if (testsOff.isEmpty()) null else tests.map { it.id }.filterNot { it in testsOff }.toSet(),
                timePoints = if (timePointsOff.isEmpty()) null else timePoints.map { it.id }.filterNot { it in timePointsOff }.toSet(),
                from = if (days) first.atStartOfDay(zone).toInstant() else null,
                before = if (days) last.plusDays(1).atStartOfDay(zone).toInstant() else null,
            )
        }

    /** How many saved sessions the choices hold. */
    val held: Int get() = selection.of(saved).size
    val savedCount: Int get() = saved.size
}
