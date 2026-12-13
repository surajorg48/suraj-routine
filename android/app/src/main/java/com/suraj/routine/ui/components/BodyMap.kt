package com.suraj.routine.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.MuscleEngine
import com.suraj.routine.data.ParsedBodyView
import com.suraj.routine.ui.theme.*
import kotlin.math.min

@Composable
private fun levelColor(level: Int, accent: Color, baseFill: Color): Color {
    return when (level) {
        1 -> lerp(baseFill, accent, 0.30f)
        2 -> lerp(baseFill, accent, 0.54f)
        3 -> lerp(baseFill, accent, 0.78f)
        4 -> accent
        else -> baseFill
    }
}

@Composable
fun BodyMap(
    load: Map<String, Float>,
    selectedMuscle: String? = null,
    onSelectMuscle: ((String) -> Unit)? = null,
    accentColor: Color = OgLime,
    height: Dp = 270.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bodyModel = remember(context) { MuscleEngine.getBodyModel(context) }
    val levels = remember(load) { MuscleEngine.levelsOf(load) }

    val baseMuscleColor = Color(0xFF2B2B2E)
    val silhouetteColor = Color(0xFF3A3A3E)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BodyViewCanvas(
            view = bodyModel.front,
            levels = levels,
            selectedMuscle = selectedMuscle,
            onSelectMuscle = onSelectMuscle,
            accentColor = accentColor,
            baseMuscleColor = baseMuscleColor,
            silhouetteColor = silhouetteColor,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        BodyViewCanvas(
            view = bodyModel.back,
            levels = levels,
            selectedMuscle = selectedMuscle,
            onSelectMuscle = onSelectMuscle,
            accentColor = accentColor,
            baseMuscleColor = baseMuscleColor,
            silhouetteColor = silhouetteColor,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
fun MiniBodyMap(
    load: Map<String, Float>,
    accentColor: Color = OgLime,
    height: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bodyModel = remember(context) { MuscleEngine.getBodyModel(context) }
    val levels = remember(load) { MuscleEngine.levelsOf(load) }

    val baseMuscleColor = Color(0xFF343438)
    val silhouetteColor = Color(0xFF48484D)

    Row(
        modifier = modifier
            .height(height)
            .width(height * 1.15f),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BodyViewCanvas(
            view = bodyModel.front,
            levels = levels,
            selectedMuscle = null,
            onSelectMuscle = null,
            accentColor = accentColor,
            baseMuscleColor = baseMuscleColor,
            silhouetteColor = silhouetteColor,
            isMini = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        BodyViewCanvas(
            view = bodyModel.back,
            levels = levels,
            selectedMuscle = null,
            onSelectMuscle = null,
            accentColor = accentColor,
            baseMuscleColor = baseMuscleColor,
            silhouetteColor = silhouetteColor,
            isMini = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun BodyViewCanvas(
    view: ParsedBodyView,
    levels: Map<String, Int>,
    selectedMuscle: String?,
    onSelectMuscle: ((String) -> Unit)?,
    accentColor: Color,
    baseMuscleColor: Color,
    silhouetteColor: Color,
    isMini: Boolean = false,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }

    val tapModifier = if (onSelectMuscle != null) {
        Modifier.pointerInput(view, selectedMuscle) {
            detectTapGestures { offset ->
                val vb = view.viewBox
                if (canvasSize.width <= 0f || canvasSize.height <= 0f) return@detectTapGestures
                val scale = min(canvasSize.width / vb.width, canvasSize.height / vb.height)
                val offsetX = (canvasSize.width - vb.width * scale) / 2f
                val offsetY = (canvasSize.height - vb.height * scale) / 2f

                // Map touch coordinates back into SVG coordinate space
                val svgX = (offset.x - offsetX) / scale + vb.minX
                val svgY = (offset.y - offsetY) / scale + vb.minY

                // Test bounding boxes of each drawable muscle group in SVG coordinates
                var hitSlug: String? = null
                var bestArea = Float.MAX_VALUE
                MuscleEngine.MUSCLE_ORDER.forEach { slug ->
                    val paths = view.paths[slug] ?: return@forEach
                    paths.forEach { p ->
                        val b = p.getBounds()
                        // Expand tiny muscles (forearms/delts/serratus) slightly for comfortable finger tapping
                        val pad = 16f
                        if (svgX >= b.left - pad && svgX <= b.right + pad &&
                            svgY >= b.top - pad && svgY <= b.bottom + pad
                        ) {
                            val area = b.width * b.height
                            if (area < bestArea) {
                                bestArea = area
                                hitSlug = slug
                            }
                        }
                    }
                }
                // Check blended side-delts if front/rear delts were tapped on front/back
                if (hitSlug != null) {
                    val mapped = if ((hitSlug == "front-delts" || hitSlug == "rear-delts") && (levels["side-delts"] ?: 0) > (levels[hitSlug] ?: 0)) {
                        "side-delts"
                    } else {
                        hitSlug!!
                    }
                    onSelectMuscle(mapped)
                }
            }
        }
    } else Modifier

    Canvas(modifier = modifier.then(tapModifier)) {
        canvasSize = size
        val vb = view.viewBox
        val scale = min(size.width / vb.width, size.height / vb.height)
        val dx = (size.width - vb.width * scale) / 2f - vb.minX * scale
        val dy = (size.height - vb.height * scale) / 2f - vb.minY * scale

        withTransform({
            translate(dx, dy)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            // 1. Draw inert silhouette shapes (head, hair, neck, hands, knees, ankles, feet)
            MuscleEngine.INERT_SLUGS.forEach { slug ->
                view.paths[slug]?.forEach { path ->
                    drawPath(path = path, color = silhouetteColor)
                }
            }

            // 2. Draw muscles shaded by intensity level 0..4
            MuscleEngine.MUSCLE_ORDER.forEach { slug ->
                val lvl = MuscleEngine.regionLevel(levels, slug)
                val fill = when (lvl) {
                    1 -> lerp(baseMuscleColor, accentColor, 0.32f)
                    2 -> lerp(baseMuscleColor, accentColor, 0.56f)
                    3 -> lerp(baseMuscleColor, accentColor, 0.80f)
                    4 -> accentColor
                    else -> baseMuscleColor
                }
                val isSelected = selectedMuscle != null && (
                    selectedMuscle == slug ||
                    (selectedMuscle == "side-delts" && (slug == "front-delts" || slug == "rear-delts"))
                )
                view.paths[slug]?.forEach { path ->
                    drawPath(path = path, color = fill)
                    if (!isMini) {
                        drawPath(
                            path = path,
                            color = if (isSelected) Color.White else OgBgBlack.copy(alpha = 0.45f),
                            style = Stroke(width = if (isSelected) 7f else 2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BodyMapLegend(
    lessLabel: String = "Less",
    moreLabel: String = "More",
    accentColor: Color = OgLime,
    modifier: Modifier = Modifier
) {
    val base = Color(0xFF2B2B2E)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = lessLabel,
            style = MaterialTheme.typography.labelSmall,
            color = OgLabelDim60
        )
        Spacer(modifier = Modifier.width(6.dp))
        listOf(0, 1, 2, 3, 4).forEach { lvl ->
            val col = when (lvl) {
                1 -> lerp(base, accentColor, 0.32f)
                2 -> lerp(base, accentColor, 0.56f)
                3 -> lerp(base, accentColor, 0.80f)
                4 -> accentColor
                else -> base
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(col)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = moreLabel,
            style = MaterialTheme.typography.labelSmall,
            color = OgLabelDim60
        )
    }
}

