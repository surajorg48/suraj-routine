package com.suraj.routine.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.service.RestToneEngine
import com.suraj.routine.service.TimerManager
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.LocalAccentColor
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgBlue
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim32
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgPurple
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgRed
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: RoutineRepository,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val settings by repository.appSettings.collectAsState()
    val customSounds by repository.customSounds.collectAsState()
    val timerState by TimerManager.timerState.collectAsState()
    val accent = LocalAccentColor.current
    var showSoundPickerSheet by remember { mutableStateOf(false) }
    var editingTimeField by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSchedulePreview by remember { mutableStateOf(false) }
    val deloadStatus = remember(settings.forceDeloadMode) { repository.getDeloadState(LocalDate.now()) }
    var customIconFile by remember { mutableStateOf(com.suraj.routine.service.AppIconManager.getSavedCustomIconFile(context)) }

    val customPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = com.suraj.routine.service.AppIconManager.saveCustomIconPhoto(context, uri)
            if (saved != null) {
                customIconFile = saved
                repository.updateSettings { it.copy(useCustomPhotoBadge = true) }
                Toast.makeText(context, "Custom photo icon saved! Tap Pin Shortcut to put it on Home Screen.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Could not load selected image.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val linkDriveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            if (repository.linkCloudDriveUri(uri) && repository.syncToCloudDriveNow()) {
                Toast.makeText(context, "Google Drive file linked & synced!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Linked file could not be written.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val restoreDriveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            repository.linkCloudDriveUri(uri)
            if (repository.checkAndRestoreFromCloudDrive(uri)) {
                Toast.makeText(context, "Cloud backup checked & auto-restored!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Selected file is not a valid Suraj ${com.suraj.routine.data.AppVersion.VERSION_LABEL} backup.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val soundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveDisplayName(context, uri) ?: "Custom Tone"
            val added = repository.importCustomSound(uri, fileName)
            if (added != null) {
                Toast.makeText(context, "Added & selected: ${added.name}", Toast.LENGTH_SHORT).show()
                TimerManager.testSound(context, repository, added.id)
            } else {
                Toast.makeText(context, "Could not read audio file (max 8 MB).", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var pendingRestorePreview by remember { mutableStateOf<com.suraj.routine.data.BackupManager.BackupPreview?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val zipBytes = repository.exportCompleteBackupZipBytes()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(zipBytes)
                }
                repository.createAutoLocalBackup("manual")
                Toast.makeText(context, "Complete .zip backup saved (${zipBytes.size / 1024} KB)!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Failed to save .zip backup file.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val preview = com.suraj.routine.data.BackupManager.validateAndPreview(bytes)
                    if (preview.valid) {
                        pendingRestorePreview = preview
                    } else {
                        Toast.makeText(context, preview.error ?: "Invalid backup file.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Could not read backup file.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack)
    ) {
        // Top Header with Back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = accent)
            }
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = OgLabel
                )
                Text(
                    text = "Sounds, reminders, backups & V6.4 controls (plan locked)",
                    fontSize = 11.sp,
                    color = OgLabelDim60
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. REST TIMER & SOUNDS (openGym Sound + Suraj default + Custom Sound Add)
            item {
                SettingsGroup(title = "REST TIMER & SOUNDS") {
                    SettingSwitchRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        iconTint = accent,
                        title = "Rest End Sound",
                        subtitle = if (!timerState.isMuted) "Play chime when rest ends" else "Muted cleanly",
                        checked = !timerState.isMuted,
                        onCheckedChange = { TimerManager.toggleMute(context) }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingActionRow(
                        icon = Icons.Rounded.MusicNote,
                        iconTint = OgRed,
                        title = "End-of-Rest Tone",
                        subtitle = "Default is Suraj Original • ${customSounds.size} custom added",
                        value = repository.getSoundDisplayName(settings.restSoundId),
                        onClick = { showSoundPickerSheet = true }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconTint = OgOrange,
                        title = "3-4s Warning Countdown",
                        subtitle = "Plays warning beep before rest finishes",
                        checked = settings.warningCountdownEnabled,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(warningCountdownEnabled = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.Vibration,
                        iconTint = OgPurple,
                        title = "Vibrate on Rest Complete",
                        subtitle = "Pulse vibration pattern even when locked",
                        checked = settings.vibrationEnabled,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(vibrationEnabled = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.Timer,
                        iconTint = OgBlue,
                        title = "Auto-Start Rest Timer",
                        subtitle = "Begins exercise rest countdown when ticking a set",
                        checked = settings.autoStartRest,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(autoStartRest = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconTint = OgGreen,
                        title = "Live Lockscreen Tracker",
                        subtitle = "Shows current exercise & set progress bar on lockscreen",
                        checked = settings.liveNotificationCard,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(liveNotificationCard = checked) }
                            if (!checked) TimerManager.dismissWorkoutCardNotification(context)
                        }
                    )
                }
            }

            // 2. WORKOUT DISPLAY & CONTROLS (Non-conflicting preferences only; RIR/Tempo/Rest stay V6.2 locked)
            item {
                SettingsGroup(
                    title = "WORKOUT DISPLAY & CONTROLS",
                    footer = "Your V6.4 exercises, sets, RIR, Tempo, and exercise rest timers stay locked as prescribed."
                ) {
                    // Weight Step Segmented Selector
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SettingIconTile(Icons.Rounded.FitnessCenter, accent)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Default Weight Stepper", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                                Text("Applies to [−] and [+] plate buttons", fontSize = 11.sp, color = OgLabelDim60)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(1.25f to "1.25 kg", 2.5f to "2.5 kg", 5.0f to "5.0 kg").forEach { (step, lbl) ->
                                val isSel = settings.defaultWeightStep == step
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isSel) accent else OgSurface2,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { repository.updateSettings { it.copy(defaultWeightStep = step) } }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                        Text(
                                            lbl,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) LimeOnAccent else OgLabel
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        iconTint = OgOrange,
                        title = "Keep Screen Awake",
                        subtitle = "Prevents screen timeout while app is open in gym",
                        checked = settings.keepScreenAwake,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(keepScreenAwake = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.ViewList,
                        iconTint = OgBlue,
                        title = "Start in Full List View",
                        subtitle = "Off = openGym Focus View (1 exercise + Next button)",
                        checked = settings.defaultListView,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(defaultListView = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.SkipNext,
                        iconTint = OgGreen,
                        title = "Auto-Advance Next Exercise",
                        subtitle = "Moves to next exercise when final set is checked in Focus view",
                        checked = settings.autoAdvanceExercise,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(autoAdvanceExercise = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.Check,
                        iconTint = OgPurple,
                        title = "Show Form Cues Expanded",
                        subtitle = "Auto-expands Do This / Never Do cues on each card",
                        checked = settings.expandCuesDefault,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(expandCuesDefault = checked) }
                        }
                    )
                }
            }

            // 3. THEME, ACCENT COLOR & CHRISTMAS SNOWFALL
            item {
                SettingsGroup(title = "APPEARANCE & CHRISTMAS THEME") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SettingIconTile(Icons.Rounded.Palette, accent)
                            Column {
                                Text("Accent Color", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                                Text("openGym Electric Lime or personal tint", fontSize = 11.sp, color = OgLabelDim60)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val swatches = listOf(
                                Triple("lime", "Lime", OgLime),
                                Triple("orange", "Flame", OgOrange),
                                Triple("blue", "Azure", OgBlue),
                                Triple("green", "Emerald", OgGreen),
                                Triple("red", "Crimson", OgRed)
                            )
                            swatches.forEach { (id, name, colorVal) ->
                                val selected = settings.accentChoice == id
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { repository.updateSettings { it.copy(accentChoice = id) } }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(colorVal)
                                            .then(if (selected) Modifier.border(2.dp, Color.White, CircleShape) else Modifier),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(name, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) OgLabel else OgLabelDim60)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.Park,
                        iconTint = OgGreen,
                        title = "Christmas Home Theme",
                        subtitle = "Shows festive December banner & frost card trim on Home",
                        checked = settings.christmasTheme,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(christmasTheme = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingSwitchRow(
                        icon = Icons.Rounded.AcUnit,
                        iconTint = Color(0xFF93C5FD),
                        title = "Home Snowfall Animation",
                        subtitle = "Smooth 60fps canvas snow on Home (zero lag)",
                        checked = settings.snowAnimation,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(snowAnimation = checked) }
                        }
                    )
                }
            }

            // 4. DELOAD WEEK PROTOCOL (Re-anchored 5-on / 1-deload from Mon Dec 21, 2026)
            item {
                val anchorDate = remember(settings.deloadAnchor) { runCatching { LocalDate.parse(settings.deloadAnchor) }.getOrDefault(com.suraj.routine.data.PlanEngine.DEFAULT_ANCHOR) }
                val eval = remember(settings.deloadAnchor, settings.forceDeloadMode) {
                    com.suraj.routine.data.PlanEngine.evaluateDeload(LocalDate.now(), anchorDate, repository.readDeloadOverrides(), settings.forceDeloadMode)
                }
                val fmtShort = java.time.format.DateTimeFormatter.ofPattern("MMM d")
                val next4Text = eval.upcomingDeloadWeeks.joinToString(" • ") { "${it.first.format(fmtShort)}–${it.second.format(fmtShort)}" }
                SettingsGroup(
                    title = "DELOAD PROTOCOL (ANCHOR ${settings.deloadAnchor})",
                    footer = "5 training weeks + 1 deload. Upcoming: $next4Text. Weights −40%, warm-ups scaled, isolation ≥3 sets −1, RIR 4+."
                ) {
                    SettingSwitchRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconTint = if (deloadStatus.isDeloadActive) OgOrange else OgGreen,
                        title = if (deloadStatus.isScheduledWeek) "Scheduled Deload Active (-40%)" else "Force / Preview Deload Week (-40%)",
                        subtitle = if (deloadStatus.isScheduledWeek) "Active for ${deloadStatus.activeRangeLabel}" else "Next auto deload: ${deloadStatus.nextDeloadRangeLabel}",
                        checked = deloadStatus.isDeloadActive,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(forceDeloadMode = checked) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Schedule,
                        iconTint = OgBlue,
                        title = "Edit Deload Anchor Monday",
                        subtitle = "Format YYYY-MM-DD (default 2026-12-21)",
                        value = settings.deloadAnchor,
                        onClick = { editingTimeField = "deloadAnchor" to settings.deloadAnchor }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.FitnessCenter,
                        iconTint = OgLime,
                        title = "Pull-Up / Chin-Up Deload Method",
                        subtitle = com.suraj.routine.data.PlanEngine.deloadPullupInstruction(settings.pullupDeloadMethod),
                        value = settings.pullupDeloadMethod.replace("_", " "),
                        onClick = {
                            val nxt = when (settings.pullupDeloadMethod) {
                                "reps_cut" -> "set_cut"
                                "set_cut" -> "assistance"
                                else -> "reps_cut"
                            }
                            repository.updateSettings { it.copy(pullupDeloadMethod = nxt) }
                        }
                    )
                }
            }

            // 4A. V6.4 RECOMP, WATER, WALK, AUTO-END & PLAN TOGGLES
            item {
                SettingsGroup(
                    title = "V6.4 TRAINING, WATER, WALK & AUTO-END",
                    footer = "About → Credits: Behavioral references inspired by OpenGym (AGPL-3.0). No OpenGym media copied."
                ) {
                    SettingSwitchRow(
                        icon = Icons.Rounded.FitnessCenter,
                        iconTint = OgLime,
                        title = "Optional Saturday Leg Add-on (+14 min)",
                        subtitle = "Adds Leg Press 3×12 + Lying Leg Curl 3×12 on Sat",
                        checked = settings.saturdayLegAddonEnabled,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(saturdayLegAddonEnabled = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.ViewList,
                        iconTint = OgBlue,
                        title = "Short on Time Mode (P1 + P2 only)",
                        subtitle = "Hides P3 finishers (~20 min shorter)",
                        checked = settings.shortOnTimeMode,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(shortOnTimeMode = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Timer,
                        iconTint = OgOrange,
                        title = "Workout Auto-End Threshold",
                        subtitle = "Auto-ends after inactivity & saves end = last set + rest",
                        value = "${settings.autoEndThresholdMin} min",
                        onClick = {
                            val next = when (settings.autoEndThresholdMin) { 30 -> 45; 45 -> 60; 60 -> 90; else -> 30 }
                            repository.updateSettings { it.copy(autoEndThresholdMin = next) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Restaurant,
                        iconTint = OgBlue,
                        title = "Water Daily Target (Step 0.25 L)",
                        subtitle = "Smart pace reminders between ${settings.waterWindowStart}–${settings.waterWindowEnd}",
                        value = "${"%.2f".format(settings.waterTargetMl / 1000.0)} L",
                        onClick = {
                            val next = if (settings.waterTargetMl >= 5000) 2000 else settings.waterTargetMl + 250
                            repository.updateSettings { it.copy(waterTargetMl = next) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconTint = OgBlue,
                        title = "Smart Water Pace Mode",
                        subtitle = "Off = fixed times; On = fires only when behind pace",
                        checked = settings.waterSmartMode,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(waterSmartMode = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.DirectionsWalk,
                        iconTint = OgGreen,
                        title = "Night Walk Timer Length",
                        subtitle = "Default 20 min (25–30 min common on weekends)",
                        value = "${settings.walkDurationMin} min",
                        onClick = {
                            val next = when (settings.walkDurationMin) { 20 -> 25; 25 -> 30; else -> 20 }
                            repository.updateSettings { it.copy(walkDurationMin = next) }
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.Check,
                        iconTint = OgGreen,
                        title = "Show Creatine Checklist Item (3–5 g)",
                        subtitle = "Optional — hidden unless enabled",
                        checked = settings.creatineEnabled,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(creatineEnabled = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconTint = OgOrange,
                        title = "Allow Sunday Make-Up (Capped ≤ 35 min)",
                        subtitle = "Keep OFF to leave Sunday as complete rest",
                        checked = settings.allowSundayMakeup,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(allowSundayMakeup = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        iconTint = OgLime,
                        title = "Set-Complete Pop Sound",
                        subtitle = "Subtle audio tick when marking a set done",
                        checked = settings.soundSetDoneEnabled,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(soundSetDoneEnabled = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.MusicNote,
                        iconTint = OgGreen,
                        title = "PR & Workout Complete Chimes",
                        subtitle = "Plays celebratory chime on PR or Finish",
                        checked = settings.soundPrEnabled && settings.soundCompleteEnabled,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(soundPrEnabled = v, soundCompleteEnabled = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.Vibration,
                        iconTint = OgOrange,
                        title = "Play Sounds in Silent Mode",
                        subtitle = "Overrides device silent/vibrate toggle",
                        checked = settings.playInSilentMode,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(playInSilentMode = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingSwitchRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        iconTint = OgBlue,
                        title = "UI Spring Animations",
                        subtitle = "Turn off for reduced-motion preference",
                        checked = settings.animationsEnabled,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(animationsEnabled = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.FitnessCenter,
                        iconTint = OgLime,
                        title = "Barbell Plates Available (kg)",
                        subtitle = "Used for per-side plate math on 20 kg bar",
                        value = settings.barbellPlatesCsv,
                        onClick = { editingTimeField = "plates" to settings.barbellPlatesCsv }
                    )
                }
            }

            // 4B. SETTINGS-DRIVEN NOTIFICATION RECORDS (Section 2: Independent toggle + editable time + reset per row!)
            item {
                val records by repository.notificationRecords.collectAsState()
                val shiftedMorningTime = repository.shiftTimeMinusMinutes(settings.notifGymTime, 35)
                SettingsGroup(
                    title = "NOTIFICATIONS (ALL EDITABLE • QUIET ${settings.notifQuietStart}–${settings.notifQuietEnd})",
                    footer = "Every reminder has its own toggle, time & reset. Water reminders include +250/+500 ml actions without opening the app. Quiet hours suppress everything except Wind Down."
                ) {
                    SettingSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconTint = OgLime,
                        title = "Master Notifications Switch",
                        subtitle = "Offline AlarmManager • Gym ${settings.notifGymTime} → Morning $shiftedMorningTime",
                        checked = settings.notifEnabled,
                        onCheckedChange = { v -> repository.updateSettings { it.copy(notifEnabled = v) } }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Schedule,
                        iconTint = OgOrange,
                        title = "Quiet Hours Window",
                        subtitle = "Tap to edit start (end edits via ${settings.notifQuietEnd})",
                        value = "${settings.notifQuietStart}–${settings.notifQuietEnd}",
                        onClick = { editingTimeField = "quietStart" to settings.notifQuietStart }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Schedule,
                        iconTint = OgBlue,
                        title = "Quiet Hours End",
                        subtitle = "Tap to edit quiet hours end (HH:mm)",
                        value = settings.notifQuietEnd,
                        onClick = { editingTimeField = "quietEnd" to settings.notifQuietEnd }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Schedule,
                        iconTint = OgOrange,
                        title = "Reset All Reminders to Recommended",
                        subtitle = "Restores all Section 2.2 times & toggles",
                        value = "Reset All",
                        onClick = {
                            repository.resetAllNotificationsToRecommended()
                            Toast.makeText(context, "All notifications reset to recommended.", Toast.LENGTH_SHORT).show()
                        }
                    )
                    if (settings.notifEnabled) {
                        records.forEach { rec ->
                            HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f).clickable { editingTimeField = "rec:${rec.id}" to rec.timeHHmm }) {
                                    Text(rec.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                                    Text("${rec.timeHHmm} (rec ${rec.recommendedTime}) • Tap time to edit", fontSize = 10.sp, color = OgLabelDim60)
                                }
                                Text(
                                    if (rec.soundOn) "🔊" else "🔇",
                                    fontSize = 14.sp,
                                    modifier = Modifier.clickable {
                                        repository.updateNotificationRecord(rec.id) { it.copy(soundOn = !it.soundOn) }
                                    }.padding(horizontal = 4.dp)
                                )
                                Text(
                                    "Reset",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OgBlue,
                                    modifier = Modifier.clickable { repository.resetNotificationRecord(rec.id) }.padding(horizontal = 4.dp)
                                )
                                Switch(
                                    checked = rec.enabled,
                                    onCheckedChange = { en -> repository.updateNotificationRecord(rec.id) { it.copy(enabled = en) } },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = accent)
                                )
                            }
                        }
                    }
                }
            }

            // 5. CUSTOM APP ICON (Snapchat-Style Presets + Gallery Photo Shortcut)
            item {
                SettingsGroup(
                    title = "APP ICON CUSTOMIZER",
                    footer = "Color presets swap your launcher icon right away (launcher may blink 1-2s). Gallery photos customize your header badge and can be pinned as a custom photo Home Screen icon."
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Launcher Icon Colors", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            com.suraj.routine.service.AppIconManager.PRESET_ICONS.forEach { variant ->
                                val isSel = settings.appIconId == variant.id
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (com.suraj.routine.service.AppIconManager.switchLauncherIconPreset(context, variant.id)) {
                                                repository.updateSettings { it.copy(appIconId = variant.id) }
                                                Toast.makeText(context, "App icon switched to ${variant.title}!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(variant.previewBgHex))
                                            .then(if (isSel) Modifier.border(2.dp, Color.White, RoundedCornerShape(10.dp)) else Modifier),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FitnessCenter,
                                            contentDescription = variant.title,
                                            tint = Color(variant.previewFgHex),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = variant.id.replaceFirstChar { it.uppercase() }.take(5),
                                        fontSize = 9.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSel) accent else OgLabelDim60
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingActionRow(
                        icon = Icons.Rounded.Image,
                        iconTint = accent,
                        title = "Upload Custom Icon from Photos",
                        subtitle = if (customIconFile != null) "Photo loaded • tap to change image" else "Pick any photo from your Gallery",
                        value = "Gallery",
                        onClick = { customPhotoPickerLauncher.launch("image/*") }
                    )

                    if (customIconFile != null) {
                        HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                        SettingSwitchRow(
                            icon = Icons.Rounded.Check,
                            iconTint = OgGreen,
                            title = "Show Uploaded Photo in Header",
                            subtitle = "Displays your custom photo inside the top-left badge",
                            checked = settings.useCustomPhotoBadge,
                            onCheckedChange = { checked ->
                                repository.updateSettings { it.copy(useCustomPhotoBadge = checked) }
                            }
                        )
                        HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                        SettingActionRow(
                            icon = Icons.Rounded.Add,
                            iconTint = OgBlue,
                            title = "Pin Custom Photo Icon to Home Screen",
                            subtitle = "Creates a Home Screen shortcut using your uploaded photo",
                            value = "Pin Icon",
                            onClick = {
                                val ok = com.suraj.routine.service.AppIconManager.pinCustomPhotoHomeShortcut(context, customIconFile!!)
                                Toast.makeText(
                                    context,
                                    if (ok) "Follow the Home Screen prompt to add your custom icon!" else "Launcher does not support pinning shortcuts.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    }
                }
            }

            // 6. GOOGLE DRIVE AUTO-SYNC & AUTO-RESTORE
            item {
                val isDriveConnected = !settings.cloudDriveUri.isNullOrEmpty()
                SettingsGroup(
                    title = "GOOGLE DRIVE AUTO-SYNC & RESTORE",
                    footer = "Link a Google Drive file via Android Drive picker once. Every completed workout, weight, and protein update auto-exports to it—and linking an existing file checks & auto-restores immediately."
                ) {
                    SettingActionRow(
                        icon = if (isDriveConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        iconTint = if (isDriveConnected) OgGreen else OgBlue,
                        title = if (isDriveConnected) "Google Drive Linked ✓" else "Connect Google Drive Auto-Backup",
                        subtitle = if (settings.cloudLastSync.isNotEmpty()) settings.cloudLastSync else "Tap to choose Google Drive save location",
                        value = if (isDriveConnected) "Relink" else "Connect",
                        onClick = { linkDriveFileLauncher.launch("suraj-v62-drive-sync.json") }
                    )

                    if (isDriveConnected) {
                        HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                        SettingSwitchRow(
                            icon = Icons.Rounded.CloudSync,
                            iconTint = accent,
                            title = "Auto-Export on Changes",
                            subtitle = "Automatically updates Drive file after workouts & logs",
                            checked = settings.cloudAutoSync,
                            onCheckedChange = { checked ->
                                repository.updateSettings { it.copy(cloudAutoSync = checked) }
                            }
                        )
                        HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                        SettingActionRow(
                            icon = Icons.Rounded.Upload,
                            iconTint = accent,
                            title = "Sync to Drive Now",
                            subtitle = "Force upload latest phone progress to linked Drive file",
                            value = "Sync",
                            onClick = {
                                val ok = repository.syncToCloudDriveNow()
                                Toast.makeText(context, if (ok) "Synced to Google Drive!" else "Sync failed—relink Drive file.", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Download,
                        iconTint = OgGreen,
                        title = "Check & Auto-Restore from Drive",
                        subtitle = if (isDriveConnected) "Reads linked Drive file & restores saved history" else "Pick existing Drive backup file to connect & auto-restore",
                        value = "Restore",
                        onClick = {
                            if (isDriveConnected) {
                                val ok = repository.checkAndRestoreFromCloudDrive()
                                Toast.makeText(context, if (ok) "Data restored from Google Drive!" else "Could not read linked file—re-pick below.", Toast.LENGTH_SHORT).show()
                                if (!ok) restoreDriveFileLauncher.launch(arrayOf("application/json", "*/*"))
                            } else {
                                restoreDriveFileLauncher.launch(arrayOf("application/json", "*/*"))
                            }
                        }
                    )
                }
            }

            // 7. COMPLETE BACKUP (.ZIP + .JSON) & DRIVE STATUS (Section 5.3 & 5.4)
            item {
                val lastLocalLabel = remember(settings) { repository.getLastLocalBackupLabel() }
                val driveStatus = remember { com.suraj.routine.service.DriveBackupManager.getStatus(context) }
                SettingsGroup(
                    title = "COMPLETE BACKUP (SCHEMA V2 + DRIVE APPDATA)",
                    footer = "$lastLocalLabel • Drive scope: drive.appdata (hidden folder). Setup guide: docs/DRIVE_SETUP.md."
                ) {
                    SettingActionRow(
                        icon = Icons.Rounded.CloudSync,
                        iconTint = if (driveStatus.needsReconnect) OgOrange else if (driveStatus.connected) OgGreen else OgBlue,
                        title = when {
                            driveStatus.needsReconnect -> "Reconnect Google Drive (Token Expired)"
                            driveStatus.connected -> "Drive Connected (${driveStatus.accountLabel})"
                            else -> "Drive Backup (drive.appdata)"
                        },
                        subtitle = when {
                            driveStatus.queuedOffline -> "Offline — backup queued to sync later"
                            driveStatus.lastSuccess.isNotBlank() -> "Last Drive backup: ${driveStatus.lastSuccess}"
                            driveStatus.lastError.isNotBlank() -> driveStatus.lastError
                            else -> "Uses SAF Drive Files picker above or REST API OAuth (no hard-coded secrets)"
                        },
                        value = if (driveStatus.connected) "OK" else "Setup",
                        onClick = {
                            Toast.makeText(context, "See docs/DRIVE_SETUP.md for Cloud Console OAuth setup (or use SAF export above).", Toast.LENGTH_LONG).show()
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Upload,
                        iconTint = OgLime,
                        title = "Create Local Auto-Backup (.zip)",
                        subtitle = "Saves data.json + manifest.json (SHA-256) + photos/ (keeps 14)",
                        value = "Back up",
                        onClick = {
                            val f = repository.createAutoLocalBackup("manual")
                            Toast.makeText(context, if (f != null) "Saved ${f.name} (${f.length() / 1024} KB)" else "Backup failed", Toast.LENGTH_SHORT).show()
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
                    SettingActionRow(
                        icon = Icons.Rounded.Upload,
                        iconTint = OgBlue,
                        title = "Export Complete Backup (.zip)",
                        subtitle = "Saves data.json + manifest.json (SHA-256) + photos/",
                        value = "Export ZIP",
                        onClick = {
                            exportBackupLauncher.launch("suraj-v64-backup-${LocalDate.now()}.zip")
                        }
                    )
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

                    SettingActionRow(
                        icon = Icons.Rounded.Download,
                        iconTint = OgGreen,
                        title = "Restore Backup (.zip / .json)",
                        subtitle = "Validates checksum, previews counts & lets you Merge or Replace",
                        value = "Import",
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "*/*"))
                        }
                    )
                }
            }
        }
    }

    // openGym Rest Sound Picker Sheet (7 Built-in Tones + Add Custom Sound!)
    if (editingTimeField != null) {
        val (fieldKey, initialVal) = editingTimeField!!
        var timeInput by remember(fieldKey, initialVal) { mutableStateOf(initialVal) }
        val dialogTitle = when (fieldKey) {
            "deloadAnchor" -> "Deload Anchor Monday (YYYY-MM-DD)"
            "plates" -> "Barbell Plates kg (comma-separated)"
            else -> "Edit Time (HH:mm)"
        }
        val dialogLabel = when (fieldKey) {
            "deloadAnchor" -> "e.g. 2026-12-21"
            "plates" -> "e.g. 20,10,5,2.5,1.25"
            else -> "24h Format e.g. 06:15"
        }
        AlertDialog(
            onDismissRequest = { editingTimeField = null },
            containerColor = OgSurface,
            titleContentColor = OgLabel,
            title = { Text(dialogTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = timeInput,
                    onValueChange = { timeInput = it },
                    label = { Text(dialogLabel, fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OgLime,
                        unfocusedBorderColor = OgRaisedLine,
                        focusedTextColor = OgLabel,
                        unfocusedTextColor = OgLabel
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = timeInput.trim()
                        if (fieldKey == "deloadAnchor") {
                            val parsed = runCatching { LocalDate.parse(trimmed) }.getOrNull()
                            if (parsed == null) {
                                Toast.makeText(context, "Use YYYY-MM-DD (e.g. 2026-12-21)", Toast.LENGTH_SHORT).show()
                            } else {
                                repository.updateSettings { it.copy(deloadAnchor = parsed.toString()) }
                                editingTimeField = null
                            }
                        } else if (fieldKey == "plates") {
                            repository.updateSettings { it.copy(barbellPlatesCsv = trimmed.ifBlank { "20,10,5,2.5,1.25" }) }
                            editingTimeField = null
                        } else {
                            val valid = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(trimmed)
                            if (!valid) {
                                Toast.makeText(context, "Enter HH:mm (e.g. 06:15)", Toast.LENGTH_SHORT).show()
                            } else {
                                val padded = if (trimmed.length == 4) "0$trimmed" else trimmed
                                if (fieldKey.startsWith("rec:")) {
                                    val recId = fieldKey.removePrefix("rec:")
                                    repository.updateNotificationRecord(recId) { it.copy(timeHHmm = padded) }
                                } else {
                                    repository.updateSettings {
                                        when (fieldKey) {
                                            "gymTime" -> it.copy(notifGymTime = padded)
                                            "quietStart" -> it.copy(notifQuietStart = padded)
                                            "quietEnd" -> it.copy(notifQuietEnd = padded)
                                            "postWorkout" -> it.copy(notifPostWorkoutTime = padded)
                                            else -> it
                                        }
                                    }
                                }
                                editingTimeField = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTimeField = null }) { Text("Cancel", color = OgLabelDim60) }
            }
        )
    }

    // Complete v2 Restore Preview Dialog (Counts + SHA-256 + Merge vs Replace)
    if (pendingRestorePreview != null) {
        val pv = pendingRestorePreview!!
        AlertDialog(
            onDismissRequest = { pendingRestorePreview = null },
            containerColor = OgSurface,
            titleContentColor = OgLabel,
            title = { Text("Restore Preview (Schema v${pv.schemaVersion})", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Checksum verified ✓ • App ${pv.appVersion}", fontSize = 12.sp, color = OgGreen, fontWeight = FontWeight.SemiBold)
                    Text("• Sessions: ${pv.sessionsCount}", fontSize = 12.sp, color = OgLabel)
                    Text("• Logged sets: ${pv.setsCount}", fontSize = 12.sp, color = OgLabel)
                    Text("• Weight entries: ${pv.weightsCount}", fontSize = 12.sp, color = OgLabel)
                    Text("• Check-ins: ${pv.checkinsCount} • Photos: ${pv.photosCount}", fontSize = 12.sp, color = OgLabel)
                    Text("• Water entries: ${pv.waterEntriesCount}", fontSize = 12.sp, color = OgLabel)
                    Text("An automatic local backup runs before restoring.", fontSize = 11.sp, color = OgLabelDim60)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val ok = repository.restoreFromBackupPreview(pv, replaceAll = false)
                        Toast.makeText(context, if (ok) "Merged backup cleanly!" else "Restore failed", Toast.LENGTH_SHORT).show()
                        pendingRestorePreview = null
                    }) { Text("Merge", color = OgBlue, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            val ok = repository.restoreFromBackupPreview(pv, replaceAll = true)
                            Toast.makeText(context, if (ok) "Replaced data from backup!" else "Restore failed", Toast.LENGTH_SHORT).show()
                            pendingRestorePreview = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
                    ) { Text("Replace", fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePreview = null }) { Text("Cancel", color = OgLabelDim60) }
            }
        )
    }

    if (showSoundPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSoundPickerSheet = false },
            containerColor = OgSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("End-of-Rest Sounds", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                        Text("Tap any tone to select and preview immediately", fontSize = 12.sp, color = OgLabelDim60)
                    }
                }

                // Built-in sounds (Suraj Original + 6 openGym tones)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OgSurface2,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        RestToneEngine.BUILTIN_SOUNDS.forEachIndexed { idx, preset ->
                            val selected = settings.restSoundId == preset.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        repository.updateSettings { it.copy(restSoundId = preset.id) }
                                        TimerManager.testSound(context, repository, preset.id)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (selected) accent else OgLabelDim60,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.title,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) accent else OgLabel
                                    )
                                    Text(preset.subtitle, fontSize = 11.sp, color = OgLabelDim60)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (idx < RestToneEngine.BUILTIN_SOUNDS.lastIndex) {
                                HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                            }
                        }
                    }
                }

                // Your Own Sounds + "+ Add a custom sound" button (matching OwnSounds.jsx)
                Text("YOUR OWN SOUNDS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OgSurface2,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        customSounds.forEach { cs ->
                            val selected = settings.restSoundId == cs.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        repository.updateSettings { it.copy(restSoundId = cs.id) }
                                        TimerManager.testSound(context, repository, cs.id)
                                    }
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (selected) accent else OgLabelDim60,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = cs.name,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) accent else OgLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { repository.deleteCustomSound(cs.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OgRed, modifier = Modifier.size(16.dp))
                                }
                            }
                            HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    soundPickerLauncher.launch(arrayOf("audio/*"))
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "Add a custom sound (MP3, WAV, M4A, OGG)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    footer: String? = null,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = OgLabelDim60,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                fontSize = 11.sp,
                color = OgLabelDim60,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun SettingIconTile(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingIconTile(icon, iconTint)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
            Text(subtitle, fontSize = 11.sp, color = OgLabelDim60)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent,
                uncheckedThumbColor = OgLabelDim60,
                uncheckedTrackColor = OgSurface2
            )
        )
    }
}

@Composable
private fun SettingActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingIconTile(icon, iconTint)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
            Text(subtitle, fontSize = 11.sp, color = OgLabelDim60)
        }
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OgLabelDim60)
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = OgLabelDim32, modifier = Modifier.size(18.dp))
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        uri.lastPathSegment
    }
}

