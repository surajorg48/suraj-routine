package com.suraj.routine.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.suraj.routine.data.MuscleEngine
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.data.WorkoutExercise
import com.suraj.routine.service.TimerManager
import com.suraj.routine.ui.components.ExerciseTempoDialog
import com.suraj.routine.ui.components.MiniBodyMap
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
import com.suraj.routine.ui.theme.OgSurface3
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    repository: RoutineRepository,
    selectedDay: String,
    onSelectDay: (String) -> Unit,
    onStartRestTimer: (Int, String) -> Unit,
    onOpenWarmup: () -> Unit
) {
    val context = LocalContext.current
    val workout = repository.getDayWorkout(selectedDay)
    val selectedDate by repository.selectedDate.collectAsState()
    val completedSets by repository.completedSets.collectAsState()
    val gymSessionTime by repository.gymSessionTime.collectAsState()
    val appSettings by repository.appSettings.collectAsState()
    val cardioDone by repository.cardioDone.collectAsState()

    var showWeightSettingsDialog by remember { mutableStateOf(false) }
    var showExitSummaryDialog by remember { mutableStateOf(false) }
    var showShareCardDialog by remember { mutableStateOf(false) }
    var activeTempoExercise by remember { mutableStateOf<WorkoutExercise?>(null) }
    var lastExitSummary by remember { mutableStateOf<RoutineRepository.GymSessionTime?>(null) }
    var weightStepDelta by remember(appSettings.defaultWeightStep) { mutableFloatStateOf(appSettings.defaultWeightStep) }
    var focusedExerciseIndex by remember(selectedDay) { mutableIntStateOf(0) }
    var showAllExercises by remember(appSettings.defaultListView) { mutableStateOf(appSettings.defaultListView) }
    var shortOnTimeOnly by remember(appSettings.shortOnTimeMode) { mutableStateOf(appSettings.shortOnTimeMode) }
    val coroutineScope = rememberCoroutineScope()

    // Fix List #6: derive weekday-matched banner date so previewing Monday while today is Wednesday shows Monday's banner & deload!
    val bannerDate = remember(selectedDate, selectedDay) {
        val targetDow = when (selectedDay.lowercase()) {
            "monday" -> java.time.DayOfWeek.MONDAY
            "tuesday" -> java.time.DayOfWeek.TUESDAY
            "wednesday" -> java.time.DayOfWeek.WEDNESDAY
            "thursday" -> java.time.DayOfWeek.THURSDAY
            "friday" -> java.time.DayOfWeek.FRIDAY
            "saturday" -> java.time.DayOfWeek.SATURDAY
            "sunday" -> java.time.DayOfWeek.SUNDAY
            else -> selectedDate.dayOfWeek
        }
        selectedDate.with(targetDow)
    }
    val deloadState = remember(bannerDate, appSettings.forceDeloadMode, appSettings.deloadAnchor) {
        repository.getDeloadState(bannerDate)
    }
    val phaseHere = remember(bannerDate, deloadState.isDeloadActive) {
        com.suraj.routine.data.PlanEngine.getPhaseForDate(bannerDate, deloadState.isDeloadActive)
    }

    val daysOrder = listOf(
        "monday" to "Mo",
        "tuesday" to "Tu",
        "wednesday" to "We",
        "thursday" to "Th",
        "friday" to "Fr",
        "saturday" to "Sa",
        "sunday" to "Su"
    )

    val isToday = selectedDate == LocalDate.now()
    val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

    val totalSets = remember(workout) { workout?.exercises?.sumOf { it.workingSets.size } ?: 0 }
    val doneSets = remember(workout, completedSets) {
        if (workout == null) 0 else workout.exercises.sumOf { ex ->
            ex.workingSets.count { s -> completedSets.contains("${workout.id}_${ex.id}_${s.set}") }
        }
    }
    val progressRatio = if (totalSets > 0) (doneSets.toFloat() / totalSets.toFloat()).coerceIn(0f, 1f) else 0f
    val animProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "workoutProgress"
    )
    val sessionVolumeKg = remember(selectedDate, completedSets) {
        repository.getDayVolumeKg(selectedDate)
    }

    // Auto-pop WorkoutCompleteDialog if this session was auto-ended due to inactivity while closed (Section 8.1)
    LaunchedEffect(selectedDate) {
        val autoEnded = repository.checkAndAutoEndIfInactive(selectedDate)
        if (autoEnded != null) {
            lastExitSummary = autoEnded
            showExitSummaryDialog = true
        }
    }

    // Apply V6.4 Saturday Leg Add-on (user toggle OR auto-enabled by leg make-up), Heavy Phase overrides (Dec 28–Jan 31),
    // Deload isolation -1 set (Section 6.2), and Short-on-Time P1+P2 filter (Section 9.1 #3).
    val makeupSatLeg = remember(selectedDate, completedSets, appSettings.allowSundayMakeup) {
        selectedDay == "saturday" && repository.getMakeupProposal(selectedDate).enableSaturdayLegAddon
    }
    val exercises = remember(workout, selectedDay, appSettings.saturdayLegAddonEnabled, makeupSatLeg, shortOnTimeOnly, phaseHere, deloadState.isDeloadActive) {
        val raw = workout?.exercises ?: emptyList()
        val withAddon = if (selectedDay == "saturday" && (appSettings.saturdayLegAddonEnabled || makeupSatLeg)) {
            raw + (repository.database.saturdayLegAddon?.exercises ?: emptyList())
        } else raw
        val filtered = if (shortOnTimeOnly) withAddon.filter { !it.priority.equals("P3", true) } else withAddon
        filtered.map { ex ->
            when {
                !deloadState.isDeloadActive && phaseHere == com.suraj.routine.data.PlanEngine.TrainingPhase.HEAVY && ex.heavyPhase != null -> {
                    val hp = ex.heavyPhase
                    ex.copy(
                        setsReps = hp.setsReps.ifBlank { ex.setsReps },
                        rir = hp.rir.ifBlank { ex.rir },
                        rest = hp.rest.ifBlank { ex.rest },
                        restSeconds = if (hp.restSeconds > 0) hp.restSeconds else ex.restSeconds,
                        workingSets = ex.workingSets.map { ws ->
                            ws.copy(
                                defaultWeight = hp.defaultWeight.ifBlank { ws.defaultWeight },
                                defaultReps = hp.defaultReps.ifBlank { ws.defaultReps },
                                target = hp.defaultReps.ifBlank { ws.target }
                            )
                        }
                    )
                }
                deloadState.isDeloadActive && com.suraj.routine.data.PlanEngine.isIsolationExercise(ex) && ex.workingSets.size >= 3 -> {
                    ex.copy(
                        workingSets = ex.workingSets.dropLast(1),
                        rir = "4+"
                    )
                }
                deloadState.isDeloadActive -> ex.copy(rir = "4+")
                else -> ex
            }
        }
    }
    val safeFocusIdx = focusedExerciseIndex.coerceIn(0, (exercises.size - 1).coerceAtLeast(0))
    val activeExercise = exercises.getOrNull(safeFocusIdx)

    // Keep live lockscreen notification synced when sets are checked in this workout
    LaunchedEffect(doneSets, safeFocusIdx, selectedDay, appSettings.liveNotificationCard) {
        if (appSettings.liveNotificationCard && workout != null && doneSets > 0 && doneSets < totalSets && !gymSessionTime.isCompleted) {
            val ex = activeExercise ?: workout.exercises.firstOrNull()
            if (ex != null) {
                val firstSet = ex.workingSets.firstOrNull()
                val summary = if (firstSet != null) "${firstSet.defaultWeight} x ${firstSet.defaultReps}" else ex.setsReps
                TimerManager.postWorkoutCardNotification(
                    context = context,
                    dayTitle = workout.sessionName.ifBlank { workout.title },
                    exerciseName = ex.name,
                    setSummary = summary,
                    completedSets = doneSets,
                    totalSets = totalSets
                )
            }
        } else {
            TimerManager.dismissWorkoutCardNotification(context)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        // 1. Top openGym Action Bar: Date, WarmUp, Progression (+2.5kg), List/Focus Toggle, Finish
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Event,
                        contentDescription = null,
                        tint = if (isToday) OgLime else OgOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isToday) "Today" else selectedDate.format(dateFormatter),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OgLabel
                    )
                    if (!isToday) {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface2,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    repository.setSelectedDate(LocalDate.now())
                                    onSelectDay(repository.getTodayDayKey())
                                }
                        ) {
                            Text(
                                text = "Today",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = OgLime,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedDay != "sunday" && exercises.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onOpenWarmup() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "WarmUp",
                                    tint = OgOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Prep",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OgLabel
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showWeightSettingsDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = "Progression",
                                    tint = OgLime,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "+kg",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OgLime
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = OgLime,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val result = repository.recordGymOutTime(selectedDate)
                                    lastExitSummary = result
                                    TimerManager.dismissWorkoutCardNotification(context)
                                    showExitSummaryDialog = true
                                }
                        ) {
                            Text(
                                text = "Finish",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = LimeOnAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Day Selector Pills (Mo..Su)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(daysOrder) { _, (dayKey, shortName) ->
                    val isSelected = selectedDay.equals(dayKey, ignoreCase = true)
                    val isSunday = dayKey == "sunday"
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isSelected -> OgLime
                            isSunday -> OgSurface
                            else -> OgSurface
                        },
                        border = BorderStroke(1.dp, if (isSelected) OgLime else OgRaisedLine),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectDay(dayKey) }
                    ) {
                        Text(
                            text = shortName,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = when {
                                isSelected -> LimeOnAccent
                                isSunday -> OgGreen
                                else -> OgLabelDim60
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // 3. Gym Session Telemetry + Electric Lime Progress Strip
        item {
            GymSessionTopBar(
                inTime = gymSessionTime.inTime,
                outTime = gymSessionTime.outTime,
                durationMinutes = gymSessionTime.totalMinutes,
                isCompleted = gymSessionTime.isCompleted,
                doneSets = doneSets,
                totalSets = totalSets,
                volumeKg = sessionVolumeKg,
                progressFraction = animProgress
            )
        }

        if (deloadState.isDeloadActive && selectedDay != "sunday") {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OgOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, OgOrange.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "DELOAD WEEK (${deloadState.activeRangeLabel}) • -40% WEIGHTS APPLIED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = OgOrange
                        )
                        Text(
                            text = "Weights −40%, warm-ups scaled, isolation ≥3 sets −1, RIR 4+, pull-ups reps −40%. Skip pre-workout.",
                            fontSize = 11.sp,
                            color = OgLabelDim60
                        )
                    }
                }
            }
        }

        // Phase 3 Heavy badge (Dec 28 - Jan 31)
        if (!deloadState.isDeloadActive && phaseHere == com.suraj.routine.data.PlanEngine.TrainingPhase.HEAVY && selectedDay != "sunday") {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OgLime.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, OgLime.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${com.suraj.routine.data.PlanEngine.getPhaseLabel(phaseHere)} • Main compounds 4×6 @ RIR 1–2, 3 min rest",
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLime,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Pre-workout rule reminder pill strictly evaluated from bannerDate (Fix List #6)
        if (selectedDay != "sunday" && workout != null) {
            item {
                val preStatus = remember(bannerDate, workout, appSettings.notifGymTime, appSettings.forceDeloadMode, appSettings.deloadAnchor) {
                    repository.getPreWorkoutStatus(bannerDate, workout)
                }
                val bannerColor = if (preStatus.shouldTake) OgLime else OgBlue
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bannerColor.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "PRE-WORKOUT: ${preStatus.label}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = bannerColor
                        )
                        Text(
                            text = preStatus.note,
                            fontSize = 10.sp,
                            color = OgLabelDim60
                        )
                    }
                }
            }
        }

        if (selectedDay == "sunday" || workout == null || exercises.isEmpty()) {
            item { SundayRestCard() }
        } else {
            // 4. Workout Title + Focus/All Switcher + Exercise Numbered Circles + MiniBodyMap
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = workout.sessionName.ifBlank { workout.title },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = OgLabel,
                                maxLines = 1
                            )
                            Text(
                                text = "${workout.primaryFocus} • ${workout.duration}",
                                fontSize = 12.sp,
                                color = OgLabelDim60,
                                maxLines = 1
                            )
                        }

                        // Short-on-Time (P1+P2) toggle + Focus/All switcher
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (shortOnTimeOnly) OgOrange.copy(alpha = 0.22f) else OgSurface,
                                border = BorderStroke(1.dp, if (shortOnTimeOnly) OgOrange else OgRaisedLine),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { shortOnTimeOnly = !shortOnTimeOnly }
                            ) {
                                Text(
                                    text = if (shortOnTimeOnly) "P1+P2" else "Short",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (shortOnTimeOnly) OgOrange else OgLabelDim60,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OgSurface,
                                border = BorderStroke(1.dp, OgRaisedLine),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAllExercises = !showAllExercises }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showAllExercises) Icons.Rounded.ViewStream else Icons.Rounded.ViewList,
                                        contentDescription = null,
                                        tint = OgLime,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (showAllExercises) "Focus" else "All (${exercises.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OgLabel
                                    )
                                }
                            }
                        }
                    }

                    // openGym numbered exercise pills + MiniBodyMap for active exercise
                    val focusedLoad = remember(workout.id, activeExercise?.id, showAllExercises) {
                        if (showAllExercises || activeExercise == null) {
                            MuscleEngine.loadOfDay(workout)
                        } else {
                            MuscleEngine.loadOfDay(workout, onlyExerciseId = activeExercise.id)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                itemsIndexed(exercises) { idx, ex ->
                                    val exAllDone = ex.workingSets.isNotEmpty() &&
                                        ex.workingSets.all { s -> completedSets.contains("${workout.id}_${ex.id}_${s.set}") }
                                    val isCurrent = !showAllExercises && idx == safeFocusIdx
                                    Surface(
                                        shape = CircleShape,
                                        color = when {
                                            exAllDone -> OgGreen
                                            isCurrent -> OgLime
                                            else -> OgSurface2
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                focusedExerciseIndex = idx
                                                showAllExercises = false
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (exAllDone && !isCurrent) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = LimeOnAccent,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = "${idx + 1}",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = when {
                                                        isCurrent || exAllDone -> LimeOnAccent
                                                        else -> OgLabelDim60
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            MiniBodyMap(
                                load = focusedLoad,
                                accentColor = OgLime,
                                height = 44.dp
                            )
                        }
                    }
                }
            }

            if (showAllExercises) {
                itemsIndexed(exercises) { idx, ex ->
                    OpenGymExerciseCard(
                        repository = repository,
                        selectedDate = selectedDate,
                        dayId = workout.id,
                        index = idx + 1,
                        exercise = ex,
                        completedSets = completedSets,
                        weightStepDelta = weightStepDelta,
                        isDeloadActive = deloadState.isDeloadActive,
                        onStartRestTimer = { onStartRestTimer(ex.restSeconds, ex.name) },
                        onStartCustomTimer = { secs, lbl -> onStartRestTimer(secs, lbl) },
                        onTempoClick = { activeTempoExercise = ex },
                        onAllSetsCompleted = {}
                    )
                }
            } else if (activeExercise != null) {
                item {
                    OpenGymExerciseCard(
                        repository = repository,
                        selectedDate = selectedDate,
                        dayId = workout.id,
                        index = safeFocusIdx + 1,
                        exercise = activeExercise,
                        completedSets = completedSets,
                        weightStepDelta = weightStepDelta,
                        isDeloadActive = deloadState.isDeloadActive,
                        onStartRestTimer = { onStartRestTimer(activeExercise.restSeconds, activeExercise.name) },
                        onStartCustomTimer = { secs, lbl -> onStartRestTimer(secs, lbl) },
                        onTempoClick = { activeTempoExercise = activeExercise },
                        onAllSetsCompleted = {
                            if (appSettings.autoAdvanceExercise && safeFocusIdx < exercises.lastIndex) {
                                coroutineScope.launch {
                                    delay(300L)
                                    focusedExerciseIndex = (safeFocusIdx + 1).coerceAtMost(exercises.lastIndex)
                                }
                            }
                        }
                    )
                }

                // Focus Mode Prev / Next Navigation Row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hasPrev = safeFocusIdx > 0
                        val hasNext = safeFocusIdx < exercises.lastIndex

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (hasPrev) OgSurface else OgBgBlack,
                            border = BorderStroke(1.dp, if (hasPrev) OgRaisedLine else Color.Transparent),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = hasPrev) { focusedExerciseIndex = safeFocusIdx - 1 }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = null,
                                    tint = if (hasPrev) OgLabel else OgLabelDim32,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Previous",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasPrev) OgLabel else OgLabelDim32
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (hasNext) OgSurface2 else OgSurface,
                            border = BorderStroke(1.dp, OgRaisedLine),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = hasNext) { focusedExerciseIndex = safeFocusIdx + 1 }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (hasNext) "Next Exercise" else "Last Exercise",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasNext) OgLime else OgLabelDim60
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (hasNext) OgLime else OgLabelDim32,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Finisher & Cardio Cards
            if (workout.finisher != null) {
                item {
                    val f = workout.finisher
                    AuxiliaryCard(
                        icon = Icons.Rounded.Bolt,
                        badge = "FINISHER",
                        badgeColor = OgLime,
                        title = f.name,
                        subtitle = "${f.setsReps} • ${f.weight} • Rest ${f.rest}",
                        note = f.note,
                        url = f.youtubeUrl,
                        onStartTimer = { onStartRestTimer(f.restSeconds, f.name) }
                    )
                }
            }

            if (workout.cardio != null) {
                item {
                    val c = workout.cardio
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (cardioDone) OgGreen.copy(alpha = 0.12f) else OgSurface,
                        border = BorderStroke(1.dp, if (cardioDone) OgGreen.copy(alpha = 0.5f) else OgRaisedLine),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { repository.toggleCardioCompleted(selectedDate) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OgBlue.copy(alpha = 0.16f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.DirectionsRun, null, tint = OgBlue, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "CARDIO CHECKLIST • ${c.duration.uppercase()}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (cardioDone) OgGreen else OgBlue
                                )
                                Text(
                                    text = c.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OgLabel
                                )
                                Text(
                                    text = "${c.timing} • ${c.intensity}" + if (c.note.isNotBlank()) "\n${c.note}" else "",
                                    fontSize = 11.sp,
                                    color = OgLabelDim60
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (cardioDone) OgGreen else OgSurface2),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Cardio Done",
                                    tint = if (cardioDone) LimeOnAccent else OgLabelDim32,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Exit Gym & Capture Out-Time Card
            item {
                ExitGymBottomSection(
                    inTime = gymSessionTime.inTime,
                    outTime = gymSessionTime.outTime,
                    durationMinutes = gymSessionTime.totalMinutes,
                    isCompleted = gymSessionTime.isCompleted,
                    onExitGym = {
                        val result = repository.recordGymOutTime(selectedDate)
                        lastExitSummary = result
                        TimerManager.dismissWorkoutCardNotification(context)
                        com.suraj.routine.service.ReminderScheduler.cancelAutoEndCheck(context)
                        repository.createAutoLocalBackup("post-workout")
                        showExitSummaryDialog = true
                    }
                )
            }
        }
    }

    if (showWeightSettingsDialog && workout != null) {
        WeightSettingsDialog(
            currentStepDelta = weightStepDelta,
            onStepChange = { weightStepDelta = it },
            onBumpAllSets = { delta ->
                repository.bumpAllWeightsForDay(selectedDate, workout.id, delta)
            },
            onDismiss = { showWeightSettingsDialog = false }
        )
    }

    if (showExitSummaryDialog && lastExitSummary != null) {
        val prsHit = remember(selectedDate, doneSets) { repository.detectPrsForDate(selectedDate) }
        val isAuto = remember(selectedDate) { repository.getSessionEndReason(selectedDate) == "auto_inactivity" }
        com.suraj.routine.ui.components.WorkoutCompleteDialog(
            repository = repository,
            date = selectedDate,
            workoutTitle = workout?.sessionName ?: workout?.title ?: selectedDay,
            durationMin = lastExitSummary?.totalMinutes ?: 0,
            volumeKg = sessionVolumeKg,
            setsDone = doneSets,
            endTime = lastExitSummary?.outTime,
            isAutoEnded = isAuto,
            prsHit = prsHit,
            onReopen = {
                repository.reopenWorkoutSession(selectedDate)
                showExitSummaryDialog = false
            },
            onShare = {
                showExitSummaryDialog = false
                showShareCardDialog = true
            },
            onDismiss = { showExitSummaryDialog = false }
        )
    }

    if (showShareCardDialog) {
        val prsHit = remember(selectedDate, doneSets) { repository.detectPrsForDate(selectedDate) }
        val liftLines = remember(workout, completedSets) {
            workout?.exercises?.mapNotNull { ex ->
                val doneWs = ex.workingSets.filter { completedSets.contains("${workout.id}_${ex.id}_${it.set}") }
                if (doneWs.isEmpty()) null else "${ex.name.substringBefore(" (")}: ${doneWs.size}/${ex.workingSets.size} sets"
            } ?: emptyList()
        }
        com.suraj.routine.ui.components.ShareWorkoutCardDialog(
            workoutTitle = workout?.sessionName ?: workout?.title ?: selectedDay,
            date = selectedDate,
            durationMin = lastExitSummary?.totalMinutes ?: gymSessionTime.totalMinutes ?: 0,
            volumeKg = sessionVolumeKg,
            setsDone = doneSets,
            prsHit = prsHit,
            liftLines = liftLines,
            onDismiss = { showShareCardDialog = false }
        )
    }

    if (activeTempoExercise != null) {
        ExerciseTempoDialog(
            exercise = activeTempoExercise!!,
            onDismiss = { activeTempoExercise = null }
        )
    }
}

@Composable
fun GymSessionTopBar(
    inTime: String?,
    outTime: String?,
    durationMinutes: Int?,
    isCompleted: Boolean,
    doneSets: Int,
    totalSets: Int,
    volumeKg: Double,
    progressFraction: Float
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, OgRaisedLine)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            text = if (inTime != null) "IN $inTime" else "READY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (inTime != null) OgLime else OgLabelDim60
                        )
                        Text(
                            text = when {
                                isCompleted && durationMinutes != null -> "${durationMinutes}m spent"
                                inTime != null && outTime != null -> "$outTime"
                                inTime != null -> "Session active"
                                else -> "Tick 1st set to clock in"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OgLabel
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("VOLUME", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                        Text(
                            text = "${volumeKg.toInt()} kg",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = OgLabel
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("SETS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                        Text(
                            text = "$doneSets/$totalSets",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (doneSets >= totalSets && totalSets > 0) OgGreen else OgLime
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(OgSurface2)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(3.dp)
                        .background(if (progressFraction >= 1f) OgGreen else OgLime)
                )
            }
        }
    }
}

@Composable
fun SundayRestCard() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(18.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, OgRaisedLine)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(OgGreen.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Weekend,
                    contentDescription = "Rest Day",
                    tint = OgGreen,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Sunday — Complete Rest",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = OgLabel
            )
            Text(
                text = "Fibers rebuild today. Complete 5-min morning hip flexor & shoulder mobility, hit 130g+ protein, walk outdoors, and get 8 hours of sleep.",
                fontSize = 13.sp,
                color = OgLabelDim60,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpenGymExerciseCard(
    repository: RoutineRepository,
    selectedDate: LocalDate,
    dayId: String,
    index: Int,
    exercise: WorkoutExercise,
    completedSets: Set<String>,
    weightStepDelta: Float,
    isDeloadActive: Boolean = false,
    onStartRestTimer: () -> Unit,
    onStartCustomTimer: (Int, String) -> Unit = { _, _ -> },
    onTempoClick: () -> Unit = {},
    onAllSetsCompleted: () -> Unit = {}
) {
    val context = LocalContext.current
    val appSettings by repository.appSettings.collectAsState()
    var showCues by remember(exercise.id, appSettings.expandCuesDefault) { mutableStateOf(appSettings.expandCuesDefault) }

    val doneCount = exercise.workingSets.count { s ->
        completedSets.contains("${dayId}_${exercise.id}_${s.set}")
    }
    val allDone = exercise.workingSets.isNotEmpty() && doneCount == exercise.workingSets.size

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, if (allDone) OgGreen.copy(alpha = 0.45f) else OgRaisedLine)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Exercise Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EXERCISE $index • ${exercise.muscleGroup.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (allDone) OgGreen else OgLime
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = OgLabel
                        )
                    }

                    if (exercise.youtubeUrl.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface2,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(exercise.youtubeUrl)))
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Form", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OgLime)
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Video",
                                    tint = OgLime,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                // Compact metadata chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaTagChip(exercise.setsReps, OgLime)
                    val pColor = when (exercise.priority.uppercase()) {
                        "P1" -> OgLime
                        "P2" -> OgBlue
                        else -> OgLabelDim60
                    }
                    MetaTagChip(exercise.priority.uppercase(), pColor)
                    MetaTagChip("Rest ${exercise.rest}", OgBlue)
                    if (exercise.rir.isNotEmpty()) MetaTagChip("RIR ${exercise.rir}", OgOrange)
                    if (exercise.dropSetNote.isNotBlank()) MetaTagChip("DROP SET", OgOrange)
                    if (exercise.restPauseNote.isNotBlank()) MetaTagChip("REST-PAUSE", OgOrange)
                    if (exercise.tempo.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = OgLime.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, OgLime.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onTempoClick() }
                        ) {
                            Text(
                                text = "Tempo ${exercise.tempo} ⓘ",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = OgLime,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Drop-set or Rest-pause instruction note
                if (exercise.dropSetNote.isNotBlank() || exercise.restPauseNote.isNotBlank()) {
                    Text(
                        text = exercise.dropSetNote.ifBlank { exercise.restPauseNote },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OgOrange
                    )
                }

                // E3 Progression Suggestion (Move up / Step back / Deload)
                val suggestion = remember(selectedDate, dayId, exercise.id, completedSets, isDeloadActive) {
                    repository.getProgressionSuggestion(selectedDate, dayId, exercise)
                }
                if (suggestion != null) {
                    val sugColor = when (suggestion.type) {
                        com.suraj.routine.data.ProgressionType.MOVE_UP -> OgLime
                        com.suraj.routine.data.ProgressionType.STEP_BACK -> OgOrange
                        com.suraj.routine.data.ProgressionType.DELOAD -> OgBlue
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = sugColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, sugColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = suggestion.message,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = sugColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // Section 6.2 Deload Pull-up / Chin-up advice
                if (isDeloadActive && com.suraj.routine.data.PlanEngine.isPullupOrChinup(exercise)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OgOrange.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, OgOrange.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = com.suraj.routine.data.PlanEngine.deloadPullupInstruction(appSettings.pullupDeloadMethod),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OgOrange,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Section 11 & 6.2 Clean Warm-Up Rows (one clean row per set, no duplicate "(90s) (90s)" — Fix List #7)
                val effectiveBaseW = exercise.workingSets.firstOrNull()?.defaultWeight?.let {
                    repository.getEffectiveDefaultWeight(selectedDate, it).filter { ch -> ch.isDigit() || ch == '.' }.toDoubleOrNull()
                } ?: 0.0
                val displayWarmups = remember(exercise.id, isDeloadActive, effectiveBaseW) {
                    if (isDeloadActive && effectiveBaseW > 0.0) {
                        com.suraj.routine.data.PlanEngine.scaleWarmupSets(
                            workingWeightKg = effectiveBaseW,
                            isBarbell = com.suraj.routine.data.PlanEngine.isBarbellExercise(exercise),
                            isDumbbell = com.suraj.routine.data.PlanEngine.isDumbbellExercise(exercise),
                            isCompound = !com.suraj.routine.data.PlanEngine.isIsolationExercise(exercise)
                        )
                    } else {
                        exercise.warmupTimers
                    }
                }

                if (displayWarmups.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isDeloadActive) "DELOAD WARM-UP SETS (scaled to ${com.suraj.routine.data.PlanEngine.formatWeight(effectiveBaseW)} kg)" else "WARM-UP SETS",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = OgLabelDim60
                        )
                        displayWarmups.forEachIndexed { wIdx, wu ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(OgSurface2)
                                    .clickable {
                                        onStartCustomTimer(wu.restSeconds, "${exercise.name} • W${wIdx + 1}")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "W${wIdx + 1} · ${wu.label}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OgLabel
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Timer, null, tint = OgBlue, modifier = Modifier.size(12.dp))
                                    Text("rest ${wu.restSeconds} s", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgBlue)
                                }
                            }
                        }
                        if (exercise.preWorkRestHint.isNotBlank()) {
                            Text(exercise.preWorkRestHint, fontSize = 10.sp, color = OgLabelDim60)
                        }
                    }
                }

                // Barbell Plate Math helper (OpenGym port — Section 8.4)
                if (com.suraj.routine.data.PlanEngine.isBarbellExercise(exercise) && effectiveBaseW > 20.0) {
                    val platesList = remember(appSettings.barbellPlatesCsv) {
                        appSettings.barbellPlatesCsv.split(",").mapNotNull { it.trim().toDoubleOrNull() }
                    }
                    val perSide = com.suraj.routine.data.PlanEngine.calculatePlatesPerSide(effectiveBaseW, 20.0, platesList)
                    if (perSide.isNotEmpty()) {
                        Text(
                            text = "Plates/side (20 kg bar): ${perSide.joinToString(" + ") { com.suraj.routine.data.PlanEngine.formatWeight(it) }} kg",
                            fontSize = 10.sp,
                            color = OgBlue
                        )
                    }
                }
            }

            HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)

            // Column Header for openGym Set Table
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SET", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim32, modifier = Modifier.width(28.dp))
                Text("WEIGHT (KG)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim32, modifier = Modifier.weight(1.15f), textAlign = TextAlign.Center)
                Text("REPS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim32, modifier = Modifier.weight(0.75f), textAlign = TextAlign.Center)
                Text("RIR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim32, modifier = Modifier.width(38.dp), textAlign = TextAlign.Center)
                Text("DONE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OgLabelDim32, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
            }

            // Working Sets Rows (zero unnecessary gaps, clean hairline separators)
            exercise.workingSets.forEachIndexed { sIdx, workingSet ->
                val isDone = completedSets.contains("${dayId}_${exercise.id}_${workingSet.set}")
                val (savedW, savedR) = remember(selectedDate, dayId, exercise.id, workingSet.set, completedSets) {
                    repository.getCustomSetData(selectedDate, dayId, exercise.id, workingSet.set)
                }
                val savedRir = remember(selectedDate, dayId, exercise.id, workingSet.set, completedSets) {
                    repository.getCustomSetRir(selectedDate, dayId, exercise.id, workingSet.set)
                }
                val resolvedBaseWeight = remember(selectedDate, dayId, exercise.id, workingSet.set) {
                    repository.getResolvedDefaultWeight(selectedDate, dayId, exercise, sIdx)
                }
                val defaultWeightForDay = remember(selectedDate, resolvedBaseWeight, isDeloadActive) {
                    repository.getEffectiveDefaultWeight(selectedDate, resolvedBaseWeight)
                }
                var weightText by remember(selectedDate, dayId, exercise.id, workingSet.set, savedW, defaultWeightForDay) {
                    mutableStateOf(savedW.ifBlank { defaultWeightForDay })
                }
                var repsText by remember(selectedDate, dayId, exercise.id, workingSet.set, savedR) {
                    mutableStateOf(savedR.ifBlank { workingSet.defaultReps.ifBlank { workingSet.target } })
                }
                var rirText by remember(selectedDate, dayId, exercise.id, workingSet.set, savedRir) {
                    mutableStateOf(savedRir)
                }

                val rowBg by animateColorAsState(
                    targetValue = if (isDone) OgGreen.copy(alpha = 0.08f) else Color.Transparent,
                    label = "setRowBg"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Set Index Pill
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (isDone) OgGreen.copy(alpha = 0.2f) else OgSurface2),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${workingSet.set}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDone) OgGreen else OgLabel
                        )
                    }

                    // Weight Stepper Pill: [ - | weight | + ]
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OgSurface2,
                        modifier = Modifier.weight(1.25f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(OgSurface3)
                                    .clickable {
                                        val next = repository.adjustSetWeight(
                                            selectedDate, dayId, exercise.id, workingSet.set,
                                            -weightStepDelta, resolvedBaseWeight
                                        )
                                        weightText = next
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "-kg", tint = OgLabel, modifier = Modifier.size(14.dp))
                            }

                            BasicTextField(
                                value = weightText,
                                onValueChange = {
                                    weightText = it
                                    repository.saveCustomSetData(selectedDate, dayId, exercise.id, workingSet.set, it, repsText)
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = if (isDone) OgGreen else OgLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(OgLime),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(OgSurface3)
                                    .clickable {
                                        val next = repository.adjustSetWeight(
                                            selectedDate, dayId, exercise.id, workingSet.set,
                                            weightStepDelta, resolvedBaseWeight
                                        )
                                        weightText = next
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "+kg", tint = OgLime, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    // Reps Field
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OgSurface2,
                        modifier = Modifier.weight(0.75f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp)
                        ) {
                            BasicTextField(
                                value = repsText,
                                onValueChange = {
                                    repsText = it
                                    repository.saveCustomSetData(selectedDate, dayId, exercise.id, workingSet.set, weightText, it, rirText)
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = if (isDone) OgGreen else OgLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(OgLime),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Quick RIR selector chip (cycles blank -> 2 -> 1 -> 0 -> 3 -> blank)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (rirText.isNotBlank()) OgOrange.copy(alpha = 0.16f) else OgSurface2,
                        border = BorderStroke(0.8.dp, if (rirText.isNotBlank()) OgOrange.copy(alpha = 0.45f) else OgRaisedLine),
                        modifier = Modifier
                            .width(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val nextRir = when (rirText) {
                                    "" -> "2"
                                    "2" -> "1"
                                    "1" -> "0"
                                    "0" -> "3"
                                    else -> ""
                                }
                                rirText = nextRir
                                repository.saveCustomSetRir(selectedDate, dayId, exercise.id, workingSet.set, nextRir)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = rirText.ifBlank { "—" },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (rirText.isNotBlank()) OgOrange else OgLabelDim60
                            )
                        }
                    }

                    // Green Check Circle
                    Box(
                        modifier = Modifier
                            .width(38.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isDone) OgGreen else OgSurface2)
                                .clickable {
                                    repository.saveCustomSetData(
                                        selectedDate, dayId, exercise.id, workingSet.set, weightText, repsText, rirText
                                    )
                                    val wasDone = repository.isSetCompleted(selectedDate, dayId, exercise.id, workingSet.set)
                                    repository.toggleSetCompletion(selectedDate, dayId, exercise.id, workingSet.set)
                                    repository.recordWorkoutActivity(selectedDate, exercise.restSeconds)
                                    com.suraj.routine.service.ReminderScheduler.scheduleAutoEndCheck(
                                        context,
                                        System.currentTimeMillis() + appSettings.autoEndThresholdMin.coerceIn(15, 180) * 60_000L
                                    )
                                    if (!wasDone) {
                                        if (appSettings.soundSetDoneEnabled) {
                                            runCatching {
                                                val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 55)
                                                tg.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 70)
                                            }
                                        }
                                        if (appSettings.autoStartRest) {
                                            onStartRestTimer()
                                        }
                                        val nowAllDone = exercise.workingSets.isNotEmpty() && exercise.workingSets.all { ws ->
                                            repository.isSetCompleted(selectedDate, dayId, exercise.id, ws.set)
                                        }
                                        if (nowAllDone) {
                                            onAllSetsCompleted()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Done",
                                tint = if (isDone) LimeOnAccent else OgLabelDim32,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (sIdx < exercise.workingSets.lastIndex) {
                    HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                }
            }

            // Progression + Quick Rest Timer bar
            HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (exercise.progression.isNotEmpty()) {
                    Text(
                        text = "Next: ${exercise.progression}",
                        fontSize = 11.sp,
                        color = OgLime,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Surface(
                    shape = CircleShape,
                    color = OgSurface2,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onStartRestTimer() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = OgLime, modifier = Modifier.size(14.dp))
                        Text("${exercise.restSeconds}s", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                    }
                }
            }

            // Collapsible Form Cues (Do This / Never Do)
            if (exercise.doThis.isNotEmpty() || exercise.neverDo.isNotEmpty()) {
                HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCues = !showCues }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Technique Cues & Mistakes to Avoid",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OgLabelDim60
                    )
                    Icon(
                        imageVector = if (showCues) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = OgLabelDim60,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = showCues) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        exercise.doThis.forEach { cue ->
                            Text(text = "✓ $cue", fontSize = 12.sp, color = OgGreen)
                        }
                        exercise.neverDo.forEach { bad ->
                            Text(text = "✕ $bad", fontSize = 12.sp, color = OgRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaTagChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun AuxiliaryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String,
    badgeColor: Color,
    title: String,
    subtitle: String,
    note: String,
    url: String,
    onStartTimer: (() -> Unit)?
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, OgRaisedLine)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
                    Text(badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeColor)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onStartTimer != null) {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface2,
                            modifier = Modifier.clip(CircleShape).clickable { onStartTimer() }
                        ) {
                            Text("Timer", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLime, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    if (url.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface2,
                            modifier = Modifier.clip(CircleShape).clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        ) {
                            Text("Demo", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OgLabel, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
            Text(subtitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OgLime)
            if (note.isNotEmpty()) {
                Text(note, fontSize = 12.sp, color = OgLabelDim60)
            }
        }
    }
}

@Composable
fun ExitGymBottomSection(
    inTime: String?,
    outTime: String?,
    durationMinutes: Int?,
    isCompleted: Boolean,
    onExitGym: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(18.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, if (isCompleted) OgGreen.copy(alpha = 0.5f) else OgRaisedLine)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isCompleted) "Session Clocked Out" else "Wrap Up Today's Session",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = OgLabel
                    )
                    Text(
                        text = when {
                            isCompleted && inTime != null && outTime != null -> "$inTime -> $outTime (${durationMinutes ?: 1}m total)"
                            inTime != null -> "Clocked in at $inTime • Tap Exit Gym to save Out-Time"
                            else -> "Saves all weights, ticked sets & gym Out-Time locally"
                        },
                        fontSize = 12.sp,
                        color = if (isCompleted) OgGreen else OgLabelDim60
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCompleted) OgSurface2 else OgLime,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onExitGym() }
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = null,
                        tint = if (isCompleted) OgGreen else LimeOnAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCompleted) "Update Out-Time" else "Exit Gym & Save Out-Time",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isCompleted) OgGreen else LimeOnAccent
                    )
                }
            }
        }
    }
}

@Composable
fun WeightSettingsDialog(
    currentStepDelta: Float,
    onStepChange: (Float) -> Unit,
    onBumpAllSets: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var customDeltaText by remember { mutableStateOf("2.5") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Weight Step & Progression",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = OgLabel
                )
                Text(
                    text = "Set [−] / [+] stepper increment or bump every exercise weight in today's session at once.",
                    fontSize = 12.sp,
                    color = OgLabelDim60
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1.25f to "1.25 kg", 2.5f to "2.5 kg", 5.0f to "5.0 kg").forEach { (step, label) ->
                        val selected = currentStepDelta == step
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) OgLime else OgSurface2,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onStepChange(step) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(
                                    label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) LimeOnAccent else OgLabel
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = OgRaisedLine)

                Text("Bump All Exercises Today", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(-2.5f to "-2.5kg", 2.5f to "+2.5kg", 5.0f to "+5kg").forEach { (d, lbl) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (d > 0) OgLime.copy(alpha = 0.16f) else OgRed.copy(alpha = 0.16f),
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                onBumpAllSets(d)
                                onDismiss()
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (d > 0) OgLime else OgRed)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customDeltaText,
                        onValueChange = { customDeltaText = it },
                        label = { Text("Custom kg", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OgLime,
                            unfocusedBorderColor = OgRaisedLine,
                            focusedTextColor = OgLabel,
                            unfocusedTextColor = OgLabel
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OgLime,
                        modifier = Modifier.height(50.dp).clip(RoundedCornerShape(12.dp)).clickable {
                            customDeltaText.toFloatOrNull()?.let { d ->
                                onBumpAllSets(d)
                                onDismiss()
                            }
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text("Apply", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutExitSummaryDialog(
    summary: RoutineRepository.GymSessionTime,
    completedSets: Int,
    totalSets: Int,
    volumeKg: Double,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgGreen.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(OgGreen.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = OgGreen, modifier = Modifier.size(28.dp))
                }
                Text("Workout Saved", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                Text(
                    "In ${summary.inTime ?: "-"} -> Out ${summary.outTime ?: "-"} (${summary.totalMinutes ?: 1} min)",
                    fontSize = 13.sp,
                    color = OgLime,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "$completedSets/$totalSets sets completed • ${String.format(Locale.US, "%,d", volumeKg.toInt())} kg lifted",
                    fontSize = 12.sp,
                    color = OgLabelDim60
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OgLime,
                    modifier = Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { onDismiss() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Done", style = MaterialTheme.typography.labelLarge, color = LimeOnAccent)
                    }
                }
            }
        }
    }
}
