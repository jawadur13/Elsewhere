package com.elsewhere.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elsewhere.app.update.UpdateState

/** Offers a new version of the app, downloads it and hands it to Android's install screen. */
@Composable
fun UpdateCard(update: UpdateState, onDownload: () -> Unit, onInstall: () -> Unit, onLater: () -> Unit) {
    val sky = LocalSky.current
    Column(
        Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .background(sky.chip, RoundedCornerShape(18.dp))
            .padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        when (update) {
            UpdateState.None -> Unit
            is UpdateState.Available -> {
                Label("Version ${update.version} is out", "Update Elsewhere here. Your saved places stay.")
                Choices("Update", onDownload, onLater)
            }
            is UpdateState.Downloading -> {
                Label("Downloading version ${update.version}", "${update.percent}%")
                LinearProgressIndicator(
                    progress = { update.percent / 100f }, modifier = Modifier.fillMaxWidth(),
                    color = sky.action, trackColor = sky.fieldLine,
                )
            }
            is UpdateState.Ready -> {
                Label(
                    "Version ${update.version} is ready to install",
                    "Android asks you to confirm. The first time, it also asks you to let Elsewhere install apps.",
                )
                Choices("Install", onInstall, onLater)
            }
            is UpdateState.Failed -> {
                Label("The update didn’t download", "Check your internet connection and free space, then try again.")
                Choices("Try again", onDownload, onLater)
            }
        }
    }
}

@Composable
private fun Choices(action: String, onAction: () -> Unit, onLater: () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Button(onAction, Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(18.dp)) {
            Text(action, style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onLater, Modifier.heightIn(min = 52.dp)) { Text("Later", color = LocalSky.current.onSheet, style = MaterialTheme.typography.titleMedium) }
    }
