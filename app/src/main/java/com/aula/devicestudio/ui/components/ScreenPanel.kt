package com.aula.devicestudio.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.theme.StudioColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Screen panel for LCD preview and upload.
 * Allows selecting an image (placeholder) and sending it to the device via driver.
 */
@Composable
fun ScreenPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    modifier: Modifier = Modifier
) {
    val brightness = remember { mutableStateOf(5) }
    Column(modifier = modifier.padding(12.dp)) {
        Text(text = "Màn hình LCD", fontSize = androidx.compose.ui.unit.sp(18), color = StudioColors.TextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        // Brightness slider (example control)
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
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = {
            scope.launch(Dispatchers.IO) {
                // Placeholder: driver should have uploadScreen method.
                // Real implementation would load a bitmap and send via driver.
            }
        }) {
            Text(text = "Upload Screen")
        }
    }
}
