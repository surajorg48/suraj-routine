package com.suraj.routine.data

import android.content.Context
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import com.suraj.routine.R
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStreamReader
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
data class BodyViewPathsRaw(
    val vb: String = "0 95 727 1280",
    val p: Map<String, List<String>> = emptyMap()
)

@Serializable
data class BodyPathsRaw(
    val front: BodyViewPathsRaw = BodyViewPathsRaw(),
    val back: BodyViewPathsRaw = BodyViewPathsRaw()
)

data class ViewBox(
    val minX: Float,
    val minY: Float,
    val width: Float,
    val height: Float
)

data class ParsedBodyView(
    val viewBox: ViewBox,
    val paths: Map<String, List<Path>>,
    val isFront: Boolean
)

data class ParsedBodyModel(
    val front: ParsedBodyView,
    val back: ParsedBodyView
)

data class MuscleExerciseMatch(
    val dayKey: String,
    val dayLabel: String,
    val exercise: WorkoutExercise,
    val isPrimary: Boolean
)

object MuscleEngine {

    val MUSCLE_ORDER = listOf(
        "trapezius", "front-delts", "side-delts", "rear-delts",
        "chest", "lats", "upper-back", "serratus",
        "biceps", "triceps", "forearm",
        "abs", "obliques", "lower-back",
        "gluteal", "quadriceps", "hamstring", "adductors", "hip-flexors",
        "calves", "tibialis"
    )

    val INERT_SLUGS = listOf("head", "hair", "neck", "hands", "feet", "knees", "ankles")

    val MUSCLE_DISPLAY_NAMES = mapOf(
        "trapezius" to "Traps",
        "front-delts" to "Front Delts",
        "side-delts" to "Side Delts",
        "rear-delts" to "Rear Delts",
        "chest" to "Chest",
        "lats" to "Lats",
        "upper-back" to "Upper Back",
        "serratus" to "Serratus",
        "biceps" to "Biceps",
        "triceps" to "Triceps",
        "forearm" to "Forearms",
        "abs" to "Abs",
        "obliques" to "Obliques",
        "lower-back" to "Lower Back",
        "gluteal" to "Glutes",
        "quadriceps" to "Quads",
        "hamstring" to "Hamstrings",
        "adductors" to "Adductors",
        "hip-flexors" to "Hip Flexors",
        "calves" to "Calves",
        "tibialis" to "Shins"
    )

    // Balanced target weekly working sets aligned with Suraj's V6.2 program
    val WEEKLY_TARGETS = mapOf(
        "chest" to (12f to 22f),
        "lats" to (12f to 20f),
        "upper-back" to (8f to 16f),
        "front-delts" to (6f to 14f),
        "side-delts" to (10f to 16f),
        "rear-delts" to (8f to 16f),
        "biceps" to (10f to 16f),
        "triceps" to (10f to 16f),
        "forearm" to (4f to 10f),
        "abs" to (18f to 33f),
        "obliques" to (6f to 12f),
        "quadriceps" to (8f to 14f),
        "hamstring" to (8f to 14f),
        "gluteal" to (6f to 12f),
        "calves" to (6f to 12f),
        "trapezius" to (4f to 10f)
    )

    @Volatile
    private var cachedBodyModel: ParsedBodyModel? = null

    fun getBodyModel(context: Context): ParsedBodyModel {
        cachedBodyModel?.let { return it }
        synchronized(this) {
            cachedBodyModel?.let { return it }
            val parsed = loadBodyPaths(context)
            cachedBodyModel = parsed
            return parsed
        }
    }

    private fun parseViewBox(vb: String): ViewBox {
        val parts = vb.trim().split(" ").mapNotNull { it.toFloatOrNull() }
        return if (parts.size == 4) {
            ViewBox(parts[0], parts[1], parts[2], parts[3])
        } else {
            ViewBox(0f, 95f, 727f, 1280f)
        }
    }

    private fun loadBodyPaths(context: Context): ParsedBodyModel {
        val raw = try {
            val stream = context.resources.openRawResource(R.raw.body_paths)
            val reader = InputStreamReader(stream)
            val txt = reader.readText()
            reader.close()
            Json { ignoreUnknownKeys = true }.decodeFromString<BodyPathsRaw>(txt)
        } catch (e: Exception) {
            BodyPathsRaw()
        }

        fun convertView(rawView: BodyViewPathsRaw, isFront: Boolean): ParsedBodyView {
            val map = HashMap<String, List<Path>>(rawView.p.size)
            val parser = PathParser()
            rawView.p.forEach { (slug, pathStrings) ->
                val list = pathStrings.mapNotNull { d ->
                    try {
                        parser.clear()
                        parser.parsePathString(d).toPath()
                    } catch (_: Exception) {
                        null
                    }
                }
                map[slug] = list
            }
            return ParsedBodyView(parseViewBox(rawView.vb), map, isFront)
        }

        return ParsedBodyModel(
            front = convertView(raw.front, true),
            back = convertView(raw.back, false)
        )
    }

    /**
     * Exact muscle contribution weights (1.0 primary, 0.4 secondary) for every exercise in Suraj's V6.2 routine.
     */
    fun musclesForExercise(ex: WorkoutExercise): Map<String, Float> {
        val n = ex.name.lowercase()
        val mg = ex.muscleGroup.lowercase()
        val out = linkedMapOf<String, Float>()

        fun add(slug: String, weight: Float) {
            val cur = out[slug] ?: 0f
            if (weight > cur) out[slug] = weight
        }

        when {
            n.contains("incline barbell press") || n.contains("incline dumbbell press") -> {
                add("chest", 1.0f); add("front-delts", 0.5f); add("triceps", 0.4f)
            }
            n.contains("incline db fly") || n.contains("cable low-to-high") -> {
                add("chest", 1.0f); add("front-delts", 0.4f)
            }
            n.contains("decline db press") || n.contains("decline dumbbell press") ||
            n.contains("flat barbell bench") || n.contains("cable high-to-low") -> {
                add("chest", 1.0f); add("triceps", 0.4f); add("front-delts", 0.4f)
            }
            n.contains("dips") -> {
                add("chest", 1.0f); add("triceps", 0.8f); add("front-delts", 0.4f)
            }
            n.contains("lateral raise") -> {
                add("side-delts", 1.0f)
            }
            n.contains("reverse fly") || n.contains("reverse pec deck") || n.contains("face pull") -> {
                add("rear-delts", 1.0f); add("upper-back", 0.4f); add("trapezius", 0.4f)
            }
            n.contains("shoulder press") -> {
                add("front-delts", 1.0f); add("side-delts", 0.7f); add("triceps", 0.4f)
            }
            n.contains("skull crusher") || n.contains("tricep") -> {
                add("triceps", 1.0f)
            }
            n.contains("pull-ups") || n.contains("pulldown") || n.contains("pullover") -> {
                add("lats", 1.0f); add("upper-back", 0.4f); add("biceps", 0.4f)
            }
            n.contains("chin-ups") -> {
                add("lats", 1.0f); add("biceps", 0.7f); add("upper-back", 0.4f)
            }
            n.contains("seated cable row") || n.contains("single arm dumbbell row") || n.contains("barbell row") -> {
                add("lats", 1.0f); add("upper-back", 0.9f); add("biceps", 0.4f); add("rear-delts", 0.4f)
            }
            n.contains("reverse curl") -> {
                add("forearm", 1.0f); add("biceps", 0.4f)
            }
            n.contains("hammer curl") || n.contains("curl") -> {
                add("biceps", 1.0f); add("forearm", 0.5f)
            }
            n.contains("shrug") -> {
                add("trapezius", 1.0f); add("forearm", 0.3f)
            }
            n.contains("heel tap") -> {
                add("obliques", 1.0f); add("abs", 0.4f)
            }
            n.contains("cable crunch") || n.contains("weighted crunch") -> {
                add("abs", 1.0f)
            }
            n.contains("knee raise") || n.contains("leg raise") || n.contains("reverse crunch") ||
            n.contains("ab wheel") || n.contains("plank") -> {
                add("abs", 1.0f); add("obliques", 0.4f); add("hip-flexors", 0.3f)
            }
            n.contains("squat") || n.contains("leg press") -> {
                add("quadriceps", 1.0f); add("gluteal", 0.7f)
            }
            n.contains("romanian deadlift") -> {
                add("hamstring", 1.0f); add("gluteal", 0.8f); add("lower-back", 0.5f)
            }
            n.contains("leg curl") -> {
                add("hamstring", 1.0f)
            }
            n.contains("calf raise") -> {
                add("calves", 1.0f)
            }
            else -> {
                // Fallback by muscleGroup string
                if (mg.contains("chest")) add("chest", 1.0f)
                if (mg.contains("lat")) add("lats", 1.0f)
                if (mg.contains("back")) add("upper-back", 1.0f)
                if (mg.contains("rear delt")) add("rear-delts", 1.0f)
                if (mg.contains("side delt")) add("side-delts", 1.0f)
                if (mg.contains("bicep")) add("biceps", 1.0f)
                if (mg.contains("tricep")) add("triceps", 1.0f)
                if (mg.contains("abs")) add("abs", 1.0f)
                if (mg.contains("oblique")) add("obliques", 1.0f)
                if (mg.contains("quad")) add("quadriceps", 1.0f)
                if (mg.contains("hamstring")) add("hamstring", 1.0f)
                if (mg.contains("calves")) add("calves", 1.0f)
            }
        }
        return out
    }

    /**
     * Load of one workout day (planned effective sets, or completed sets if completedKeys != null).
     */
    fun loadOfDay(
        day: DayWorkout,
        completedKeys: Set<String>? = null,
        onlyExerciseId: String? = null
    ): Map<String, Float> {
        val load = mutableMapOf<String, Float>()
        day.exercises.forEach { ex ->
            if (onlyExerciseId != null && ex.id != onlyExerciseId) return@forEach
            val activeSets = if (completedKeys == null) {
                ex.workingSets.size
            } else {
                ex.workingSets.count { s -> completedKeys.contains("${day.id}_${ex.id}_${s.set}") }
            }
            if (activeSets > 0) {
                musclesForExercise(ex).forEach { (slug, factor) ->
                    load[slug] = (load[slug] ?: 0f) + (activeSets * factor)
                }
            }
        }
        if (completedKeys == null && onlyExerciseId == null && day.finisher != null) {
            // Finisher on Monday is Cable Face Pull 2 x 12
            if (day.finisher.name.contains("Face Pull", ignoreCase = true)) {
                load["rear-delts"] = (load["rear-delts"] ?: 0f) + 2f
                load["upper-back"] = (load["upper-back"] ?: 0f) + 0.8f
            }
        }
        return load
    }

    fun loadOfWeeklyPlan(days: List<DayWorkout>): Map<String, Float> {
        val total = mutableMapOf<String, Float>()
        days.forEach { day ->
            loadOfDay(day).forEach { (slug, v) ->
                total[slug] = (total[slug] ?: 0f) + v
            }
        }
        return total
    }

    /**
     * Computes completed effective sets per muscle across a calendar week (Mon..Sun containing weekDate).
     */
    fun loadOfCompletedWeek(repository: RoutineRepository, referenceDate: LocalDate = LocalDate.now()): Map<String, Float> {
        val monday = referenceDate.with(DayOfWeek.MONDAY)
        val total = mutableMapOf<String, Float>()
        for (offset in 0L..6L) {
            val d = monday.plusDays(offset)
            val key = repository.getDayKeyForDate(d)
            val workout = repository.getDayWorkout(key) ?: continue
            val doneKeys = repository.getCompletedSetKeysForDate(d)
            if (doneKeys.isNotEmpty()) {
                loadOfDay(workout, doneKeys).forEach { (slug, v) ->
                    total[slug] = (total[slug] ?: 0f) + v
                }
            }
        }
        return total
    }

    /**
     * Converts V6.2 physique audit percentages to heatmap levels (0..4) for each muscle slug.
     */
    fun auditLoadMap(progress: ProgressData?): Map<String, Float> {
        val m = mutableMapOf<String, Float>()
        progress?.muscles?.forEach { item ->
            val label = item.muscle.lowercase()
            val pct = item.percent.coerceAtLeast(0).toFloat()
            when {
                label.contains("back") -> { m["lats"] = pct; m["upper-back"] = pct; m["trapezius"] = pct * 0.85f }
                label.contains("chest") -> { m["chest"] = pct }
                label.contains("arms") -> { m["biceps"] = pct; m["triceps"] = pct; m["forearm"] = pct * 0.8f }
                label.contains("shoulder") -> { m["side-delts"] = pct; m["front-delts"] = pct }
                label.contains("rear delt") -> { m["rear-delts"] = pct }
                label.contains("upper abs") -> { m["abs"] = pct }
                label.contains("lower belly") -> { m["obliques"] = max(pct, 10f) }
            }
        }
        // Baseline lower body visibility
        m.putIfAbsent("quadriceps", 48f)
        m.putIfAbsent("hamstring", 44f)
        m.putIfAbsent("gluteal", 46f)
        m.putIfAbsent("calves", 40f)
        return m
    }

    /**
     * Converts muscle load map into 0..4 heatmap levels (relative to max worked muscle).
     */
    fun levelsOf(load: Map<String, Float>): Map<String, Int> {
        val peak = load.values.maxOrNull() ?: 0f
        if (peak <= 0f) return emptyMap()
        val levels = mutableMapOf<String, Int>()
        load.forEach { (slug, valFloat) ->
            if (valFloat > 0f) {
                val ratio = valFloat / peak
                levels[slug] = when {
                    ratio >= 0.78f -> 4
                    ratio >= 0.52f -> 3
                    ratio >= 0.28f -> 2
                    else -> 1
                }
            }
        }
        return levels
    }

    /**
     * openGym blend logic: shoulder views blend side-delts onto front-delts and rear-delts!
     */
    fun regionLevel(levels: Map<String, Int>, slug: String): Int {
        val own = levels[slug] ?: 0
        return if (slug == "front-delts" || slug == "rear-delts") {
            max(own, levels["side-delts"] ?: 0)
        } else {
            own
        }
    }

    /**
     * Maps tap coordinates back to a clickable muscle slug (checking muscles in order).
     */
    fun exercisesForMuscle(days: List<DayWorkout>, slug: String): List<MuscleExerciseMatch> {
        val results = mutableListOf<MuscleExerciseMatch>()
        days.forEach { day ->
            day.exercises.forEach { ex ->
                val weights = musclesForExercise(ex)
                val w = weights[slug]
                if (w != null && w > 0f) {
                    results.add(
                        MuscleExerciseMatch(
                            dayKey = day.id,
                            dayLabel = day.day,
                            exercise = ex,
                            isPrimary = w >= 0.7f
                        )
                    )
                }
            }
        }
        return results.sortedByDescending { it.isPrimary }
    }

    fun muscleLabel(slug: String): String {
        return MUSCLE_DISPLAY_NAMES[slug] ?: slug.replace("-", " ").replaceFirstChar { it.uppercase() }
    }

    fun targetSetsRange(slug: String): String {
        val pair = WEEKLY_TARGETS[slug] ?: return "6–14"
        return "${pair.first.toInt()}–${pair.second.toInt()}"
    }

    fun formatLikenessKg(totalKg: Long): String {
        return when {
            totalKg >= 300_000 -> "About ${(totalKg / 150_000.0).let { ((it * 10).roundToInt() / 10.0) }}× a blue whale"
            totalKg >= 50_000 -> "About ${(totalKg / 5_000.0).roundToInt()}× Asian elephants"
            totalKg >= 5_000 -> "About ${(totalKg / 1_500.0).roundToInt()}× sedans lifted"
            totalKg > 0 -> "Every rep logged locally counts toward your V-taper"
            else -> "Complete your first set to build lifetime volume"
        }
    }
}

