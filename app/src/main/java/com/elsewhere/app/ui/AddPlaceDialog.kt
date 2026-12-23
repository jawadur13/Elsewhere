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
import androidx.compose.runtime.saveable.rememberSaveable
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

/** Saves a place from typed coordinates or from where the phone really is. */
@Composable
fun AddPlaceDialog(
    saved: List<SavedPlace>,
    sessionRunning: Boolean,
    locate: suspend () -> Located,
    onSave: (GeoPoint, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sky = LocalSky.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val nameBox = remember { FocusRequester() }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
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
                    text = result.point.asText()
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
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(nameBox),
                    label = { Text("Name") },
                    supportingText = {
                        Text(if (existing == null) "For example, Home" else "Already saved as ${existing.label}. A new name replaces it.")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; located = null; search?.cancel() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Latitude, longitude") },
                    isError = text.isNotBlank() && point == null,
                    supportingText = { Text("Two numbers, like 48.8566, 2.3522") },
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
                val note = if (sessionRunning) "To use your real location, stop the fake one first." else located?.note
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
        Located.Problem.NO_PERMISSION -> "Allow precise location for Elsewhere, then try again."
        Located.Problem.LOCATION_OFF -> "Location is off. Turn it on in the phone’s quick settings, then try again."
        Located.Problem.STILL_FAKE -> "The phone is still giving a fake location. Close other location apps, then try again."
        Located.Problem.NOT_FOUND -> "Couldn’t find you. Try again near a window."
    }
