package com.zsimolabs.tmt.app

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RequiresApi
import com.zsimolabs.tmt.core.RunEnvironment
import com.zsimolabs.tmt.core.SessionExport
import com.zsimolabs.tmt.core.TrailSessionRecord
import com.zsimolabs.tmt.core.TrailTool
import kotlin.math.roundToInt

/**
 * The frames of the screen, from Android's `Choreographer`. While running it
 * is called at the start of every frame, before anything is drawn, and keeps
 * that frame's time.
 *
 * From Android 13 the time is the one the system expects the frame to reach
 * the screen at. Before, the system does not say, and the time is the start
 * of the frame, which reaches the screen one or two frames later.
 */
class AndroidFrames : FrameSource {
    private val choreographer = Choreographer.getInstance()
    private var running = false

    override var frameNanos: Long = System.nanoTime()
        private set

    private val plain = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            frameNanos = frameTimeNanos
            if (running) choreographer.postFrameCallback(this)
        }
    }

    private val expected: Expected? = if (Build.VERSION.SDK_INT >= 33) Expected() else null

    @RequiresApi(33)
    private inner class Expected : Choreographer.VsyncCallback {
        override fun onVsync(data: Choreographer.FrameData) {
            frameNanos = data.preferredFrameTimeline.expectedPresentationTimeNanos
            if (running) choreographer.postVsyncCallback(this)
        }
    }

    override fun start() {
        if (running) return
        running = true
        if (Build.VERSION.SDK_INT >= 33 && expected != null) {
            choreographer.postVsyncCallback(expected)
        } else {
            choreographer.postFrameCallback(plain)
        }
    }

    override fun stop() {
        if (!running) return
        running = false
        if (Build.VERSION.SDK_INT >= 33 && expected != null) {
            choreographer.removeVsyncCallback(expected)
        } else {
            choreographer.removeFrameCallback(plain)
        }
    }
}

/** Runs a block on the main thread after a while. */
class MainThreadScheduler : Scheduler {
    private val handler = Handler(Looper.getMainLooper())

    override fun after(milliseconds: Long, block: () -> Unit): () -> Unit {
        val task = Runnable(block)
        handler.postDelayed(task, milliseconds)
        return { handler.removeCallbacks(task) }
    }
}

/**
 * The two sounds and the vibration, for the settings that ask for them.
 * The sounds are those of the iOS app. They play at the volume of music
 * and videos, the one the volume keys change while the app is in front,
 * and stop nothing else that is playing. The vibration is the one the
 * system gives for something refused, and follows the device's own setting
 * for touch feedback; it needs no permission.
 */
class AndroidFeedback(context: Context, private val view: View, private val settings: TrailSessionRecord.Settings) : SheetFeedback {
    private val pool: SoundPool? = if (settings.soundOnReached || settings.soundOnMistake) {
        SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
    } else {
        null
    }
    private val reachedSound = if (settings.soundOnReached) pool?.load(context, R.raw.reached, 1) else null
    private val mistakeSound = if (settings.soundOnMistake) pool?.load(context, R.raw.mistake, 1) else null

    override fun reached() {
        reachedSound?.let { pool?.play(it, 1f, 1f, 1, 0, 1f) }
    }

    override fun mistake() {
        mistakeSound?.let { pool?.play(it, 1f, 1f, 1, 0, 1f) }
        if (settings.vibrationOnMistake) {
            view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
        }
    }

    fun release() {
        pool?.release()
    }
}

object Device {
    /** Nanoseconds as the seconds the core counts in. */
    private fun seconds(nanos: Long): Double = nanos / 1e9

    /**
     * When a touch happened, in seconds on the clock of `System.nanoTime()`.
     * From Android 14 the event carries nanoseconds; before, milliseconds.
     */
    fun time(event: MotionEvent): Double =
        if (Build.VERSION.SDK_INT >= 34) seconds(event.eventTimeNanos) else event.eventTime / 1000.0

    /** The same for one of the samples the system batched into [event] before its newest. */
    fun time(event: MotionEvent, sample: Int): Double =
        if (Build.VERSION.SDK_INT >= 34) seconds(event.getHistoricalEventTimeNanos(sample)) else event.getHistoricalEventTime(sample) / 1000.0

    /**
     * What touched the screen. A stylus Android reports as one, and its
     * eraser end, are saved under the word the shared format has: `pencil`.
     */
    fun tool(type: Int): TrailTool = when (type) {
        MotionEvent.TOOL_TYPE_STYLUS, MotionEvent.TOOL_TYPE_ERASER -> TrailTool.PENCIL
        MotionEvent.TOOL_TYPE_MOUSE -> TrailTool.POINTER
        else -> TrailTool.FINGER
    }

    /** How the sheet's appearance is timestamped, in words, for a saved session. */
    val onsetClock: String
        get() = if (Build.VERSION.SDK_INT >= 33) {
            "Choreographer.FrameData.preferredFrameTimeline.expectedPresentationTimeNanos of the frame that first drew the sheet (resolution: one display frame)"
        } else {
            "Choreographer frame time of the frame that first drew the sheet: the start of that frame, which reaches the screen one or two frames later (resolution: one display frame)"
        }

    /** How touches are timestamped, in words. */
    val responseClock: String
        get() = if (Build.VERSION.SDK_INT >= 34) {
            "MotionEvent.getEventTimeNanos of every touch sample, batched samples included (same time base as the onset)"
        } else {
            "MotionEvent.getEventTime of every touch sample, batched samples included, in whole milliseconds (same time base as the onset)"
        }

    /** The app as it names itself in a saved session and in an export. */
    val app = SessionExport.App(BuildConfig.APPLICATION_ID, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toString())

    /** The highest refresh rate the screen of [activity] offers, in Hz. */
    @Suppress("DEPRECATION") // Activity.getDisplay needs Android 11; this app runs on 8.
    fun displayHz(activity: Activity): Double? {
        val display = if (Build.VERSION.SDK_INT >= 30) activity.display else activity.windowManager.defaultDisplay
        // Android gives the rate as a float, 60.000004 for 60: kept to a thousandth.
        return display?.supportedModes?.maxOfOrNull { Math.round(it.refreshRate * 1000.0) / 1000.0 }
    }

    /**
     * How many dp of this screen make an inch: the pixels per inch the
     * device reports, divided by its pixels per dp. The device's own
     * figure, which is wrong on some models; nothing when it gives none.
     */
    fun dpPerInch(metrics: DisplayMetrics): Double? =
        if (metrics.xdpi > 0 && metrics.density > 0) metrics.xdpi.toDouble() / metrics.density else null

    /**
     * What a saved session says about the device and about how its times
     * were measured.
     *
     * @param windowDp the size of the app's window when the session started, in dp.
     * @param fontScale the system's text size setting when the session started.
     */
    fun environment(displayHz: Double?, windowDp: Pair<Double, Double>?, fontScale: Float) = RunEnvironment(
        app = app.name,
        appVersion = app.version,
        appBuild = app.build,
        deviceModel = Build.MODEL,
        system = "Android",
        systemVersion = Build.VERSION.RELEASE,
        displayHz = displayHz,
        onsetClock = onsetClock,
        responseClock = responseClock,
        windowWidth = windowDp?.first,
        windowHeight = windowDp?.second,
        textScale = (fontScale * 100).roundToInt() / 100.0,
    )
}
