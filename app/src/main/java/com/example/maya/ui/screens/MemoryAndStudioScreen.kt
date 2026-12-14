package com.example.maya.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.maya.memory.DecryptedMemoryNote
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.FirebaseRequiredNoticeBanner
import com.example.maya.ui.components.GlassPanelCard
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.MayaAmber
import com.example.ui.theme.MayaCoral
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaEmerald
import com.example.ui.theme.MayaViolet
import com.example.ui.theme.NebulaSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightWhite

@Composable
fun MemoryAndStudioScreen(
    viewModel: MayaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val notes by viewModel.memoryNotes.collectAsStateWithLifecycle()
    val studioResult by viewModel.studioResult.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<DecryptedMemoryNote?>(null) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    // SAF encrypted export/restore launchers (zero broad storage permission)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackup(it) } }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.restoreBackup(it) } }

    // Zero-permission Android Photo Picker for AI Visual Studio
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pickedPhotoDims by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var studioPrompt by rememberSaveable { mutableStateOf("Futuristic Jaipur cyber-lotus skyline at night") }
    var studioStyle by rememberSaveable { mutableStateOf("Photorealistic") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        pickedPhotoUri = uri
        if (uri != null) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            pickedPhotoDims = opts.outWidth to opts.outHeight
            viewModel.runStudioImageAnalysis("Analyze selected photo", opts.outWidth, opts.outHeight)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = DeepSpaceSurface,
            contentColor = MayaCyan
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Encrypted Memory") },
                icon = { Icon(Icons.Rounded.Memory, contentDescription = null) },
                modifier = Modifier.testTag("tab_memory_vault")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("AI Studio") },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                modifier = Modifier.testTag("tab_ai_studio")
            )
        }

        if (selectedTab == 0) {
            val filtered = remember(notes, searchQuery) {
                if (searchQuery.isBlank()) notes
                else notes.filter {
                    it.title.contains(searchQuery, ignoreCase = true) ||
                        it.body.contains(searchQuery, ignoreCase = true) ||
                        it.category.contains(searchQuery, ignoreCase = true) ||
                        it.tags.contains(searchQuery, ignoreCase = true)
                }
            }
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
                            Text("Encrypted AI Memory", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MayaEmerald, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AES-256-GCM Android Keystore", style = MaterialTheme.typography.labelSmall, color = MayaEmerald)
                            }
                        }
                        Button(
                            onClick = { showAddNoteDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.testTag("add_memory_note_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text("Search encrypted notes, preferences, tasks...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_memory_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("maya_encrypted_backup.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_button")
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = MayaCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Backup", color = StarlightWhite)
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = MayaViolet, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore", color = StarlightWhite)
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        GlassPanelCard {
                            Text("Vault is ready for your preferences & notes.", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                            Text("Say \"Maya, yaad rakhna meri chai bina cheeni ki hoti hai\" or tap Save above.", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { note ->
                        GlassPanelCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.category, style = MaterialTheme.typography.labelSmall, color = MayaCyan)
                                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingNote = note },
                                        modifier = Modifier.testTag("edit_note_${note.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit memory", tint = NebulaSilver)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteMemoryNote(note.id) },
                                        modifier = Modifier.testTag("delete_note_${note.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete memory", tint = MayaCoral)
                                    }
                                }
                            }
                            Text(note.body, style = MaterialTheme.typography.bodyMedium, color = StarlightWhite)
                            if (note.tags.isNotBlank()) {
                                Text("#${note.tags}", style = MaterialTheme.typography.labelSmall, color = MayaViolet)
                            }
                        }
                    }
                }
            }
        } else {
            // AI Visual Studio Tab
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .clip(RoundedCornerShape(20.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_maya_hero_backdrop_1797206899222),
                            contentDescription = "Maya AI Visual Studio banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text("MAYA VISUAL STUDIO", style = MaterialTheme.typography.labelMedium, color = MayaCyan)
                            Text("Image Understanding, Generation & Video", style = MaterialTheme.typography.titleLarge, color = StarlightWhite)
                        }
                    }
                }

                item {
                    FirebaseRequiredNoticeBanner(
                        text = "AI Studio requires Firebase AI Logic for live Gemini image generation, multimodal vision, and server-side video generation. Selecting device photos via Android Photo Picker works live right now."
                    )
                }

                item {
                    GlassPanelCard {
                        Text("1. Photo Understanding & Editing", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                        Text("Uses zero-permission Android Photo Picker (no storage permission needed).", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_pick_photo_button")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MayaCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pick Photo from Gallery", color = StarlightWhite)
                        }
                        if (pickedPhotoUri != null) {
                            AsyncImage(
                                model = pickedPhotoUri,
                                contentDescription = "Selected photo for Maya Vision",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            pickedPhotoDims?.let { (w, h) ->
                                Text("Verified photo dimensions: ${w} × ${h} px", style = MaterialTheme.typography.labelSmall, color = MayaEmerald)
                            }
                        }
                    }
                }

                item {
                    GlassPanelCard {
                        Text("2. Gemini Image & Video Prompt", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                        OutlinedTextField(
                            value = studioPrompt,
                            onValueChange = { studioPrompt = it },
                            label = { Text("Describe image or video scene") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_prompt_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Photorealistic", "Cyberpunk", "Watercolor").forEach { st ->
                                FilterChip(
                                    selected = studioStyle == st,
                                    onClick = { studioStyle = st },
                                    label = { Text(st) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.runStudioImageGeneration(studioPrompt, studioStyle) },
                                colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_generate_image_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate Image")
                            }
                            OutlinedButton(
                                onClick = { viewModel.runStudioVideoGeneration(studioPrompt) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_generate_video_button")
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MayaViolet, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Video", color = StarlightWhite)
                            }
                        }
                    }
                }

                if (studioResult != null) {
                    item {
                        GlassPanelCard(borderColor = MayaAmber) {
                            Text("AI STUDIO OUTPUT (PLACEHOLDER)", style = MaterialTheme.typography.labelMedium, color = MayaAmber)
                            Text(studioResult!!.summary, style = MaterialTheme.typography.bodyMedium, color = StarlightWhite)
                            Text(studioResult!!.firebaseRequiredNotice, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                        }
                    }
                }
            }
        }
    }

    if (showAddNoteDialog || editingNote != null) {
        MemoryNoteEditorDialog(
            existing = editingNote,
            onDismiss = {
                showAddNoteDialog = false
                editingNote = null
            },
            onSave = { id, cat, title, body, tags ->
                viewModel.saveMemoryNote(id, cat, title, body, tags)
                showAddNoteDialog = false
                editingNote = null
            }
        )
    }
}

@Composable
private fun MemoryNoteEditorDialog(
    existing: DecryptedMemoryNote?,
    onDismiss: () -> Unit,
    onSave: (id: Long, category: String, title: String, body: String, tags: String) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: "NOTE") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var body by remember { mutableStateOf(existing?.body ?: "") }
    var tags by remember { mutableStateOf(existing?.tags ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Save Encrypted Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PREFERENCE", "NOTE", "SAVED_TASK").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Encrypted Details") })
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(existing?.id ?: 0L, category, title.ifBlank { "Untitled Entry" }, body, tags)
            }) { Text("Encrypt & Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
