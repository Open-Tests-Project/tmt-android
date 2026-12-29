package com.zsimolabs.tmt.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.zsimolabs.tmt.core.SessionSelection
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailSessionRecord
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

/** "A 25.3 s · B 50.5 s", with "–" for a part that was not completed. */
fun timesLine(record: TrailSessionRecord, strings: Strings): String = record.summary.parts.joinToString(" · ") { part ->
    "${part.id} " + (part.totalMs?.let { strings.seconds(it, record.test.language) } ?: "–")
}

private fun started(record: TrailSessionRecord, time: FormatStyle): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, time).withLocale(Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(record.startedAt)

/**
 * Hands the saved sessions [selection] holds to the system's share sheet as
 * one zip. The app sends nothing itself: the researcher chooses where the
 * file goes. Says whether there was something to share.
 */
@Throws(IOException::class)
fun share(context: Context, research: ResearchModel, selection: SessionSelection): Boolean {
    val file = research.export(exportsFolder(context), Device.app, selection) ?: return false
    val address = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(Intent.EXTRA_STREAM, address)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, address)
    context.startActivity(Intent.createChooser(send, null))
    return true
}

/** The sessions saved on this device, newest first, and their export. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun SessionsScreen(model: AppModel, research: ResearchModel, onSession: (UUID) -> Unit, onExport: () -> Unit, onBack: () -> Unit) {
    val strings = model.strings
    var confirmsDeleteAll by remember { mutableStateOf(false) }
    val sessions = research.sessions
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.savedSessions, maxLines = 1) },
                navigationIcon = { BackButton(strings, onBack) },
                actions = {
                    IconButton(
                        onClick = onExport,
                        enabled = sessions.isNotEmpty(),
                        modifier = Modifier.testTag("exportSessions"),
                    ) { Icon(Icons.Filled.Share, contentDescription = strings.export) }
                    IconButton(
                        onClick = { confirmsDeleteAll = true },
                        enabled = sessions.isNotEmpty(),
                        modifier = Modifier.testTag("deleteAllSessions"),
                    ) { Icon(Icons.Filled.Delete, contentDescription = strings.deleteAll) }
                },
            )
        },
    ) { inner ->
        if (sessions.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(inner).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(strings.noSessions, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(strings.noSessionsHint, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        } else {
            Box(Modifier.fillMaxSize().padding(inner), Alignment.TopCenter) {
                LazyColumn(Modifier.widthIn(max = 700.dp).fillMaxWidth().testTag("savedSessionsList")) {
                    items(sessions, key = { it.id }) { record ->
                        SessionRow(record, strings) { onSession(record.id) }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
    if (confirmsDeleteAll) {
        AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = { confirmsDeleteAll = false },
            title = { Text(strings.deleteAllQuestion) },
            text = { Text(strings.deleteAllWarning) },
            confirmButton = {
                TextButton(
                    onClick = {
                        research.deleteAll()
                        confirmsDeleteAll = false
                    },
                    modifier = Modifier.testTag("confirmDeleteAllSessions"),
                ) { Text(strings.deleteAll, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmsDeleteAll = false }) { Text(strings.cancel) } },
        )
    }
}

@Composable
private fun SessionRow(record: TrailSessionRecord, strings: Strings, onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 24.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {}.testTag("savedSession"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(record.participant.ifEmpty { strings.unknownParticipant }, style = MaterialTheme.typography.titleMedium)
        Text(timesLine(record, strings), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = EVEN_DIGITS))
        Text(started(record, FormatStyle.SHORT), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

/** A name and its value on one line; the value goes under the name when the two do not fit. */
@Composable
fun ValueRow(name: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            value, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
            style = LocalTextStyle.current.copy(fontFeatureSettings = EVEN_DIGITS),
        )
    }
}

/** Everything a saved session says, for the researcher. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun SavedSessionScreen(record: TrailSessionRecord, model: AppModel, research: ResearchModel, onBack: () -> Unit) {
    val strings = model.strings
    var confirmsDelete by remember { mutableStateOf(false) }
    val environment = record.environment
    val language = record.test.language
    val rows = buildList {
        add(strings.participant to record.participant.ifEmpty { strings.unknownParticipant })
        record.timePoint?.let { add(strings.timePoint to it) }
        add(strings.test to "${record.test.name} ${record.test.version}")
        add(strings.language to language)
        add(strings.started to started(record, FormatStyle.MEDIUM))
        val seconds = (Duration.between(record.startedAt, record.finishedAt).toMillis() / 1000.0).roundToLong()
        add(strings.duration to String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60))
        add(strings.answering to if (record.settings.input == TrailInput.TAP) strings.inputTap else strings.inputDraw)
        record.handUsed?.let { add(strings.handUsed to if (it == TrailSessionRecord.Hand.LEFT) strings.left else strings.right) }
        record.writingHand?.let {
            add(
                strings.writingHand to when (it) {
                    TrailSessionRecord.WritingHand.LEFT -> strings.left
                    TrailSessionRecord.WritingHand.RIGHT -> strings.right
                    TrailSessionRecord.WritingHand.BOTH -> strings.both
                },
            )
        }
        if (record.tools.isNotEmpty()) add(strings.answeredWith to record.tools.joinToString(", ", transform = strings::name))
        add(strings.sheetNumber to record.settings.seed.toString())
        add(null)
        add(strings.sheets to "")
        for (entry in record.sheets) {
            val result = entry.result
            add(
                (if (entry.sheet.isPractice) "${entry.sheet.partId} · ${strings.practice}" else entry.sheet.partId) to
                    (result.totalMs?.let { strings.seconds(it, language) } ?: if (result.timedOut) strings.timeRanOut else strings.notCompleted) +
                    " · ${strings.mistakes}: ${result.mistakes}" +
                    (if (result.interruptions > 0) " · ${strings.interruptions}: ${result.interruptions}" else ""),
            )
        }
        add(null)
        add(strings.device to environment.deviceModel)
        add(environment.system to environment.systemVersion)
        add(strings.sheetSize to "${record.display.sheetWidthPoints.toInt()} × ${record.display.sheetHeightPoints.toInt()} dp")
        record.display.circleDiameterMm?.let { add(strings.circleSize to fixed(it, 1, language) + " mm") }
        add(strings.appVersion to "${environment.appVersion} (${environment.appBuild})")
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.session, maxLines = 1) },
                navigationIcon = { BackButton(strings, onBack) },
                actions = {
                    IconButton(onClick = { confirmsDelete = true }, modifier = Modifier.testTag("deleteSession")) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 700.dp).fillMaxWidth().testTag("savedSessionPage")) {
                items(rows) { row ->
                    when {
                        row == null -> HorizontalDivider()
                        row.second.isEmpty() -> SectionTitle(row.first)
                        else -> ValueRow(row.first, row.second)
                    }
                }
            }
        }
    }
    if (confirmsDelete) {
        AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = { confirmsDelete = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmsDelete = false
                        research.delete(record.id)
                        onBack()
                    },
                    modifier = Modifier.testTag("confirmDeleteSession"),
                ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmsDelete = false }) { Text(strings.cancel) } },
            text = { Text(strings.deleteQuestion) },
        )
    }
}
