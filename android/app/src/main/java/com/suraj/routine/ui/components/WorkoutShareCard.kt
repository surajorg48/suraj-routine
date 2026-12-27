package com.suraj.routine.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.suraj.routine.data.AppVersion
import com.suraj.routine.data.MuscleEngine
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.OgBlue
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgLime
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * OpenGym-inspired Workout Complete Summary Modal (Section 8.2)
 * with auto-end notice + Reopen button, PR badges, Muscle Map, and Share Card launch.
 */
@Composable
fun WorkoutCompleteDialog(
    repository: RoutineRepository,
    date: LocalDate,
    workoutTitle: String,
    durationMin: Int,
    volumeKg: Double,
    setsDone: Int,
    endTime: String?,
    isAutoEnded: Boolean,
    prsHit: List<String>,
    onReopen: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val dayKey = repository.getDayKeyForDate(date)
    val workout = repository.getDayWorkout(dayKey)
    val completedKeys = repository.getCompletedSetKeysForDate(date)
    val trainedLoad = remember(date, completedKeys) {
        if (workout != null) MuscleEngine.loadOfDay(workout, completedKeys) else emptyMap()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = OgGreen, modifier = Modifier.size(44.dp))
                Text("Workout complete!", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = OgLabel)
                Text(workoutTitle, fontSize = 13.sp, color = OgLime, fontWeight = FontWeight.SemiBold)

                if (isAutoEnded && !endTime.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OgOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, OgOrange.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Ended by itself after a quiet spell. Saved as ending at $endTime, after your last set and its rest.",
                                fontSize = 11.sp,
                                color = OgLabel
                            )
                            Text(
                                "Reopen workout",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OgOrange,
                                modifier = Modifier.clickable { onReopen() }
                            )
                        }
                    }
                }

                // KPI row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryStatBox("DURATION", "${durationMin}m", OgBlue, Modifier.weight(1f))
                    SummaryStatBox("VOLUME", "${volumeKg.toInt()} kg", OgLime, Modifier.weight(1f))
                    SummaryStatBox("SETS", "$setsDone", OgGreen, Modifier.weight(1f))
                }

                if (prsHit.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OgLime.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("PRs HIT TODAY", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = OgLime)
                            prsHit.take(4).forEach { pr ->
                                Text("• $pr", fontSize = 12.sp, color = OgLabel, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Muscle Map: "What you just trained"
                if (trainedLoad.isNotEmpty()) {
                    Text("What you just trained", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
                    BodyMap(
                        load = trainedLoad,
                        selectedMuscle = null,
                        onSelectMuscle = null,
                        accentColor = OgLime,
                        height = 140.dp
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Share, null, tint = OgLime, modifier = Modifier.size(16.dp))
                        Text(" Share", color = OgLime, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatBox(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(12.dp), color = OgSurface2, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OgLabelDim60)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
        }
    }
}

/**
 * 5-Tab Share Workout Card Modal (Section 8.3):
 * Classic (1080×1080) / Photo (1080×1920) / Lifts / Sticker (transparent PNG) / All sets.
 * Exports to cache only and invokes Android Share Sheet.
 */
@Composable
fun ShareWorkoutCardDialog(
    workoutTitle: String,
    date: LocalDate,
    durationMin: Int,
    volumeKg: Double,
    setsDone: Int,
    prsHit: List<String>,
    liftLines: List<String>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tabs = listOf("Classic", "Photo", "Lifts", "Sticker", "All sets")
    var activeTab by remember { mutableStateOf("Classic") }
    var showVolume by remember { mutableStateOf(true) }
    var showDuration by remember { mutableStateOf(true) }
    var showPrs by remember { mutableStateOf(true) }
    var showDate by remember { mutableStateOf(true) }
    var showAppName by remember { mutableStateOf(true) }
    var bgPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var accentHex by remember { mutableStateOf(android.graphics.Color.parseColor("#A3E635")) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) bgPhotoUri = uri
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Share Workout Card", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, null, tint = OgLabelDim60)
                    }
                }

                // 5 tabs
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    tabs.forEach { tab ->
                        val sel = activeTab == tab
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) OgLime else OgSurface2,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { activeTab = tab }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                Text(tab, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (sel) LimeOnAccent else OgLabel)
                            }
                        }
                    }
                }

                // Live Preview Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (activeTab == "Sticker") Color(0xFF222222) else Color(0xFF0A0A0A),
                    border = BorderStroke(1.dp, Color(accentHex).copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().height(170.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            if (showAppName) Text("SURAJ ROUTINE • ${AppVersion.VERSION_LABEL}", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(accentHex))
                            Text(workoutTitle, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                            if (showDate) Text(date.toString(), fontSize = 11.sp, color = Color(0xFFAAAAAA))
                        }
                        if (activeTab == "Lifts" || activeTab == "All sets") {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                liftLines.take(if (activeTab == "Lifts") 4 else 6).forEach { ln ->
                                    Text(ln, fontSize = 10.sp, color = Color.White, maxLines = 1)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (showVolume) Text("${volumeKg.toInt()} kg", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(accentHex))
                            if (showDuration) Text("${durationMin} min", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("$setsDone sets", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        if (showPrs && prsHit.isNotEmpty()) {
                            Text("PRs: ${prsHit.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(accentHex))
                        }
                    }
                }

                // Accent colors
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Highlight:", fontSize = 11.sp, color = OgLabelDim60)
                    listOf("#A3E635", "#FF9F0A", "#0A84FF", "#30D158", "#FF453A").forEach { hex ->
                        val cInt = android.graphics.Color.parseColor(hex)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(cInt))
                                .clickable { accentHex = cInt }
                        )
                    }
                    if (activeTab == "Photo") {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface2,
                            modifier = Modifier.clip(CircleShape).clickable { picker.launch("image/*") }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PhotoCamera, null, tint = OgBlue, modifier = Modifier.size(14.dp))
                                Text(" Pick", fontSize = 10.sp, color = OgBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Compact show/hide toggles
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Vol", fontSize = 11.sp, color = OgLabel); Switch(showVolume, { showVolume = it }) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Dur", fontSize = 11.sp, color = OgLabel); Switch(showDuration, { showDuration = it }) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("PRs", fontSize = 11.sp, color = OgLabel); Switch(showPrs, { showPrs = it }) }
                }

                Button(
                    onClick = {
                        shareRenderedCardPng(
                            context = context,
                            tab = activeTab,
                            title = workoutTitle,
                            dateStr = if (showDate) date.toString() else "",
                            volumeKg = if (showVolume) volumeKg else null,
                            durationMin = if (showDuration) durationMin else null,
                            setsDone = setsDone,
                            prsHit = if (showPrs) prsHit else emptyList(),
                            liftLines = liftLines,
                            showAppName = showAppName,
                            accentColor = accentHex,
                            bgPhotoUri = bgPhotoUri
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OgLime, contentColor = LimeOnAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Text("  Export & Share PNG", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun shareRenderedCardPng(
    context: Context,
    tab: String,
    title: String,
    dateStr: String,
    volumeKg: Double?,
    durationMin: Int?,
    setsDone: Int,
    prsHit: List<String>,
    liftLines: List<String>,
    showAppName: Boolean,
    accentColor: Int,
    bgPhotoUri: Uri?
) {
    val w = 1080
    val h = if (tab == "Classic") 1080 else 1920
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    if (tab != "Sticker") {
        if (tab == "Photo" && bgPhotoUri != null) {
            runCatching {
                context.contentResolver.openInputStream(bgPhotoUri)?.use { inp ->
                    val bg = BitmapFactory.decodeStream(inp)
                    if (bg != null) canvas.drawBitmap(bg, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), null)
                }
            }
            val dim = Paint().apply { color = android.graphics.Color.argb(150, 0, 0, 0) }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), dim)
        } else {
            canvas.drawColor(android.graphics.Color.parseColor("#0B0B0D"))
        }
    }

    val pAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 68f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E5E5E7")
        textSize = 42f
    }
    val pDim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#9A9AA0")
        textSize = 36f
    }

    var y = 160f
    if (showAppName) {
        canvas.drawText("SURAJ ROUTINE • ${AppVersion.VERSION_LABEL}", 80f, y, pAccent)
        y += 90f
    }
    canvas.drawText(title.take(26), 80f, y, pTitle)
    y += 70f
    if (dateStr.isNotBlank()) {
        canvas.drawText(dateStr, 80f, y, pDim)
        y += 90f
    }

    val metrics = buildList {
        if (volumeKg != null) add("Volume: ${volumeKg.toInt()} kg")
        if (durationMin != null) add("Duration: ${durationMin} min")
        add("Sets: $setsDone")
    }
    metrics.forEach { m ->
        canvas.drawText(m, 80f, y, pAccent)
        y += 72f
    }

    if (prsHit.isNotEmpty()) {
        y += 30f
        canvas.drawText("PRs Hit: ${prsHit.size}", 80f, y, pTitle.apply { textSize = 48f })
        y += 60f
        prsHit.take(4).forEach { pr ->
            canvas.drawText("• $pr", 80f, y, pBody)
            y += 54f
        }
    }

    if (tab == "Lifts" || tab == "All sets") {
        y += 40f
        val limit = if (tab == "Lifts") 8 else 16
        liftLines.take(limit).forEach { ln ->
            canvas.drawText(ln.take(36), 80f, y, pDim)
            y += 52f
        }
    }

    val cacheFile = File(context.cacheDir, "share_workout_${System.currentTimeMillis()}.png")
    FileOutputStream(cacheFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

    val uri = androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        cacheFile
    )
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Workout Card"))
}

