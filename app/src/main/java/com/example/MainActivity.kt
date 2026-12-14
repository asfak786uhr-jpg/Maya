package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.screens.AssistantHomeScreen
import com.example.maya.ui.screens.AutomationAndRemindersScreen
import com.example.maya.ui.screens.ControlsAndModulesScreen
import com.example.maya.ui.screens.MemoryAndStudioScreen
import com.example.maya.ui.screens.SettingsAndSecurityScreen
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.MayaAiTheme
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaCyanContainer
import com.example.ui.theme.NebulaSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightWhite

private enum class MayaDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    ASSISTANT("assistant", "Maya", Icons.Rounded.AutoAwesome),
    AUTOMATION("automation", "Tasks", Icons.Rounded.AutoMode),
    MEMORY("memory", "Vault", Icons.Rounded.Memory),
    CONTROLS("controls", "Control", Icons.Rounded.Devices),
    SETTINGS("settings", "System", Icons.Rounded.Tune)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MayaAiTheme {
                MayaAppShell()
            }
        }
    }
}

@Composable
fun MayaAppShell(viewModel: MayaViewModel = viewModel()) {
    val context = LocalContext.current
    var currentDest by rememberSaveable { mutableStateOf(MayaDestination.ASSISTANT) }
    var controlsInitialSubTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pendingConfirm by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val navEvent by viewModel.navigationEvent.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(navEvent) {
        when (navEvent) {
            "chess" -> {
                controlsInitialSubTab = 3
                currentDest = MayaDestination.CONTROLS
                viewModel.consumeNavigationEvent()
            }
            "home" -> {
                controlsInitialSubTab = 2
                currentDest = MayaDestination.CONTROLS
                viewModel.consumeNavigationEvent()
            }
        }
    }

    // Handle Android Back cleanly from secondary destinations back to Maya Home
    BackHandler(enabled = currentDest != MayaDestination.ASSISTANT) {
        currentDest = MayaDestination.ASSISTANT
    }

    // Runtime Permission Launchers (Dangerous permissions requested gracefully)
    var pendingWakeWordListen by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleListening(pendingWakeWordListen)
        } else {
            viewModel.postNotice("Microphone permission denied. You can still type commands below.")
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.searchContacts("")
        else viewModel.postNotice("Contacts permission not granted.")
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.loadCalendarEvents()
        else viewModel.postNotice("Calendar permission not granted.")
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) viewModel.postNotice("Notification permission needed to display reminder alerts.")
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.refreshHomeDevices()
        else viewModel.postNotice("Bluetooth Connect permission not granted.")
    }

    fun requestMicAndListen(requireWakeWord: Boolean) {
        pendingWakeWordListen = requireWakeWord
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            viewModel.toggleListening(requireWakeWord)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun requestMicOnly() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.refreshHomeDevices()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = DeepSpaceSurface) {
                        MayaDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MayaCyan,
                                    selectedTextColor = MayaCyan,
                                    indicatorColor = MayaCyanContainer,
                                    unselectedIconColor = NebulaSilver,
                                    unselectedTextColor = NebulaSilver
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = DeepSpaceSurface) {
                        MayaDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentDest) {
                        MayaDestination.ASSISTANT -> AssistantHomeScreen(
                            viewModel = viewModel,
                            onRequestMicAndListen = { wake -> requestMicAndListen(wake) }
                        )
                        MayaDestination.AUTOMATION -> AutomationAndRemindersScreen(
                            viewModel = viewModel,
                            onRequestNotificationPermission = { requestNotificationPermission() }
                        )
                        MayaDestination.MEMORY -> MemoryAndStudioScreen(
                            viewModel = viewModel
                        )
                        MayaDestination.CONTROLS -> ControlsAndModulesScreen(
                            viewModel = viewModel,
                            initialSubTab = controlsInitialSubTab,
                            onRequestContactsPermission = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                }
                            },
                            onRequestCalendarPermission = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
                                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                }
                            },
                            onRequestBluetoothPermission = { requestBluetoothPermission() }
                        )
                        MayaDestination.SETTINGS -> SettingsAndSecurityScreen(
                            viewModel = viewModel,
                            onRequestMicPermission = { requestMicOnly() },
                            onRequestContactsPermission = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            onRequestCalendarPermission = { calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR) },
                            onRequestNotificationPermission = { requestNotificationPermission() },
                            onRequestBluetoothPermission = { requestBluetoothPermission() }
                        )
                    }
                }
            }
        }
    }

    // Mandatory Sensitive Action Confirmation Dialog
    pendingConfirm?.let { confirm ->
        AlertDialog(
            onDismissRequest = confirm.onDeny,
            title = { Text(confirm.title, color = StarlightWhite) },
            text = { Text(confirm.message, color = NebulaSilver) },
            confirmButton = {
                Button(
                    onClick = confirm.onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("confirm_sensitive_approve")
                ) { Text("Allow Action") }
            },
            dismissButton = {
                TextButton(
                    onClick = confirm.onDeny,
                    modifier = Modifier.testTag("confirm_sensitive_deny")
                ) { Text("Cancel") }
            }
        )
    }
}
