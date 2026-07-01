package com.anticarsick.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anticarsick.overlay.DotConfig

@Composable
fun SettingsScreen(
    settingsState: SettingsState,
    modifier: Modifier = Modifier
) {
    val config by settingsState.config.collectAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Dot Settings",
            style = MaterialTheme.typography.titleMedium
        )

        // Dot count
        Column {
            Text(
                text = "Dot Count: ${config.dotCount}",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = config.dotCount.toFloat(),
                onValueChange = { settingsState.updateDotCount(it.toInt()) },
                valueRange = 20f..60f,
                steps = 1,  // 20, 40, 60
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Low (20)", style = MaterialTheme.typography.bodySmall)
                Text("High (60)", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Dot size
        Column {
            Text(
                text = "Dot Size: ${String.format("%.1f", config.dotRadiusDp)}dp",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = config.dotRadiusDp,
                onValueChange = { settingsState.updateDotRadius(it) },
                valueRange = 4f..16f,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Small (4dp)", style = MaterialTheme.typography.bodySmall)
                Text("Large (16dp)", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Displacement sensitivity
        Column {
            Text(
                text = "Sensitivity: ${String.format("%.0f", config.displacementScale)}px/m/s²",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = config.displacementScale,
                onValueChange = { settingsState.updateDisplacementScale(it) },
                valueRange = 10f..600f,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Low", style = MaterialTheme.typography.bodySmall)
                Text("High", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Dot color
        Column {
            Text(
                text = "Dot Color",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { settingsState.updateDotColor(DotConfig.DARK_COLOR) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.dotColor == DotConfig.DARK_COLOR)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text("Dark")
                }
                Button(
                    onClick = { settingsState.updateDotColor(DotConfig.LIGHT_COLOR) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.dotColor == DotConfig.LIGHT_COLOR)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text("Light")
                }
            }
        }

        // Info
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Text(
                text = "Settings apply immediately when the service is running.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
