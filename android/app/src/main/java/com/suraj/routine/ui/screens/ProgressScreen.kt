package com.suraj.routine.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.GateState
import com.suraj.routine.data.MuscleEngine
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.data.WorkoutDayStatusType
import com.suraj.routine.ui.components.BodyMap
import com.suraj.routine.ui.components.BodyMapLegend
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgBlue
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim32
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgRed
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressScreen(
    repository: RoutineRepository,
    onJumpToWorkout: (LocalDate, String) -> Unit
) {
    val database = repository.database
    val progress = database.progress
    val athlete = database.athlete

    var activeStatsTab by remember { mutableStateOf("overview") } // overview, muscles, lifts, audit
    var muscleMode by remember { mutableStateOf("planned") } // done, planned, audit
    var selectedMuscleSlug by remember { mutableStateOf<String?>("chest") }

    var currentYearMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var selectedWeek by remember { mutableIntStateOf(1) }
    var currentLog by remember(selectedWeek) { mutableStateOf(repository.getWeeklyLog(selectedWeek)) }

    val completedSetsState by repository.completedSets.collectAsState()
    val weighIns by repository.weighIns.collectAsState()
    val photoCheckIns by repository.photoCheckIns.collectAsState()
    val gateStatus = remember(weighIns) { repository.getGateRuleStatus() }
    var showWeighInDialog by remember { mutableStateOf(false) }
    var showCheckInDialog by remember { mutableStateOf(false) }
    var showArchivedExercises by remember { mutableStateOf(false) }

    val aggStats = remember(completedSetsState, currentLog, weighIns) { repository.getAggregateStats() }
    val monthMetrics = remember(currentYearMonth, completedSetsState) { repository.getMonthMetrics(currentYearMonth) }
    val selectedDayStatus = remember(selectedCalendarDate, completedSetsState) { repository.getDayCalendarStatus(selectedCalendarDate) }
    val heatmapWeeks = remember(completedSetsState) { repository.getRecentActivityWeeks(12) }

    val doneWeekLoad = remember(completedSetsState) { MuscleEngine.loadOfCompletedWeek(repository, LocalDate.now()) }
    val plannedWeekLoad = remember { MuscleEngine.loadOfWeeklyPlan(database.days) }
    val auditLoad = remember { MuscleEngine.auditLoadMap(progress) }
    val tillDateAudits = remember { repository.getTillDateMuscleAudits() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // openGym Segmented Top Sub-Tabs: Overview | Muscles | Lifts | Audit
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        "overview" to "Overview",
                        "muscles" to "Muscles",
                        "lifts" to "Lifts",
                        "audit" to "Audit"
                    )
                    tabs.forEach { (key, label) ->
                        val isSelected = activeStatsTab == key
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (isSelected) OgSurface2 else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { activeStatsTab = key }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) OgLime else OgLabelDim60
                                )
                            }
                        }
                    }
                }
            }
        }

        when (activeStatsTab) {
            "overview" -> {
                // 1. TILL-DATE PROGRESS CARD (Dynamic Day 170 of 180, ~50% vs Nov 15 44%)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = athlete?.name?.ifBlank { "Suraj Kumar" } ?: "Suraj Kumar",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = OgLabel
                                    )
                                    val nearestMeasured = remember { repository.getNearestMeasuredProgress(LocalDate.now()) }
                                    Text(
                                        text = "${com.suraj.routine.data.AppVersion.VERSION_LABEL} • Day ${aggStats.tillDateDayNumber} of ${aggStats.totalDaysOriginal} (${aggStats.today.format(DateTimeFormatter.ofPattern("MMM d"))})",
                                        fontSize = 12.sp,
                                        color = OgLime,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                val nearestM = remember { repository.getNearestMeasuredProgress(LocalDate.now()) }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "~${aggStats.tillDateOverallPercent}% est.",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = OgLime
                                    )
                                    Text(
                                        text = "was ${nearestM.second}% on ${nearestM.first}",
                                        fontSize = 10.sp,
                                        color = OgLabelDim60
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(OgSurface2)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((aggStats.tillDateOverallPercent / 100f).coerceIn(0f, 1f))
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(OgLime)
                                )
                            }

                            Text(
                                text = "Extended target: ${progress?.extendedDeadline ?: "April-May 2027"} • ${aggStats.daysRemainingTo180}d to original 180-day mark.",
                                fontSize = 11.sp,
                                color = OgLabelDim60
                            )
                        }
                    }
                }

                // 2. openGym KPI 3-UP + LIFETIME VOLUME CARD
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                KpiColumn(
                                    label = "Workouts",
                                    value = "${aggStats.estimatedProgramWorkouts}",
                                    sub = "${aggStats.phoneWorkouts} on phone",
                                    accent = OgLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiColumn(
                                    label = "This Month",
                                    value = "${aggStats.thisMonthWorkouts}/${aggStats.thisMonthExpected}",
                                    sub = "${aggStats.monthAdherencePct}% adher.",
                                    accent = OgLime,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiColumn(
                                    label = "Weight",
                                    value = "${String.format(Locale.US, "%.1f", aggStats.displayWeightKg)}kg",
                                    sub = if (aggStats.hasCustomWeight) "Latest log" else "Baseline",
                                    accent = OgBlue,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("LIFTED IN TOTAL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                                    Text(
                                        text = if (aggStats.totalLiftedKg >= 1000) {
                                            "${String.format(Locale.US, "%.1f", aggStats.totalLiftedKg / 1000.0)} tonnes"
                                        } else {
                                            "${aggStats.totalLiftedKg.toInt()} kg"
                                        },
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = OgLabel
                                    )
                                    Text(
                                        text = aggStats.volumeLikeness,
                                        fontSize = 12.sp,
                                        color = OgLime
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = OgLime.copy(alpha = 0.6f),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }

                // 3. openGym STREAK & CONSISTENCY MEDALS CARD
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(OgOrange.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = OgOrange,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${aggStats.currentStreakDays} Day Streak",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = OgLabel
                                    )
                                    Text(
                                        text = "${aggStats.totalSetsLogged} sets logged • ${String.format(Locale.US, "%.1f", aggStats.totalHoursLogged)}h gym time",
                                        fontSize = 12.sp,
                                        color = OgLabelDim60
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = OgLabelDim32,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { activeStatsTab = "lifts" }
                            )
                        }
                    }
                }

                // 4. 12-WEEK ACTIVITY HEATMAP (openGym grid)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("12-Week Activity", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                Text("Mon -> Sun", fontSize = 11.sp, color = OgLabelDim60)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                heatmapWeeks.forEach { weekDays ->
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        weekDays.forEach { day ->
                                            val cellColor = when (day.status) {
                                                WorkoutDayStatusType.COMPLETED -> OgLime
                                                WorkoutDayStatusType.RESCHEDULED -> OgGreen
                                                WorkoutDayStatusType.PARTIAL -> OgLime.copy(alpha = 0.45f)
                                                WorkoutDayStatusType.REST_DAY -> OgSurface2
                                                WorkoutDayStatusType.DELOAD -> OgBlue.copy(alpha = 0.35f)
                                                WorkoutDayStatusType.UNLOGGED -> OgLabelDim32.copy(alpha = 0.35f)
                                                WorkoutDayStatusType.MISSED -> OgRed.copy(alpha = 0.28f)
                                                WorkoutDayStatusType.TODAY_PENDING -> OgOrange.copy(alpha = 0.55f)
                                                WorkoutDayStatusType.FUTURE -> OgSurface2.copy(alpha = 0.35f)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(cellColor)
                                                    .clickable(enabled = day.status != WorkoutDayStatusType.FUTURE) {
                                                        selectedCalendarDate = day.date
                                                        currentYearMonth = YearMonth.from(day.date)
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. MONTHLY ATTENDANCE CALENDAR (Completed / Missed / Partial / Rest)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { currentYearMonth = currentYearMonth.minusMonths(1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Prev", tint = OgLabel, modifier = Modifier.size(18.dp))
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${currentYearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${currentYearMonth.year}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = OgLabel
                                    )
                                    Text(
                                        text = "${monthMetrics.completedWorkouts} Done • ${monthMetrics.missedWorkouts} Missed • ${monthMetrics.adherencePercentage}%",
                                        fontSize = 11.sp,
                                        color = OgLime
                                    )
                                }

                                IconButton(
                                    onClick = { currentYearMonth = currentYearMonth.plusMonths(1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next", tint = OgLabel, modifier = Modifier.size(18.dp))
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                    Text(d, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLabelDim32, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                }
                            }

                            val daysInMonth = currentYearMonth.lengthOfMonth()
                            val firstDayOfMonth = currentYearMonth.atDay(1)
                            val leadingEmptySlots = firstDayOfMonth.dayOfWeek.value - 1
                            val monthStatuses = remember(currentYearMonth, completedSetsState) {
                                repository.getMonthDaysStatus(currentYearMonth)
                            }
                            val totalCells = leadingEmptySlots + daysInMonth
                            val numRows = (totalCells + 6) / 7

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (row in 0 until numRows) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (col in 0 until 7) {
                                            val cellIndex = row * 7 + col
                                            val dayNum = cellIndex - leadingEmptySlots + 1
                                            if (dayNum in 1..daysInMonth) {
                                                val dayStatus = monthStatuses[dayNum - 1]
                                                val isSelected = dayStatus.date == selectedCalendarDate
                                                val bgColor = when (dayStatus.status) {
                                                    WorkoutDayStatusType.COMPLETED -> OgGreen.copy(alpha = 0.24f)
                                                    WorkoutDayStatusType.RESCHEDULED -> OgGreen.copy(alpha = 0.20f)
                                                    WorkoutDayStatusType.PARTIAL -> OgOrange.copy(alpha = 0.24f)
                                                    WorkoutDayStatusType.DELOAD -> OgBlue.copy(alpha = 0.22f)
                                                    WorkoutDayStatusType.UNLOGGED -> OgLabelDim32.copy(alpha = 0.16f)
                                                    WorkoutDayStatusType.MISSED -> OgRed.copy(alpha = 0.22f)
                                                    WorkoutDayStatusType.TODAY_PENDING -> OgLime.copy(alpha = 0.22f)
                                                    WorkoutDayStatusType.REST_DAY -> OgBlue.copy(alpha = 0.14f)
                                                    WorkoutDayStatusType.FUTURE -> OgSurface2
                                                }
                                                val txtColor = when (dayStatus.status) {
                                                    WorkoutDayStatusType.COMPLETED -> OgGreen
                                                    WorkoutDayStatusType.RESCHEDULED -> OgGreen
                                                    WorkoutDayStatusType.PARTIAL -> OgOrange
                                                    WorkoutDayStatusType.DELOAD -> OgBlue
                                                    WorkoutDayStatusType.UNLOGGED -> OgLabelDim60
                                                    WorkoutDayStatusType.MISSED -> OgRed
                                                    WorkoutDayStatusType.TODAY_PENDING -> OgLime
                                                    WorkoutDayStatusType.REST_DAY -> OgBlue
                                                    WorkoutDayStatusType.FUTURE -> OgLabelDim32
                                                }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bgColor)
                                                .then(if (isSelected) Modifier.border(1.5.dp, OgLime, RoundedCornerShape(10.dp)) else Modifier)
                                                .clickable { selectedCalendarDate = dayStatus.date },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (dayStatus.status == WorkoutDayStatusType.UNLOGGED) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    val step = 10f
                                                    var x = -size.height
                                                    while (x < size.width + size.height) {
                                                        drawLine(
                                                            color = Color.White.copy(alpha = 0.14f),
                                                            start = Offset(x, size.height),
                                                            end = Offset(x + size.height, 0f),
                                                            strokeWidth = 1.5f
                                                        )
                                                        x += step
                                                    }
                                                }
                                            }
                                            Text("$dayNum", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = txtColor)
                                        }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                            }
                                        }
                                    }
                                }
                            }

                            // Selected date action strip
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OgSurface2,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${selectedDayStatus.date.format(DateTimeFormatter.ofPattern("EEE, MMM d"))} • ${selectedDayStatus.title}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OgLabel
                                        )
                                        Text(
                                            text = when (selectedDayStatus.status) {
                                                WorkoutDayStatusType.COMPLETED -> "Completed (${selectedDayStatus.completedSetsCount}/${selectedDayStatus.totalSetsCount} sets)"
                                                WorkoutDayStatusType.RESCHEDULED -> "Rescheduled & Completed"
                                                WorkoutDayStatusType.PARTIAL -> "Partial (${selectedDayStatus.completedSetsCount}/${selectedDayStatus.totalSetsCount} sets)"
                                                WorkoutDayStatusType.DELOAD -> "Deload Week (−40% weights, RIR 4+)"
                                                WorkoutDayStatusType.UNLOGGED -> "Unlogged — needs status (Done / Missed / Backfill)"
                                                WorkoutDayStatusType.MISSED -> "Missed (0/${selectedDayStatus.totalSetsCount} sets)"
                                                WorkoutDayStatusType.REST_DAY -> "Rest & Mobility"
                                                WorkoutDayStatusType.TODAY_PENDING -> "Scheduled today (0/${selectedDayStatus.totalSetsCount})"
                                                WorkoutDayStatusType.FUTURE -> "Upcoming session"
                                            },
                                            fontSize = 11.sp,
                                            color = OgLime
                                        )
                                    }
                                    if (selectedDayStatus.status != WorkoutDayStatusType.FUTURE) {
                                        Surface(
                                            shape = CircleShape,
                                            color = OgLime,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    repository.setSelectedDate(selectedDayStatus.date)
                                                    onJumpToWorkout(selectedDayStatus.date, selectedDayStatus.dayKey)
                                                }
                                        ) {
                                            Text("Open", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "muscles" -> {
                // openGym Anatomical Muscle Structure UI connected to Suraj V6.2
                val activeLoad = when (muscleMode) {
                    "done" -> doneWeekLoad
                    "audit" -> auditLoad
                    else -> plannedWeekLoad
                }
                val accent = when (muscleMode) {
                    "done" -> OgGreen
                    "audit" -> OgOrange
                    else -> OgLime
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Anatomical Muscle Map", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                    Text("Tap any muscle to view Suraj's ${com.suraj.routine.data.AppVersion.VERSION_LABEL} exercises", fontSize = 11.sp, color = OgLabelDim60)
                                }
                                BodyMapLegend(accentColor = accent)
                            }

                            // Mode Switcher: This Week | Planned | Audit
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OgSurface2,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    listOf(
                                        "planned" to "Weekly Plan",
                                        "done" to "Done This Wk",
                                        "audit" to "Physique Audit"
                                    ).forEach { (mKey, mLbl) ->
                                        val isSel = muscleMode == mKey
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSel) accent else Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { muscleMode = mKey }
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                                Text(
                                                    text = mLbl,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) LimeOnAccent else OgLabelDim60
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Interactive Front & Back BodyMap!
                            BodyMap(
                                load = activeLoad,
                                selectedMuscle = selectedMuscleSlug,
                                onSelectMuscle = { slug -> selectedMuscleSlug = slug },
                                accentColor = accent,
                                height = 276.dp
                            )
                        }
                    }
                }

                // Tapped Muscle Exercise Drilldown Card (Connected to Suraj's V6.2 Exercises!)
                if (selectedMuscleSlug != null) {
                    val slug = selectedMuscleSlug!!
                    item(key = "drilldown_$slug") {
                        val hittingExercises = remember(slug) { MuscleEngine.exercisesForMuscle(database.days, slug) }
                        val plannedSets = plannedWeekLoad[slug] ?: 0f
                        val doneSets = doneWeekLoad[slug] ?: 0f
                        val targetRange = MuscleEngine.targetSetsRange(slug)

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OgSurface,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = MuscleEngine.muscleLabel(slug),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = accent
                                        )
                                        Text(
                                            text = "Target: $targetRange • Planned: ${String.format(Locale.US, "%.1f", plannedSets)} eff. sets • Done this wk: ${String.format(Locale.US, "%.1f", doneSets)}",
                                            fontSize = 11.sp,
                                            color = OgLabelDim60
                                        )
                                    }
                                }

                                if (hittingExercises.isEmpty()) {
                                    Text("No direct ${com.suraj.routine.data.AppVersion.VERSION_LABEL} exercises target this secondary region.", fontSize = 12.sp, color = OgLabelDim60)
                                } else {
                                    hittingExercises.forEach { match ->
                                        val role = if (match.isPrimary) "Primary" else "Secondary"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(OgSurface2)
                                                .clickable { onJumpToWorkout(LocalDate.now(), match.dayKey) }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(match.exercise.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel, maxLines = 1)
                                                Text("${match.dayLabel} • ${match.exercise.setsReps}", fontSize = 11.sp, color = OgLabelDim60)
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = if (match.isPrimary) accent.copy(alpha = 0.18f) else OgSurface
                                            ) {
                                                Text(
                                                    text = role,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (match.isPrimary) accent else OgLabelDim60,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // All Muscles Target Volume Bars
                item {
                    val rankedMuscles = remember(plannedWeekLoad) {
                        MuscleEngine.MUSCLE_ORDER
                            .map { it to (plannedWeekLoad[it] ?: 0f) }
                            .filter { it.second > 0f }
                            .sortedByDescending { it.second }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Weekly Set Distribution", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                            rankedMuscles.forEach { (slug, plannedVal) ->
                                val doneVal = doneWeekLoad[slug] ?: 0f
                                val maxBar = 20f
                                val plannedRatio = (plannedVal / maxBar).coerceIn(0f, 1f)
                                val isSel = selectedMuscleSlug == slug

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) OgSurface2 else Color.Transparent)
                                        .clickable { selectedMuscleSlug = slug }
                                        .padding(vertical = 6.dp, horizontal = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(MuscleEngine.muscleLabel(slug), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = OgLabel)
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", doneVal)} / ${String.format(Locale.US, "%.1f", plannedVal)} sets (rec ${MuscleEngine.targetSetsRange(slug)})",
                                            fontSize = 11.sp,
                                            color = if (isSel) OgLime else OgLabelDim60
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(OgSurface2)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(plannedRatio)
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(if (isSel) accent else OgLime.copy(alpha = 0.7f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "lifts" -> {
                // 1. Recent Phone Session Logs
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = OgLime, modifier = Modifier.size(18.dp))
                                Text("Recent Gym Sessions", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                            }
                            if (aggStats.recentWorkouts.isEmpty()) {
                                Text(
                                    "No phone sets logged yet. Start today's workout to record your first session here!",
                                    fontSize = 12.sp,
                                    color = OgLabelDim60
                                )
                            } else {
                                aggStats.recentWorkouts.forEachIndexed { idx, row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                repository.setSelectedDate(row.date)
                                                onJumpToWorkout(row.date, row.dayKey)
                                            }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(row.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel, maxLines = 1)
                                            Text(
                                                "${row.date.format(DateTimeFormatter.ofPattern("MMM d"))} • ${row.completedSets}/${row.totalSets} sets • ${row.durationMinutes}m",
                                                fontSize = 11.sp,
                                                color = OgLabelDim60
                                            )
                                        }
                                        Text("${row.volumeKg.toInt()} kg", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgLime)
                                    }
                                    if (idx < aggStats.recentWorkouts.lastIndex) {
                                        HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Weekly Progress Tracker (Week 1 to Week 24)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Weekly Check-In & Key Lifts (W1–W24)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items((1..24).toList()) { wk ->
                                    val isSel = selectedWeek == wk
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSel) OgLime else OgSurface2,
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                            selectedWeek = wk
                                            currentLog = repository.getWeeklyLog(wk)
                                        }
                                    ) {
                                        Text(
                                            text = "W$wk",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) LimeOnAccent else OgLabelDim60,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DarkCompactInput("Bodyweight (kg)", currentLog.bodyweight, Modifier.weight(1f)) { currentLog = currentLog.copy(bodyweight = it) }
                                DarkCompactInput("Belly (in)", currentLog.belly, Modifier.weight(1f)) { currentLog = currentLog.copy(belly = it) }
                                DarkCompactInput("Sleep (hr)", currentLog.sleep, Modifier.weight(1f)) { currentLog = currentLog.copy(sleep = it) }
                            }

                            database.trackingLifts.forEach { lift ->
                                val setsList = currentLog.lifts[lift.name] ?: listOf("", "", "", "")
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(lift.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                                        Text("Target: ${lift.target}", fontSize = 11.sp, color = OgLime)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (s in 0..3) {
                                            DarkCompactInput(
                                                label = "S${s + 1}",
                                                value = setsList.getOrElse(s) { "" },
                                                modifier = Modifier.weight(1f)
                                            ) { newVal ->
                                                val updated = setsList.toMutableList()
                                                updated[s] = newVal
                                                val newMap = currentLog.lifts.toMutableMap()
                                                newMap[lift.name] = updated
                                                currentLog = currentLog.copy(lifts = newMap)
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OgLime,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { repository.saveWeeklyLog(selectedWeek, currentLog) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("Save Week $selectedWeek Log", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent)
                                }
                            }
                        }
                    }
                }
            }

            "audit" -> {
                // 0. OVERALL PROGRESS SEEDED CHART + PHOTO CHECK-INS (E4, Section F, H9)
                item {
                    val basePoints = progress?.overallHistory ?: emptyList()
                    val combinedPoints = remember(basePoints, photoCheckIns) {
                        val map = linkedMapOf<String, Int>()
                        basePoints.forEach { map[it.date] = it.percent }
                        photoCheckIns.forEach { map[it.date] = it.overallPercent }
                        map.entries.sortedBy { it.key }.map { it.key to it.value }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Overall Progress Trajectory", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                    Text("Jun 22 (14%) → Dec 13 (50%) • Est. Feb 14: 63–66%", fontSize = 11.sp, color = OgLabelDim60)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = OgLime,
                                    modifier = Modifier.clip(CircleShape).clickable { showCheckInDialog = true }
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.PhotoCamera, null, tint = LimeOnAccent, modifier = Modifier.size(13.dp))
                                        Text("+ Check-In", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent)
                                    }
                                }
                            }

                            // Progress Line Chart Canvas (0% -> 75% scale with 63-66% target band)
                            if (combinedPoints.isNotEmpty()) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(OgSurface2)
                                        .padding(12.dp)
                                ) {
                                    val maxVal = 75f
                                    val w = size.width
                                    val h = size.height
                                    // 63-66% Feb 14 target dashed line
                                    val targetY = h * (1f - (64.5f / maxVal))
                                    drawLine(
                                        color = Color(0xFF4ADE80).copy(alpha = 0.45f),
                                        start = Offset(0f, targetY),
                                        end = Offset(w, targetY),
                                        strokeWidth = 2f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                    )
                                    val path = Path()
                                    combinedPoints.forEachIndexed { idx, (_, pct) ->
                                        val x = if (combinedPoints.size == 1) w / 2f else (idx.toFloat() / (combinedPoints.size - 1)) * w
                                        val y = h * (1f - (pct.toFloat().coerceIn(0f, maxVal) / maxVal))
                                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(path = path, color = Color(0xFFB4F02E), style = Stroke(width = 5f))
                                    combinedPoints.forEachIndexed { idx, (_, pct) ->
                                        val x = if (combinedPoints.size == 1) w / 2f else (idx.toFloat() / (combinedPoints.size - 1)) * w
                                        val y = h * (1f - (pct.toFloat().coerceIn(0f, maxVal) / maxVal))
                                        drawCircle(color = Color(0xFFB4F02E), radius = 8f, center = Offset(x, y))
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    combinedPoints.forEach { (dt, pct) ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("$pct%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLime)
                                            Text(dt.takeLast(5), fontSize = 9.sp, color = OgLabelDim60)
                                        }
                                    }
                                }
                            }

                            // Milestone pills: Jan 10 & Feb 14 (63-66%)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(10.dp), color = OgBlue.copy(alpha = 0.14f), modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Next Check-In #1", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgBlue)
                                        Text("Sun Jan 10, 2027", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(10.dp), color = OgGreen.copy(alpha = 0.14f), modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Mini-Cut Target #2", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgGreen)
                                        Text("Sun Feb 14 (63–66%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                                    }
                                }
                            }

                            if (photoCheckIns.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("CHECK-IN LOGS & PHOTOS (±4 pts accuracy)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                                    photoCheckIns.reversed().take(4).forEach { chk ->
                                        Surface(shape = RoundedCornerShape(10.dp), color = OgSurface2, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("${chk.date} • ${chk.overallPercent}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLime)
                                                    val meta = listOfNotNull(
                                                        chk.weightKg?.let { "${it}kg" },
                                                        chk.waistCm?.let { "${it}cm" },
                                                        if (chk.photoUris.isNotEmpty()) "${chk.photoUris.size} photo(s)" else null
                                                    ).joinToString(" • ")
                                                    if (meta.isNotBlank()) Text(meta, fontSize = 11.sp, color = OgBlue)
                                                }
                                                if (chk.notes.isNotBlank()) Text(chk.notes, fontSize = 11.sp, color = OgLabelDim60)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 0B. MONDAY WEIGH-IN, WAIST TREND & SECTION 6 GATE RULE (E4, H10)
                item {
                    val gateColor = when (gateStatus.state) {
                        GateState.ON_TRACK -> OgGreen
                        GateState.GATE_TRIGGERED -> OgOrange
                        GateState.TOO_FAST -> OgRed
                        GateState.INSUFFICIENT_DATA -> OgBlue
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.MonitorWeight, null, tint = OgLime, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("Monday Weigh-In & Waist Trend", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                        Text("Target: 64–64.5 kg by Feb 14 • Baseline ~66 kg", fontSize = 11.sp, color = OgLabelDim60)
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = OgLime,
                                    modifier = Modifier.clip(CircleShape).clickable { showWeighInDialog = true }
                                ) {
                                    Text("+ Log", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }

                            // 2-week average metrics strip
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(10.dp), color = OgSurface2, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("2-WK AVG WEIGHT", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                                        Text(
                                            text = gateStatus.twoWeekAvgWeightKg?.let { String.format(Locale.US, "%.1f kg", it) } ?: "—",
                                            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OgLime
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(10.dp), color = OgSurface2, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("2-WK AVG WAIST", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                                        Text(
                                            text = gateStatus.twoWeekAvgWaistCm?.let { String.format(Locale.US, "%.1f cm", it) } ?: "—",
                                            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OgBlue
                                        )
                                    }
                                }
                            }

                            // Section 6 & 9.6 Recomposition Decision Banner
                            val recomp = remember(weighIns) { com.suraj.routine.data.PlanEngine.evaluateRecompDecision(weighIns) }
                            val recompCol = when (recomp.status) {
                                "trim" -> OgOrange
                                "add_carbs" -> OgBlue
                                "on_track" -> OgGreen
                                else -> OgLime
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = recompCol.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, recompCol.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("RECOMP: ${recomp.title}", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = recompCol)
                                    Text(recomp.advice, fontSize = 11.sp, color = OgLabel)
                                }
                            }

                            // Weight Chart with 7-day moving average + Waist Chart (Section 5.1)
                            val wPts = weighIns.mapNotNull { it.weightKg?.let { kg -> it.date to kg } }
                            if (wPts.size >= 2) {
                                Text("WEIGHT TREND (solid) & MOVING AVG (dashed)", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                                Canvas(
                                    modifier = Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(10.dp)).background(OgSurface2).padding(10.dp)
                                ) {
                                    val minV = (wPts.minOf { it.second } - 0.5).toFloat()
                                    val maxV = (wPts.maxOf { it.second } + 0.5).toFloat()
                                    val span = (maxV - minV).coerceAtLeast(1f)
                                    val path = Path()
                                    val maPath = Path()
                                    wPts.forEachIndexed { i, (_, kg) ->
                                        val x = (i.toFloat() / (wPts.size - 1)) * size.width
                                        val y = size.height * (1f - ((kg.toFloat() - minV) / span))
                                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        val window = wPts.subList((i - 6).coerceAtLeast(0), i + 1).map { it.second }.average()
                                        val my = size.height * (1f - ((window.toFloat() - minV) / span))
                                        if (i == 0) maPath.moveTo(x, my) else maPath.lineTo(x, my)
                                    }
                                    drawPath(path, OgLime, style = Stroke(width = 4f))
                                    drawPath(maPath, OgBlue, style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)))
                                }
                            }
                            val waistPts = weighIns.mapNotNull { it.waistCm?.let { cm -> it.date to cm } }
                            if (waistPts.size >= 2) {
                                Text("WAIST TREND (CM)", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                                Canvas(
                                    modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(10.dp)).background(OgSurface2).padding(10.dp)
                                ) {
                                    val minV = (waistPts.minOf { it.second } - 0.5).toFloat()
                                    val maxV = (waistPts.maxOf { it.second } + 0.5).toFloat()
                                    val span = (maxV - minV).coerceAtLeast(1f)
                                    val path = Path()
                                    waistPts.forEachIndexed { i, (_, cm) ->
                                        val x = (i.toFloat() / (waistPts.size - 1)) * size.width
                                        val y = size.height * (1f - ((cm.toFloat() - minV) / span))
                                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(path, OgOrange, style = Stroke(width = 4f))
                                }
                            }

                            // Logged Mondays list
                            weighIns.reversed().take(5).forEach { w ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(OgSurface2)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${w.date}: ${w.weightKg?.let { "${it} kg" } ?: "—"} • Waist ${w.waistCm?.let { "${it} cm" } ?: "—"} • Sleep ${w.sleepHours?.let { "${it}h" } ?: "—"}",
                                        fontSize = 11.sp,
                                        color = OgLabel,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (w.date != "2026-12-13") {
                                        IconButton(onClick = { repository.deleteWeighInEntry(w.date) }, modifier = Modifier.size(22.dp)) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OgLabelDim32, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 0C. PER-MUSCLE TABLE (Oct 27 -> Nov 15 -> Dec 13)
                if (!progress?.muscleHistory.isNullOrEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Muscle Audit Table (Oct 27 → Dec 13)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Text("MUSCLE GROUP", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60, modifier = Modifier.weight(1.7f))
                                    Text("OCT 27", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                    Text("NOV 15", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                    Text("DEC 13", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLime, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                }
                                HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
                                progress?.muscleHistory?.forEach { row ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(row.muscle, fontSize = 12.sp, color = OgLabel, modifier = Modifier.weight(1.7f))
                                        Text(row.oct27?.let { "$it%" } ?: "—", fontSize = 11.sp, color = OgLabelDim60, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                        Text(row.nov15?.let { "$it%" } ?: "—", fontSize = 11.sp, color = OgLabelDim60, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                        Text("${row.dec13}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLime, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. TILL-DATE PHYSIQUE AUDIT BARS
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Till-Date Muscle Readiness", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                Text("Day ${aggStats.tillDateDayNumber}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLime)
                            }
                            Text(
                                text = progress?.assessment ?: "",
                                fontSize = 12.sp,
                                color = OgLabelDim60
                            )

                            tillDateAudits.forEach { m ->
                                val barColor = when {
                                    m.tillDatePercent >= 60 -> OgGreen
                                    m.tillDatePercent >= 45 -> OgLime
                                    else -> OgOrange
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(m.muscle, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel, modifier = Modifier.weight(1f))
                                        Text(
                                            text = "${m.tillDatePercent}% (+${m.deltaPercent}% since Dec 13)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                    }
                                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(OgSurface2)) {
                                        Box(modifier = Modifier.fillMaxWidth((m.tillDatePercent / 100f).coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(barColor))
                                    }
                                    Text(m.note, fontSize = 11.sp, color = OgLabelDim60)
                                }
                            }
                        }
                    }
                }

                // 2. ABS SUMMARY (33 sets/wk in V6.2)
                if (progress?.absSummary != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${com.suraj.routine.data.AppVersion.VERSION_LABEL} Ab & Waist Priority", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                    Surface(shape = CircleShape, color = OgLime.copy(alpha = 0.16f)) {
                                        Text("${progress.absSummary.totalSetsPerWeek} sets/wk", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLime, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                                Text(progress.absSummary.sessionsWithAbsFirst, fontSize = 12.sp, color = OgLabelDim60)
                                progress.absSummary.structure.forEach { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(OgSurface2)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(row.day, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLime)
                                            Text(row.exercises, fontSize = 11.sp, color = OgLabelDim60)
                                        }
                                        Text(row.sets, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. TARGET TIMELINE
                if (!progress?.timeline.isNullOrEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = OgLime, modifier = Modifier.size(18.dp))
                                    Text("Milestones & Realistic Dates", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                }
                                progress?.timeline?.forEach { t ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(OgSurface2)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(t.goal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                                        Text("Target: ${t.realistic} (orig ${t.original})", fontSize = 11.sp, color = OgLabelDim60)
                                        Text(t.status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLime)
                                    }
                                }
                            }
                        }
                    }
                }
                // 4. V6.3 ARCHIVED EXERCISES & CHANGE LOG (H1)
                if (database.archivedExercises.isNotEmpty() || database.changeLog.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { showArchivedExercises = !showArchivedExercises }
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Archive, null, tint = OgOrange, modifier = Modifier.size(18.dp))
                                        Text("V6.4 Change Log & Archived (${database.archivedExercises.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                                    }
                                    Text(if (showArchivedExercises) "Hide" else "Show", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLime)
                                }
                                if (showArchivedExercises) {
                                    database.archivedExercises.forEach { arch ->
                                        Surface(shape = RoundedCornerShape(8.dp), color = OgSurface2, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("${arch.name} (${arch.day.replaceFirstChar { it.uppercase() }})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgOrange)
                                                Text(arch.reason, fontSize = 11.sp, color = OgLabelDim60)
                                            }
                                        }
                                    }
                                    database.changeLog.forEach { cg ->
                                        Text("V${cg.version} (${cg.date}): ${cg.entries.joinToString(" • ")}", fontSize = 11.sp, color = OgLabelDim60)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWeighInDialog) {
        MondayWeighInDialog(
            onDismiss = { showWeighInDialog = false },
            onSave = { date, w, waist, sleep ->
                repository.addWeighInEntry(date, w, waist, sleep)
                showWeighInDialog = false
            }
        )
    }

    if (showCheckInDialog) {
        AddPhotoCheckInDialog(
            defaultPercent = aggStats.tillDateOverallPercent,
            onDismiss = { showCheckInDialog = false },
            onSave = { date, pct, w, waist, notes, uris ->
                repository.addPhotoCheckIn(date, pct, w, waist, notes, uris)
                showCheckInDialog = false
            }
        )
    }
}

@Composable
private fun KpiColumn(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = OgLabelDim60)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = accent)
        Text(sub, fontSize = 11.sp, color = OgLabelDim60, maxLines = 1)
    }
}

@Composable
private fun DarkCompactInput(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 10.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = OgLime,
            unfocusedBorderColor = OgRaisedLine,
            focusedLabelColor = OgLime,
            unfocusedLabelColor = OgLabelDim60,
            focusedTextColor = OgLabel,
            unfocusedTextColor = OgLabel
        ),
        modifier = modifier
    )
}

@Composable
private fun MondayWeighInDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double?, Double?, Double?) -> Unit
) {
    var dateStr by remember { mutableStateOf(LocalDate.now().toString()) }
    var weightStr by remember { mutableStateOf("66.0") }
    var waistStr by remember { mutableStateOf("81.0") }
    var sleepStr by remember { mutableStateOf("7.5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OgSurface,
        titleContentColor = OgLabel,
        title = { Text("Monday Morning Weigh-In", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Log before food every Monday AM toward 64–64.5 kg.", fontSize = 12.sp, color = OgLabelDim60)
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("Date (YYYY-MM-DD)", fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OgLime, unfocusedBorderColor = OgRaisedLine, focusedTextColor = OgLabel, unfocusedTextColor = OgLabel)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DarkCompactInput("Weight kg", weightStr, Modifier.weight(1f)) { weightStr = it }
                    DarkCompactInput("Waist cm", waistStr, Modifier.weight(1f)) { waistStr = it }
                    DarkCompactInput("Sleep h", sleepStr, Modifier.weight(1f)) { sleepStr = it }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(dateStr.trim(), weightStr.toDoubleOrNull(), waistStr.toDoubleOrNull(), sleepStr.toDoubleOrNull()) },
                colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
            ) {
                Text("Save Entry", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = OgLabelDim60) }
        }
    )
}

@Composable
private fun AddPhotoCheckInDialog(
    defaultPercent: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int, Double?, Double?, String, List<String>) -> Unit
) {
    val context = LocalContext.current
    var dateStr by remember { mutableStateOf(LocalDate.now().toString()) }
    var pctStr by remember { mutableStateOf(defaultPercent.toString()) }
    var weightStr by remember { mutableStateOf("") }
    var waistStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<List<String>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        selectedUris = uris.map { it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OgSurface,
        titleContentColor = OgLabel,
        title = { Text("Add Progress Check-In", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Attach relaxed front, side, back, stretched back & flexed biceps photos.", fontSize = 11.sp, color = OgLabelDim60)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("Date", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OgLime, unfocusedBorderColor = OgRaisedLine, focusedTextColor = OgLabel, unfocusedTextColor = OgLabel)
                    )
                    DarkCompactInput("Overall %", pctStr, Modifier.weight(1f)) { pctStr = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DarkCompactInput("Weight kg", weightStr, Modifier.weight(1f)) { weightStr = it }
                    DarkCompactInput("Waist cm", waistStr, Modifier.weight(1f)) { waistStr = it }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Check-in Notes", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OgLime, unfocusedBorderColor = OgRaisedLine, focusedTextColor = OgLabel, unfocusedTextColor = OgLabel)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = OgSurface2,
                    border = BorderStroke(1.dp, OgBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { photoPicker.launch("image/*") }
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PhotoCamera, null, tint = OgBlue, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (selectedUris.isEmpty()) "Attach Check-In Photos (Gallery)" else "${selectedUris.size} photo(s) attached",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OgBlue
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        dateStr.trim(),
                        pctStr.toIntOrNull() ?: defaultPercent,
                        weightStr.toDoubleOrNull(),
                        waistStr.toDoubleOrNull(),
                        notes.trim(),
                        selectedUris
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent)
            ) {
                Text("Save Check-In", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = OgLabelDim60) }
        }
    )
}
