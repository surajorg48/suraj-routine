package com.suraj.routine.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Deterministic, idempotent Missed-Day Compensation Engine (Section 7).
 * Caps: <= +20 min, <= +8 sets, <= +3 sets per muscle, host <= 115 min total.
 * Never compensates during deload or across a deload boundary.
 */
object MakeupEngine {

    const val MAX_EXTRA_MIN_PER_HOST = 20
    const val MAX_EXTRA_SETS_PER_HOST = 8
    const val MAX_EXTRA_SETS_PER_MUSCLE = 3
    const val MAX_HOST_TOTAL_MIN = 115
    const val MAX_SUNDAY_CAP_MIN = 35

    data class MakeupItem(
        val id: String,
        val sourceDate: LocalDate,
        val sourceDayKey: String,
        val targetDate: LocalDate,
        val targetDayKey: String,
        val exerciseId: String,
        val exerciseName: String,
        val priority: String,
        val primaryMuscle: String,
        val setsToAdd: Int,
        val estimatedMinutes: Int,
        val mergedIntoExisting: Boolean,
        val status: String // "pending" | "accepted" | "skipped" | "dropped"
        ,
        val dropReason: String = ""
    )

    data class MakeupProposal(
        val items: List<MakeupItem>,
        val droppedItems: List<MakeupItem>,
        val warnings: List<String>,
        val enableSaturdayLegAddon: Boolean
    )

    private fun parseDurationMinutes(day: DayWorkout?): Int {
        val txt = day?.duration ?: return 75
        val m = Regex("~?(\\d+)").find(txt)
        return m?.groupValues?.get(1)?.toIntOrNull() ?: 75
    }

    private fun priorityRank(p: String): Int = when (p.uppercase()) {
        "P1" -> 1
        "P2" -> 2
        else -> 3
    }

    private fun compatibleHostDays(sourceDayKey: String, allowSundayMakeup: Boolean): List<String> {
        val base = when (sourceDayKey) {
            "monday" -> listOf("thursday", "monday")
            "thursday" -> listOf("monday", "thursday")
            "tuesday" -> listOf("friday", "tuesday")
            "friday" -> listOf("tuesday", "friday")
            "wednesday" -> listOf("saturday", "wednesday")
            "saturday" -> listOf("monday", "thursday")
            else -> emptyList()
        }
        return if (allowSundayMakeup) base + "sunday" else base
    }

    /**
     * Generates deterministic make-up proposals for all [missedDates].
     * Enforces: P1 before P2, P3 dropped silently, dedupe identical exercises,
     * host caps (+20 min, +8 sets, +3 per muscle, <=115 min total), and no deload carry-over.
     */
    fun computeProposal(
        database: RoutineDatabase,
        missedDates: List<LocalDate>,
        referenceDate: LocalDate,
        deloadAnchor: LocalDate = PlanEngine.DEFAULT_ANCHOR,
        allowSundayMakeup: Boolean = false
    ): MakeupProposal {
        val daysByKey = database.days.associateBy { it.id.lowercase() }
        val sortedMissed = missedDates.distinct().sorted()
        val warnings = mutableListOf<String>()
        val items = mutableListOf<MakeupItem>()
        val dropped = mutableListOf<MakeupItem>()
        var enableSatLegAddon = false

        // Track host capacity consumption
        val hostExtraSets = mutableMapOf<LocalDate, Int>()
        val hostExtraMins = mutableMapOf<LocalDate, Int>()
        val hostMuscleAdded = mutableMapOf<String, Int>() // "YYYY-MM-DD|muscle" -> sets
        val placedByHostAndEx = mutableMapOf<String, Int>() // "YYYY-MM-DD|exId" -> index in items

        fun isDeload(d: LocalDate): Boolean = PlanEngine.evaluateDeload(d, deloadAnchor).isDeloadActive

        // Candidate work items from missed sessions (P1 then P2; P3 never moved)
        data class WorkCandidate(val sourceDate: LocalDate, val sourceDayKey: String, val ex: WorkoutExercise, val defaultSets: Int)
        val candidates = mutableListOf<WorkCandidate>()
        for (mDate in sortedMissed) {
            if (isDeload(mDate)) continue // Missed deload day is skipped cleanly
            val dk = mDate.dayOfWeek.name.lowercase()
            val w = daysByKey[dk] ?: continue
            w.exercises
                .filter { it.priority.equals("P1", true) || it.priority.equals("P2", true) }
                .sortedBy { priorityRank(it.priority) }
                .forEach { ex ->
                    candidates.add(WorkCandidate(mDate, dk, ex, ex.workingSets.size.coerceAtLeast(1)))
                }
        }
        // Global sort: P1 before P2, then chronological
        candidates.sortWith(compareBy({ priorityRank(it.ex.priority) }, { it.sourceDate }))

        for (cand in candidates) {
            val ex = cand.ex
            val muscle = ex.muscleGroups.firstOrNull() ?: ex.muscleGroup.lowercase().ifBlank { "general" }
            val allowedDays = compatibleHostDays(cand.sourceDayKey, allowSundayMakeup)

            // Find candidate host dates strictly after source date (within next 7 days of source)
            val hostDates = (1L..7L).map { cand.sourceDate.plusDays(it) }
                .filter { hDate ->
                    !hDate.isBefore(referenceDate) &&
                        hDate.dayOfWeek.name.lowercase() in allowedDays
                }

            var placed = false
            var lastReason = "No compatible host within 7 days"

            for (hDate in hostDates) {
                if (isDeload(hDate)) {
                    lastReason = "Deload week boundary ($hDate) — never carried into deload"
                    continue
                }
                // Never place across a deload week between source and host
                val crossedDeload = (1L until ChronoUnit.DAYS.between(cand.sourceDate, hDate))
                    .any { isDeload(cand.sourceDate.plusDays(it)) }
                if (crossedDeload) {
                    lastReason = "Crosses deload week boundary"
                    continue
                }

                val hKey = hDate.dayOfWeek.name.lowercase()
                val hWorkout = daysByKey[hKey]
                val baseMin = if (hKey == "sunday") 0 else parseDurationMinutes(hWorkout)
                val maxAddMin = if (hKey == "sunday") MAX_SUNDAY_CAP_MIN else minOf(MAX_EXTRA_MIN_PER_HOST, MAX_HOST_TOTAL_MIN - baseMin)
                if (maxAddMin <= 0) {
                    lastReason = "Host $hKey already at 115 min cap"
                    continue
                }

                val curSets = hostExtraSets[hDate] ?: 0
                val curMins = hostExtraMins[hDate] ?: 0
                val curMuscleSets = hostMuscleAdded["$hDate|$muscle"] ?: 0

                val remainingSetsCap = (MAX_EXTRA_SETS_PER_HOST - curSets).coerceAtLeast(0)
                val remainingMuscleCap = (MAX_EXTRA_SETS_PER_MUSCLE - curMuscleSets).coerceAtLeast(0)
                val remainingMinCap = (maxAddMin - curMins).coerceAtLeast(0)

                val minPerSet = 3 // ~3 min per set incl. rest
                val desiredSets = if (cand.ex.priority.equals("P1", true)) minOf(cand.defaultSets, 3) else minOf(cand.defaultSets, 2)
                val maxSetsByTime = remainingMinCap / minPerSet
                val setsToAdd = listOf(desiredSets, remainingSetsCap, remainingMuscleCap, maxSetsByTime).minOrNull() ?: 0

                if (setsToAdd <= 0) {
                    lastReason = "Host $hDate reached cap (+${curSets} sets, +${curMins} min, $muscle +$curMuscleSets)"
                    continue
                }

                val existingKey = "$hDate|${ex.id}"
                val estMins = setsToAdd * minPerSet
                val mergesHost = hWorkout?.exercises?.any { it.id == ex.id } == true
                val prevIdx = placedByHostAndEx[existingKey]

                if (prevIdx != null) {
                    // Deduplicate identical exercise on the same host (do once with extra sets)
                    val prev = items[prevIdx]
                    items[prevIdx] = prev.copy(
                        setsToAdd = (prev.setsToAdd + setsToAdd).coerceAtMost(MAX_EXTRA_SETS_PER_MUSCLE),
                        estimatedMinutes = prev.estimatedMinutes + estMins,
                        mergedIntoExisting = true
                    )
                } else {
                    placedByHostAndEx[existingKey] = items.size
                    items.add(
                        MakeupItem(
                            id = "mk_${cand.sourceDate}_${hDate}_${ex.id}",
                            sourceDate = cand.sourceDate,
                            sourceDayKey = cand.sourceDayKey,
                            targetDate = hDate,
                            targetDayKey = hKey,
                            exerciseId = ex.id,
                            exerciseName = ex.name,
                            priority = ex.priority,
                            primaryMuscle = muscle,
                            setsToAdd = setsToAdd,
                            estimatedMinutes = estMins,
                            mergedIntoExisting = mergesHost,
                            status = "pending"
                        )
                    )
                }

                hostExtraSets[hDate] = curSets + setsToAdd
                hostExtraMins[hDate] = curMins + estMins
                hostMuscleAdded["$hDate|$muscle"] = curMuscleSets + setsToAdd
                if (cand.sourceDayKey == "wednesday" && hKey == "saturday") {
                    enableSatLegAddon = true
                }
                placed = true
                break
            }

            if (!placed) {
                dropped.add(
                    MakeupItem(
                        id = "drop_${cand.sourceDate}_${ex.id}",
                        sourceDate = cand.sourceDate,
                        sourceDayKey = cand.sourceDayKey,
                        targetDate = cand.sourceDate,
                        targetDayKey = "",
                        exerciseId = ex.id,
                        exerciseName = ex.name,
                        priority = ex.priority,
                        primaryMuscle = muscle,
                        setsToAdd = cand.defaultSets,
                        estimatedMinutes = 0,
                        mergedIntoExisting = false,
                        status = "dropped",
                        dropReason = lastReason
                    )
                )
            }
        }

        if (dropped.isNotEmpty()) {
            val grouped = dropped.groupBy { it.primaryMuscle }
            grouped.forEach { (m, list) ->
                warnings.add("${m.replaceFirstChar { it.uppercase() }}: ${list.sumOf { it.setsToAdd }} set(s) dropped (${list.first().dropReason}).")
            }
        }

        return MakeupProposal(
            items = items,
            droppedItems = dropped,
            warnings = warnings,
            enableSaturdayLegAddon = enableSatLegAddon
        )
    }
}

