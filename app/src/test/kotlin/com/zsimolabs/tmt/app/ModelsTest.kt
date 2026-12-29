package com.zsimolabs.tmt.app

import android.content.SharedPreferences
import com.zsimolabs.tmt.core.RunEnvironment
import com.zsimolabs.tmt.core.SessionExport
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSessionRecord
import com.zsimolabs.tmt.core.TrailSheet
import com.zsimolabs.tmt.core.TrailTool
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.zip.ZipInputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings kept in memory, as Android keeps them in a file. */
class Preferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values
    override fun getString(key: String, default: String?): String? = values[key] as String? ?: default
    override fun getBoolean(key: String, default: Boolean): Boolean = values[key] as Boolean? ?: default
    override fun getInt(key: String, default: Int): Int = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long): Long = values[key] as Long? ?: default
    override fun getFloat(key: String, default: Float): Float = values[key] as Float? ?: default
    override fun getStringSet(key: String, default: MutableSet<String>?): MutableSet<String>? = default
    override fun contains(key: String): Boolean = key in values
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = also { values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = also { values[key] = value }
        override fun putInt(key: String, value: Int) = also { values[key] = value }
        override fun putLong(key: String, value: Long) = also { values[key] = value }
        override fun putFloat(key: String, value: Float) = also { values[key] = value }
        override fun putStringSet(key: String, value: MutableSet<String>?) = this
        override fun remove(key: String) = also { values.remove(key) }
        override fun clear() = also { values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}

/** What a saved session says about a device, made up. */
val testEnvironment = RunEnvironment(
    app = "com.zsimolabs.tmt", appVersion = "1.0.0", appBuild = "1", deviceModel = "Pixel 9",
    system = "Android", systemVersion = "16", displayHz = 120.0, onsetClock = "frame", responseClock = "touch",
    windowWidth = 411.0, windowHeight = 914.0, textScale = 1.0,
)

/**
 * A session of the short form, answered by touching, in which every sheet
 * is done without a mistake: one touch a second.
 */
fun finishedSession(
    participant: String = "P01",
    settings: TrailSessionRecord.Settings = ResearchModel(Preferences(), Files.createTempDirectory("tmt-none").toFile())
        .also { it.input = TrailInput.TAP }.settingsForNextSession(Random(7)),
    startedAt: Instant = Instant.parse("2026-12-24T10:00:00Z"),
    timePoint: String? = null,
): SessionModel {
    var clock = startedAt
    val session = SessionModel(
        com.zsimolabs.tmt.core.TrailDefinition.bundled(AppModel.SHORT_TEST), "en", participant, timePoint = timePoint, settings = settings,
        now = { clock }, uptime = { 0.0 },
    )
    for (sheet in session.plan.sheets) {
        session.begin()
        session.showSheet()
        val run = TrailRun(sheet, settings.input)
        run.appeared(100.0)
        for ((index, target) in sheet.targets.withIndex()) run.tap(target.point, 101.0 + index, TrailTool.FINGER)
        clock = clock.plusSeconds(30)
        session.complete(run)
    }
    return session
}

class ModelsTest {
    private val folder: File = Files.createTempDirectory("tmt-app").toFile()

    @Test
    fun `a phone starts with the short form and a larger screen with the full test`() {
        assertEquals("trail-making-short", AppModel(Preferences(), listOf("en"), largeScreen = false).definition.id)
        assertEquals("trail-making", AppModel(Preferences(), listOf("en"), largeScreen = true).definition.id)
    }

    @Test
    fun `the test chosen in the settings is remembered, whatever the screen`() {
        val preferences = Preferences()
        val model = AppModel(preferences, listOf("it-IT"), largeScreen = false)
        model.select("trail-making")
        model.select("no-such-test")
        assertEquals("trail-making", model.definition.id)
        assertEquals("trail-making", AppModel(preferences, listOf("it-IT"), largeScreen = false).definition.id)
        assertEquals("it", model.language)
        assertEquals("Inizia", model.strings.start)
    }

    @Test
    fun `an app that was never set up draws, marks what is reached, counts down and saves nothing`() {
        val research = ResearchModel(Preferences(), folder)
        val settings = research.settingsForNextSession(Random(1))
        assertEquals(TrailInput.DRAW, settings.input)
        assertTrue(settings.marksReached)
        assertFalse(settings.soundOnReached || settings.soundOnMistake || settings.vibrationOnMistake)
        assertEquals(3, settings.countdownSeconds)
        assertTrue(settings.resultShown)
        assertFalse(settings.seedFixed)
        assertFalse(research.isEnabled)
        assertFalse(research.save(finishedSession().record(testEnvironment)))
        assertTrue(research.sessions.isEmpty())
        assertNull(folder.listFiles()?.firstOrNull())
    }

    @Test
    fun `the settings are remembered`() {
        val preferences = Preferences()
        ResearchModel(preferences, folder).apply {
            input = TrailInput.TAP
            marksReached = false
            soundOnMistake = true
            countdown = false
            isEnabled = true
            showsResultToParticipant = false
            sameSheets = true
            seed = 42
            recordsHand = true
        }
        val again = ResearchModel(preferences, folder)
        val settings = again.settingsForNextSession()
        assertEquals(TrailInput.TAP, settings.input)
        assertFalse(settings.marksReached)
        assertTrue(settings.soundOnMistake)
        assertEquals(0, settings.countdownSeconds)
        assertFalse(settings.resultShown)
        assertTrue(settings.seedFixed)
        assertEquals(42, settings.seed)
        assertTrue(again.asksForHand)
    }

    @Test
    fun `the study's sheet number is used only in research mode, and stays a sheet number`() {
        val research = ResearchModel(Preferences(), folder)
        research.sameSheets = true
        research.seed = TrailSheet.MAXIMUM_SEED + 10
        assertEquals(TrailSheet.MAXIMUM_SEED, research.seed)
        research.seed = -3
        assertEquals(0, research.seed)
        research.seed = 42
        // Outside research mode every session draws its own number.
        assertFalse(research.settingsForNextSession(Random(1)).seedFixed)
        assertTrue(research.settingsForNextSession(Random(1)).seed != research.settingsForNextSession(Random(2)).seed)
        research.isEnabled = true
        assertEquals(42, research.settingsForNextSession(Random(1)).seed)
        assertFalse(research.asksForHand)
    }

    @Test
    fun `in research mode a session is saved, listed newest first, and can be deleted`() {
        val research = ResearchModel(Preferences(), folder).also { it.isEnabled = true }
        val first = finishedSession("P01").record(testEnvironment)
        val second = finishedSession("P02", startedAt = Instant.parse("2026-12-25T09:00:00Z")).record(testEnvironment)
        assertTrue(research.save(first))
        assertTrue(research.save(second))
        assertEquals(listOf("P02", "P01"), research.sessions.map { it.participant })
        // What is on the device is what another start of the app finds.
        assertEquals(2, ResearchModel(Preferences(), folder).sessions.size)
        research.delete(second.id)
        assertEquals(listOf("P01"), research.sessions.map { it.participant })
        research.deleteAll()
        assertTrue(research.sessions.isEmpty())
    }

    @Test
    fun `the export is one zip in a folder emptied of earlier exports`() {
        val research = ResearchModel(Preferences(), folder).also { it.isEnabled = true }
        val exports = File(folder, "exports")
        val app = SessionExport.App("com.zsimolabs.tmt", "1.0.0", "1")
        assertNull(research.export(exports, app), "nothing saved, nothing to export")
        research.save(finishedSession("P01").record(testEnvironment))
        val now = ZonedDateTime.of(2026, 12, 24, 12, 52, 0, 0, ZoneOffset.UTC)
        val first = assertNotNull(research.export(exports, app, now = now))
        val second = assertNotNull(research.export(exports, app, now = now.plusMinutes(10)))
        assertEquals("tmt-export-20261224-1302.zip", second.name)
        assertEquals(listOf(second.name), exports.list()?.toList())
        assertFalse(first.exists())
        // Deleting sessions leaves the export: the app it was shared with
        // may still be reading it. The app's next start removes it.
        research.deleteAll()
        assertTrue(second.exists())
        research.save(finishedSession("P01").record(testEnvironment))
        val names = ZipInputStream(second.inputStream()).use { zip -> generateSequence { zip.nextEntry }.map { it.name }.toList() }
        assertEquals(
            listOf("tmt-export-20261224-1302.json", "tmt-sessions-20261224-1302.csv", "tmt-targets-20261224-1302.csv", "tmt-sessions-20261224-1302.json"),
            names,
        )
    }

    @Test
    fun `the time point is kept, and a session has it only in research mode and when it is not empty`() {
        val preferences = Preferences()
        val research = ResearchModel(preferences, folder)
        assertEquals("", research.timePoint)
        assertNull(research.currentTimePoint)

        research.timePoint = "  before "
        assertNull(research.currentTimePoint, "research mode is off: no session is saved, and none is labelled")
        research.isEnabled = true
        assertEquals("before", research.currentTimePoint)
        // The field keeps what was typed; another model, as after a restart, reads the same.
        assertEquals("  before ", ResearchModel(preferences, folder).timePoint)
        assertEquals("before", ResearchModel(preferences, folder).currentTimePoint)

        research.timePoint = "   "
        assertNull(research.currentTimePoint)
    }

    @Test
    fun `a session is saved with the time point it started with and with the app's measurement version`() {
        val research = ResearchModel(Preferences(), folder).also { it.isEnabled = true }
        research.timePoint = "after"
        val labelled = finishedSession("P01", timePoint = research.currentTimePoint).record(testEnvironment)
        research.timePoint = ""
        val plain = finishedSession("P02", timePoint = research.currentTimePoint, startedAt = Instant.parse("2026-12-24T11:00:00Z"))
            .record(testEnvironment)
        assertTrue(research.save(labelled) && research.save(plain))

        val saved = research.sessions.associateBy { it.participant }
        assertEquals("after", saved.getValue("P01").timePoint)
        assertNull(saved.getValue("P02").timePoint)
        // The environment the device gives does not name the number: the session does, with the code's own.
        assertNull(testEnvironment.measurementVersion)
        assertEquals(
            listOf(com.zsimolabs.tmt.core.MEASUREMENT_VERSION, com.zsimolabs.tmt.core.MEASUREMENT_VERSION),
            research.sessions.map { it.environment.measurementVersion },
        )
        val rows = TrailSessionRecord.sessionsCsv(research.sessions).lines()
        assertTrue(rows[0].endsWith(",time_point,measurement_version"))
        assertTrue(rows[1].endsWith(",after,${com.zsimolabs.tmt.core.MEASUREMENT_VERSION}"))
        assertTrue(rows[2].endsWith(",,${com.zsimolabs.tmt.core.MEASUREMENT_VERSION}"))
    }

    @Test
    fun `the session the start screen makes has the time point of the settings`() {
        val model = AppModel(Preferences(), listOf("en"), largeScreen = false)
        val research = ResearchModel(Preferences(), folder).also { it.isEnabled = true }
        assertNull(assertNotNull(newSession(model, research, "P01", null, null)).timePoint)
        research.timePoint = " before"
        val session = assertNotNull(newSession(model, research, "P01", null, null))
        assertEquals("before", session.timePoint)
        assertEquals("before", session.record(testEnvironment).timePoint)
        // Outside research mode nothing is saved, and a session has no label.
        research.isEnabled = false
        assertNull(assertNotNull(newSession(model, research, "P01", null, null)).timePoint)
    }

    @Test
    fun `a time point switched off on the export page is left out`() {
        val before = finishedSession("P01", timePoint = "before").record(testEnvironment)
        val none = finishedSession("P02", startedAt = Instant.parse("2026-12-24T11:00:00Z")).record(testEnvironment)
        val after = finishedSession("P03", timePoint = "after", startedAt = Instant.parse("2026-12-24T12:00:00Z")).record(testEnvironment)

        // One time point among the saved sessions, or none at all: no choice of time points.
        assertFalse(ExportChoices(listOf(before), ZoneOffset.UTC).offersTimePoints)
        assertFalse(ExportChoices(listOf(none), ZoneOffset.UTC).offersTimePoints)

        val choices = ExportChoices(listOf(after, none, before), ZoneOffset.UTC)
        assertTrue(choices.offersTimePoints)
        // By name, the sessions without one first.
        assertEquals(listOf("", "after", "before"), choices.timePoints.map { it.id })
        assertEquals(listOf(1, 1, 1), choices.timePoints.map { it.sessions })
        assertNull(choices.selection.timePoints, "nothing switched off: the part is left out")
        assertEquals(3, choices.held)

        choices.timePointsOff = setOf("after")
        assertEquals(setOf("", "before"), choices.selection.timePoints)
        assertEquals(listOf("P02", "P01"), choices.selection.of(listOf(after, none, before)).map { it.participant })
        choices.timePointsOff = setOf("", "after")
        assertEquals(setOf("before"), choices.selection.timePoints)
        assertEquals(1, choices.held)
        choices.timePointsOff = setOf("", "after", "before")
        assertEquals(0, choices.held)
    }

    @Test
    fun `an export page that was not touched asks for every saved session`() {
        val saved = listOf(finishedSession("P01").record(testEnvironment))
        val choices = ExportChoices(saved, ZoneOffset.UTC)
        assertEquals(com.zsimolabs.tmt.core.SessionSelection(), choices.selection)
        assertEquals(1, choices.held)
        assertFalse(choices.offersTests, "one test: no choice of tests")
        assertFalse(choices.offersTimePoints, "no time point: no choice of time points")
    }

    @Test
    fun `the days of the export page are days of the device's calendar`() {
        // 23:30 in Rome on the 24th is 22:30 UTC; 00:30 in Rome on the 25th is 23:30 UTC on the 24th.
        val late = finishedSession("P01", startedAt = Instant.parse("2026-12-24T22:30:00Z")).record(testEnvironment)
        val after = finishedSession("P02", startedAt = Instant.parse("2026-12-24T23:30:00Z")).record(testEnvironment)
        val rome = ExportChoices(listOf(after, late), ZoneId.of("Europe/Rome"))
        assertEquals(LocalDate.of(2026, 12, 24), rome.firstDay)
        assertEquals(LocalDate.of(2026, 12, 25), rome.lastDay)
        rome.onlySomeDays = true
        rome.to = LocalDate.of(2026, 12, 24)
        assertEquals(1, rome.held)
        assertEquals(Instant.parse("2026-12-23T23:00:00Z"), rome.selection.from)
        assertEquals(Instant.parse("2026-12-24T23:00:00Z"), rome.selection.before)
        // The two days the other way round are the same days.
        rome.from = LocalDate.of(2026, 12, 25)
        rome.to = LocalDate.of(2026, 12, 25)
        assertEquals(listOf("P02"), rome.selection.of(listOf(after, late)).map { it.participant })
        // In UTC both sessions are of the 24th.
        assertEquals(LocalDate.of(2026, 12, 24), ExportChoices(listOf(after, late), ZoneOffset.UTC).lastDay)
    }

    @Test
    fun `a test switched off on the export page is left out`() {
        val short = finishedSession("P01").record(testEnvironment)
        val other = short.copy(id = java.util.UUID.randomUUID(), test = short.test.copy(id = "trail-making", name = "Trail making"))
        val choices = ExportChoices(listOf(short, other), ZoneOffset.UTC)
        assertTrue(choices.offersTests)
        choices.testsOff = setOf("trail-making")
        assertEquals(setOf("trail-making-short"), choices.selection.tests)
        assertEquals(1, choices.held)
        choices.testsOff = setOf("trail-making", "trail-making-short")
        assertEquals(0, choices.held)
    }
}
