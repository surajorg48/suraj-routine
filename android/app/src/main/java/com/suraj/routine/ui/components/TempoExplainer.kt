package com.suraj.routine.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.window.Dialog
import com.suraj.routine.data.WorkoutExercise
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.LocalAccentColor
import com.suraj.routine.ui.theme.OgBlue
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgPurple
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2

data class TempoPhaseDetail(
    val secondsLabel: String,
    val title: String,
    val detail: String,
    val color: Color
)

object TempoGuideEngine {

    fun parseForExercise(exercise: WorkoutExercise): List<TempoPhaseDetail> {
        val raw = exercise.tempo.trim()
        val n = exercise.name.lowercase()

        if (raw.equals("Hold", ignoreCase = true) || n.contains("plank")) {
            return listOf(
                TempoPhaseDetail("Hold", "Isometric Tension Hold", "Lock ribs down, tuck hips slightly (posterior tilt), squeeze glutes & brace hard for the full duration without sagging your lower back.", OgGreen),
                TempoPhaseDetail("Breathe", "Controlled Nasal Breaths", "Keep tension through steady short breaths—never hold your breath to pass out or lose core stiffness.", OgBlue)
            )
        }

        val match = Regex("(\\d)\\s*-\\s*(\\d)\\s*-\\s*(\\d)\\s*-\\s*(\\d)").find(raw)
        if (match == null) {
            return listOf(
                TempoPhaseDetail("Slow", "Controlled Tempo", "Execute \"$raw\" cleanly on ${exercise.name}: stay steady during the stretch/lowering phase and squeeze firmly at peak contraction.", OgOrange)
            )
        }

        val d1 = match.groupValues[1].toInt()
        val d2 = match.groupValues[2].toInt()
        val d3 = match.groupValues[3].toInt()
        val d4 = match.groupValues[4].toInt()

        val rawLower = raw.lowercase()
        val startsWithRaiseOrConcentric = rawLower.contains("raise fast") ||
            rawLower.contains("hold at top") ||
            rawLower.contains("pause top") ||
            rawLower.contains("slow return") ||
            (n.contains("lateral raise") && d1 <= 1 && d3 >= 2) ||
            (n.contains("calf") && d1 <= 1)

        if (startsWithRaiseOrConcentric) {
            // Notation: Concentric - Peak Hold - Eccentric Lower - Bottom Pause
            val targetName = movementTargetCue(n)
            return listOf(
                TempoPhaseDetail("${d1}s", "1. Drive / Lift Up (Concentric)", "Move smoothly for ${secWord(d1)} to $targetName without swinging or using momentum.", OgGreen),
                TempoPhaseDetail("${d2}s", "2. Peak Contraction Hold", if (d2 > 0) "Pause & squeeze hard for ${secWord(d2)} at the strongest contraction point." else "Reach the peak cleanly and immediately start lowering under control.", OgOrange),
                TempoPhaseDetail("${d3}s", "3. Slow Lower / Return (Eccentric)", "Take a full ${secWord(d3)} fighting gravity back down—this slow negative creates maximum hypertrophy on ${exercise.name}.", OgBlue),
                TempoPhaseDetail("${d4}s", "4. Bottom Stretch Pause", if (d4 > 0) "Hold ${secWord(d4)} in the full stretch at the bottom so momentum stays zero." else "Keep light tension at the bottom and start your next rep right away.", OgPurple)
            )
        }

        // Standard Eccentric-first notation: Lower/Stretch - Bottom Pause - Lift/Drive - Top Pause
        val (eccText, botText, conText, topText) = when {
            n.contains("squat") || n.contains("leg press") -> QuadTuple(
                "Lower slowly for ${secWord(d1)} sitting between hips—keep knees tracking toes and chest braced.",
                if (d2 > 0) "Hold ${secWord(d2)} in the bottom hole with tight core (zero bounce!)." else "Hit depth cleanly and immediately reverse up.",
                "Drive powerfully through mid-foot & heels for ${secWord(d3)} back toward standing.",
                if (d4 > 0) "Pause ${secWord(d4)} at top to re-brace before next rep." else "Keep constant quad tension and start lowering right into next rep."
            )
            n.contains("romanian deadlift") -> QuadTuple(
                "Hinge hips back slowly for ${secWord(d1)} keeping bar close to shins until hamstrings feel deeply stretched.",
                if (d2 > 0) "Hold ${secWord(d2)} in the deep hamstring stretch without rounding lower back." else "Feel the stretch load cleanly, then drive hips forward.",
                "Snap hips forward for ${secWord(d3)} squeezing glutes and hamstrings.",
                if (d4 > 0) "Pause ${secWord(d4)} upright with glutes tight." else "Keep bar moving right back into hip hinge."
            )
            n.contains("leg curl") -> QuadTuple(
                "Extend legs back slowly for ${secWord(d1)} resisting the pad on every inch.",
                if (d2 > 0) "Pause ${secWord(d2)} at full stretch or peak squeeze as cued." else "Smooth turnaround with zero swinging.",
                "Curl heels smoothly for ${secWord(d3)} keeping hips pressed firmly into the bench.",
                if (d4 > 0) "Squeeze hamstrings hard for ${secWord(d4)} at top." else "Control the transition smoothly back down."
            )
            n.contains("pull") || n.contains("row") || n.contains("chin") || n.contains("reverse fly") || n.contains("pec deck") || n.contains("face pull") -> QuadTuple(
                "Let the weight stretch your back/rear delts slowly for ${secWord(d1)} letting shoulder blades protract cleanly.",
                if (d2 > 0) "Hold ${secWord(d2)} in the full stretch or contraction hold as noted (${exercise.tempo})." else "Smooth stretch transition with zero jerking.",
                "Pull elbows cleanly for ${secWord(d3)} toward your hips/ribs or side without shrugging.",
                if (d4 > 0) "Hold & squeeze shoulder blades hard for ${secWord(d4)} at peak." else "Reverse smoothly back into the slow eccentric."
            )
            n.contains("curl") -> QuadTuple(
                "Lower the weight slowly down for ${secWord(d1)} until arms nearly straighten (full bicep stretch).",
                if (d2 > 0) "Hold ${secWord(d2)} at full hang so there's zero swinging/cheating." else "Touch the bottom stretch cleanly without dropping elbow forward.",
                "Curl up strongly for ${secWord(d3)} keeping elbows pinned beside ribs.",
                if (d4 > 0) "Flex & squeeze biceps hard for ${secWord(d4)} at the top." else "Immediately start your slow lowering negative."
            )
            n.contains("crunch") || n.contains("raise") || n.contains("ab wheel") || n.contains("heel tap") -> QuadTuple(
                "Control the uncurling/lowering phase for ${secWord(d1)} without letting your lower back arch or feet drop.",
                if (d2 > 0) "Pause ${secWord(d2)} in the stretched position while keeping abs braced." else "Stop right at full extension before losing rib-cage brace.",
                "Curl ribs toward pelvis (or knees/arms in) cleanly for ${secWord(d3)} breathing out.",
                if (d4 > 0) "Squeeze & hold peak ab contraction for ${secWord(d4)}!" else "Move immediately back into controlled lowering."
            )
            else -> QuadTuple(
                "Lower the weight under strict control for ${secWord(d1)} stretching the target muscle deeply.",
                if (d2 > 0) "Pause motionless for ${secWord(d2)} at the bottom stretch (eliminates elastic bounce)." else "Smooth turnaround right above chest/bottom stretch.",
                "Drive/press powerfully for ${secWord(d3)} squeezing target fibers together.",
                if (d4 > 0) "Hold peak squeeze for ${secWord(d4)} at top lockout/contraction." else "Keep constant tension—start next lowering negative right away."
            )
        }

        return listOf(
            TempoPhaseDetail("${d1}s", "1. Lower / Stretch (Eccentric)", eccText, OgBlue),
            TempoPhaseDetail("${d2}s", "2. Bottom / Stretch Pause", botText, OgPurple),
            TempoPhaseDetail("${d3}s", "3. Lift / Drive (Concentric)", conText, OgGreen),
            TempoPhaseDetail("${d4}s", "4. Top / Peak Contraction", topText, OgOrange)
        )
    }

    private fun movementTargetCue(n: String): String = when {
        n.contains("calf") -> "rise high onto your big toes"
        n.contains("lateral") -> "sweep dumbbells out to shoulder height (lead with elbows)"
        n.contains("face pull") -> "pull rope toward your forehead/ears with high elbows"
        n.contains("crunch") -> "curl spine & ribs down tight"
        else -> "reach peak contraction"
    }

    private fun secWord(v: Int): String = if (v == 1) "1 second" else "$v seconds"

    private data class QuadTuple(val a: String, val b: String, val c: String, val d: String)
}

@Composable
fun ExerciseTempoDialog(
    exercise: WorkoutExercise,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val phases = TempoGuideEngine.parseForExercise(exercise)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text(
                                text = "Tempo Guide • ${exercise.tempo}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                            Text(
                                text = exercise.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OgLabel,
                                maxLines = 2
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = OgLabelDim60, modifier = Modifier.size(19.dp))
                    }
                }

                HorizontalDivider(color = OgRaisedLine)

                phases.forEach { phase ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OgSurface2,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = phase.color.copy(alpha = 0.18f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = phase.secondsLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = phase.color
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(phase.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                                Text(phase.detail, fontSize = 12.sp, color = OgLabelDim60, lineHeight = 16.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onDismiss() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Got it", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent)
                    }
                }
            }
        }
    }
}

