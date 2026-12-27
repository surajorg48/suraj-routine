package com.suraj.routine.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Pure Kotlin domain engine for V6.4:
 * - Single adherence formula (Section 1 #3)
 * - Streak ignoring rest & deload (Section 1 #5)
 * - Deload cycle re-anchored to Mon Dec 21, 2026 (Section 6.1)
 * - Deload warm-up scaling & pull-up/chin-up advice (Section 6.2)
 * - Heavy/Volume phase resolution (Section 9.1 #2)
 * - OpenGym e1RM & plate math (Section 8.4)
 */
object PlanEngine {

    val DEFAULT_ANCHOR: LocalDate = LocalDate.of(2026, 12, 21)
    val HEAVY_START: LocalDate = LocalDate.of(2026, 12, 28)
    val HEAVY_END: LocalDate = LocalDate.of(2027, 1, 31)
    val VOLUME_START: LocalDate = LocalDate.of(2027, 2, 8)
    val VOLUME_END: LocalDate = LocalDate.of(2027, 3, 14)

    /**
     * Single source of truth adherence calculation:
     * adherence(range) = (done + 0.5 * partial + rescheduledDone) / scheduledTrainingSessions
     * Excludes Sundays and UNLOGGED days from denominator when unresolved (Section 1 #3 & #4).
     */
    fun computeAdherencePercent(
        doneCount: Int,
        partialCount: Int,
        rescheduledDoneCount: Int,
        scheduledTrainingDays: Int
    ): Int {
        if (scheduledTrainingDays <= 0) return 100
        val credit = doneCount + rescheduledDoneCount + (partialCount * 0.5f)
        return ((credit / scheduledTrainingDays.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    /**
     * Computes consecutive scheduled training days completed backwards from [endDate].
     * Sundays (rest), deload days, and today-pending do NOT break the streak.
     */
    fun computeStreak(
        endDate: LocalDate,
        statusOf: (LocalDate) -> WorkoutDayStatusType
    ): Int {
        var streak = 0
        var cursor = endDate
        for (i in 0 until 400) {
            val st = statusOf(cursor)
            when (st) {
                WorkoutDayStatusType.COMPLETED, WorkoutDayStatusType.RESCHEDULED -> {
                    streak++
                    cursor = cursor.minusDays(1)
                }
                WorkoutDayStatusType.REST_DAY, WorkoutDayStatusType.DELOAD -> {
                    cursor = cursor.minusDays(1)
                }
                WorkoutDayStatusType.TODAY_PENDING -> {
                    if (cursor == endDate) cursor = cursor.minusDays(1) else break
                }
                else -> break
            }
        }
        return streak
    }

    data class DeloadEvaluation(
        val isDeloadActive: Boolean,
        val isScheduledWeek: Boolean,
        val isManualOverride: Boolean,
        val activeRangeLabel: String,
        val nextDeloadStart: LocalDate,
        val nextDeloadRangeLabel: String,
        val daysUntilNextDeload: Int,
        val upcomingDeloadWeeks: List<Pair<LocalDate, LocalDate>>,
        val summaryLine: String
    )

    /**
     * Re-anchored 5 training weeks + 1 deload week (anchor + 6*N weeks).
     * With default anchor 2026-12-21: Dec 21–27, Feb 1–7, Mar 15–21, Apr 26–May 2, 2027.
     */
    fun evaluateDeload(
        selectedDate: LocalDate,
        anchorMonday: LocalDate = DEFAULT_ANCHOR,
        weekOverrides: Map<String, Boolean> = emptyMap(),
        forceDeloadMode: Boolean = false
    ): DeloadEvaluation {
        val selMonday = selectedDate.with(DayOfWeek.MONDAY)
        val anchorMon = anchorMonday.with(DayOfWeek.MONDAY)
        val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)

        fun isScheduledWeek(mon: LocalDate): Boolean {
            val diffDays = ChronoUnit.DAYS.between(anchorMon, mon)
            val override = weekOverrides[mon.toString()]
            if (override != null) return override
            return diffDays >= 0 && Math.floorMod(diffDays, 42L) == 0L
        }

        val isSched = isScheduledWeek(selMonday)
        val hasOverride = weekOverrides.containsKey(selMonday.toString())
        val isActive = isSched || forceDeloadMode

        // Next 4 scheduled deload Mondays on or strictly after selected week
        val upcoming = mutableListOf<Pair<LocalDate, LocalDate>>()
        var scanMon = if (isSched) selMonday else selMonday.plusWeeks(1)
        var guard = 0
        while (upcoming.size < 4 && guard < 120) {
            if (isScheduledWeek(scanMon)) {
                upcoming.add(scanMon to scanMon.plusDays(6))
            }
            scanMon = scanMon.plusWeeks(1)
            guard++
        }
        val nextPair = upcoming.firstOrNull { !it.first.isBefore(selMonday) } ?: (anchorMon.plusWeeks(6) to anchorMon.plusWeeks(6).plusDays(6))
        val nextStrictlyFuture = upcoming.firstOrNull { it.first.isAfter(selMonday) } ?: nextPair
        val displayNext = if (isSched) nextStrictlyFuture else nextPair
        val activeStart = if (isSched) selMonday else displayNext.first
        val activeEnd = activeStart.plusDays(6)
        val daysUntil = ChronoUnit.DAYS.between(selectedDate, displayNext.first).toInt().coerceAtLeast(0)

        val summary = if (isActive) {
            "Weights −40%, warm-ups scaled, isolation ≥3 sets −1 set, RIR 4+, pull-ups/chin-ups reps −40%."
        } else {
            "Next deload: ${displayNext.first.format(fmt)} – ${displayNext.second.format(fmt)} ($daysUntil d away)."
        }

        return DeloadEvaluation(
            isDeloadActive = isActive,
            isScheduledWeek = isSched,
            isManualOverride = (forceDeloadMode && !isSched) || hasOverride,
            activeRangeLabel = "${activeStart.format(fmt)} – ${activeEnd.format(fmt)}",
            nextDeloadStart = displayNext.first,
            nextDeloadRangeLabel = "${displayNext.first.format(fmt)} – ${displayNext.second.format(fmt)}",
            daysUntilNextDeload = daysUntil,
            upcomingDeloadWeeks = upcoming,
            summaryLine = summary
        )
    }

    enum class TrainingPhase { STANDARD, HEAVY, DELOAD, VOLUME }

    fun getPhaseForDate(date: LocalDate, isDeload: Boolean): TrainingPhase = when {
        isDeload -> TrainingPhase.DELOAD
        !date.isBefore(HEAVY_START) && !date.isAfter(HEAVY_END) -> TrainingPhase.HEAVY
        !date.isBefore(VOLUME_START) && !date.isAfter(VOLUME_END) -> TrainingPhase.VOLUME
        else -> TrainingPhase.STANDARD
    }

    fun getPhaseLabel(phase: TrainingPhase): String = when (phase) {
        TrainingPhase.DELOAD -> "DELOAD WEEK"
        TrainingPhase.HEAVY -> "PHASE 3 • HEAVY (4×6)"
        TrainingPhase.VOLUME -> "PHASE 4 • VOLUME (4×8–10)"
        TrainingPhase.STANDARD -> "STANDARD PROGRESSION"
    }

    fun roundTo2_5(kg: Double): Double = round(kg / 2.5) * 2.5

    fun formatWeight(kg: Double): String {
        val rounded = round(kg * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString()
        else String.format(Locale.US, "%.1f", rounded)
    }

    /**
     * Exact Section 6.2 warm-up scaling rules:
     * - Computed from the effective (deloaded or heavy) working weight: ~50% / 70% / 85%, rounded to 2.5 kg.
     * - Barbell min is 20 kg empty bar.
     * - If deloaded barbell working weight <= 25 kg -> ONE bar-only set (20 kg x 8).
     * - If working weight <= 12 kg on dumbbells -> ONE light set only.
     * - Never show a warm-up weight >= working weight!
     */
    fun scaleWarmupSets(
        workingWeightKg: Double,
        isBarbell: Boolean,
        isDumbbell: Boolean,
        isCompound: Boolean = true
    ): List<WarmupTimerItem> {
        if (workingWeightKg <= 0.0) return emptyList()

        if (isBarbell && workingWeightKg <= 25.0) {
            return if (20.0 < workingWeightKg) {
                listOf(WarmupTimerItem(label = "20 kg × 8", restSeconds = 45))
            } else {
                listOf(WarmupTimerItem(label = "Empty bar × 8", restSeconds = 45))
            }
        }
        if (isDumbbell && workingWeightKg <= 12.0) {
            val light = roundTo2_5(workingWeightKg * 0.5).coerceAtLeast(2.5)
            val safe = if (light >= workingWeightKg) (workingWeightKg - 2.5).coerceAtLeast(2.5) else light
            return listOf(WarmupTimerItem(label = "${formatWeight(safe)} kg × 10", restSeconds = 30))
        }
        if (!isCompound) {
            val light = roundTo2_5(workingWeightKg * 0.5).coerceAtLeast(2.5)
            if (light >= workingWeightKg) return emptyList()
            return listOf(WarmupTimerItem(label = "${formatWeight(light)} kg × 12", restSeconds = 30))
        }

        val candidates = listOf(
            Triple(0.50, 12, 30),
            Triple(0.70, 6, 45),
            Triple(0.85, 3, 90)
        )
        val result = mutableListOf<WarmupTimerItem>()
        val usedWeights = mutableSetOf<Double>()
        for ((pct, reps, restSec) in candidates) {
            var w = roundTo2_5(workingWeightKg * pct)
            if (isBarbell && w < 20.0) w = 20.0
            if (w >= workingWeightKg) continue
            if (w > 0.0 && usedWeights.add(w)) {
                result.add(WarmupTimerItem(label = "${formatWeight(w)} kg × $reps", restSeconds = restSec))
            }
        }
        return result
    }

    /** Section 6.2 bodyweight pull-up / chin-up deload advice. */
    fun deloadPullupInstruction(method: String): String = when (method) {
        "set_cut" -> "DELOAD (Set Cut): Cut to 2 sets × 5 clean reps, no AMRAP. If you normally add weight, drop added weight completely."
        "assistance" -> "DELOAD (Assistance): Use band/assist machine (~20–30% BW off) for planned sets, stop 3+ RIR, no AMRAP."
        else -> "DELOAD (Reps Cut −40%): Keep sets, cut reps by ~40% (6–8 → 4 reps), stop ≥3 reps short of failure, no AMRAP. If weighted, drop added weight entirely."
    }

    fun isPullupOrChinup(ex: WorkoutExercise): Boolean {
        val n = ex.name.lowercase()
        return n.contains("pull-up") || n.contains("chin-up")
    }

    fun isBarbellExercise(ex: WorkoutExercise): Boolean {
        val n = ex.name.lowercase()
        val eq = ex.equipment.lowercase()
        return (n.contains("barbell") || n.contains("squat") || n.contains("bench press") || n.contains("romanian deadlift") || eq.contains("barbell")) &&
            !n.contains("dumbbell") && !n.contains("db ") && !n.contains("ez bar curl")
    }

    fun isDumbbellExercise(ex: WorkoutExercise): Boolean {
        val n = ex.name.lowercase()
        return n.contains("dumbbell") || n.contains(" db ") || n.startsWith("db ")
    }

    fun isIsolationExercise(ex: WorkoutExercise): Boolean {
        val n = ex.name.lowercase()
        return n.contains("fly") || n.contains("lateral") || n.contains("curl") || n.contains("pushdown") ||
            n.contains("extension") || n.contains("face pull") || n.contains("shrug") || n.contains("calf") ||
            n.contains("crunch") || n.contains("leg raise") || n.contains("knee raise") || n.contains("plank") ||
            n.contains("heel tap") || n.contains("ab wheel") || n.contains("pec deck") || n.contains("pullover") ||
            n.contains("straight-arm")
    }

    /** Epley estimated 1RM (matches OpenGym progression formula). */
    fun estimate1RM(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return round((weightKg * (1.0 + reps / 30.0)) * 10.0) / 10.0
    }

    /**
     * Barbell plate math per side (20 kg standard bar).
     * Default plates: [20.0, 10.0, 5.0, 2.5, 1.25].
     */
    fun calculatePlatesPerSide(
        targetWeightKg: Double,
        barKg: Double = 20.0,
        availablePlates: List<Double> = listOf(20.0, 10.0, 5.0, 2.5, 1.25)
    ): List<Double> {
        if (targetWeightKg <= barKg) return emptyList()
        var perSide = (targetWeightKg - barKg) / 2.0
        val out = mutableListOf<Double>()
        for (plate in availablePlates.sortedDescending()) {
            while (perSide + 0.01 >= plate) {
                out.add(plate)
                perSide -= plate
            }
        }
        return out
    }

    /** Recomposition decision card (Section 9.6). */
    data class RecompDecision(
        val status: String, // "on_track" | "trim" | "add_carbs" | "info"
        val title: String,
        val advice: String
    )

    fun evaluateRecompDecision(
        entries: List<WeeklyCheckEntry>,
        anyMainLiftStalled: Boolean = false
    ): RecompDecision {
        val sorted = entries.filter { it.weightKg != null || it.waistCm != null }.sortedBy { it.date }
        if (sorted.size < 2) {
            return RecompDecision(
                status = "info",
                title = "Recomp Baseline Active",
                advice = "Log Monday morning weight (0.05 kg) & waist (cm) each week. Primary metrics: waist & strength."
            )
        }
        val latest = sorted.last()
        val twoWksAgoDate = runCatching { LocalDate.parse(latest.date).minusDays(14) }.getOrNull()
        val earlier = sorted.firstOrNull {
            val d = runCatching { LocalDate.parse(it.date) }.getOrNull()
            d != null && twoWksAgoDate != null && !d.isAfter(twoWksAgoDate.plusDays(4))
        } ?: sorted.first()

        val wLatest = latest.weightKg
        val wEarlier = earlier.weightKg
        val waLatest = latest.waistCm
        val waEarlier = earlier.waistCm

        val daysSpan = runCatching {
            ChronoUnit.DAYS.between(LocalDate.parse(earlier.date), LocalDate.parse(latest.date))
        }.getOrDefault(14L).coerceAtLeast(7L)
        val weeks = daysSpan / 7.0

        val waistDelta = if (waLatest != null && waEarlier != null) waLatest - waEarlier else null
        val weeklyDrop = if (wLatest != null && wEarlier != null) (wEarlier - wLatest) / weeks else null

        if (waistDelta != null && waistDelta >= 0.5) {
            return RecompDecision(
                status = "trim",
                title = "Waist Up ≥ 0.5 cm vs 2 Weeks Ago",
                advice = "Remove the extra roti/banana for 2 weeks. Keep protein at 140 g & night walk 20–30 min."
            )
        }
        if (weeklyDrop != null && weeklyDrop > 0.3 && anyMainLiftStalled) {
            return RecompDecision(
                status = "add_carbs",
                title = "Dropping > 0.3 kg/wk & Lift Stalled",
                advice = "Add 1 roti on heavy days (Mon, Wed, Thu) to protect strength & recovery."
            )
        }
        return RecompDecision(
            status = "on_track",
            title = "On Track. Keep Going.",
            advice = "Weight & waist trends fit recomposition. Hold 140 g protein & day-type carb cycling."
        )
    }

    /** Formats a numeric diff cleanly avoiding "-0.0". */
    fun formatSignedDelta(value: Double, unit: String): String {
        val cleaned = if (abs(value) < 0.01) 0.0 else value
        return String.format(Locale.US, "%+.2f %s", cleaned, unit)
    }
}

