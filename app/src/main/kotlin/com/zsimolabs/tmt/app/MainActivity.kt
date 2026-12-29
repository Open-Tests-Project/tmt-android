package com.zsimolabs.tmt.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val tokens = Tokens(assets.open("design/open-tests.tokens.json").use { it.readBytes().decodeToString() })
        val preferences = getSharedPreferences("settings", MODE_PRIVATE)
        val locales = resources.configuration.locales
        val model = AppModel(
            preferences, List(locales.size()) { locales[it].toLanguageTag() },
            // A tablet, or a phone unfolded: 600 dp or more across its shorter side.
            largeScreen = resources.configuration.smallestScreenWidthDp >= 600,
        )
        // The saved sessions are in the part of the app's own storage that
        // Android leaves out of every backup.
        val research = ResearchModel(preferences, File(noBackupFilesDir, "Sessions"))
        // The last export does not outlive the app's last run. Not when the
        // screen is only built again, as after turning the device.
        if (savedInstanceState == null) emptyExports(exportsFolder(this))
        setContent { TmtTheme(tokens) { App(model, research) } }
    }
}

/** Where the app is. */
private sealed interface Screen {
    data object Start : Screen
    data object Info : Screen
    data object Settings : Screen
    data object Sessions : Screen
    data object Export : Screen
    data class SavedSession(val id: UUID) : Screen
    class Session(val session: SessionModel) : Screen
}

/** The screens, one on top of the other; the system's back takes the top one away. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun App(model: AppModel, research: ResearchModel) {
    var stack: List<Screen> by remember { mutableStateOf(listOf(Screen.Start)) }
    fun open(screen: Screen) { stack = stack + screen }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }
    val top = stack.last()
    BackHandler(enabled = stack.size > 1 && top !is Screen.Session) { back() }

    // The names the screens give their parts are what a tool that drives the
    // app finds them by.
    Box(Modifier.semantics { testTagsAsResourceId = true }) {
        when (top) {
            Screen.Start -> StartScreen(
                model, research,
                onSettings = { open(Screen.Settings) }, onInfo = { open(Screen.Info) }, onStart = { open(Screen.Session(it)) },
            )
            Screen.Info -> InfoScreen(model.strings, onBack = ::back)
            Screen.Settings -> SettingsScreen(model, research, onSessions = { open(Screen.Sessions) }, onBack = ::back)
            Screen.Sessions -> SessionsScreen(
                model, research,
                onSession = { open(Screen.SavedSession(it)) }, onExport = { open(Screen.Export) }, onBack = ::back,
            )
            Screen.Export -> ExportScreen(model, research, onClose = ::back)
            is Screen.SavedSession -> {
                val record = research.sessions.firstOrNull { it.id == top.id }
                if (record == null) back() else SavedSessionScreen(record, model, research, onBack = ::back)
            }
            is Screen.Session -> SessionScreen(top.session, research, onClose = ::back)
        }
    }
}
