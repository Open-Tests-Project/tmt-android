package com.zsimolabs.tmt.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.zsimolabs.tmt.core.SheetGeneratorException
import com.zsimolabs.tmt.core.TrailFileException
import com.zsimolabs.tmt.core.TrailSessionRecord

/**
 * A session for the test and the settings as they are now. A sheet number
 * may, rarely, give no usable sheet. A session that draws its own number
 * draws another, up to five times; the study's number is the researcher's
 * to change. Nothing when no sheets could be made.
 */
fun newSession(
    model: AppModel,
    research: ResearchModel,
    participant: String,
    handUsed: TrailSessionRecord.Hand?,
    writingHand: TrailSessionRecord.WritingHand?,
): SessionModel? {
    repeat(5) {
        val settings = research.settingsForNextSession()
        try {
            return SessionModel(
                model.definition, model.language,
                participant = if (research.isEnabled) participant else "",
                handUsed = if (research.asksForHand) handUsed else null,
                writingHand = if (research.asksForHand) writingHand else null,
                timePoint = research.currentTimePoint,
                settings = settings,
            )
        } catch (_: SheetGeneratorException) {
            if (settings.seedFixed) return null
        } catch (_: TrailFileException) {
            return null
        }
    }
    return null
}

/** The first screen: what the test is, who is taking it, and the way into it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartScreen(model: AppModel, research: ResearchModel, onSettings: () -> Unit, onInfo: () -> Unit, onStart: (SessionModel) -> Unit) {
    val strings = model.strings
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val focus = LocalFocusManager.current
    var participant by rememberSaveable { mutableStateOf("") }
    var handUsed: TrailSessionRecord.Hand? by remember { mutableStateOf(null) }
    var writingHand: TrailSessionRecord.WritingHand? by remember { mutableStateOf(null) }
    var sheetsFailed by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onSettings, modifier = Modifier.testTag("settings")) {
                        Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                    }
                },
                actions = {
                    IconButton(onClick = onInfo, modifier = Modifier.testTag("info")) {
                        Icon(Icons.Filled.Info, contentDescription = strings.showInfo)
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 0.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp), Alignment.Center) {
                    Button(
                        onClick = {
                            focus.clearFocus()
                            val session = newSession(model, research, participant, handUsed, writingHand)
                            if (session == null) sheetsFailed = true else onStart(session)
                        },
                        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("startButton"),
                        colors = largeButtonColors(),
                    ) {
                        Text(strings.start, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        model.definition.displayName(model.language), Modifier.semantics { heading() }.testTag("testName"),
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                    )
                    model.texts.about?.let { Text(it, color = secondary) }
                    if (research.isEnabled) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape,
                            modifier = Modifier.padding(top = 6.dp).testTag("researchBadge"),
                        ) {
                            Text(
                                strings.researchMode, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        // Whoever holds the device sees with which time point the session will be saved.
                        research.currentTimePoint?.let {
                            Text(
                                "${strings.timePoint}: $it", Modifier.testTag("timePointNote"),
                                color = secondary, style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }

                if (research.isEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.participantCode, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = participant,
                            onValueChange = { participant = it },
                            placeholder = { Text(strings.participantCodePrompt) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().testTag("participantCode"),
                        )
                        if (research.asksForHand) {
                            HandRow(
                                strings.handUsed, "handUsed", strings,
                                listOf(null to strings.notRecorded, TrailSessionRecord.Hand.LEFT to strings.left, TrailSessionRecord.Hand.RIGHT to strings.right),
                                handUsed,
                            ) { handUsed = it }
                            HandRow(
                                strings.writingHand, "writingHand", strings,
                                listOf(
                                    null to strings.notRecorded, TrailSessionRecord.WritingHand.LEFT to strings.left,
                                    TrailSessionRecord.WritingHand.RIGHT to strings.right, TrailSessionRecord.WritingHand.BOTH to strings.both,
                                ),
                                writingHand,
                            ) { writingHand = it }
                        }
                    }
                }
            }
        }
    }
    if (sheetsFailed) {
        AlertDialog(
            onDismissRequest = { sheetsFailed = false },
            title = { Text(strings.sheetsCannotBeMade) },
            text = { Text(strings.sheetsCannotBeMadeHint) },
            confirmButton = { TextButton(onClick = { sheetsFailed = false }) { Text(Strings.OK) } },
        )
    }
}

/** A question about a hand, for the researcher: its words and a menu of answers. */
@Composable
private fun <T> HandRow(name: String, tag: String, strings: Strings, answers: List<Pair<T?, String>>, chosen: T?, onChoose: (T?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.DropdownList) { open = true }
                .semantics(mergeDescendants = true) {}.testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(answers.firstOrNull { it.first == chosen }?.second ?: strings.notRecorded, color = MaterialTheme.colorScheme.primary)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((answer, words) in answers) {
                DropdownMenuItem(
                    text = { Text(words) },
                    trailingIcon = { if (answer == chosen) Icon(Icons.Filled.Check, contentDescription = null) },
                    onClick = {
                        onChoose(answer)
                        open = false
                    },
                )
            }
        }
    }
}
