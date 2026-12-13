package com.suraj.routine.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.suraj.routine.ui.theme.SlateSurface
import com.suraj.routine.ui.theme.TextMuted
import com.suraj.routine.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestTimerModal(
    timerState: TimerState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onAdjustTime: (Int) -> Unit,
    onResetTimer: () -> Unit,
    onStartPreset: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onTestSound: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SlateContainer,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header with 3 clean borderless icons: Mute, Test Sound, Minimize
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BrandPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = BrandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Rest Timer",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = timerState.exerciseName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                }

                // Exact 3 clean borderless top icons: Mute, Test, Minimize
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleMute, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (timerState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (timerState.isMuted) "Unmute" else "Mute",
                            tint = if (timerState.isMuted) ErrorRed else BrandPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = onTestSound, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Test Sound",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Minimize",
                            tint = TextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Electric Lime Circular Progress Ring
            val progress by animateFloatAsState(
                targetValue = if (timerState.totalSeconds > 0) {
                    (timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat()).coerceIn(0f, 1f)
                } else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "ringProgress"
            )
            val isUrgent = timerState.isRunning && timerState.remainingSeconds in 1..10
            val ringColor = if (isUrgent) ErrorRed else BrandPrimary

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(204.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = SlateContainerHigh,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val min = timerState.remainingSeconds / 60
                    val sec = timerState.remainingSeconds % 60
                    Text(
                        text = String.format("%d:%02d", min, sec),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isUrgent) ErrorRed else TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            timerState.isRunning && timerState.remainingSeconds <= 4 -> "Get ready to lift"
                            timerState.isRunning -> "3s chime + vibration at end"
                            else -> "Paused"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Primary Controls: -15s, Play/Pause, +15s, Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModalAdjustButton(
                    label = "-15s",
                    modifier = Modifier.weight(1f),
                    onClick = { onAdjustTime(-15) }
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (timerState.isRunning) SlateContainerHigh else BrandPrimary,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onTogglePlayPause() }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (timerState.isRunning) TextPrimary else LimeOnAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (timerState.isRunning) "Pause" else "Start",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (timerState.isRunning) TextPrimary else LimeOnAccent
                        )
                    }
                }

                ModalAdjustButton(
                    label = "+15s",
                    modifier = Modifier.weight(1f),
                    onClick = { onAdjustTime(15) }
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateSurface,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onResetTimer() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Skip/Reset",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Preset chips: 30s, 60s, 90s, 2m, 3m
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(30 to "30s", 60 to "1m", 90 to "90s", 120 to "2m", 180 to "3m")
                presets.forEach { (sec, label) ->
                    val selected = timerState.totalSeconds == sec && timerState.isRunning
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) BrandPrimary else SlateSurface,
                        border = BorderStroke(1.dp, if (selected) BrandPrimary else HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onStartPreset(sec) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) LimeOnAccent else TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalAdjustButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateSurface,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}
