package com.elsewhere.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elsewhere.app.core.parseCoordinates
import com.elsewhere.app.mock.MockEngine
import com.elsewhere.app.mock.MockService
import com.elsewhere.app.settings.createSettingsController

class MainActivity : ComponentActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!MockService.state.value.running) recoverFromCrash()
        requestPermissions()
        setContent { MaterialTheme { Surface { TestScreen() } } }
    }

    private fun recoverFromCrash() {
        MockEngine(this).stop()
        Thread { runCatching { createSettingsController(this).restoreAll() } }.start()
    }

    private fun requestPermissions() = permissions.launch(
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
        ),
    )

    private fun hasPreciseLocation() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Composable
    private fun TestScreen() {
        val state by MockService.state.collectAsState()
        var text by remember { mutableStateOf("35.6762, 139.6503") }
        var stable by remember { mutableStateOf(false) }
        val point = parseCoordinates(text)
        Column(Modifier.safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Text("Elsewhere: test build")
            OutlinedTextField(text, { text = it }, label = { Text("Latitude, longitude") }, isError = point == null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(stable, { stable = it }, enabled = !state.running)
                Text("Extra stable mode")
            }
            Button(
                enabled = point != null,
                onClick = {
                    if (hasPreciseLocation()) MockService.start(this@MainActivity, point!!, stable)
                    else requestPermissions()
                },
            ) { Text(if (state.running) "Move here" else "Start") }
            Button(enabled = state.running, onClick = { MockService.stop(this@MainActivity) }) { Text("Stop") }
            Button(onClick = { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }) {
                Text("Developer options")
            }
            Button(onClick = { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                Text("Location settings")
            }
            Text(state.message)
        }
    }
}
