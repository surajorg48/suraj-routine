package com.suraj.routine.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.MuscleEngine
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgBlue
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2
import java.time.LocalDate

/**
 * Missed-Day Compensation Queue Screen (Section 7 /makeup).
 * Shows pending P1/P2 make-up items, warnings, dropped items, and weekly volume view (planned / done / pending).
 */
@Composable
fun MakeupQueueScreen(
    repository: RoutineRepository,
    onBack: () -> Unit
) {
    var refreshTick by remember { mutableIntStateOf(0) }
    val today = remember { LocalDate.now() }
    val proposal = remember(refreshTick) { repository.getMakeupProposal(today) }
    val planned = remember { MuscleEngine.loadOfWeeklyPlan(repository.database.days) }
    val done = remember(refreshTick) { MuscleEngine.loadOfCompletedWeek(repository, today) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Make-Up Queue", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = OgLabel)
                    Text("Caps: ≤ +20m, ≤ +8 sets, ≤ +3/muscle, host ≤ 115m", fontSize = 11.sp, color = OgLabelDim60)
                }
                Text("Back", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgLime, modifier = Modifier.clickable { onBack() })
            }
        }

        if (proposal.items.isNotEmpty()) {
            item {
                Button(
                    onClick = {
                        proposal.items.forEach { repository.setMakeupItemDecision(it.id, "accepted") }
                        refreshTick++
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Accept All (${proposal.items.size})", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = OgSurface, border = BorderStroke(1.dp, OgRaisedLine), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("No Make-Up Items Pending", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OgGreen)
                        Text("Mark a missed session on Home/Stats to generate a capped compensation plan.", fontSize = 12.sp, color = OgLabelDim60)
                    }
                }
            }
        }

        proposal.items.forEach { item ->
            item {
                val dec = repository.getMakeupItemDecision(item.id)
                Surface(shape = RoundedCornerShape(14.dp), color = OgSurface, border = BorderStroke(1.dp, if (dec == "accepted") OgGreen else OgRaisedLine), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.priority} • ${item.exerciseName}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgLabel, modifier = Modifier.weight(1f))
                            Text("+${item.setsToAdd} sets", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = OgLime)
                        }
                        Text("From ${item.sourceDate} (${item.sourceDayKey}) → ${item.targetDate} (${item.targetDayKey}) • ~${item.estimatedMinutes}m", fontSize = 11.sp, color = OgLabelDim60)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = if (dec == "accepted") OgGreen else OgLime.copy(alpha = 0.2f),
                                modifier = Modifier.clip(CircleShape).clickable {
                                    repository.setMakeupItemDecision(item.id, "accepted")
                                    refreshTick++
                                }
                            ) {
                                Text("Accept", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (dec == "accepted") LimeOnAccent else OgLime, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                            }
                            OutlinedButton(onClick = {
                                repository.setMakeupItemDecision(item.id, "skipped")
                                refreshTick++
                            }) {
                                Text(if (dec == "skipped") "Skipped" else "Skip", fontSize = 11.sp, color = OgOrange)
                            }
                        }
                    }
                }
            }
        }

        if (proposal.warnings.isNotEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = OgOrange.copy(alpha = 0.14f), border = BorderStroke(1.dp, OgOrange.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Dropped Items & Volume Warnings", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = OgOrange)
                        proposal.warnings.forEach { w ->
                            Text("• $w", fontSize = 11.sp, color = OgLabel)
                        }
                    }
                }
            }
        }

        // Weekly Volume View: planned / done / pending (Section 7.4 #9)
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = OgSurface, border = BorderStroke(1.dp, OgRaisedLine), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Weekly Whole-Set Volume", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("MUSCLE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60, modifier = Modifier.weight(1.5f))
                        Text("DONE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgGreen, modifier = Modifier.weight(0.6f))
                        Text("PLAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLime, modifier = Modifier.weight(0.6f))
                        Text("MAKE-UP", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgBlue, modifier = Modifier.weight(0.7f))
                    }
                    HorizontalDivider(color = OgRaisedLine)
                    MuscleEngine.MUSCLE_ORDER.forEach { slug ->
                        val pSets = (planned[slug] ?: 0f).toInt()
                        if (pSets > 0) {
                            val dSets = (done[slug] ?: 0f).toInt()
                            val pending = proposal.items.filter { it.primaryMuscle == slug && repository.getMakeupItemDecision(it.id) != "skipped" }.sumOf { it.setsToAdd }
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(MuscleEngine.MUSCLE_DISPLAY_NAMES[slug] ?: slug, fontSize = 12.sp, color = OgLabel, modifier = Modifier.weight(1.5f))
                                Text("$dSets", fontSize = 12.sp, color = OgGreen, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.6f))
                                Text("$pSets", fontSize = 12.sp, color = OgLime, modifier = Modifier.weight(0.6f))
                                Text(if (pending > 0) "+$pending" else "—", fontSize = 12.sp, color = OgBlue, modifier = Modifier.weight(0.7f))
                            }
                        }
                    }
                }
            }
        }
    }
}

