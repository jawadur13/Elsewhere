package com.elsewhere.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.elsewhere.app.R
import com.elsewhere.app.core.SetupStatus
import com.elsewhere.app.core.SetupStep
import com.elsewhere.app.core.developerOptionsHelp
import com.elsewhere.app.core.isXiaomi

private class Words(val title: String, val text: String, val button: String)

private fun words(step: SetupStep, manufacturer: String) = when (step) {
    SetupStep.LOCATION -> Words(
        "Let Elsewhere use your location", "It can’t change your location without this. Pick “While using the app” and keep “Precise” on.",
        "Allow location",
    )
    SetupStep.DEVELOPER_OPTIONS -> Words("Turn on Developer options", developerOptionsHelp(manufacturer), "Open About phone")
    SetupStep.MOCK_APP -> Words(
        "Pick Elsewhere as the mock location app", "In Developer options, scroll down to “Select mock location app” and pick Elsewhere.",
        "Open Developer options",
    )
    SetupStep.NOTIFICATIONS -> Words("Show notifications", "So you can stop the fake location without opening the app.", "Allow notifications")
    SetupStep.BATTERY -> Words(
        "Keep it running in the background",
        "If your phone keeps closing Elsewhere, set its battery use to “No restrictions”" + (if (isXiaomi(manufacturer)) " and turn on Autostart." else "."),
        "Open app settings",
    )
    SetupStep.STABLE_MODE -> Words("Set up Extra stable mode", "Lets Elsewhere pause Wi-Fi and Bluetooth scanning for you. You’ll need a computer, just once.", "See how")
}

/** Walks a new user through what the phone needs, one step at a time. */
@Composable
fun SetupGuide(status: SetupStatus, manufacturer: String, onStep: (SetupStep) -> Unit, onClose: () -> Unit) {
    val sky = LocalSky.current
    BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize().background(sky.sheet).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Text(
            if (status.ready) "You’re all set" else "Let’s get you set up", color = sky.onSheet, style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            if (status.ready) "Elsewhere is ready to go." else "Three quick steps, and you only do them once.",
            Modifier.padding(bottom = 6.dp), sky.onSheetMuted, style = MaterialTheme.typography.bodyLarge,
        )
        SetupStep.entries.filter { it.needed }.forEachIndexed { i, step ->
            Step("${i + 1}", words(step, manufacturer), status.isDone(step), open = step == status.next) { onStep(step) }
        }
        if (status.ready) Button(onClose, Modifier.fillMaxWidth().heightIn(min = 64.dp), shape = RoundedCornerShape(20.dp)) {
            Text("Let’s go", style = MaterialTheme.typography.titleLarge)
        }
        Text("Nice to have", Modifier.padding(top = 14.dp), sky.onSheet, style = MaterialTheme.typography.titleLarge)
        SetupStep.entries.filter { !it.needed }.forEach { step ->
            Step("+", words(step, manufacturer), status.isDone(step), open = true) { onStep(step) }
        }
        if (!status.ready) TextButton(onClose, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
            Text("I’ll do this later", color = sky.onSheet, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Step(mark: String, words: Words, done: Boolean, open: Boolean, onClick: () -> Unit) {
    val sky = LocalSky.current
    val active = open && !done
    Row(
        Modifier.fillMaxWidth().background(if (active) sky.chip else sky.sheet, RoundedCornerShape(18.dp)).padding(16.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(32.dp).semantics { stateDescription = if (done) "Done" else "Not done yet" }
                .then(if (done) Modifier.background(sky.action, CircleShape) else Modifier.border(2.dp, sky.fieldLine, CircleShape)),
            Alignment.Center,
        ) {
            if (done) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp), sky.onAction)
            else Text(mark, color = sky.onSheet, style = MaterialTheme.typography.labelLarge)
        }
        Column(Modifier.weight(1f).padding(top = 4.dp), Arrangement.spacedBy(10.dp)) {
            Text(words.title, color = if (done || active) sky.onSheet else sky.onSheetMuted, style = MaterialTheme.typography.titleMedium)
            if (active) {
                Text(words.text, color = sky.onSheetMuted, style = MaterialTheme.typography.bodyMedium)
                Button(onClick, Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                    Text(words.button, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
