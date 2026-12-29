package com.zsimolabs.tmt.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zsimolabs.tmt.core.TrailInput
import com.zsimolabs.tmt.core.TrailSheet

/** Which test to give, how it is answered, and research mode with what it saves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(model: AppModel, research: ResearchModel, onSessions: () -> Unit, onBack: () -> Unit) {
    val strings = model.strings
    val focus = LocalFocusManager.current
    Scaffold(
        topBar = { TopAppBar(title = { Text(strings.settings, maxLines = 1) }, navigationIcon = { BackButton(strings, onBack) }) },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxWidth().padding(vertical = 8.dp)) {
                SectionTitle(strings.test)
                Column(Modifier.selectableGroup()) {
                    for (test in model.tests) {
                        Choice(
                            test.displayName(model.language), chosen = test.id == model.definition.id, tag = "test-${test.id}",
                            detail = Strings.fill(strings.circlesOnEachSheet, "count" to (test.parts.maxOfOrNull { it.targets } ?: 0).toString()),
                        ) { model.select(test.id) }
                    }
                }
                Footer(strings.testFooter)

                SectionTitle(strings.answering)
                Column(Modifier.selectableGroup()) {
                    Choice(strings.inputDraw, chosen = research.input == TrailInput.DRAW, tag = "inputDraw") { research.input = TrailInput.DRAW }
                    Choice(strings.inputTap, chosen = research.input == TrailInput.TAP, tag = "inputTap") { research.input = TrailInput.TAP }
                }
                Footer(strings.answeringFooter)

                SectionTitle(strings.feedback)
                SwitchRow(strings.marksReached, research.marksReached, "marksReachedToggle") { research.marksReached = it }
                SwitchRow(strings.soundOnReached, research.soundOnReached, "soundOnReachedToggle") { research.soundOnReached = it }
                SwitchRow(strings.soundOnMistake, research.soundOnMistake, "soundOnMistakeToggle") { research.soundOnMistake = it }
                SwitchRow(strings.vibrationOnMistake, research.vibrationOnMistake, "vibrationOnMistakeToggle") { research.vibrationOnMistake = it }
                Footer(strings.feedbackFooter)

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                SwitchRow(strings.countdown, research.countdown, "countdownToggle") { research.countdown = it }
                Footer(strings.countdownFooter)

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                SwitchRow(strings.researchMode, research.isEnabled, "researchModeToggle") { research.isEnabled = it }
                Footer(strings.researchModeFooter)
                if (research.isEnabled) {
                    SwitchRow(strings.showResult, research.showsResultToParticipant, "showResultToggle") { research.showsResultToParticipant = it }
                    Footer(strings.showResultFooter)

                    SwitchRow(strings.sameSheets, research.sameSheets, "sameSheetsToggle") { research.sameSheets = it }
                    if (research.sameSheets) {
                        // The field holds what is typed; the study's number follows it whenever it is one.
                        var typed by remember { mutableStateOf(research.seed.toString()) }
                        OutlinedTextField(
                            value = typed,
                            onValueChange = { text ->
                                val digits = text.filter(Char::isDigit).take(10)
                                val number = digits.toLongOrNull()
                                if (digits.isEmpty()) {
                                    typed = ""
                                    research.seed = 0
                                } else if (number != null && number <= TrailSheet.MAXIMUM_SEED) {
                                    typed = number.toString()
                                    research.seed = number
                                }
                            },
                            label = { Text(strings.sheetNumber) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag("seedField"),
                        )
                    }
                    Footer(strings.sameSheetsFooter)

                    SwitchRow(strings.recordHand, research.recordsHand, "recordHandToggle") { research.recordsHand = it }
                    Footer(strings.recordHandFooter)

                    OutlinedTextField(
                        value = research.timePoint,
                        onValueChange = { research.timePoint = it },
                        label = { Text(strings.timePoint) },
                        placeholder = { Text(strings.timePointNone) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag("timePointField"),
                    )
                    Footer(strings.timePointFooter)
                }

                // Sessions stay reachable after research mode is switched off,
                // so that saved data can always be exported or deleted.
                if (research.isEnabled || research.sessions.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onSessions)
                            .padding(horizontal = 24.dp).testTag("savedSessions"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(strings.savedSessions, style = MaterialTheme.typography.bodyLarge)
                        Text(research.sessions.size.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
    )
}

/** The words under a setting that say what it does. */
@Composable
fun Footer(text: String) {
    Text(
        text, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
    )
}

/** One of a few things of which one is chosen. */
@Composable
private fun Choice(text: String, chosen: Boolean, tag: String, detail: String? = null, onChoose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = chosen, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = 12.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(12.dp))
        Column(Modifier.padding(vertical = 6.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A switch with its name, and under the name what there is to say about it. */
@Composable
fun SwitchRow(text: String, on: Boolean, tag: String, detail: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 24.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Switch(checked = on, onCheckedChange = null)
    }
}
