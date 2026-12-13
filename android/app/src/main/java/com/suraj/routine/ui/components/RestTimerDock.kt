package com.suraj.routine.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.service.TimerState
import com.suraj.routine.ui.theme.BrandPrimary
import com.suraj.routine.ui.theme.ErrorRed
import com.suraj.routine.ui.theme.HairlineBorder
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.SlateContainer
import com.suraj.routine.ui.theme.SlateContainerHigh
import com.suraj.routine.ui.theme.TextMuted
import com.suraj.routine.ui.theme.TextPrimary
import com.suraj.routine.ui.theme.TextSecondary

/**
 * openGym-inspired docked rest timer bar sitting neatly above the bottom nav.
 * Shows live countdown `1:23`, progress bar, `-15s`, `+15s`, Pause/Play, and `Skip`.
 */
@Composable
fun RestTimerDock(
    timerState: TimerState,
    onOpenModal: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onAdjustTime: (Int) -> Unit = {},
    onSkip: () -> Unit = {}
) {
    val min = timerState.remainingSeconds / 60
    val sec = timerState.remainingSeconds % 60
    val timeFormatted = String.format("%d:%02d", min, sec)
    val total = timerState.totalSeconds.coerceAtLeast(1)
    val progressFraction = (timerState.remainingSeconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    val isUrgent = timerState.isRunning && timerState.remainingSeconds in 1..10
    val accentTint by animateColorAsState(
        targetValue = when {
            isUrgent -> ErrorRed
            timerState.isRunning -> BrandPrimary
            else -> TextSecondary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "timerAccent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (timerState.isRunning) 1.12f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateContainer,
        border = BorderStroke(1.dp, if (isUrgent) ErrorRed.copy(alpha = 0.55f) else HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onOpenModal() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Ultra-thin top progress bar
            if (timerState.isRunning || timerState.remainingSeconds < timerState.totalSeconds) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(SlateContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .height(2.5.dp)
                            .background(accentTint)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: pulsing dot + countdown + exercise label
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .scale(if (timerState.isRunning) pulseScale else 1f)
                            .clip(CircleShape)
                            .background(accentTint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Rest Timer",
                            tint = accentTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column {
                        Text(
                            text = timeFormatted,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isUrgent) ErrorRed else TextPrimary
                        )
                        Text(
                            text = if (timerState.isRunning) timerState.exerciseName else "Rest ready • tap to open",
                            fontSize = 11.sp,
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                }

                // Right controls: -15s, +15s, Play/Pause, Skip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (timerState.isRunning || timerState.remainingSeconds != timerState.totalSeconds) {
                        DockStepPill(label = "-15s") { onAdjustTime(-15) }
                        DockStepPill(label = "+15s") { onAdjustTime(15) }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (timerState.isRunning) SlateContainerHigh else BrandPrimary,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onTogglePlayPause() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (timerState.isRunning) "Pause" else "Start",
                                tint = if (timerState.isRunning) TextPrimary else LimeOnAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (timerState.isRunning) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ErrorRed.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSkip() }
                        ) {
                            Text(
                                text = "Skip",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ErrorRed,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockStepPill(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SlateContainerHigh,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}
