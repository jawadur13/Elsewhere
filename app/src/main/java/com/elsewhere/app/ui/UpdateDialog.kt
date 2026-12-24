package com.elsewhere.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elsewhere.app.update.UpdateState

/** Offers a new version of the app, downloads it and hands it to Android's install screen. */
@Composable
fun UpdateDialog(update: UpdateState, onDownload: () -> Unit, onInstall: () -> Unit, onLater: () -> Unit) {
    val downloading = update is UpdateState.Downloading
    var hidden by remember(downloading) { mutableStateOf(false) } // It comes back when the download ends.
    when (update) {
        UpdateState.None -> Unit
        is UpdateState.Available -> Popup(
            "There’s a new version", "Elsewhere ${update.version} is out. Your saved places will still be here after you update.",
            "Update", onDownload, "Later", onLater,
        )
        is UpdateState.Downloading -> if (!hidden) Popup(
            "Getting the update", "${update.percent}% done", null, {}, "Hide", { hidden = true }, update.percent / 100f,
        )
        is UpdateState.Ready -> Popup(
            "Ready to install", "Your phone will check with you first. If this is your first update, it’ll also ask you to let Elsewhere install apps.",
            "Install", onInstall, "Later", onLater,
        )
        is UpdateState.Failed -> Popup(
            "That didn’t work", "The update didn’t download. Check your internet and free space, then try again.",
            "Try again", onDownload, "Later", onLater,
        )
    }
}

@Composable
private fun Popup(
    title: String, text: String, action: String?, onAction: () -> Unit, close: String, onClose: () -> Unit, progress: Float? = null,
) {
    val sky = LocalSky.current
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = sky.sheet, titleContentColor = sky.onSheet, textContentColor = sky.onSheetMuted,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(text, style = MaterialTheme.typography.bodyLarge)
                if (progress != null) LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.fillMaxWidth(), color = sky.action, trackColor = sky.chip,
                )
            }
        },
        confirmButton = { if (action != null) TextButton(onAction) { Text(action) } },
        dismissButton = { TextButton(onClose) { Text(close) } },
    )
}
