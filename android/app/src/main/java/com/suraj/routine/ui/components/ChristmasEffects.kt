package com.suraj.routine.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgRed
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class SnowFlake(
    var xNorm: Float,
    var yNorm: Float,
    val radiusDp: Float,
    val speedNorm: Float,
    val swayAmpNorm: Float,
    val swayPhase: Float,
    val alpha: Float
)

/**
 * Lag-free 60fps Canvas snowfall layer (openGym Christmas SnowGlobe inspired).
 * Allocates all 38 particles once in remember{} and draws purely via DrawScope.drawCircle
 * with zero per-frame allocations and zero pointer consumption.
 */
@Composable
fun SnowfallOverlay(
    enabled: Boolean,
    swirlTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val flakes = remember {
        val rng = Random(20261225)
        List(38) {
            val depth = 0.35f + rng.nextFloat() * 0.65f
            SnowFlake(
                xNorm = rng.nextFloat(),
                yNorm = rng.nextFloat(),
                radiusDp = 1.2f + depth * 2.2f,
                speedNorm = 0.045f + depth * 0.055f,
                swayAmpNorm = 0.006f + rng.nextFloat() * 0.012f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.25f + depth * 0.50f
            )
        }
    }

    var frameClock by remember { mutableLongStateOf(0L) }
    var lastSwirlHandled by remember { mutableLongStateOf(0L) }

    LaunchedEffect(swirlTrigger) {
        if (swirlTrigger > 0 && swirlTrigger.toLong() != lastSwirlHandled) {
            lastSwirlHandled = swirlTrigger.toLong()
            val rng = Random(swirlTrigger)
            flakes.forEach {
                it.yNorm = rng.nextFloat() * 0.65f
            }
        }
    }

    LaunchedEffect(enabled) {
        var lastMs = 0L
        while (true) {
            withFrameMillis { ms ->
                if (lastMs == 0L) lastMs = ms
                val dt = ((ms - lastMs).coerceIn(0L, 48L)) / 1000f
                lastMs = ms
                val timeSec = ms / 1000f
                for (f in flakes) {
                    f.yNorm += f.speedNorm * dt
                    if (f.yNorm > 1.02f) {
                        f.yNorm = -0.02f
                    }
                    f.xNorm = (f.xNorm + sin(timeSec * 1.4f + f.swayPhase) * f.swayAmpNorm * dt + 1f) % 1f
                }
                frameClock = ms
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Touch frameClock so Compose redraws only the Canvas layer cleanly at display refresh rate
        val _tick = frameClock
        if (_tick >= 0L) {
            val w = size.width
            val h = size.height
            for (f in flakes) {
                drawCircle(
                    color = Color.White.copy(alpha = f.alpha),
                    radius = f.radiusDp.dp.toPx(),
                    center = Offset(f.xNorm * w, f.yNorm * h)
                )
            }
        }
    }
}

/**
 * Festive openGym-style December Christmas banner at top of HomeScreen with frost trim & snow swirl trigger.
 */
@Composable
fun ChristmasHomeBanner(
    today: LocalDate,
    onSwirlSnow: () -> Unit
) {
    val dec25 = LocalDate.of(today.year, 12, 25)
    val daysToXmas = ChronoUnit.DAYS.between(today, dec25).toInt()
    val subtitleText = when {
        daysToXmas > 1 -> "$daysToXmas days to Christmas • Tap to swirl snow"
        daysToXmas == 1 -> "Christmas Eve tomorrow • Tap to swirl snow"
        daysToXmas == 0 -> "Merry Christmas! Festive PR energy • Tap to swirl snow"
        else -> "Holiday Gains Season • Tap to swirl snow"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF101C14),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    Color(0x55FFFFFF),
                    OgGreen.copy(alpha = 0.45f),
                    OgRed.copy(alpha = 0.40f)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onSwirlSnow() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Frost cap trim line along top edge of card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.65f),
                                OgGreen.copy(alpha = 0.7f),
                                OgRed.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.65f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(OgGreen.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Park,
                        contentDescription = "Holiday Theme",
                        tint = OgGreen,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Winter Strength Season",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = OgLabel
                        )
                        Surface(
                            shape = CircleShape,
                            color = OgRed.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "DEC",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFF8A80),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        fontSize = 11.sp,
                        color = OgLabelDim60
                    )
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = "Swirl Snow",
                        tint = OgLime,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

