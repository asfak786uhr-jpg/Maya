package com.example.maya.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.maya.accessibility.AccessibilityBridge
import com.example.maya.extras.ChessPos
import com.example.maya.notifications.NotificationBridge
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.GlassPanelCard
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.LuminousBorder
import com.example.ui.theme.MayaAmber
import com.example.ui.theme.MayaCoral
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaEmerald
import com.example.ui.theme.MayaViolet
import com.example.ui.theme.NebulaSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightWhite

@Composable
fun ControlsAndModulesScreen(
    viewModel: MayaViewModel,
    initialSubTab: Int = 0,
    onRequestContactsPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by rememberSaveable(initialSubTab) { mutableIntStateOf(initialSubTab) }

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = subTab,
            containerColor = DeepSpaceSurface,
            contentColor = MayaCyan,
            edgePadding = 12.dp
        ) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("Phone & Apps") },
                icon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                modifier = Modifier.testTag("subtab_phone")
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("Screen & Alerts") },
                icon = { Icon(Icons.Rounded.AccessibilityNew, contentDescription = null) },
                modifier = Modifier.testTag("subtab_accessibility")
            )
            Tab(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                text = { Text("Maya Home") },
                icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                modifier = Modifier.testTag("subtab_home")
            )
            Tab(
                selected = subTab == 3,
                onClick = { subTab = 3 },
                text = { Text("Chess") },
                icon = { Icon(Icons.Rounded.Extension, contentDescription = null) },
                modifier = Modifier.testTag("subtab_chess")
            )
        }

        when (subTab) {
            0 -> PhoneAndAppsPanel(
                viewModel = viewModel,
                onRequestContactsPermission = onRequestContactsPermission,
                onRequestCalendarPermission = onRequestCalendarPermission
            )
            1 -> AccessibilityAndNotificationsPanel(viewModel = viewModel, context = context)
            2 -> MayaHomePanel(
                viewModel = viewModel,
                onRequestBluetoothPermission = onRequestBluetoothPermission
            )
            3 -> ChessWithMayaPanel(viewModel = viewModel)
        }
    }
}

@Composable
private fun PhoneAndAppsPanel(
    viewModel: MayaViewModel,
    onRequestContactsPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit
) {
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val calendarEvents by viewModel.calendarEvents.collectAsStateWithLifecycle()

    var appSearch by rememberSaveable { mutableStateOf("") }
    var contactQuery by rememberSaveable { mutableStateOf("") }
    var browserQuery by rememberSaveable { mutableStateOf("") }

    val fileShareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val res = viewModel.deviceControl.shareTextOrFile("Share File via Maya AI", fileUri = uri, mimeType = "*/*")
            viewModel.postNotice(res.summary)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Device & Media Controls
        item {
            GlassPanelCard {
                Text("Media, Camera & File Transfer", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { viewModel.deviceControl.controlMedia("previous") }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = StarlightWhite)
                    }
                    IconButton(onClick = { viewModel.deviceControl.controlMedia("play_pause") }) {
                        Icon(Icons.Rounded.PauseCircle, contentDescription = "Play or pause media", tint = MayaCyan)
                    }
                    IconButton(onClick = { viewModel.deviceControl.controlMedia("next") }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = StarlightWhite)
                    }
                    IconButton(onClick = { viewModel.deviceControl.controlMedia("volume_down") }) {
                        Icon(Icons.Rounded.VolumeDown, contentDescription = "Volume down", tint = NebulaSilver)
                    }
                    IconButton(onClick = { viewModel.deviceControl.controlMedia("volume_up") }) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume up", tint = MayaEmerald)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val r = viewModel.deviceControl.openCamera()
                            viewModel.postNotice(r.summary)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_camera_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MayaCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera", color = StarlightWhite)
                    }
                    OutlinedButton(
                        onClick = { fileShareLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browse_share_file_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MayaViolet, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share File", color = StarlightWhite)
                    }
                }
            }
        }

        // Browser Assistant
        item {
            GlassPanelCard {
                Text("Browser Assistant", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = browserQuery,
                        onValueChange = { browserQuery = it },
                        placeholder = { Text("Search Google or enter URL...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (browserQuery.isNotBlank()) {
                                val r = viewModel.deviceControl.openBrowserSearch(browserQuery)
                                viewModel.postNotice(r.summary)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                        modifier = Modifier.testTag("browser_search_button")
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search web")
                    }
                }
            }
        }

        // Installed Applications Launcher
        item {
            GlassPanelCard {
                Text("Installed Apps (${apps.size})", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                OutlinedTextField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    placeholder = { Text("Filter installed apps (YouTube, Calculator...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val shownApps = remember(apps, appSearch) {
                    if (appSearch.isBlank()) apps.take(12)
                    else apps.filter { it.label.contains(appSearch, ignoreCase = true) }.take(12)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shownApps, key = { it.packageName }) { app ->
                        OutlinedButton(
                            onClick = {
                                val r = viewModel.deviceControl.launchAppByName(app.label)
                                viewModel.postNotice(r.summary)
                            },
                            border = BorderStroke(1.dp, LuminousBorder)
                        ) {
                            Text(app.label, color = StarlightWhite)
                        }
                    }
                }
            }
        }

        // Contacts Search + Confirmed Call / SMS Draft
        item {
            GlassPanelCard {
                Text("Contacts, Call & SMS Draft", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = contactQuery,
                        onValueChange = { contactQuery = it },
                        placeholder = { Text("Search name or phone...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onRequestContactsPermission()
                            viewModel.searchContacts(contactQuery)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MayaViolet, contentColor = ObsidianVoid),
                        modifier = Modifier.testTag("search_contacts_button")
                    ) {
                        Text("Find")
                    }
                }
                contacts.take(5).forEach { c ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyMedium, color = StarlightWhite)
                            Text(c.phoneNumber, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                        }
                        Row {
                            IconButton(onClick = { viewModel.requestConfirmedCall(c.name, c.phoneNumber) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Confirm call to ${c.name}", tint = MayaEmerald)
                            }
                            IconButton(onClick = {
                                viewModel.requestConfirmedSms(c.name, c.phoneNumber, "Namaste ${c.name}!")
                            }) {
                                Icon(Icons.Rounded.Sms, contentDescription = "Confirm SMS draft to ${c.name}", tint = MayaCyan)
                            }
                        }
                    }
                }
            }
        }

        // Calendar Reader
        item {
            GlassPanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Calendar Schedule", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                onRequestCalendarPermission()
                                viewModel.loadCalendarEvents()
                            },
                            modifier = Modifier.testTag("load_calendar_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MayaCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync", color = StarlightWhite)
                        }
                        OutlinedButton(onClick = { viewModel.calendarController.openAddCalendarEvent("Maya Scheduled Event") }) {
                            Text("+ Event", color = MayaViolet)
                        }
                    }
                }
                if (calendarEvents.isEmpty()) {
                    Text("Tap Sync (with READ_CALENDAR permission) to load upcoming 7-day events.", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                } else {
                    calendarEvents.forEach { ev ->
                        Text("• ${ev.title} — ${ev.formattedTime()}", style = MaterialTheme.typography.bodySmall, color = StarlightWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessibilityAndNotificationsPanel(
    viewModel: MayaViewModel,
    context: android.content.Context
) {
    val accConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val accNodes by viewModel.accessibilityNodes.collectAsStateWithLifecycle()
    val notifConnected by viewModel.notificationConnected.collectAsStateWithLifecycle()
    val notifications by viewModel.activeNotifications.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassPanelCard(borderColor = if (accConnected) MayaEmerald else MayaAmber) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Accessibility Screen Control", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                        Text(
                            if (accConnected) "CONNECTED • Authorized screen reading active" else "OFF • Enable Maya AI in Android Accessibility Settings",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (accConnected) MayaEmerald else MayaAmber
                        )
                    }
                    Button(
                        onClick = { AccessibilityBridge.openAccessibilitySettings(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                        modifier = Modifier.testTag("open_accessibility_settings_button")
                    ) {
                        Text("Settings")
                    }
                }
                Text("Security guarantee: Password fields and OTP codes are never read or exposed.", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                if (accConnected && accNodes.isNotEmpty()) {
                    Text("Latest captured UI elements (${accNodes.size}):", style = MaterialTheme.typography.labelSmall, color = MayaCyan)
                    accNodes.take(6).forEach { n ->
                        Text("• ${n.text.ifBlank { n.contentDescription }}", style = MaterialTheme.typography.bodySmall, color = StarlightWhite)
                    }
                }
            }
        }

        item {
            GlassPanelCard(borderColor = if (notifConnected) MayaEmerald else MayaAmber) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notification Listener", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                        Text(
                            if (notifConnected) "CONNECTED • ${notifications.size} active alert(s)" else "OFF • Enable Notification Access to read alerts aloud",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (notifConnected) MayaEmerald else MayaAmber
                        )
                    }
                    Button(
                        onClick = { NotificationBridge.openNotificationAccessSettings(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = MayaViolet, contentColor = ObsidianVoid),
                        modifier = Modifier.testTag("open_notification_settings_button")
                    ) {
                        Text("Enable")
                    }
                }
                if (notifications.isEmpty()) {
                    Text("No active notifications captured yet. Financial & OTP alerts are masked automatically.", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                } else {
                    notifications.take(8).forEach { n ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (n.isSensitiveMasked) MayaAmber else MayaCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(n.title, style = MaterialTheme.typography.bodyMedium, color = StarlightWhite)
                                Text(n.text, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MayaHomePanel(
    viewModel: MayaViewModel,
    onRequestBluetoothPermission: () -> Unit
) {
    val btStatus by viewModel.bluetoothStatus.collectAsStateWithLifecycle()
    val pairedBt by viewModel.pairedBluetooth.collectAsStateWithLifecycle()
    val wifiState by viewModel.wifiState.collectAsStateWithLifecycle()
    val smartPlugs by viewModel.smartPlugs.collectAsStateWithLifecycle()

    var showAddPlugDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Maya Home", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
                    Text("Real Bluetooth, Wi-Fi & local LAN HTTP smart plugs", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                }
                IconButton(
                    onClick = {
                        onRequestBluetoothPermission()
                        viewModel.refreshHomeDevices()
                    },
                    modifier = Modifier.testTag("refresh_home_devices_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh device status", tint = MayaCyan)
                }
            }
        }

        item {
            GlassPanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = if (wifiState.isConnectedToWifi) MayaEmerald else MayaAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Wi-Fi Status", style = MaterialTheme.typography.titleMedium, color = StarlightWhite, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.deviceControl.openPhoneSettings("wifi") }) { Text("Wi-Fi Panel") }
                }
                Text(wifiState.summary, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
            }
        }

        item {
            GlassPanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = MayaCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bluetooth Devices", style = MaterialTheme.typography.titleMedium, color = StarlightWhite, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.deviceControl.openPhoneSettings("bluetooth") }) { Text("Pair Device") }
                }
                Text(btStatus, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                pairedBt.forEach { dev ->
                    Text("• ${dev.name} (${dev.address}) — ${dev.bondStateLabel}", style = MaterialTheme.typography.bodySmall, color = StarlightWhite)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Local Smart Plugs (${smartPlugs.size})", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Button(
                    onClick = { showAddPlugDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("add_smart_plug_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Plug")
                }
            }
        }

        if (smartPlugs.isEmpty()) {
            item {
                GlassPanelCard {
                    Text("No smart plugs configured.", style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                    Text("Add a real Tasmota, Shelly, or local HTTP smart plug IP on your Wi-Fi network. Maya never pretends unconnected devices are online.", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                }
            }
        } else {
            items(smartPlugs, key = { it.id }) { plug ->
                GlassPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plug.name, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                            Text(plug.hostUrl, style = MaterialTheme.typography.labelSmall, color = MayaCyan)
                            Text("Status: ${plug.lastKnownStatus}", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                        }
                        IconButton(onClick = { viewModel.deleteSmartPlug(plug.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove smart plug", tint = MayaCoral)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.toggleSmartPlug(plug, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = MayaEmerald, contentColor = ObsidianVoid),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Power ON")
                        }
                        OutlinedButton(
                            onClick = { viewModel.toggleSmartPlug(plug, false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Power OFF", color = MayaCoral)
                        }
                    }
                }
            }
        }
    }

    if (showAddPlugDialog) {
        var plugName by remember { mutableStateOf("Living Room Plug") }
        var plugIp by remember { mutableStateOf("http://192.168.1.50") }
        var onPath by remember { mutableStateOf("/cm?cmnd=Power%20On") }
        var offPath by remember { mutableStateOf("/cm?cmnd=Power%20Off") }
        AlertDialog(
            onDismissRequest = { showAddPlugDialog = false },
            title = { Text("Add Local HTTP Smart Plug") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = plugName, onValueChange = { plugName = it }, label = { Text("Device Name") }, singleLine = true)
                    OutlinedTextField(value = plugIp, onValueChange = { plugIp = it }, label = { Text("Local IP / URL") }, singleLine = true)
                    OutlinedTextField(value = onPath, onValueChange = { onPath = it }, label = { Text("ON Path (Tasmota/Shelly)") }, singleLine = true)
                    OutlinedTextField(value = offPath, onValueChange = { offPath = it }, label = { Text("OFF Path") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addSmartPlug(plugName, plugIp, onPath, offPath)
                    showAddPlugDialog = false
                }) { Text("Save Plug") }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlugDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChessWithMayaPanel(viewModel: MayaViewModel) {
    val chessState by viewModel.chessState.collectAsStateWithLifecycle()
    val selectedPos by viewModel.selectedChessSquare.collectAsStateWithLifecycle()
    val legalMoves by viewModel.legalChessMoves.collectAsStateWithLifecycle()
    var moveText by rememberSaveable { mutableStateOf("") }

    val legalTargets = remember(legalMoves) { legalMoves.map { it.to }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Chess with Maya", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
                    Text(chessState.statusText, style = MaterialTheme.typography.bodySmall, color = MayaCyan)
                }
                Row {
                    IconButton(onClick = { viewModel.undoChessMove() }, modifier = Modifier.testTag("chess_undo_button")) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Undo move", tint = StarlightWhite)
                    }
                    IconButton(onClick = { viewModel.resetChessGame() }, modifier = Modifier.testTag("chess_reset_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "New chess game", tint = MayaCyan)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, MayaCyan.copy(alpha = 0.55f)),
                color = ElevatedPanel,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    for (r in 0..7) {
                        Row(modifier = Modifier.weight(1f)) {
                            for (c in 0..7) {
                                val pos = ChessPos(r, c)
                                val piece = chessState.squares[r][c]
                                val isDark = (r + c) % 2 == 1
                                val isSelected = selectedPos == pos
                                val isTarget = pos in legalTargets
                                val bgColor = when {
                                    isSelected -> MayaCyan.copy(alpha = 0.55f)
                                    isDark -> Color(0xFF1A2542)
                                    else -> Color(0xFF2D3E66)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(bgColor)
                                        .clickable { viewModel.onChessSquareTapped(pos) }
                                        .testTag("chess_sq_${r}_${c}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isTarget) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(MayaEmerald.copy(alpha = 0.75f))
                                        )
                                    }
                                    if (piece != null) {
                                        Text(
                                            text = piece.glyph(),
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (piece.color == com.example.maya.extras.PieceColor.WHITE) {
                                                Color(0xFFF8FAFC)
                                            } else {
                                                Color(0xFF93C5FD)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = moveText,
                    onValueChange = { moveText = it },
                    placeholder = { Text("Type move (e.g. e2 to e4)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (moveText.isNotBlank()) {
                            viewModel.submitChessAlgebraicMove(moveText)
                            moveText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("chess_submit_move_button")
                ) {
                    Text("Move")
                }
            }
        }

        if (chessState.moveHistory.isNotEmpty()) {
            item {
                GlassPanelCard {
                    Text("Move Log (${chessState.moveHistory.size})", style = MaterialTheme.typography.labelMedium, color = MayaCyan)
                    Text(chessState.moveHistory.joinToString("  •  "), style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                }
            }
        }
    }
}
