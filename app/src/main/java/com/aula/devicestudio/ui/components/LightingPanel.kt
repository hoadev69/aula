package com.aula.devicestudio.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.ui.theme.StudioColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lighting panel for DeX layout.
 * Allows selecting a lighting mode, brightness, speed and applying it via the driver.
 */
@Composable
fun LightingPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    modifier: Modifier = Modifier
) {
    // UI state
    val mode = remember { mutableStateOf(S75ProProfile.LIGHT_MODES.first()) }
    val brightness = remember { mutableStateOf(5) }
    val speed = remember { mutableStateOf(3) }
    val expanded = remember { mutableStateOf(false) }

    Column(modifier = modifier.padding(12.dp)) {
        Text(text = "Ánh sáng", fontSize = androidx.compose.ui.unit.sp(18), color = StudioColors.TextPrimary)
        Divider(color = StudioColors.Border, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

        // Mode selector
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Mode: ")
            Button(onClick = { expanded.value = true }) {
                Text(text = mode.value)
            }
            DropdownMenu(expanded = expanded.value, onDismissRequest = { expanded.value = false }) {
                S75ProProfile.LIGHT_MODES.forEach { m ->
                    DropdownMenuItem(onClick = { mode.value = m; expanded.value = false }) {
                        Text(text = m)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        // Brightness slider
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Độ sáng")
            Slider(
                value = brightness.value.toFloat(),
                onValueChange = { brightness.value = it.toInt() },
                valueRange = 0f..10f,
                steps = 9,
                modifier = Modifier.width(200.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = brightness.value.toString())
        }
        // Speed slider
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Tốc độ")
            Slider(
                value = speed.value.toFloat(),
                onValueChange = { speed.value = it.toInt() },
                valueRange = 0f..10f,
                steps = 9,
                modifier = Modifier.width(200.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = speed.value.toString())
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = {
            scope.launch(Dispatchers.IO) {
                // Build payload and send via driver (driver should implement applyLighting)
                // This placeholder logs the chosen settings.
                // Real implementation can call driver-specific methods.
            }
        }) {
            Text(text = "Áp dụng")
        }
    }
}
