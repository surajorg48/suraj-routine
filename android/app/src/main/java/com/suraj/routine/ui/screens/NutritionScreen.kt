package com.suraj.routine.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.suraj.routine.data.BellyFatRuleItem
import com.suraj.routine.data.CustomProteinSource
import com.suraj.routine.data.MealPlanItem
import com.suraj.routine.data.ProteinSourceItem
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.LocalAccentColor
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgGreen
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgOrange
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgRed
import com.suraj.routine.ui.theme.OgSurface
import com.suraj.routine.ui.theme.OgSurface2
import kotlinx.coroutines.delay

@Composable
fun NutritionScreen(
    repository: RoutineRepository
) {
    val database = repository.database
    val nutrition = database.nutrition
    val currentProtein by repository.proteinGrams.collectAsState()
    val customSources by repository.customProteinSources.collectAsState()
    val accent = LocalAccentColor.current

    var showAddFoodDialog by remember { mutableStateOf(false) }
    var lastAddedBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lastAddedBanner) {
        if (lastAddedBanner != null) {
            delay(2200L)
            lastAddedBanner = null
        }
    }

    val targetGrams = com.suraj.routine.data.AppVersion.DEFAULT_PROTEIN_TARGET_G.toFloat()
    val progress = (currentProtein / targetGrams).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "proteinProgress"
    )
    val hitTarget = currentProtein >= com.suraj.routine.data.AppVersion.DEFAULT_PROTEIN_TARGET_G

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OgBgBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Protein Hero Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = OgSurface,
                border = BorderStroke(1.dp, OgRaisedLine)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("DAILY PROTEIN • ${com.suraj.routine.data.AppVersion.VERSION_LABEL} RECOMP", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
                            Text("Today's Intake", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                            Text(
                                text = if (hitTarget) "Daily target reached ✓ (range 135–145 g)" else "${(140 - currentProtein).coerceAtLeast(0)}g remaining to 140g (135–145g)",
                                fontSize = 12.sp,
                                color = if (hitTarget) OgGreen else OgLabelDim60
                            )
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${currentProtein}g",
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (hitTarget) OgGreen else accent
                            )
                            Text(
                                text = " / 140g",
                                fontSize = 13.sp,
                                color = OgLabelDim60,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (hitTarget) OgGreen else accent,
                        trackColor = OgSurface2
                    )

                    if (lastAddedBanner != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = OgGreen.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = lastAddedBanner!!,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OgGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = OgSurface2,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    repository.addProtein(20)
                                    lastAddedBanner = "+20g added to today's intake!"
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 9.dp)) {
                                Text("+20g Snack", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLabel)
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = accent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    repository.addProtein(30)
                                    lastAddedBanner = "+30g added to today's intake!"
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 9.dp)) {
                                Text("+30g Meal", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LimeOnAccent)
                            }
                        }

                        IconButton(
                            onClick = { repository.resetProtein() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(OgSurface2)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = OgLabelDim60, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Interactive Protein Sources Header + "+ Add Custom Food" button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Protein Sources (Tap to Add)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                    Text("Tap any item below to log its protein immediately", fontSize = 11.sp, color = OgLabelDim60)
                }
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showAddFoodDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Text("Custom Food", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
                    }
                }
            }
        }

        // User's Custom Foods
        items(customSources, key = { it.id }) { src ->
            CustomProteinCard(
                source = src,
                onAdd = {
                    repository.addProtein(src.grams)
                    lastAddedBanner = "Added +${src.grams}g (${src.food})!"
                },
                onDelete = { repository.deleteCustomProteinSource(src.id) }
            )
        }

        // V6.2 Built-in Sources (Interactive Tap-to-Add!)
        items(nutrition?.proteinSources ?: emptyList()) { src ->
            val grams = repository.parseProteinGrams(src.protein)
            ProteinSourceCard(
                source = src,
                parsedGrams = grams,
                onTapAdd = {
                    if (grams > 0) {
                        repository.addProtein(grams)
                        lastAddedBanner = "Added +${grams}g (${src.food})!"
                    }
                }
            )
        }

        // Daily Meal Plan
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Daily Meal Plan (${nutrition?.mealPlanTotal ?: "140g Protein (135–145g)"})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = OgLabel
            )
        }

        items(nutrition?.mealPlan ?: emptyList()) { meal ->
            MealPlanCard(meal = meal)
        }

        // Belly Fat Rules
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Food Non-Negotiables & Belly Fat Rules",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = OgLabel
            )
            if (!nutrition?.bellyFatPhilosophy.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = OgOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, OgOrange.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = nutrition.bellyFatPhilosophy,
                        fontSize = 12.sp,
                        color = OgOrange,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        items(nutrition?.bellyFatRules ?: emptyList()) { rule ->
            BellyRuleCard(rule = rule)
        }
    }

    if (showAddFoodDialog) {
        AddCustomFoodDialog(
            onDismiss = { showAddFoodDialog = false },
            onSave = { food, serving, grams, logNow ->
                val saved = repository.addCustomProteinSource(food, serving, grams)
                if (saved != null && logNow) {
                    repository.addProtein(saved.grams)
                    lastAddedBanner = "Added custom +${saved.grams}g (${saved.food})!"
                }
                showAddFoodDialog = false
            }
        )
    }
}

@Composable
fun ProteinSourceCard(
    source: ProteinSourceItem,
    parsedGrams: Int,
    onTapAdd: () -> Unit
) {
    val accent = LocalAccentColor.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onTapAdd() },
        shape = RoundedCornerShape(14.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, OgRaisedLine)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(source.food, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                Text("${source.serving} • ${source.cost}", fontSize = 11.sp, color = OgLabelDim60)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (source.costPerGram.isNotEmpty()) {
                    Text(source.costPerGram, fontSize = 10.sp, color = OgLabelDim60)
                }
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "+${parsedGrams}g",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomProteinCard(
    source: CustomProteinSource,
    onAdd: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = LocalAccentColor.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onAdd() },
        shape = RoundedCornerShape(14.dp),
        color = OgSurface2,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${source.food} (Custom)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                Text(source.serving, fontSize = 11.sp, color = OgLabelDim60)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.18f)) {
                    Text(
                        text = "+${source.grams}g",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OgRed, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AddCustomFoodDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Boolean) -> Unit
) {
    val accent = LocalAccentColor.current
    var food by remember { mutableStateOf("") }
    var serving by remember { mutableStateOf("") }
    var grams by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OgSurface,
            border = BorderStroke(1.dp, OgRaisedLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add Custom Protein Food", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = OgLabel)
                OutlinedTextField(
                    value = food,
                    onValueChange = { food = it },
                    label = { Text("Food Name (e.g. Whey Shake)", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = OgRaisedLine, focusedTextColor = OgLabel, unfocusedTextColor = OgLabel),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = serving,
                        onValueChange = { serving = it },
                        label = { Text("Serving (e.g. 1 glass)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = OgRaisedLine, focusedTextColor = OgLabel, unfocusedTextColor = OgLabel),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = grams,
                        onValueChange = { grams = it.filter { c -> c.isDigit() } },
                        label = { Text("Protein (g)", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = OgRaisedLine, focusedTextColor = OgLabel, unfocusedTextColor = OgLabel),
                        modifier = Modifier.weight(0.75f)
                    )
                }
                val parsedG = grams.toIntOrNull() ?: 0
                val valid = food.isNotBlank() && parsedG > 0
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OgSurface2,
                        modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = valid) {
                            onSave(food, serving, parsedG, false)
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text("Save Only", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OgLabel) }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (valid) accent else OgSurface2,
                        modifier = Modifier.weight(1.2f).height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = valid) {
                            onSave(food, serving, parsedG, true)
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text("Save & Log +${parsedG}g", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (valid) LimeOnAccent else OgLabelDim60) }
                    }
                }
            }
        }
    }
}

@Composable
fun MealPlanCard(meal: MealPlanItem) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, OgRaisedLine)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(meal.meal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
                Text(meal.foods, fontSize = 12.sp, color = OgLabelDim60)
            }
            Surface(shape = CircleShape, color = OgGreen.copy(alpha = 0.16f)) {
                Text(
                    text = "+${meal.protein}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = OgGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun BellyRuleCard(rule: BellyFatRuleItem) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = OgSurface,
        border = BorderStroke(1.dp, OgRaisedLine)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(rule.rule, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OgLabel)
            Spacer(modifier = Modifier.height(2.dp))
            Text(rule.reason, fontSize = 12.sp, color = OgLabelDim60)
        }
    }
}
