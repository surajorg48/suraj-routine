package com.suraj.routine.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.CloudSyncManager
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.service.CloudSyncWorker
import com.suraj.routine.ui.screens.SettingActionRow
import com.suraj.routine.ui.screens.SettingSwitchRow
import com.suraj.routine.ui.screens.SettingsGroup
import com.suraj.routine.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Settings -> Cloud (AWS Sync & Backup) UI for native Android.
 * Replaces Google Drive backup completely (offline-first, username + password, no email).
 */
@Composable
fun CloudSettingsSection(
    repository: RoutineRepository,
    accent: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloudState by CloudSyncManager.state.collectAsState()

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var totpCode by remember { mutableStateOf("") }
    var needsTotp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showConflicts by remember { mutableStateOf(false) }

    val localCounts = remember(cloudState.lastSyncedAt, cloudState.migrated) {
        CloudSyncManager.exportLocalRecords(context, repository)
            .filter { !it.deleted && it.type != "integrity" && it.type != "meta" }
            .groupingBy { it.type }
            .eachCount()
    }

    SettingsGroup(
        title = "CLOUD SYNC & BACKUP (AWS)",
        footer = "Private single-user backup in ap-south-1. Offline-first — signing in is optional. Forgot password = reset from AWS CLI (see docs/AWS_SETUP.md)."
    ) {
        if (cloudState.expired) {
            Text(
                text = "Sign in again to resume cloud backup. Your local data is safe.",
                color = OgOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
            HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)
        }

        if (cloudState.signedIn) {
            SettingActionRow(
                icon = Icons.Rounded.CloudDone,
                iconTint = OgGreen,
                title = cloudState.username ?: "Signed in",
                subtitle = buildString {
                    append(if (cloudState.syncing) "Syncing…" else if (cloudState.lastSyncedAt != null) "Synced ${cloudState.lastSyncedAt}" else "Not synced yet")
                    if (cloudState.pendingCount > 0) append(" • ${cloudState.pendingCount} pending")
                    if (cloudState.lastError.isNotBlank()) append("\n${cloudState.lastError}")
                    if (cloudState.lastIntegrityMsg.isNotBlank()) append("\n${cloudState.lastIntegrityMsg}")
                },
                value = "Sign out",
                onClick = {
                    scope.launch {
                        CloudSyncManager.signOut(context)
                        Toast.makeText(context, "Signed out. Local data is untouched.", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

            SettingActionRow(
                icon = Icons.Rounded.CloudSync,
                iconTint = accent,
                title = "Sync Now",
                subtitle = "Push changes & pull updates from the cloud",
                value = if (cloudState.syncing || busy) "…" else "Sync",
                onClick = {
                    if (busy || cloudState.syncing) return@SettingActionRow
                    scope.launch {
                        busy = true
                        val r = CloudSyncManager.syncNow(context, repository)
                        busy = false
                        Toast.makeText(context, r.message, Toast.LENGTH_SHORT).show()
                    }
                }
            )
            HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

            if (!cloudState.migrated) {
                SettingActionRow(
                    icon = Icons.Rounded.CloudUpload,
                    iconTint = OgLime,
                    title = "Upload Existing Data & Verify",
                    subtitle = "${localCounts["session"] ?: 0} sessions • ${localCounts["set"] ?: 0} sets • ${localCounts["weight"] ?: 0} weights. Auto-saves local backup .zip first.",
                    value = if (busy) "…" else "Upload",
                    onClick = {
                        if (busy) return@SettingActionRow
                        scope.launch {
                            busy = true
                            val m = CloudSyncManager.migrateAndVerify(context, repository)
                            busy = false
                            val msg = if (m.verified) {
                                "Verified: everything is in the cloud (${m.totalLocal} records)!"
                            } else {
                                "Differences found: ${m.diffs.joinToString(", ")}"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            } else {
                SettingActionRow(
                    icon = Icons.Rounded.Verified,
                    iconTint = OgGreen,
                    title = "Existing Data Verified in Cloud",
                    subtitle = "Tap to run a full cloud restore & merge",
                    value = "Restore",
                    onClick = {
                        if (busy) return@SettingActionRow
                        scope.launch {
                            busy = true
                            val r = CloudSyncManager.syncNow(context, repository, fullPull = true)
                            busy = false
                            Toast.makeText(context, if (r.ok) "Restored (${r.pulled} updated)." else r.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

            SettingSwitchRow(
                icon = Icons.Rounded.Wifi,
                iconTint = OgBlue,
                title = "Wi-Fi Only",
                subtitle = "Skip background sync on mobile data",
                checked = cloudState.wifiOnly,
                onCheckedChange = { checked ->
                    CloudSyncManager.setWifiOnly(context, checked)
                    CloudSyncWorker.schedulePeriodic(context, checked)
                }
            )
            HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

            SettingSwitchRow(
                icon = Icons.Rounded.PauseCircle,
                iconTint = OgOrange,
                title = "Pause Sync",
                subtitle = "Keep logging offline without uploading",
                checked = cloudState.paused,
                onCheckedChange = { checked -> CloudSyncManager.setPaused(context, checked) }
            )
            HorizontalDivider(color = OgRaisedLine, thickness = 0.7.dp)

            SettingActionRow(
                icon = Icons.Rounded.BugReport,
                iconTint = OgLabelDim60,
                title = "Diagnostics: conflicts.log",
                subtitle = "${cloudState.conflictCount} resolved conflict entries • Device ${cloudState.deviceId.take(14)}…",
                value = if (showConflicts) "Hide" else "View",
                onClick = { showConflicts = !showConflicts }
            )
            if (showConflicts) {
                val entries = remember(cloudState.conflictCount) { CloudSyncManager.loadConflicts(context) }
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    if (entries.isEmpty()) {
                        Text("No sync conflicts recorded.", color = OgLabelDim60, fontSize = 11.sp)
                    } else {
                        entries.take(15).forEach { e ->
                            Text(
                                text = "${e.optString("at")} • ${e.optString("type")} • ${e.optString("winner")} (${e.optString("reason")})",
                                color = OgLabelDim60,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (needsTotp) {
                    OutlinedTextField(
                        value = totpCode,
                        onValueChange = { totpCode = it },
                        label = { Text("6-digit authenticator code (TOTP)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        if (busy) return@Button
                        scope.launch {
                            busy = true
                            val out = if (needsTotp) {
                                CloudSyncManager.confirmTotp(context, totpCode)
                            } else {
                                CloudSyncManager.signIn(context, username, password)
                            }
                            busy = false
                            if (out.needsTotp) needsTotp = true
                            if (out.ok) {
                                password = ""
                                totpCode = ""
                                needsTotp = false
                            }
                            Toast.makeText(context, out.message, Toast.LENGTH_LONG).show()
                        }
                    },
                    enabled = !busy && (needsTotp && totpCode.isNotBlank() || (!needsTotp && username.isNotBlank() && password.isNotBlank())),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) "Signing in…" else if (needsTotp) "Verify Code" else "Sign in to Cloud Sync")
                }
                if (!cloudState.initialized) {
                    Text(
                        text = "Cloud config not bundled yet — app continues working 100% offline.",
                        color = OgOrange,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // About & Signed In-App APK Updates (Amendment 1 Section 3)
    val updState by com.suraj.routine.data.AppUpdater.state.collectAsState()
    LaunchedEffect(Unit) {
        com.suraj.routine.data.AppUpdater.init(context)
    }
    SettingsGroup(
        title = "ABOUT & APP UPDATES",
        footer = "Updates are ECDSA P-256 signed & SHA-256 verified. Because updates come outside the Play Store, Android may ask once to allow installs from Suraj Routine. Your final tap installs the update."
    ) {
        SettingActionRow(
            icon = Icons.Rounded.SystemUpdate,
            iconTint = if (updState.readyToInstall) OgGreen else accent,
            title = "Suraj Routine v${updState.installedVersionName} (build ${updState.installedVersionCode})",
            subtitle = buildString {
                if (updState.latestVersionName != null) append("Latest: v${updState.latestVersionName} (${updState.latestVersionCode}) • ")
                if (updState.lastCheckIso != null) append("Checked ${updState.lastCheckIso?.take(16)} UTC")
                else append("Not checked yet")
                if (updState.statusMessage.isNotBlank()) append("\n${updState.statusMessage}")
            },
            value = when {
                updState.readyToInstall -> "Install"
                updState.checking || updState.downloading -> "…"
                else -> "Check"
            },
            onClick = {
                if (updState.readyToInstall) {
                    val msg = com.suraj.routine.data.AppUpdater.launchInstaller(context)
                    if (msg != null) Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                } else if (!updState.checking && !updState.downloading) {
                    scope.launch {
                        val isWorkoutActive = repository.gymSessionTime.value.inTime != null && !repository.gymSessionTime.value.isCompleted
                        val next = com.suraj.routine.data.AppUpdater.checkForUpdate(
                            context = context,
                            force = true,
                            isWorkoutOrTimerActive = isWorkoutActive,
                            wifiOnly = cloudState.wifiOnly
                        )
                        Toast.makeText(context, next.statusMessage.ifBlank { "Checked for updates." }, Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}
