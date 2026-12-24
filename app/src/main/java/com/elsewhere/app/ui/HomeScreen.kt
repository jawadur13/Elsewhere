package com.elsewhere.app.ui

import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.elsewhere.app.core.QUICK_PLACES
import com.elsewhere.app.core.Route
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.SetupStatus
import com.elsewhere.app.core.SetupStep
import com.elsewhere.app.core.adding
import com.elsewhere.app.core.at
import com.elsewhere.app.core.decodePlaces
import com.elsewhere.app.core.distanceText
import com.elsewhere.app.core.durationText
import com.elsewhere.app.core.encodePlaces
import com.elsewhere.app.core.leadFor
import com.elsewhere.app.core.nameAt
import com.elsewhere.app.core.parseCoordinates
import com.elsewhere.app.core.placeAt
import com.elsewhere.app.core.removing
import com.elsewhere.app.core.renaming
import com.elsewhere.app.core.runningLabel
import com.elsewhere.app.core.skyLine
import com.elsewhere.app.core.skyPhase
import com.elsewhere.app.core.sourcesDetail
import com.elsewhere.app.core.sourcesTitle
import com.elsewhere.app.core.stopsIn
import com.elsewhere.app.core.sunElevation
import com.elsewhere.app.core.titleOf
import com.elsewhere.app.core.travelMillis
import com.elsewhere.app.mock.RouteState
import com.elsewhere.app.mock.SessionState
import com.elsewhere.app.places.Located
import com.elsewhere.app.settings.ManagedSetting
import com.elsewhere.app.update.UpdateState
import java.time.Instant
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Which box a place picked on the map goes into. */
private enum class MapFor { HOME, ADD }

private val TIMER_MINUTES = listOf(0, 15, 30, 60, 120, 240)

private fun timerText(minutes: Int) = if (minutes == 0) "Off" else "After ${durationText(minutes * 60_000L)}"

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
    /** Set while the setup guide is open. */
    setup: SetupStatus?,
    onSetupStep: (SetupStep) -> Unit,
    onSetupOpen: (Boolean) -> Unit,
    saved: List<SavedPlace>,
    onSavedChange: (List<SavedPlace>) -> Unit,
    recent: List<SavedPlace>,
    onRecentChange: (List<SavedPlace>) -> Unit,
    locate: suspend () -> Located,
    /** Place, route if there is one, extra stable mode, and minutes until it stops (0 for never). False if it can't start yet. */
    onStart: (SavedPlace, Route?, Boolean, Int) -> Boolean,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val first = remember { (recent.firstOrNull() ?: saved.firstOrNull())?.point ?: QUICK_PLACES.first().point }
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
    var foundText by rememberSaveable { mutableStateOf("") } // The last place picked on the map, with its name.
    var routeText by rememberSaveable { mutableStateOf("") }
    var routeOpen by rememberSaveable { mutableStateOf(false) }
    var stopAfter by rememberSaveable { mutableIntStateOf(0) }
    var timerOpen by rememberSaveable { mutableStateOf(false) }
    var recentOpen by remember { mutableStateOf<SavedPlace?>(null) }
    val known = saved + decodePlaces(foundText) + recent
    LaunchedEffect(session.running) { if (!session.running) changing = false }

    val picking = !session.running || changing
    val shown = if (picking) lastValid else session.point ?: lastValid
    val trip = session.route.takeIf { !picking }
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
        if (setup != null) {
            SetupGuide(setup, Build.MANUFACTURER, onSetupStep, onClose = { onSetupOpen(false) })
            return@SkyTheme
        }
        mapFor?.let { target ->
            MapPicker(
                start = parseCoordinates(addText).takeIf { target == MapFor.ADD } ?: shown,
                known = known,
                onPick = {
                    foundText = encodePlaces(listOf(it))
                    if (target == MapFor.HOME) text = it.point.asText() else {
                        addText = it.point.asText()
                        if (addName.isBlank()) addName = it.name.orEmpty()
                    }
                    mapFor = null
                },
                onClose = { mapFor = null },
            )
            return@SkyTheme
        }
        if (routeOpen) {
            RouteEditor(
                start = shown,
                dots = decodePlaces(routeText).map { it.point },
                onDots = { dots -> routeText = encodePlaces(dots.map(::SavedPlace)) },
                running = session.running,
                onGo = {
                    if (onStart(SavedPlace(it.points.first()), it, stable, stopAfter)) {
                        routeOpen = false
                        changing = false
                    }
                },
                onClose = { routeOpen = false },
            )
            return@SkyTheme
        }
        recentOpen?.let { place ->
            RecentPlaceDialog(
                place,
                onSave = { onSavedChange(saved.adding(place.point, place.name.orEmpty())); recentOpen = null },
                onForget = { onRecentChange(recent.removing(place.point)); recentOpen = null },
                onDismiss = { recentOpen = null },
            )
        }
        if (timerOpen) TimerDialog(stopAfter, onPick = { stopAfter = it; timerOpen = false }, onDismiss = { timerOpen = false })
        if (addOpen) AddPlaceDialog(
            addName, { addName = it }, addText, { addText = it }, saved, session.running, locate,
            onMap = { mapFor = MapFor.ADD },
            onSave = { point, name -> onSavedChange(saved.adding(point, name)); text = point.asText(); addOpen = false },
            onDismiss = { addOpen = false },
        )
        if (!addOpen && !timerOpen && editing == null && recentOpen == null && notice == null && !session.running) {
            UpdateDialog(update, onUpdate, onInstallUpdate, onUpdateLater)
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(sky.sheet).imePadding()) {
            // Small screens, landscape, an open keyboard and notices scroll instead of squeezing the sky.
            val compact = maxHeight < 800.dp || (picking && notice != null)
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
                    lead = if (!session.running || trip != null) null else if (picking) "Move to" else known.leadFor(shown),
                    title = when {
                        trip == null -> known.titleOf(shown)
                        trip.arrived -> "You’re there"
                        trip.paused -> "On a break"
                        else -> "On the move"
                    },
                    line = skyLine(shown, placeAt(shown)?.zone, now, use24Hour),
                ) {
                    val here = saved.at(shown)
                    if (trip == null) SaveButton(here != null, enabled = !picking || typed != null) {
                        if (here != null) editing = here else onSavedChange(saved.adding(shown, known.nameAt(shown).orEmpty()))
                    }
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
                                recent = recent,
                                onRecent = { recentOpen = it },
                                onAdd = { addName = ""; addText = ""; addOpen = true },
                                onMap = { mapFor = MapFor.HOME },
                                onRoute = {
                                    // Until there's a real route, it starts from the place on screen.
                                    if (decodePlaces(routeText).size < 2) routeText = encodePlaces(listOf(SavedPlace(shown)))
                                    routeOpen = true
                                },
                                timer = timerText(stopAfter).takeIf { !session.running },
                                onTimer = { timerOpen = true },
                                onEdit = { editing = it },
                                text = text,
                                onText = { text = it },
                                valid = typed != null,
                                stable = stable.takeIf { !session.running },
                                onStable = { stable = it },
                                action = if (session.running) "Move here" else "Start",
                                onAction = {
                                    if (typed != null && onStart(SavedPlace(typed, known.nameAt(typed)), null, stable, stopAfter)) changing = false
                                },
                                onCancel = { changing = false }.takeIf { session.running },
                            )
                            if (!session.running) TextButton(
                                { onSetupOpen(true) }, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                            ) { Text("Setup guide", color = sky.onSheet, style = MaterialTheme.typography.titleMedium) }
                        } else {
                            Running(session, onOpenLocationSettings, onPause, onChange = { changing = true }, onStop = onStop)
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
    recent: List<SavedPlace>,
    onRecent: (SavedPlace) -> Unit,
    onAdd: () -> Unit,
    onMap: () -> Unit,
    onRoute: () -> Unit,
    timer: String?,
    onTimer: () -> Unit,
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
        saved, recent, parseCoordinates(text),
        onAdd = { focus.clearFocus(); onAdd() },
        onPick = { focus.clearFocus(); onText(it.asText()) },
        onEdit = onEdit,
        onRecent = onRecent,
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
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(10.dp)) {
        SecondaryButton("Pick on map", R.drawable.ic_map, Modifier.weight(1f)) { focus.clearFocus(); onMap() }
        SecondaryButton("Make a route", R.drawable.ic_route, Modifier.weight(1f)) { focus.clearFocus(); onRoute() }
    }
    if (timer != null) Row(
        Modifier
            .clickable(role = Role.Button) { focus.clearFocus(); onTimer() }
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 4.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Text("Stop by itself", Modifier.weight(1f), sky.onSheet, style = MaterialTheme.typography.titleMedium)
        Text(timer, color = sky.onSheetMuted, style = MaterialTheme.typography.titleMedium)
    }
    if (stable != null) {
        SwitchRow("Extra stable mode", "Turn this on if your location jumps around. It pauses Wi-Fi and Bluetooth scanning.", stable, onStable)
    }
    Actions {
        if (onCancel != null) SecondaryButton("Stay here", onClick = onCancel)
        PrimaryButton(action, enabled = valid) { focus.clearFocus(); onAction() }
    }
}

@Composable
internal fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val sky = LocalSky.current
    Row(
        Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 24.dp, vertical = 4.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Label(title, detail, Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = sky.onAction, checkedTrackColor = sky.action,
                uncheckedThumbColor = sky.fieldLine, uncheckedTrackColor = sky.chip, uncheckedBorderColor = sky.fieldLine,
            ),
        )
    }
}

@Composable
private fun TimerDialog(minutes: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val sky = LocalSky.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = sky.sheet, titleContentColor = sky.onSheet, textContentColor = sky.onSheet,
        title = { Text("Stop by itself", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                Text(
                    "When the time’s up, you go back to your real location.",
                    Modifier.padding(bottom = 8.dp), sky.onSheetMuted, style = MaterialTheme.typography.bodyMedium,
                )
                TIMER_MINUTES.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(option == minutes, role = Role.RadioButton) { onPick(option) }
                            .heightIn(min = 48.dp),
                        Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically,
                    ) {
                        RadioButton(option == minutes, null, colors = RadioButtonDefaults.colors(sky.action, sky.fieldLine))
                        Text(timerText(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RouteProgress(trip: RouteState) {
    val sky = LocalSky.current
    val left = travelMillis(trip.total - trip.done, trip.kmh)
    Label(
        if (trip.repeat) "${distanceText(trip.total)} route, on repeat" else "${distanceText(trip.done)} of ${distanceText(trip.total)}",
        when {
            trip.arrived -> "Your phone stays here until you stop."
            trip.paused -> "Your phone stays right here until you carry on."
            trip.repeat -> "Going ${trip.kmh.roundToInt()} km/h until you stop it"
            else -> "Going ${trip.kmh.roundToInt()} km/h, ${durationText(left)} to go"
        },
        Modifier.padding(horizontal = 24.dp),
    )
    LinearProgressIndicator(
        progress = { if (trip.total > 0) (trip.done / trip.total).toFloat() else 1f },
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 14.dp),
        color = sky.action, trackColor = sky.chip,
    )
}

@Composable
private fun Running(
    session: SessionState, onOpenLocationSettings: () -> Unit, onPause: () -> Unit, onChange: () -> Unit, onStop: () -> Unit,
) {
    val trip = session.route
    Column(Modifier.fillMaxWidth()) {
        if (trip != null) RouteProgress(trip)
        session.stopAt?.let {
            Label(
                stopsIn(it - SystemClock.elapsedRealtime()), "Then you go back to your real location",
                Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
            )
        }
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
        if (trip == null || trip.arrived) SecondaryButton("Change place", onClick = onChange) else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            SecondaryButton(if (trip.paused) "Keep going" else "Pause", modifier = Modifier.weight(1f), onClick = onPause)
            SecondaryButton("Change place", modifier = Modifier.weight(1f), onClick = onChange)
        }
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
private fun SecondaryButton(
    text: String, icon: Int? = null, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit,
) = OutlinedButton(
    onClick, modifier.heightIn(min = 52.dp),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(2.dp, LocalSky.current.fieldLine),
    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
) {
    if (icon != null) Icon(painterResource(icon), null, Modifier.padding(end = 8.dp).size(20.dp), LocalSky.current.onSheet)
    Text(text, color = LocalSky.current.onSheet, style = MaterialTheme.typography.titleMedium)
}
