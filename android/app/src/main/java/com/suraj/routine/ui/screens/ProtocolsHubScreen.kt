package com.suraj.routine.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2

/**
 * Unified Tab 5 Hub (openGym Library slot equivalent): houses Suraj's V6.2 Guide (RIR/Tempo/Deload/Roadmap),
 * 130g+ Protein Nutrition Plan, and Daily Mobility Flow under one crisp segmented control.
 */
@Composable
fun ProtocolsHubScreen(
    repository: RoutineRepository,
    selectedSubTab: String,
    onSelectSubTab: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val subTabs = listOf(
                    "guide" to "Guide & RIR",
                    "diet" to "Diet 130g",
                    "mobility" to "Mobility"
                )
                subTabs.forEach { (key, label) ->
                    val isSel = selectedSubTab == key
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSel) OgLime else OgSurface2.copy(alpha = 0.35f),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onSelectSubTab(key) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) LimeOnAccent else OgLabelDim60
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (selectedSubTab) {
                "diet" -> NutritionScreen(repository = repository)
                "mobility" -> MobilityScreen(repository = repository)
                else -> GuideScreen(repository = repository)
            }
        }
    }
}

