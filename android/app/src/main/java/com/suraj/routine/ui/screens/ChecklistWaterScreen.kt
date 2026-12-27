package com.suraj.routine.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.service.WalkTimerService
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgBlue
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgRed
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2
import java.time.LocalDate

/**
 * Dedicated Checklist + Water + Night Walk Timer Screen (Sections 3 & 4).
 * Deep links: /water, /checklist, /checklist/night-walk.
 */
@Composable
fun ChecklistWaterScreen(
    repository: RoutineRepository,
    initialFocusWalk: Boolean = false,
    onOpenMakeup: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by repository.appSettings.collectAsState()
    val waterEntries by repository.waterEntries.collectAsState()
    val checklistTick by repository.checklistTickVersion.collectAsState()
    val walkState by WalkTimerService.state.collectAsState()
    val today = remember { LocalDate.now() }

    val waterTotalMl = remember(waterEntries) { repository.getWaterTotalForDate(today) }
    val waterTargetMl = settings.waterTargetMl
    val waterProgress = (waterTotalMl.toFloat() / waterTargetMl.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val todayWaterList = remember(waterEntries) { repository.getWaterEntriesForDate(today) }
    val waterHistory14 = remember(waterEntries) { repository.getWaterHistory14Days(today) }
    val checklistItems = remember(settings, checklistTick) { repository.getChecklistItems() }

    var showAddItemDialog by remember { mutableStateOf(false) }
    var showEarlyStopDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<com.suraj.routine.data.ChecklistItemDef?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. NIGHT WALK BACKGROUND TIMER (Section 4)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, if (initialFocusWalk || walkState.isActive) OgLime else OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DirectionsWalk, null, tint = OgLime, modifier = Modifier.size(22.dp))
                            Column {
                                Text("Night Walk Timer (${settings.walkDurationMin} min)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                                Text("Runs in background • auto-marks done at 00:00", fontSize = 11.sp, color = OgLabelDim60)
                            }
                        }
                        if (walkState.isActive) {
                            val mm = walkState.remainingSeconds / 60
                            val ss = walkState.remainingSeconds % 60
                            Text("%02d:%02d".format(mm, ss), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = OgLime)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!walkState.isActive) {
                            Button(
                                onClick = { WalkTimerService.startWalk(context, settings.walkDurationMin) },
                                colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Text(" Start ${settings.walkDurationMin}:00", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { WalkTimerService.togglePauseResume(context) },
                                colors = ButtonDefaults.buttonColors(containerColor = OgBlue, contentColor = OgLabel),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(if (walkState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Text(if (walkState.isRunning) " Pause" else " Resume", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { showEarlyStopDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = OgRed, contentColor = OgLabel),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Stop, null, modifier = Modifier.size(18.dp))
                                Text(" Stop", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2. WATER TRACKER & 14-DAY HISTORY (Section 3)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.WaterDrop, null, tint = OgBlue, modifier = Modifier.size(20.dp))
                            Text("Water Intake", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                        }
                        Text(
                            text = "${"%.2f".format(waterTotalMl / 1000.0)} / ${"%.2f".format(waterTargetMl / 1000.0)} L",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (waterTotalMl >= waterTargetMl) OgGreen else OgBlue
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(OgSurface2)) {
                        Box(modifier = Modifier.fillMaxWidth(waterProgress).height(8.dp).clip(CircleShape).background(if (waterTotalMl >= waterTargetMl) OgGreen else OgBlue))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = OgBlue.copy(alpha = 0.16f),
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { repository.addWaterEntry(250, today) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text("+250 ml", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgBlue)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = OgBlue.copy(alpha = 0.24f),
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { repository.addWaterEntry(500, today) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text("+500 ml", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgBlue)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = OgSurface2,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { repository.undoLastWater(today) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Icon(Icons.Rounded.Undo, contentDescription = "Undo", tint = OgLabelDim60, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (todayWaterList.isNotEmpty()) {
                        HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                        todayWaterList.take(6).forEach { w ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${w.timeHHmm} • ${w.ml} ml", fontSize = 12.sp, color = OgLabel)
                                IconButton(onClick = { repository.deleteWaterEntry(w.id) }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Rounded.Delete, null, tint = OgLabelDim60, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    // 14-day mini bar strip
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                    Text("14-DAY WATER HISTORY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                    Row(modifier = Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                        waterHistory14.forEach { (_, ml) ->
                            val frac = (ml.toFloat() / waterTargetMl.toFloat().coerceAtLeast(1f)).coerceIn(0.06f, 1f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((36 * frac).dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (ml >= waterTargetMl) OgGreen else if (ml > 0) OgBlue else OgSurface2)
                            )
                        }
                    }
                }
            }
        }

        // 3. DAILY CHECKLIST (Section 4 — 7-day dots per item!)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily Checklist", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                        Surface(
                            shape = CircleShape,
                            color = OgLime.copy(alpha = 0.16f),
                            modifier = Modifier.clip(CircleShape).clickable { showAddItemDialog = true }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.Add, null, tint = OgLime, modifier = Modifier.size(14.dp))
                                Text("Add Item", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLime)
                            }
                        }
                    }

                    checklistItems.forEach { item ->
                        val done = remember(checklistTick, waterEntries) { repository.isChecklistItemDone(today, item.id) }
                        val dots = remember(checklistTick, waterEntries) { repository.getChecklist7DayDots(item.id, today) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { repository.setChecklistItemDone(today, item.id, !done) }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.title, fontSize = 13.sp, fontWeight = if (done) FontWeight.Bold else FontWeight.Normal, color = if (done) OgGreen else OgLabel)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    dots.forEach { ok ->
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (ok) OgGreen else OgSurface2)
                                        )
                                    }
                                }
                            }
                            if (item.isCustom) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("↑", fontSize = 13.sp, color = OgLabelDim60, modifier = Modifier.clickable { repository.moveCustomChecklistItem(item.id, -1) }.padding(4.dp))
                                    Text("↓", fontSize = 13.sp, color = OgLabelDim60, modifier = Modifier.clickable { repository.moveCustomChecklistItem(item.id, 1) }.padding(4.dp))
                                    Text("✎", fontSize = 12.sp, color = OgBlue, modifier = Modifier.clickable { editingItem = item }.padding(4.dp))
                                    Text("×", fontSize = 14.sp, color = OgRed, modifier = Modifier.clickable { repository.hideCustomChecklistItem(item.id) }.padding(4.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (done) OgGreen else OgSurface2),
                                contentAlignment = Alignment.Center
                            ) {
                                if (done) Icon(Icons.Rounded.Check, null, tint = LimeOnAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                        HorizontalDivider(color = OgRaisedLine, thickness = 0.5.dp)
                    }

                    Text("Checklist items never affect workout adherence.", fontSize = 10.sp, color = OgLabelDim60)
                }
            }
        }
    }

    if (showAddItemDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            containerColor = OgSurface,
            title = { Text("Add Checklist Item", color = OgLabel, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Item name") }, singleLine = true)
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.addCustomChecklistItem(title)
                        showAddItemDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddItemDialog = false }) { Text("Cancel", color = OgLabelDim60) } }
        )
    }

    if (editingItem != null) {
        val target = editingItem!!
        var renameVal by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = OgSurface,
            title = { Text("Rename Checklist Item", color = OgLabel, fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = renameVal, onValueChange = { renameVal = it }, label = { Text("New name") }, singleLine = true) },
            confirmButton = {
                Button(
                    onClick = {
                        repository.renameCustomChecklistItem(target.id, renameVal)
                        editingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingItem = null }) { Text("Cancel", color = OgLabelDim60) } }
        )
    }

    if (showEarlyStopDialog) {
        AlertDialog(
            onDismissRequest = { showEarlyStopDialog = false },
            containerColor = OgSurface,
            title = { Text("Stop Walk Early?", color = OgLabel, fontWeight = FontWeight.Bold) },
            text = { Text("Mark Night Walk done anyway for today?", color = OgLabelDim60) },
            confirmButton = {
                Button(
                    onClick = {
                        WalkTimerService.stopWalk(context)
                        repository.setChecklistItemDone(today, "night_walk", true)
                        showEarlyStopDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
                ) { Text("Mark Done") }
            },
            dismissButton = {
                TextButton(onClick = {
                    WalkTimerService.stopWalk(context)
                    showEarlyStopDialog = false
                }) { Text("Stop Only", color = OgOrange) }
            }
        )
    }
}

