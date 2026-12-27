package com.suraj.routine.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.suraj.routine.data.WorkoutDayStatusType
import com.suraj.routine.ui.components.BodyMap
import com.suraj.routine.ui.components.ChristmasHomeBanner
import com.suraj.routine.ui.components.MiniBodyMap
import com.suraj.routine.ui.components.SnowfallOverlay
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    repository: RoutineRepository,
    onStartWorkout: (LocalDate, String) -> Unit,
    onOpenPlan: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHub: (String) -> Unit,
    onOpenWarmup: (String) -> Unit,
    onOpenChecklistWater: (Boolean) -> Unit = {},
    onOpenMakeup: () -> Unit = {}
) {
    val selectedDate by repository.selectedDate.collectAsState()
    val completedSets by repository.completedSets.collectAsState()
    val proteinGrams by repository.proteinGrams.collectAsState()
    val mobilityDone by repository.mobilityCompleted.collectAsState()
    val appSettings by repository.appSettings.collectAsState()
    val dailyHabits by repository.dailyHabits.collectAsState()
    val waterEntries by repository.waterEntries.collectAsState()
    val waterTotalMl = remember(waterEntries, selectedDate) { repository.getWaterTotalForDate(selectedDate) }
    val unloggedDates = remember(completedSets) { repository.getRecentUnloggedDates(14) }
    val nearestMeasured = remember { repository.getNearestMeasuredProgress(LocalDate.now()) }

    var snowSwirlCount by remember { mutableIntStateOf(0) }
    val today = remember { LocalDate.now() }
    val weekDays = remember(completedSets) { repository.getWeekDayStatuses(0) }
    val aggStats = remember(completedSets, proteinGrams) { repository.getAggregateStats() }
    val weeklyDoneLoad = remember(completedSets) { MuscleEngine.loadOfCompletedWeek(repository, today) }

    val activeDayKey = repository.getDayKeyForDate(selectedDate)
    val activeWorkout = repository.getDayWorkout(activeDayKey)
    val activeStatus = remember(selectedDate, completedSets) { repository.getDayCalendarStatus(selectedDate) }
    val activeDayLoad = remember(activeDayKey) {
        activeWorkout?.let { MuscleEngine.loadOfDay(it) } ?: emptyMap()
    }

    // Upcoming days (next 2 non-Sunday days after selectedDate)
    val upcomingDays = remember(selectedDate, completedSets) {
        (1L..4L).map { selectedDate.plusDays(it) }
            .map { repository.getDayCalendarStatus(it) }
            .filter { it.dayKey != "sunday" }
            .take(2)
    }

    val topRecoveryMuscles = remember(weeklyDoneLoad) {
        weeklyDoneLoad.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key to it.value }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (appSettings.christmasTheme) {
                item {
                    ChristmasHomeBanner(
                        today = today,
                        onSwirlSnow = { snowSwirlCount++ }
                    )
                }
            }

            // 1. WEEK STRIP (openGym Summary style)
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
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    weekDays.forEach { dayStatus ->
                        val isSelected = dayStatus.date == selectedDate
                        val isToday = dayStatus.date == today
                        val shortDay = dayStatus.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).take(2)
                        val dotColor = when (dayStatus.status) {
                            WorkoutDayStatusType.COMPLETED -> OgGreen
                            WorkoutDayStatusType.PARTIAL -> OgOrange
                            WorkoutDayStatusType.MISSED -> OgRed.copy(alpha = 0.7f)
                            WorkoutDayStatusType.REST_DAY -> OgBlue.copy(alpha = 0.55f)
                            else -> if (isToday) OgLime else OgSurface2
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) OgSurface2 else OgSurface)
                                .clickable { repository.setSelectedDate(dayStatus.date) }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = shortDay,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isToday) OgLime else OgLabelDim60
                            )

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            dayStatus.status == WorkoutDayStatusType.COMPLETED -> OgGreen.copy(alpha = 0.22f)
                                            isSelected -> OgLime
                                            else -> OgSurface2
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (dayStatus.status == WorkoutDayStatusType.COMPLETED) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = OgGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${dayStatus.date.dayOfMonth}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) LimeOnAccent else OgLabel
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                }
            }
        }

        // 2. THIS WEEK / NEXT UP WORKOUT CARD (openGym Home centerpiece)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedDate == today) "Today's Workout" else selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = OgLabel
                    )
                    val deload = remember(selectedDate, appSettings.forceDeloadMode) { repository.getDeloadState(selectedDate) }
                    Text(
                        text = if (deload.isDeloadActive) {
                            "DELOAD -40% • Day ${aggStats.tillDateDayNumber}"
                        } else {
                            "Deload in ${deload.daysUntilNextDeload}d (${deload.nextDeloadRangeLabel})"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (deload.isDeloadActive) OgOrange else OgLime
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = OgSurface,
                    border = BorderStroke(1.dp, OgRaisedLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Primary active workout row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onStartWorkout(selectedDate, activeDayKey) }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MiniBodyMap(
                                load = activeDayLoad,
                                accentColor = if (activeDayKey == "sunday") OgBlue else OgLime,
                                height = 52.dp
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeWorkout?.sessionName?.ifBlank { activeWorkout.title } ?: activeStatus.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = OgLabel,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (activeDayKey == "sunday") {
                                        "Active recovery • 5 min mobility + walk"
                                    } else {
                                        "${activeWorkout?.exercises?.size ?: 0} exercises • ${activeStatus.completedSetsCount}/${activeStatus.totalSetsCount} sets • ${activeWorkout?.duration ?: "60m"}"
                                    },
                                    fontSize = 12.sp,
                                    color = OgLabelDim60,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = when {
                                    activeStatus.status == WorkoutDayStatusType.COMPLETED -> OgGreen
                                    else -> OgLime
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onStartWorkout(selectedDate, activeDayKey) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (activeStatus.status == WorkoutDayStatusType.COMPLETED) Icons.Rounded.Check else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = LimeOnAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when {
                                            activeDayKey == "sunday" -> "Flow"
                                            activeStatus.status == WorkoutDayStatusType.COMPLETED -> "Done"
                                            activeStatus.completedSetsCount > 0 -> "Resume"
                                            else -> "Start"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LimeOnAccent
                                    )
                                }
                            }
                        }

                        // Warmup quick strip right inside today's card
                        if (activeDayKey != "sunday") {
                            HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenWarmup(activeWorkout?.warmupKey ?: "push") }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = OgOrange,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Pre-Lift Dynamic Warm-Up (${activeWorkout?.warmupKey?.uppercase() ?: "PUSH"})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OgLabelDim60
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = OgLabelDim32,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Upcoming next 2 days preview rows
                        upcomingDays.forEach { up ->
                            val upWorkout = repository.getDayWorkout(up.dayKey)
                            val upLoad = remember(up.dayKey) { upWorkout?.let { MuscleEngine.loadOfDay(it) } ?: emptyMap() }
                            HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        repository.setSelectedDate(up.date)
                                        onStartWorkout(up.date, up.dayKey)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MiniBodyMap(load = upLoad, accentColor = OgLabelDim60, height = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${up.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)} • ${up.title}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OgLabel,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${upWorkout?.exercises?.size ?: 0} exercises • ${upWorkout?.duration ?: "60m"}",
                                        fontSize = 11.sp,
                                        color = OgLabelDim60
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = OgLabelDim32,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPlan() }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Choose a different workout day",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OgLime
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = OgLime,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. MUSCLE RECOVERY / ACTIVE WEEKLY HEATMAP CARD
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Muscle Load & Recovery",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = OgLabel
                    )
                    Text(
                        text = "Stats >",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OgLime,
                        modifier = Modifier.clickable { onOpenStats() }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = OgSurface,
                    border = BorderStroke(1.dp, OgRaisedLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenStats() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.width(126.dp)) {
                            BodyMap(
                                load = if (weeklyDoneLoad.isNotEmpty()) weeklyDoneLoad else activeDayLoad,
                                accentColor = if (weeklyDoneLoad.isNotEmpty()) OgLime else OgOrange,
                                height = 136.dp
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (weeklyDoneLoad.isNotEmpty()) "This Week Trained" else "Next Session Focus",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OgLabelDim60
                            )
                            val showList = if (topRecoveryMuscles.isNotEmpty()) topRecoveryMuscles else {
                                activeDayLoad.entries.sortedByDescending { it.value }.take(4).map { it.key to it.value }
                            }
                            showList.forEach { (slug, loadVal) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = MuscleEngine.muscleLabel(slug),
                                        fontSize = 12.sp,
                                        color = OgLabel,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", loadVal)} sets",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OgLime
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. THIS MONTH'S CHALLENGES: TILL-DATE PROGRESS, PROTEIN 130G & MOBILITY
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Daily Targets & Progress",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = OgLabel
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = OgSurface,
                    border = BorderStroke(1.dp, OgRaisedLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Protein 140g quick tracker (Fix List #10)
                        val proteinPct = (proteinGrams.toFloat() / 140f).coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenHub("diet") }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restaurant,
                                        contentDescription = null,
                                        tint = if (proteinGrams >= 140) OgGreen else OgLime,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Daily Protein Target",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OgLabel
                                    )
                                }
                                Text(
                                    text = "$proteinGrams / 140g",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (proteinGrams >= 140) OgGreen else OgLime
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(OgSurface2)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(proteinPct)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(if (proteinGrams >= 140) OgGreen else OgLime)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuickAddProteinChip("+25g") { repository.addProtein(25) }
                                QuickAddProteinChip("+10g") { repository.addProtein(10) }
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "Meal Plan >",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OgLime,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }

                        HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)

                        // Mobility & Posture check row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenHub("mobility") }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccessibilityNew,
                                    contentDescription = null,
                                    tint = if (mobilityDone) OgGreen else OgBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Daily Mobility Base 5",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OgLabel
                                    )
                                    Text(
                                        text = if (mobilityDone) "Completed today" else "10 min spine, hips & posture",
                                        fontSize = 12.sp,
                                        color = if (mobilityDone) OgGreen else OgLabelDim60
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (mobilityDone) OgGreen.copy(alpha = 0.18f) else OgSurface2,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { repository.toggleMobility() }
                            ) {
                                Text(
                                    text = if (mobilityDone) "Done ✓" else "Mark",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mobilityDone) OgGreen else OgLabel,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)

                        // Guide / RIR / Tempo Quick Shortcut
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenHub("guide") }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = OgOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "V6.4 Guide (RIR, Tempo & Deload)",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OgLabel
                                    )
                                    Text(
                                        text = "Day ${aggStats.tillDateDayNumber} (~${aggStats.tillDateOverallPercent}% est. • was ${nearestMeasured.second}% on ${nearestMeasured.first})",
                                        fontSize = 11.sp,
                                        color = OgLabelDim60
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = OgLabelDim32,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            }

            // 5B. UNLOGGED DAYS BANNER + WATER QUICK CARD + CHECKLIST/MAKE-UP SHORTCUTS
            if (unloggedDates.isNotEmpty()) {
                item {
                    val firstUnlogged = unloggedDates.first()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = OgOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, OgOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${unloggedDates.size} past day(s) need a status (next: $firstUnlogged)",
                                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgOrange
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = CircleShape, color = OgGreen, modifier = Modifier.clip(CircleShape).clickable { repository.markDayManualStatus(firstUnlogged, "done") }) {
                                    Text("Mark Done", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                                Surface(shape = CircleShape, color = OgRed.copy(alpha = 0.25f), modifier = Modifier.clip(CircleShape).clickable { repository.markDayManualStatus(firstUnlogged, "missed"); onOpenMakeup() }) {
                                    Text("Missed → Make-Up", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgRed, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                                Surface(shape = CircleShape, color = OgSurface2, modifier = Modifier.clip(CircleShape).clickable { onStartWorkout(firstUnlogged, repository.getDayKeyForDate(firstUnlogged)) }) {
                                    Text("Backfill", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLabel, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                val wPct = (waterTotalMl.toFloat() / appSettings.waterTargetMl.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OgSurface,
                    border = BorderStroke(1.dp, OgRaisedLine),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onOpenChecklistWater(false) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Water • Checklist • Walk Timer", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                            Text(
                                "${"%.2f".format(waterTotalMl / 1000.0)} / ${"%.2f".format(appSettings.waterTargetMl / 1000.0)} L",
                                fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                                color = if (waterTotalMl >= appSettings.waterTargetMl) OgGreen else OgBlue
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(OgSurface2)) {
                            Box(modifier = Modifier.fillMaxWidth(wPct).height(6.dp).clip(CircleShape).background(if (waterTotalMl >= appSettings.waterTargetMl) OgGreen else OgBlue))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickAddProteinChip("+250 ml") { repository.addWaterEntry(250, selectedDate) }
                            QuickAddProteinChip("+500 ml") { repository.addWaterEntry(500, selectedDate) }
                            QuickAddProteinChip("Undo") { repository.undoLastWater(selectedDate) }
                            QuickAddProteinChip("Checklist >") { onOpenChecklistWater(false) }
                        }
                    }
                }
            }

            // 6. E5 Daily Mini-Cut Habits Checklist (Compact 1-screen card + weekly %)
            item {
                val weeklyHabitPct = remember(dailyHabits, proteinGrams) { repository.getWeeklyHabitCompletionPct(selectedDate) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY MINI-CUT HABITS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = OgLabelDim32
                        )
                        Surface(
                            shape = CircleShape,
                            color = OgLime.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "7-Day: $weeklyHabitPct%",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = OgLime,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OgSurface,
                        border = BorderStroke(1.dp, OgRaisedLine)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            @Composable
                            fun HabitRow(label: String, checked: Boolean, onToggle: () -> Unit) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onToggle() }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, fontSize = 13.sp, color = if (checked) OgGreen else OgLabel, fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal)
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (checked) OgGreen else OgSurface2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (checked) Icon(Icons.Rounded.Check, null, tint = LimeOnAccent, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }

                            HabitRow("5 Whole Eggs", dailyHabits.eggs5) { repository.updateDailyHabits(selectedDate) { it.copy(eggs5 = !it.eggs5) } }
                            HabitRow("38g Soya Chunks", dailyHabits.soya38g) { repository.updateDailyHabits(selectedDate) { it.copy(soya38g = !it.soya38g) } }
                            HabitRow("Milk (250–500ml)", dailyHabits.milk) { repository.updateDailyHabits(selectedDate) { it.copy(milk = !it.milk) } }
                            HabitRow("Protein Target Met ($proteinGrams g / 140g)", dailyHabits.proteinMet || proteinGrams >= 140) {
                                repository.updateDailyHabits(selectedDate) { it.copy(proteinMet = !it.proteinMet, proteinLoggedG = proteinGrams) }
                            }
                            HabitRow("Water 3–4L", dailyHabits.water3to4L) { repository.updateDailyHabits(selectedDate) { it.copy(water3to4L = !it.water3to4L) } }
                            HabitRow("Post-Dinner Walk (25–30 min)", dailyHabits.nightWalk) { repository.updateDailyHabits(selectedDate) { it.copy(nightWalk = !it.nightWalk) } }
                            HabitRow("No Food After 9:00 PM (1 roti dinner)", dailyHabits.noFoodAfter9Pm) { repository.updateDailyHabits(selectedDate) { it.copy(noFoodAfter9Pm = !it.noFoodAfter9Pm) } }

                            HorizontalDivider(color = OgRaisedLine, thickness = 0.6.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sleep Target (≥ 7.5 h)", fontSize = 12.sp, color = OgLabelDim60)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("6.5", "7.5", "8.0").forEach { hrs ->
                                        val active = dailyHabits.sleepHours == hrs
                                        Surface(
                                            shape = CircleShape,
                                            color = if (active) OgLime else OgSurface2,
                                            modifier = Modifier.clip(CircleShape).clickable {
                                                repository.updateDailyHabits(selectedDate) { it.copy(sleepHours = hrs) }
                                            }
                                        ) {
                                            Text(
                                                "${hrs}h",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) LimeOnAccent else OgLabel,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Lag-free 60fps canvas snowfall overlay on Home
        SnowfallOverlay(
            enabled = appSettings.snowAnimation && appSettings.christmasTheme,
            swirlTrigger = snowSwirlCount
        )
    }
}

@Composable
private fun QuickAddProteinChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = OgSurface2,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = OgLime,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

