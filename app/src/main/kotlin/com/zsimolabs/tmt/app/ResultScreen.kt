package com.zsimolabs.tmt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zsimolabs.tmt.core.TrailSessionRecord
import java.util.Locale

/** Digits that all take the same room, so that numbers stand under one another. */
const val EVEN_DIGITS = "tnum"

/** A number with a fixed count of decimals, in the notation of [language]. */
fun fixed(value: Double, decimals: Int, language: String): String =
    String.format(Locale.forLanguageTag(language), "%.${decimals}f", value)

/**
 * The end of a session: the time and the mistakes of each part, or, in
 * research mode when the study hides them, a word of thanks.
 */
@Composable
fun ResultScreen(session: SessionModel, record: TrailSessionRecord?, strings: Strings, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).testTag("resultPage"), Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    if (session.settings.resultShown && record != null) {
                        Text(
                            strings.result, Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                        )
                        for (part in record.summary.parts) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Heading(session.texts.parts[part.id]?.title ?: part.id)
                                ResultLine(strings.time, part.totalMs?.let { strings.seconds(it, session.language) } ?: strings.notCompleted)
                                ResultLine(strings.mistakes, part.mistakes.toString(), "mistakes-${part.id}")
                            }
                        }
                        val difference = record.summary.differenceMs
                        val ratio = record.summary.ratio
                        if (difference != null && ratio != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ResultLine(strings.difference, strings.seconds(difference, session.language))
                                ResultLine(strings.ratio, fixed(ratio, 2, session.language))
                            }
                        }
                        Text(
                            strings.caveat, Modifier.testTag("caveat"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        )
                    } else if (!session.settings.resultShown) {
                        Text(session.texts.finished, Modifier.testTag("thanks"), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                Button(
                    onClick = onClose, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("doneButton"),
                    colors = largeButtonColors(),
                ) {
                    Text(strings.done, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 6.dp))
                }
            }
        }
    }
}

/** A name and its value; one thing for a screen reader: "Time, 9.5 s". */
@Composable
private fun ResultLine(name: String, value: String, tag: String = "") {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.then(if (tag.isEmpty()) Modifier else Modifier.testTag(tag)),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(name, Modifier.weight(1f))
        Text(
            value, textAlign = TextAlign.End, fontWeight = FontWeight.SemiBold,
            style = LocalTextStyle.current.copy(fontFeatureSettings = EVEN_DIGITS),
        )
    }
}

/** A title inside a page. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}
