package com.anticarsick

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.anticarsick.service.MotionCueService
import com.anticarsick.service.OverlayManager
import com.anticarsick.ui.SettingsScreen
import com.anticarsick.ui.SettingsState

class MainActivity : ComponentActivity() {

    private var serviceBinder: MotionCueService? = null
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            serviceBinder = null
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val overlayManager = OverlayManager(this)
        val settingsState = SettingsState(this)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        overlayManager = overlayManager,
                        settingsState = settingsState,
                        context = this@MainActivity
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    overlayManager: OverlayManager,
    settingsState: SettingsState,
    context: Context
) {
    var isServiceRunning by remember { mutableStateOf(MotionCueService.isServiceRunning) }
    var hasOverlayPermission by remember { mutableStateOf(overlayManager.hasPermission()) }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            hasOverlayPermission = overlayManager.hasPermission()
            isServiceRunning = MotionCueService.isServiceRunning
            kotlinx.coroutines.delay(500)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AntiCarSick") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Permission status
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (hasOverlayPermission)
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (hasOverlayPermission) "Overlay Permission: Granted"
                        else "Overlay Permission: Required",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!hasOverlayPermission) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                overlayManager.requestPermission(context as ComponentActivity)
                            }
                        ) {
                            Text("Grant Permission")
                        }
                    }
                }
            }

            // Service toggle
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isServiceRunning)
                        MaterialTheme.colorScheme.secondaryContainer
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Motion Cues",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (isServiceRunning) "Active" else "Inactive",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isServiceRunning)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = isServiceRunning,
                        onCheckedChange = { enabled ->
                            if (enabled && hasOverlayPermission) {
                                val serviceIntent = Intent(
                                    context,
                                    MotionCueService::class.java
                                )
                                ContextCompat.startForegroundService(context, serviceIntent)
                                isServiceRunning = true
                            } else if (!enabled) {
                                val serviceIntent = Intent(
                                    context,
                                    MotionCueService::class.java
                                )
                                serviceIntent.action = MotionCueService.ACTION_STOP
                                context.startService(serviceIntent)
                                isServiceRunning = false
                            }
                        },
                        enabled = hasOverlayPermission
                    )
                }
            }

            // Settings toggle
            OutlinedButton(
                onClick = { showSettings = !showSettings },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (showSettings) "Hide Settings" else "Show Settings")
            }

            // Settings
            if (showSettings) {
                SettingsScreen(settingsState = settingsState)
            }

            // Instructions
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "How it works",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Motion cues display animated dots around your screen edges that move in sync with vehicle motion. This helps reduce motion sickness by providing visual reference points that match what your inner ear feels.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Enable the service above, then use your phone normally in a moving vehicle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
