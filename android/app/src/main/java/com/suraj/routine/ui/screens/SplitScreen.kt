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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.MuscleEngine
import com.suraj.routine.data.RoutineRepository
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
import com.suraj.routine.ui.theme.OgPurple
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2

@Composable
fun SplitScreen(
    repository: RoutineRepository,
    onSelectDay: (String) -> Unit
) {
    val database = repository.database
    val stats = remember { repository.getAggregateStats() }
    val daysList = listOf(
        Triple("monday", "Mo", "Push A — Upper Chest, Lower Chest, Shoulders & Triceps"),
        Triple("tuesday", "Tu", "Pull A — Lats + Biceps + Upper Back"),
        Triple("wednesday", "We", "Abs First, Then Legs"),
        Triple("thursday", "Th", "Push B — Mid + Lower Chest + Triceps"),
        Triple("friday", "Fr", "Pull B — Rear Delts + Back + Abs"),
        Triple("saturday", "Sa", "Abs First, Then Shoulders + Arms"),
        Triple("sunday", "Su", "Complete Rest (5 min mobility + light walk)")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Plan overview KPI header card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "6-DAY SPLIT • ${com.suraj.routine.data.AppVersion.VERSION_LABEL}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = OgLime
                        )
                        Text(
                            text = "Planned: ${(stats.plannedWeeklyVolumeKg / 1000.0).let { String.format(java.util.Locale.US, "%.1f", it) }}t / wk",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OgLabelDim60
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Weekly Training Plan",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = OgLabel
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Men's Physique: V-taper width, shoulder caps, rear delts, upper/lower chest sweep & carved waist.",
                        fontSize = 13.sp,
                        color = OgLabelDim60
                    )
                }
            }
        }

        // openGym grouped schedule list with MiniBodyMaps
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    daysList.forEachIndexed { idx, (dayKey, badgeText, fallbackDesc) ->
                        val workout = repository.getDayWorkout(dayKey)
                        val isRest = (dayKey == "sunday")
                        val dayLoad = remember(dayKey) { workout?.let { MuscleEngine.loadOfDay(it) } ?: emptyMap() }
                        val badgeColor = when (idx) {
                            0 -> OgLime
                            1 -> OgBlue
                            2 -> OgOrange
                            3 -> OgGreen
                            4 -> OgPurple
                            5 -> OgLime
                            else -> OgSurface2
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectDay(dayKey) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(badgeColor.copy(alpha = if (isRest) 1f else 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRest) OgLabelDim60 else badgeColor
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = workout?.title ?: fallbackDesc,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OgLabel,
                                    maxLines = 2
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isRest) {
                                            "Rest & 5m mobility"
                                        } else {
                                            "${workout?.exercises?.size ?: 0} ex • ${workout?.duration ?: "60m"}"
                                        },
                                        fontSize = 12.sp,
                                        color = OgLabelDim60
                                    )
                                    if (workout?.preWorkout == true) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = OgLime.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "PRE-W",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OgLime,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (workout?.cardio != null) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = OgOrange.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "CARDIO",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OgOrange,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            MiniBodyMap(
                                load = dayLoad,
                                accentColor = if (isRest) OgBlue else badgeColor,
                                height = 40.dp
                            )

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open workout",
                                tint = OgLabelDim32,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (idx < daysList.lastIndex) {
                            HorizontalDivider(color = OgRaisedLine, thickness = 0.8.dp)
                        }
                    }
                }
            }
        }

        // Pre-Workout Protocol Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = OgLime,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Pre-Workout Timing & Tolerance",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = OgLabel
                        )
                    }
                    database.preWorkout?.rules?.forEach { rule ->
                        Text(
                            text = "• $rule",
                            fontSize = 12.sp,
                            color = OgLabelDim60
                        )
                    }
                }
            }
        }

        // Deload Protocol Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = OgGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Deload Protocol (Every 6th Week)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = OgLabel
                        )
                    }
                    Text(
                        text = database.deload?.description ?: "Drop working weights by 40%, keep sets and reps identical, skip pre-workout.",
                        fontSize = 12.sp,
                        color = OgLabelDim60
                    )
                    database.deload?.earlyWarningSigns?.forEach { sign ->
                        Text(
                            text = "⚠ $sign",
                            fontSize = 12.sp,
                            color = OgOrange
                        )
                    }
                }
            }
        }
    }
}
