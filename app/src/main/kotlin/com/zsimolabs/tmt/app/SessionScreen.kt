package com.zsimolabs.tmt.app

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailRun
import com.zsimolabs.tmt.core.TrailSessionRecord
import kotlinx.coroutines.delay
import kotlin.math.min

/** The bar above a sheet keeps one height, and its text grows with the system's text size only this far. */
private const val MAX_BAR_TEXT_SCALE = 1.3f

/**
 * One session on screen, from the first instructions to the result:
 * instructions before each sheet, a countdown when the settings ask for
 * one, the sheet, then the result.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SessionScreen(session: SessionModel, research: ResearchModel, onClose: () -> Unit) {
    val tokens = LocalTokens.current
    val activity = LocalContext.current as Activity
    val view = LocalView.current
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val fontScale = LocalConfiguration.current.fontScale
    val strings = Strings.of(session.language)

    // The device as it was when the session started.
    val environment = remember {
        Device.environment(
            displayHz = Device.displayHz(activity),
            // Worked out with doubles: a float would give 411.4285583 for 1080 pixels at 2.625.
            windowDp = window.width / density.density.toDouble() to window.height / density.density.toDouble(),
            fontScale = fontScale,
        )
    }
    var record: TrailSessionRecord? by remember { mutableStateOf(null) }
    var confirmsStop by remember { mutableStateOf(false) }
    val step = session.step
    val finished = step == SessionModel.Step.Finished

    // The sheet's clock runs on while the question is open and while the app
    // is not in front. Both are saved with the sheet (see SPEC.md,
    // "Interruptions").
    fun ask(open: Boolean) {
        confirmsStop = open
        if (open) {
            session.interruptionBegan(TrailRun.Interruption.Kind.STOP_QUESTION)
        } else {
            session.interruptionEnded(TrailRun.Interruption.Kind.STOP_QUESTION)
        }
    }
    DisposableEffect(Unit) {
        val lifecycle = (activity as ComponentActivity).lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> session.interruptionBegan(TrailRun.Interruption.Kind.APP_INACTIVE)
                Lifecycle.Event.ON_RESUME -> session.interruptionEnded(TrailRun.Interruption.Kind.APP_INACTIVE)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(finished) {
        if (!finished) return@LaunchedEffect
        if (session.hasData) {
            // Kept only in research mode; saving does nothing otherwise.
            val made = session.record(environment, Device.dpPerInch(activity.resources.displayMetrics))
            record = made
            research.save(made)
        } else {
            // Stopped before the first sheet: there is nothing to show or to save.
            onClose()
        }
    }

    // While the test runs the screen stays on, at its highest refresh rate,
    // without the system's bars. With the navigation bar hidden Android does
    // not take a stroke that starts at the edge of the screen for its "back"
    // gesture: tried on Android 15, where with the bar showing such a stroke
    // was cut short everywhere but in the lowest 200 dp. The price is the
    // system's own panel, "Viewing full screen", the first time on a device.
    // The result follows the device again.
    DisposableEffect(finished) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (!finished) {
            view.keepScreenOn = true
            Device.displayHz(activity)?.let { hz ->
                activity.window.attributes = activity.window.attributes.also { it.preferredRefreshRate = hz.toFloat() }
            }
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            view.keepScreenOn = false
            activity.window.attributes = activity.window.attributes.also { it.preferredRefreshRate = 0f }
            controller.show(WindowInsetsCompat.Type.systemBars())
            (activity as? ComponentActivity)?.enableEdgeToEdge()
        }
    }

    if (finished) {
        BackHandler(onBack = onClose)
        if (session.hasData) ResultScreen(session, record, strings, onClose)
        return
    }

    // A session is left by the cross in its bar. The system's back asks the
    // same question from the instructions, and does nothing on a sheet, so
    // that a hand that slips cannot end the test.
    BackHandler { if (step is SessionModel.Step.Instructions) ask(true) }

    // From the first instructions to the last sheet the screen is light on
    // every device, whatever its setting, so that every participant sees the
    // same sheet: dark circles on white, like the paper.
    MaterialTheme(colorScheme = scheme(tokens, dark = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(if (step is SessionModel.Step.Instructions) tokens.page.light else tokens.grouped.light))
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            when (step) {
                is SessionModel.Step.Instructions -> InstructionsPage(
                    session.page(step.index), session.settings.input, strings, onStop = { ask(true) }, onStart = session::begin,
                )
                is SessionModel.Step.Countdown -> {
                    SheetBar(session, step.index, strings, onStop = { ask(true) })
                    // Starts again when the question about stopping is answered with "no".
                    Countdown(session.settings.countdownSeconds, strings.getReady, paused = confirmsStop, done = session::showSheet)
                }
                is SessionModel.Step.Sheet -> {
                    SheetBar(session, step.index, strings, onStop = { ask(true) })
                    key(step.index) { SheetSurface(session.plan.sheets[step.index], session, strings) }
                }
                SessionModel.Step.Finished -> Unit
            }
        }
        if (confirmsStop) {
            AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
                onDismissRequest = { ask(false) },
                title = { Text(strings.stopTestQuestion) },
                text = { Text(strings.stopTestWarning) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            session.stop()
                            ask(false)
                        },
                        modifier = Modifier.testTag("confirmStop"),
                    ) { Text(strings.stopTest, color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { ask(false) }, modifier = Modifier.testTag("cancelStop")) { Text(strings.cancel) }
                },
            )
        }
    }
}

/** The cross that stops the test, after a question. */
@Composable
private fun StopButton(strings: Strings, onStop: () -> Unit) {
    IconButton(onClick = onStop, modifier = Modifier.testTag("stopButton")) {
        Icon(Icons.Filled.Close, contentDescription = strings.stopTest)
    }
}

/**
 * The bar above a sheet. It keeps one height whatever the text size and
 * whether or not the hint shows, so that the sheet under it always has the
 * same size on a given device and never moves under the finger.
 */
@Composable
private fun SheetBar(session: SessionModel, index: Int, strings: Strings, onStop: () -> Unit) {
    val page = session.page(index)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, MAX_BAR_TEXT_SCALE))) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StopButton(strings, onStop)
            Text(
                if (page.isPractice) "${page.title} · ${strings.practice}" else page.title,
                Modifier.weight(1f).testTag("sheetTitle"),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val label = session.returnLabel
            if (session.timeIsUp) {
                BarHint(strings.timeIsUp, "timeIsUpHint")
            } else if (label != null) {
                BarHint(Strings.fill(strings.goBack, "label" to label), "goBackHint")
            }
            Spacer(Modifier.padding(end = 8.dp))
        }
    }
}

/** A few words at the end of the bar above the sheet. They appear away from where a screen reader is, so they are said. */
@Composable
private fun BarHint(text: String, tag: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Text(
            text, Modifier.padding(horizontal = 10.dp, vertical = 5.dp).semantics { liveRegion = LiveRegionMode.Assertive }.testTag(tag),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}

/**
 * The seconds before a sheet appears: time to look at where it will be.
 * The sheet's clock starts when the sheet shows, after the count.
 */
@Composable
private fun Countdown(seconds: Int, label: String, paused: Boolean, done: () -> Unit) {
    var remaining by remember { mutableIntStateOf(seconds) }
    LaunchedEffect(paused) {
        remaining = seconds
        if (paused) return@LaunchedEffect
        for (second in seconds downTo 1) {
            remaining = second
            delay(1000)
        }
        done()
    }
    Column(
        Modifier.fillMaxSize().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("countdown"),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        // The number keeps its size whatever the text size: it is a sign, not something to read.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
            Text(
                remaining.toString(),
                style = LocalTextStyle.current.copy(fontSize = 120.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = EVEN_DIGITS),
            )
        }
    }
}

/** What to do on the sheet to come, with a moving example before the first sheet of a part. */
@Composable
private fun ColumnScope.InstructionsPage(page: SessionModel.Page, input: TrailInput, strings: Strings, onStop: () -> Unit, onStart: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        StopButton(strings, onStop)
    }
    Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // The texts have one name between them; the example has its own.
            Column(Modifier.testTag("instructions"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (page.isPractice) {
                        Text(
                            strings.practice.uppercase(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        page.title, Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                    )
                }
                Text(page.text, style = MaterialTheme.typography.titleLarge)
                page.how?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
            }
            val example = page.example
            if (example != null && example.size >= 2) {
                Demo(
                    example, input,
                    Strings.fill(
                        if (input == TrailInput.TAP) strings.exampleTap else strings.exampleDraw,
                        "sequence" to example.joinToString(", "),
                    ),
                )
            }
        }
    }
    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
        Button(
            onClick = onStart, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("startSheet"),
            colors = largeButtonColors(),
        ) {
            Text(
                if (page.isPractice) strings.startPractice else strings.startSheet,
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
}
