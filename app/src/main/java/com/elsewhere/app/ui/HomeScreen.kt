package com.elsewhere.app.ui

import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.elsewhere.app.R
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.QUICK_PLACES
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.adding
import com.elsewhere.app.core.at
import com.elsewhere.app.core.leadFor
import com.elsewhere.app.core.parseCoordinates
import com.elsewhere.app.core.placeAt
import com.elsewhere.app.core.removing
import com.elsewhere.app.core.renaming
import com.elsewhere.app.core.runningLabel
import com.elsewhere.app.core.saving
import com.elsewhere.app.core.skyLine
import com.elsewhere.app.core.skyPhase
import com.elsewhere.app.core.sourcesDetail
import com.elsewhere.app.core.sourcesTitle
import com.elsewhere.app.core.sunElevation
import com.elsewhere.app.core.titleOf
import com.elsewhere.app.mock.SessionState
import com.elsewhere.app.places.Located
import com.elsewhere.app.settings.ManagedSetting
import com.elsewhere.app.update.UpdateState
import java.time.Instant
import kotlinx.coroutines.delay

/** Which box a place picked on the map goes into. */
private enum class MapFor { HOME, ADD }

/** Something the user has to fix, with a button to the screen where they can fix it. */
data class Notice(val title: String, val detail: String, val action: String, val open: () -> Unit)

@Composable
fun HomeScreen(
    session: SessionState,
    notice: Notice?,
    update: UpdateState,
    onUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onUpdateLater: () -> Unit,
    saved: List<SavedPlace>,
    onSavedChange: (List<SavedPlace>) -> Unit,
    locate: suspend () -> Located,
    onStart: (GeoPoint, Boolean) -> Unit,
    onStop: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val first = remember { saved.firstOrNull()?.point ?: QUICK_PLACES.first().point }
    var text by rememberSaveable { mutableStateOf(first.asText()) }
    var stable by rememberSaveable { mutableStateOf(false) }
    var changing by rememberSaveable { mutableStateOf(false) }
    val typed = parseCoordinates(text)
    var lastValid by remember { mutableStateOf(typed ?: first) }
    if (typed != null) lastValid = typed
    var editing by remember { mutableStateOf<SavedPlace?>(null) }
    var addOpen by rememberSaveable { mutableStateOf(false) }
    var addName by rememberSaveable { mutableStateOf("") }
    var addText by rememberSaveable { mutableStateOf("") }
    var mapFor by rememberSaveable { mutableStateOf<MapFor?>(null) }
    LaunchedEffect(session.running) { if (!session.running) changing = false }

    val picking = !session.running || changing
    val shown = if (picking) lastValid else session.point ?: lastValid
    val now = rememberNow()
    val phase = skyPhase(shown, now)
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)

    SkyTheme(phase) {
        val sky = LocalSky.current
        editing?.let { place ->
            EditPlaceDialog(
                place,
                onRename = { onSavedChange(saved.renaming(place.point, it)); editing = null },
                onRemove = { onSavedChange(saved.removing(place.point)); editing = null },
                onDismiss = { editing = null },
            )
        }
        mapFor?.let { target ->
            MapPicker(
                start = parseCoordinates(addText).takeIf { target == MapFor.ADD } ?: shown,
                nameOf = { saved.at(it)?.label ?: placeAt(it)?.name },
                onPick = { if (target == MapFor.ADD) addText = it.asText() else text = it.asText(); mapFor = null },
                onClose = { mapFor = null },
            )
            return@SkyTheme
        }
        if (addOpen) AddPlaceDialog(
            addName, { addName = it }, addText, { addText = it }, saved, session.running, locate,
            onMap = { mapFor = MapFor.ADD },
            onSave = { point, name -> onSavedChange(saved.adding(point, name)); text = point.asText(); addOpen = false },
            onDismiss = { addOpen = false },
        )
        if (!addOpen && editing == null && notice == null && !session.running) {
            UpdateDialog(update, onUpdate, onInstallUpdate, onUpdateLater)
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(sky.sheet).imePadding()) {
            // Small screens, landscape, an open keyboard and notices scroll instead of squeezing the sky.
            val compact = maxHeight < 740.dp || (picking && notice != null)
            val scroll = rememberScrollState()
            // Always scrollable: adding the scroll only when the keyboard opens cuts the text box off from
            // key events, so backspace stops working.
            Column(Modifier.verticalScroll(scroll).heightIn(min = maxHeight)) {
                SkyHeader(
                    phase = phase,
                    sunElevation = sunElevation(shown, now),
                    status = if (session.running) runningLabel(SystemClock.elapsedRealtime() - session.startedAt) else "Off",
                    running = session.running,
                    modifier = if (compact) Modifier.height(150.dp) else Modifier.weight(1f),
                )
                PlaceBand(
                    lead = if (!session.running) null else if (picking) "Move to" else saved.leadFor(shown),
                    title = saved.titleOf(shown),
                    line = skyLine(shown, placeAt(shown)?.zone, now, use24Hour),
                ) {
                    val here = saved.at(shown)
                    SaveButton(here != null, enabled = !picking || typed != null) { if (here != null) editing = here else onSavedChange(saved.saving(shown)) }
                }
                Box(Modifier.fillMaxWidth().background(sky.low).padding(top = 20.dp)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(sky.sheet, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .navigationBarsPadding()
                            .padding(top = 22.dp, bottom = 20.dp),
                        Arrangement.spacedBy(18.dp),
                    ) {
                        if (picking) {
                            if (notice != null) NoticeCard(notice)
                            Picker(
                                saved = saved,
                                onAdd = { addName = ""; addText = ""; addOpen = true },
                                onMap = { mapFor = MapFor.HOME },
                                onEdit = { editing = it },
                                text = text,
                                onText = { text = it },
                                valid = typed != null,
                                stable = stable.takeIf { !session.running },
                                onStable = { stable = it },
                                action = if (session.running) "Move here" else "Start",
                                onAction = { typed?.let { onStart(it, stable); changing = false } },
                                onCancel = { changing = false }.takeIf { session.running },
                            )
                        } else {
                            Running(session, onOpenLocationSettings, onChange = { changing = true }, onStop = onStop)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberNow(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            now = Instant.now()
        }
    }
    return now
}

@Composable
private fun Picker(
    saved: List<SavedPlace>,
    onAdd: () -> Unit,
    onMap: () -> Unit,
    onEdit: (SavedPlace) -> Unit,
    text: String,
    onText: (String) -> Unit,
    valid: Boolean,
    stable: Boolean?,
    onStable: (Boolean) -> Unit,
    action: String,
    onAction: () -> Unit,
    onCancel: (() -> Unit)?,
) {
    val sky = LocalSky.current
    val focus = LocalFocusManager.current
    PlaceChips(
        saved, parseCoordinates(text),
        onAdd = { focus.clearFocus(); onAdd() },
        onPick = { focus.clearFocus(); onText(it.asText()) },
        onEdit = onEdit,
    )
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        label = { Text("Latitude, longitude") },
        isError = !valid,
        supportingText = if (valid) null else ({ Text("That doesn’t look right. Try something like 48.8566, 2.3522") }),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = sky.field, unfocusedContainerColor = sky.field, errorContainerColor = sky.field,
        ),
    )
    Column(Modifier.padding(horizontal = 24.dp)) {
        SecondaryButton("Pick on the map", R.drawable.ic_map) { focus.clearFocus(); onMap() }
    }
    if (stable != null) {
        Row(
            Modifier
                .toggleable(stable, role = Role.Switch, onValueChange = onStable)
                .padding(horizontal = 24.dp, vertical = 4.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            Label("Extra stable mode", "Turn this on if your location jumps around. It pauses Wi-Fi and Bluetooth scanning.", Modifier.weight(1f))
            Switch(
                checked = stable,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = sky.onAction, checkedTrackColor = sky.action,
                    uncheckedThumbColor = sky.fieldLine, uncheckedTrackColor = sky.chip, uncheckedBorderColor = sky.fieldLine,
                ),
            )
        }
    }
    Actions {
        if (onCancel != null) SecondaryButton("Stay here", onClick = onCancel)
        PrimaryButton(action, enabled = valid) { focus.clearFocus(); onAction() }
    }
}

@Composable
private fun Running(session: SessionState, onOpenLocationSettings: () -> Unit, onChange: () -> Unit, onStop: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Label(
            sourcesTitle(session.failedSources), sourcesDetail(session.failedSources),
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
        )
        if (session.stableMode) {
            val stuck = listOfNotNull(
                "Wi-Fi".takeIf { ManagedSetting.WIFI_SCANNING in session.needsManual },
                "Bluetooth".takeIf { ManagedSetting.BLUETOOTH_SCANNING in session.needsManual },
            )
            Divider()
            if (stuck.isEmpty()) {
                Label(
                    "Wi-Fi and Bluetooth scanning are paused", "They’ll go back to how you had them when you stop",
                    Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                )
            } else {
                Label(
                    "Couldn’t pause ${stuck.joinToString(" and ")} scanning", "Tap here to turn it off yourself",
                    Modifier.clickable(onClick = onOpenLocationSettings).padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
            if (ManagedSetting.LOCATION_ACCURACY in session.needsManual) {
                Divider()
                Label(
                    "Elsewhere can’t switch off Google Location Accuracy", "If your location jumps around, tap here to do it yourself",
                    Modifier.clickable(onClick = onOpenLocationSettings).padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
        }
    }
    Actions {
        SecondaryButton("Change place", onClick = onChange)
        PrimaryButton("Stop", onClick = onStop)
    }
}

@Composable
private fun NoticeCard(notice: Notice) {
    val sky = LocalSky.current
    Column(
        Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .background(sky.chip, RoundedCornerShape(18.dp))
            .padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Label(notice.title, notice.detail)
        SecondaryButton(notice.action, onClick = notice.open)
    }
}

@Composable
internal fun Label(title: String, detail: String, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    Text(title, color = LocalSky.current.onSheet, style = MaterialTheme.typography.titleMedium)
    Text(detail, color = LocalSky.current.onSheetMuted, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = LocalSky.current.line)

@Composable
internal fun Actions(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(10.dp)) { content() }

@Composable
internal fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().heightIn(min = 64.dp), enabled, RoundedCornerShape(20.dp),
) { Text(text, style = MaterialTheme.typography.titleLarge) }

@Composable
private fun SecondaryButton(text: String, icon: Int? = null, onClick: () -> Unit) = OutlinedButton(
    onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(2.dp, LocalSky.current.fieldLine),
) {
    if (icon != null) Icon(painterResource(icon), null, Modifier.padding(end = 8.dp).size(20.dp), LocalSky.current.onSheet)
    Text(text, color = LocalSky.current.onSheet, style = MaterialTheme.typography.titleMedium)
}
