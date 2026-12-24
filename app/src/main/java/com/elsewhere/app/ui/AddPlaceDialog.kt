package com.elsewhere.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.elsewhere.app.R
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.accuracyNote
import com.elsewhere.app.core.at
import com.elsewhere.app.core.parseCoordinates
import com.elsewhere.app.places.Located
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Saves a place from typed coordinates, the map, or where the phone really is. */
@Composable
fun AddPlaceDialog(
    name: String,
    onName: (String) -> Unit,
    text: String,
    onText: (String) -> Unit,
    saved: List<SavedPlace>,
    sessionRunning: Boolean,
    locate: suspend () -> Located,
    onMap: () -> Unit,
    onSave: (GeoPoint, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sky = LocalSky.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val nameBox = remember { FocusRequester() }
    var located by remember { mutableStateOf<Located?>(null) }
    var search by remember { mutableStateOf<Job?>(null) }
    val point = parseCoordinates(text)
    val existing = point?.let(saved::at)

    fun findMe() {
        focus.clearFocus()
        located = null
        search = scope.launch {
            try {
                val result = locate()
                located = result
                if (result is Located.Found) {
                    onText(result.point.asText())
                    if (name.isBlank()) nameBox.requestFocus()
                }
            } finally {
                search = null
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = sky.sheet, titleContentColor = sky.onSheet, textContentColor = sky.onSheetMuted,
        title = { Text("Add place", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onName,
                    modifier = Modifier.fillMaxWidth().focusRequester(nameBox),
                    label = { Text("Name") },
                    supportingText = {
                        Text(if (existing == null) "Home, gym, wherever" else "You’ve already saved this one as ${existing.label}. Type a new name to change it.")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { onText(it); located = null; search?.cancel() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Latitude, longitude") },
                    isError = text.isNotBlank() && point == null,
                    supportingText = { Text("Something like 48.8566, 2.3522") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                )
                OutlinedButton(
                    ::findMe, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    enabled = !sessionRunning && search == null,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, sky.fieldLine),
                ) {
                    if (search != null) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(painterResource(R.drawable.ic_my_location), null, Modifier.size(20.dp))
                    Text(
                        if (search != null) "Finding you…" else "Use my current location",
                        Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium,
                    )
                }
                OutlinedButton(
                    onMap, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, sky.fieldLine),
                ) {
                    Icon(painterResource(R.drawable.ic_map), null, Modifier.size(20.dp))
                    Text("Pick on the map", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                }
                val note = if (sessionRunning) "Your fake location is on. Stop it first to use your real one." else located?.note
                if (note != null) Text(
                    note, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    if (located is Located.Problem) sky.error else sky.onSheetMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton({ point?.let { onSave(it, name) } }, enabled = point != null) { Text("Save place") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

private val Located.note
    get() = when (this) {
        is Located.Found -> accuracyNote(accuracyMeters)
        Located.Problem.NO_PERMISSION -> "Elsewhere can’t see your location yet. Allow it, then try again."
        Located.Problem.LOCATION_OFF -> "Your phone’s location is off. Turn it on and try again."
        Located.Problem.STILL_FAKE -> "Your phone’s still giving a fake location. Close any other location app and try again."
        Located.Problem.NOT_FOUND -> "Couldn’t find you. Try again near a window."
    }
