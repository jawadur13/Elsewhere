package com.elsewhere.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elsewhere.app.R
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.QUICK_PLACES
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.at
import com.elsewhere.app.core.placeAt

/** Saves the place on screen with one tap. Once it's saved, the same button edits it. */
@Composable
fun SaveButton(saved: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val sky = LocalSky.current
    Surface(
        onClick = onClick,
        modifier = Modifier.alpha(if (enabled) 1f else 0.4f),
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = if (saved) sky.onSky else sky.middle,
        contentColor = if (saved) sky.middle else sky.onSky,
        border = BorderStroke(2.dp, sky.onSky),
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(start = 12.dp, end = 16.dp),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark),
                contentDescription = null, modifier = Modifier.size(20.dp),
            )
            Text(if (saved) "Saved" else "Save", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Add place, then saved places, recent ones, and the built-in cities that are in neither. */
@Composable
fun PlaceChips(
    saved: List<SavedPlace>,
    recent: List<SavedPlace>,
    selected: GeoPoint?,
    onAdd: () -> Unit,
    onPick: (GeoPoint) -> Unit,
    onEdit: (SavedPlace) -> Unit,
    onRecent: (SavedPlace) -> Unit,
) {
    val scroll = rememberScrollState()
    val newest = saved.firstOrNull()?.point
    LaunchedEffect(newest) { scroll.animateScrollTo(0) }
    val savedHere = selected?.let(saved::at)
    val others = recent.filter { saved.at(it.point) == null }
    val recentHere = if (savedHere == null) selected?.let(others::at) else null
    val cityHere = if (savedHere == null && recentHere == null) selected?.let { placeAt(it) } else null
    Row(Modifier.horizontalScroll(scroll).padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) {
        AddChip(onAdd)
        saved.forEach { place ->
            Chip(place.label, place == savedHere, R.drawable.ic_bookmark_filled, { onEdit(place) }, "Rename or remove") { onPick(place.point) }
        }
        others.forEach { place ->
            Chip(place.label, place == recentHere, R.drawable.ic_recent, { onRecent(place) }, "Save or forget") { onPick(place.point) }
        }
        QUICK_PLACES.filter { saved.at(it.point) == null && others.at(it.point) == null }.forEach { place ->
            Chip(place.name, place == cityHere) { onPick(place.point) }
        }
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    val sky = LocalSky.current
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(2.dp, sky.fieldLine, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 14.dp, end = 18.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp), sky.onSheet)
        Text("Add place", color = sky.onSheet, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Chip(
    label: String,
    on: Boolean,
    icon: Int? = null,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    onClick: () -> Unit,
) {
    val sky = LocalSky.current
    val haptics = LocalHapticFeedback.current
    val content = if (on) sky.onAction else sky.onSheet
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) sky.action else sky.chip)
            .semantics { selected = on }
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick?.let { { haptics.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(16.dp), content)
        }
        Text(
            label, Modifier.widthIn(max = 220.dp), content,
            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun EditPlaceDialog(place: SavedPlace, onRename: (String) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val sky = LocalSky.current
    var name by rememberSaveable(place.point.toString()) { mutableStateOf(place.name.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = sky.sheet, titleContentColor = sky.onSheet, textContentColor = sky.onSheetMuted,
        title = { Text("Edit place", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                placeholder = { Text(place.copy(name = null).label) },
                supportingText = { Text("Call it whatever you like. Leave it blank to go back to the original.") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyLarge,
            )
        },
        confirmButton = { TextButton({ onRename(name) }) { Text("Save") } },
        dismissButton = {
            TextButton(onRemove, colors = ButtonDefaults.textButtonColors(contentColor = sky.error)) { Text("Remove") }
            TextButton(onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun RecentPlaceDialog(place: SavedPlace, onSave: () -> Unit, onForget: () -> Unit, onDismiss: () -> Unit) {
    val sky = LocalSky.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = sky.sheet, titleContentColor = sky.onSheet, textContentColor = sky.onSheetMuted,
        title = { Text(place.label, style = MaterialTheme.typography.titleLarge) },
        text = { Text("You went here recently. Save it to keep it, or take it off the list.", style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onSave) { Text("Save") } },
        dismissButton = {
            TextButton(onForget, colors = ButtonDefaults.textButtonColors(contentColor = sky.error)) { Text("Forget it") }
            TextButton(onDismiss) { Text("Cancel") }
        },
    )
}
