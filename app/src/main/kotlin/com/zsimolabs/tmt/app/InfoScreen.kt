package com.zsimolabs.tmt.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** The arrow that goes back, at the start of a bar. */
@Composable
fun BackButton(strings: Strings, onBack: () -> Unit) {
    IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
    }
}

/** What the test is, how it works here, what its times can say, the source code and the licence. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(strings: Strings, onBack: () -> Unit) {
    val context = LocalContext.current
    var showsLicence by remember { mutableStateOf(false) }
    Scaffold(
        topBar = { TopAppBar(title = { Text(strings.showInfo, maxLines = 1) }, navigationIcon = { BackButton(strings, onBack) }) },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).testTag("infoPage"), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (paragraph in strings.about) Text(paragraph)
                Heading(strings.howItWorksTitle, Modifier.padding(top = 8.dp))
                for (paragraph in strings.howItWorks) Text(paragraph)
                Text(strings.caveat, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Heading(strings.openSource, Modifier.padding(top = 8.dp))
                // The app opens nothing itself: it asks the system for a browser.
                LinkLine(strings.sourceCode, "sourceCode") {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Strings.SOURCE)))
                    } catch (_: ActivityNotFoundException) {
                        // A device without a browser: nothing to open it with.
                    }
                }
                LinkLine(strings.licence, "licence") { showsLicence = true }
                // Someone who reports a problem can say which app it was,
                // without opening a saved session to find out.
                ProjectLine(strings, Modifier.padding(top = 8.dp))
                Text(
                    "${strings.appVersion} ${Device.app.version} (${Device.app.build})", Modifier.testTag("appVersion"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
    if (showsLicence) {
        AlertDialog(
            onDismissRequest = { showsLicence = false },
            title = { Text(Strings.LICENCE_TITLE) },
            text = { Text(Strings.LICENCE_TEXT, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { showsLicence = false }) { Text(Strings.OK) } },
        )
    }
}

/** Words to press, in the colour of what can be pressed, with room for a finger. */
@Composable
private fun LinkLine(text: String, tag: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).wrapContentHeight(Alignment.CenterVertically).testTag(tag),
        color = MaterialTheme.colorScheme.primary,
    )
}
