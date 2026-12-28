package com.suraj.routine.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.suraj.routine.R
import com.suraj.routine.service.NotificationDefaults
import com.suraj.routine.service.NotificationRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.InputStreamReader
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

data class WeeklyLog(
    val bodyweight: String = "",
    val belly: String = "",
    val sleep: String = "",
    val notes: String = "",
    val lifts: Map<String, List<String>> = emptyMap() // "Incline Barbell Press" -> ["60", "60", "60", "60"]
)

enum class WorkoutDayStatusType {
    REST_DAY,
    COMPLETED,
    PARTIAL,
    MISSED,
    RESCHEDULED,
    DELOAD,
    UNLOGGED,
    TODAY_PENDING,
    FUTURE
}

data class DayCalendarStatus(
    val date: LocalDate,
    val dayKey: String,
    val status: WorkoutDayStatusType,
    val completedSetsCount: Int,
    val totalSetsCount: Int,
    val title: String
)

class RoutineRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private var _database: RoutineDatabase? = null
    val database: RoutineDatabase
        get() {
            if (_database == null) {
                _database = loadDatabase()
            }
            return _database ?: RoutineDatabase()
        }

    // Map of dayId (e.g. "monday", "tuesday") -> DayWorkout
    val daysMap: Map<String, DayWorkout> by lazy {
        database.days.associateBy { it.id.lowercase() }
    }

    // Active selected calendar date for workout logging (defaults to Today)
    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    // Completed sets set for the currently selected date: e.g. "monday_ex_1_1"
    private val _completedSets = MutableStateFlow<Set<String>>(emptySet())
    val completedSets: StateFlow<Set<String>> = _completedSets.asStateFlow()

    // Daily protein for selected date
    private val _proteinGrams = MutableStateFlow(0)
    val proteinGrams: StateFlow<Int> = _proteinGrams.asStateFlow()

    // Daily mobility status for selected date
    private val _mobilityCompleted = MutableStateFlow(false)
    val mobilityCompleted: StateFlow<Boolean> = _mobilityCompleted.asStateFlow()

    // Gym In/Out session timing for selected date
    data class GymSessionTime(
        val inTime: String? = null,
        val outTime: String? = null,
        val totalMinutes: Int? = null,
        val isCompleted: Boolean = false
    )

    private val _gymSessionTime = MutableStateFlow(GymSessionTime())
    val gymSessionTime: StateFlow<GymSessionTime> = _gymSessionTime.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _customSounds = MutableStateFlow<List<CustomSoundItem>>(emptyList())
    val customSounds: StateFlow<List<CustomSoundItem>> = _customSounds.asStateFlow()

    private val _customProteinSources = MutableStateFlow<List<CustomProteinSource>>(emptyList())
    val customProteinSources: StateFlow<List<CustomProteinSource>> = _customProteinSources.asStateFlow()

    private val _dailyHabits = MutableStateFlow(DailyHabitsState())
    val dailyHabits: StateFlow<DailyHabitsState> = _dailyHabits.asStateFlow()

    private val _cardioDone = MutableStateFlow(false)
    val cardioDone: StateFlow<Boolean> = _cardioDone.asStateFlow()

    private val _weighIns = MutableStateFlow<List<WeeklyCheckEntry>>(emptyList())
    val weighIns: StateFlow<List<WeeklyCheckEntry>> = _weighIns.asStateFlow()

    private val _photoCheckIns = MutableStateFlow<List<PhotoCheckIn>>(emptyList())
    val photoCheckIns: StateFlow<List<PhotoCheckIn>> = _photoCheckIns.asStateFlow()

    private val _waterEntries = MutableStateFlow<List<WaterEntry>>(emptyList())
    val waterEntries: StateFlow<List<WaterEntry>> = _waterEntries.asStateFlow()

    private val _checklistTickVersion = MutableStateFlow(0)
    val checklistTickVersion: StateFlow<Int> = _checklistTickVersion.asStateFlow()

    private val _notificationRecords = MutableStateFlow<List<NotificationRecord>>(emptyList())
    val notificationRecords: StateFlow<List<NotificationRecord>> = _notificationRecords.asStateFlow()

    private val syncExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    init {
        // Load initial state for today & settings
        _appSettings.value = readAppSettings()
        _customSounds.value = readCustomSounds()
        _customProteinSources.value = readCustomProteinSources()
        _weighIns.value = readWeighIns()
        _photoCheckIns.value = readPhotoCheckIns()
        _waterEntries.value = readWaterEntries()
        _notificationRecords.value = readNotificationRecords()
        if (!prefs.contains("device_id")) {
            prefs.edit().putString("device_id", "and-${java.util.UUID.randomUUID().toString().take(8)}").apply()
        }
        refreshStateForDate(LocalDate.now())
    }

    private fun loadDatabase(): RoutineDatabase {
        return try {
            val inputStream = context.resources.openRawResource(R.raw.routine_data)
            val reader = InputStreamReader(inputStream)
            val content = reader.readText()
            reader.close()
            val parsed = json.decodeFromString<RoutineDatabase>(content)
            Log.d("RoutineRepository", "Database loaded successfully! Days count: ${parsed.days.size}")
            parsed
        } catch (e: Exception) {
            Log.e("RoutineRepository", "CRITICAL ERROR decoding routine database", e)
            RoutineDatabase()
        }
    }

    fun setSelectedDate(date: LocalDate) {
        _selectedDate.value = date
        refreshStateForDate(date)
    }

    internal fun refreshStateForDate(date: LocalDate) {
        val dateStr = date.toString()
        val sets = prefs.getStringSet("sets_$dateStr", emptySet()) ?: emptySet()
        _completedSets.value = sets
        _proteinGrams.value = prefs.getInt("protein_$dateStr", 0)
        _mobilityCompleted.value = prefs.getBoolean("mobility_$dateStr", false)

        val inTime = prefs.getString("gym_in_$dateStr", null)
        val outTime = prefs.getString("gym_out_$dateStr", null)
        val duration = if (prefs.contains("gym_duration_min_$dateStr")) prefs.getInt("gym_duration_min_$dateStr", 0) else null
        val done = prefs.getBoolean("gym_session_done_$dateStr", false)
        _gymSessionTime.value = GymSessionTime(inTime, outTime, duration, done)
        _cardioDone.value = prefs.getBoolean("cardio_done_$dateStr", false)
        _dailyHabits.value = readDailyHabits(date)
    }

    fun getDayKeyForDate(date: LocalDate): String {
        return when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "monday"
            DayOfWeek.TUESDAY -> "tuesday"
            DayOfWeek.WEDNESDAY -> "wednesday"
            DayOfWeek.THURSDAY -> "thursday"
            DayOfWeek.FRIDAY -> "friday"
            DayOfWeek.SATURDAY -> "saturday"
            DayOfWeek.SUNDAY -> "sunday"
            null -> "monday"
        }
    }

    fun getTodayDayKey(): String {
        return getDayKeyForDate(LocalDate.now())
    }

    fun getDayWorkout(dayKey: String): DayWorkout? {
        return daysMap[dayKey.lowercase()] ?: database.days.firstOrNull { it.id.equals(dayKey, ignoreCase = true) }
    }

    // -------------------------------------------------------------
    // DATE-BASED SET CHECKLIST TRACKING
    // -------------------------------------------------------------
    fun isSetCompleted(date: LocalDate, dayId: String, exerciseId: String, setIndex: Int): Boolean {
        val key = "${dayId}_${exerciseId}_$setIndex"
        return if (date == _selectedDate.value) {
            _completedSets.value.contains(key)
        } else {
            val sets = prefs.getStringSet("sets_${date}", emptySet()) ?: emptySet()
            sets.contains(key)
        }
    }

    fun toggleSetCompletion(date: LocalDate, dayId: String, exerciseId: String, setIndex: Int) {
        val dateStr = date.toString()
        val key = "${dayId}_${exerciseId}_$setIndex"
        val current = (prefs.getStringSet("sets_$dateStr", emptySet()) ?: emptySet()).toMutableSet()

        if (current.contains(key)) {
            current.remove(key)
        } else {
            current.add(key)
            recordGymInTimeIfEmpty(date)
        }

        prefs.edit().putStringSet("sets_$dateStr", current).apply()

        // Track that this date had activity in history
        val recordedDates = (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet()).toMutableSet()
        if (current.isNotEmpty()) {
            recordedDates.add(dateStr)
        } else {
            recordedDates.remove(dateStr)
        }
        prefs.edit().putStringSet("recorded_workout_dates", recordedDates).apply()

        if (date == _selectedDate.value) {
            _completedSets.value = current
        }
        autoSyncIfConnected()
    }

    // Custom weight, reps, and actual RIR per set logged on that date
    fun getCustomSetData(date: LocalDate, dayId: String, exerciseId: String, setIndex: Int): Pair<String, String> {
        val prefix = "set_val_${date}_${dayId}_${exerciseId}_$setIndex"
        val weight = prefs.getString("${prefix}_w", "") ?: ""
        val reps = prefs.getString("${prefix}_r", "") ?: ""
        return Pair(weight, reps)
    }

    fun getCustomSetRir(date: LocalDate, dayId: String, exerciseId: String, setIndex: Int): String {
        val prefix = "set_val_${date}_${dayId}_${exerciseId}_$setIndex"
        return prefs.getString("${prefix}_rir", "") ?: ""
    }

    fun saveCustomSetData(
        date: LocalDate,
        dayId: String,
        exerciseId: String,
        setIndex: Int,
        weight: String,
        reps: String,
        rir: String = getCustomSetRir(date, dayId, exerciseId, setIndex)
    ) {
        val prefix = "set_val_${date}_${dayId}_${exerciseId}_$setIndex"
        prefs.edit()
            .putString("${prefix}_w", weight)
            .putString("${prefix}_r", reps)
            .putString("${prefix}_rir", rir)
            .apply()
    }

    fun saveCustomSetRir(date: LocalDate, dayId: String, exerciseId: String, setIndex: Int, rir: String) {
        val prefix = "set_val_${date}_${dayId}_${exerciseId}_$setIndex"
        prefs.edit().putString("${prefix}_rir", rir).apply()
    }

    fun toggleCardioCompleted(date: LocalDate) {
        val dateStr = date.toString()
        val next = !prefs.getBoolean("cardio_done_$dateStr", false)
        prefs.edit().putBoolean("cardio_done_$dateStr", next).apply()
        if (date == _selectedDate.value) _cardioDone.value = next
    }

    /** Resolves "your current weight" on Saturday or falls back to the last logged phone weight before falling back to plan default. */
    fun getResolvedDefaultWeight(date: LocalDate, dayId: String, exercise: WorkoutExercise, setIndex: Int): String {
        val wsDefault = exercise.workingSets.getOrNull(setIndex)?.defaultWeight ?: ""
        val isPromptWeight = wsDefault.contains("current", ignoreCase = true) || wsDefault.isBlank()
        if (isPromptWeight) {
            val recordedDates = (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet())
                .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
                .filter { it < date }
                .sortedDescending()
            for (d in recordedDates) {
                val (prevW, _) = getCustomSetData(d, dayId, exercise.id, setIndex)
                if (prevW.isNotBlank() && prevW != "BW") {
                    return prevW
                }
            }
        }
        return wsDefault
    }

    /** E3 Progression Engine: +1 step when top of rep range met at/below target RIR; -1 step if missed lower end 2 sessions in a row. */
    fun getProgressionSuggestion(date: LocalDate, dayId: String, exercise: WorkoutExercise): ProgressionSuggestion? {
        val deload = getDeloadState(date)
        if (deload.isDeloadActive) {
            return ProgressionSuggestion(
                type = ProgressionType.DELOAD,
                message = "DELOAD (−40% weights): Same sets & reps, stop shy of failure."
            )
        }
        val recordedDates = (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet())
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .filter { it <= date && getDayKeyForDate(it) == dayId }
            .sortedDescending()
        if (recordedDates.isEmpty()) return null

        val setsCount = exercise.workingSets.size.coerceAtLeast(1)
        val rangeNums = Regex("(\\d+)\\s*[–-]\\s*(\\d+)").find(exercise.setsReps.substringAfter("×", exercise.setsReps))
        val singleRep = Regex("\\d+").findAll(exercise.setsReps.substringAfter("×", "")).firstOrNull()?.value?.toIntOrNull()
        val repMin = rangeNums?.groupValues?.get(1)?.toIntOrNull() ?: singleRep ?: 8
        val repMax = rangeNums?.groupValues?.get(2)?.toIntOrNull() ?: singleRep ?: repMin
        val targetRirMax = Regex("\\d+").findAll(exercise.rir).map { it.value.toInt() }.maxOrNull() ?: 2

        val recentTwo = recordedDates.take(2).mapNotNull { d ->
            val setSet = prefs.getStringSet("sets_$d", emptySet()) ?: emptySet()
            val completedFlags = (0 until setsCount).map { idx -> setSet.contains("${dayId}_${exercise.id}_$idx") }
            if (completedFlags.none { it }) return@mapNotNull null
            val repsPerSet = (0 until setsCount).map { idx ->
                val (_, rStr) = getCustomSetData(d, dayId, exercise.id, idx)
                rStr.filter { it.isDigit() }.toIntOrNull()
                    ?: exercise.workingSets.getOrNull(idx)?.defaultReps?.filter { it.isDigit() }?.toIntOrNull()
                    ?: repMin
            }
            val rirPerSet = (0 until setsCount).mapNotNull { idx ->
                getCustomSetRir(d, dayId, exercise.id, idx).filter { it.isDigit() }.toIntOrNull()
            }
            Triple(completedFlags.all { it }, repsPerSet, rirPerSet)
        }
        if (recentTwo.isEmpty()) return null

        val latest = recentTwo.first()
        val hitTop = latest.first && latest.second.all { it >= repMax } && (latest.third.isEmpty() || latest.third.all { it <= targetRirMax })
        if (hitTop && !exercise.setsReps.contains("s", ignoreCase = true)) {
            val ruleText = exercise.progressionRule.ifEmpty { exercise.progression }
            if (ruleText.isNotBlank()) {
                return ProgressionSuggestion(
                    type = ProgressionType.MOVE_UP,
                    message = "Move up next session (+1 step max): $ruleText"
                )
            }
        }
        if (recentTwo.size >= 2) {
            val missedTwoInARow = recentTwo.take(2).all { sess ->
                sess.second.any { it < repMin } || sess.third.any { it > targetRirMax + 1 }
            }
            if (missedTwoInARow) {
                return ProgressionSuggestion(
                    type = ProgressionType.STEP_BACK,
                    message = "Missed low end ($repMin reps) 2 sessions in a row — step back 1 small plate step."
                )
            }
        }
        return null
    }

    // Step increase / decrease set weight by deltaKg (+2.5, +5.0, -2.5, etc.)
    fun adjustSetWeight(date: LocalDate, dayId: String, exerciseId: String, setIndex: Int, deltaKg: Float, defaultWeight: String): String {
        val (curW, curR) = getCustomSetData(date, dayId, exerciseId, setIndex)
        val effectiveDef = getEffectiveDefaultWeight(date, defaultWeight)
        val baseStr = curW.ifEmpty { effectiveDef }.filter { it.isDigit() || it == '.' }
        val baseVal = baseStr.toFloatOrNull() ?: 0f
        val newVal = (baseVal + deltaKg).coerceAtLeast(0f)
        val formatted = if (newVal % 1.0f == 0f) newVal.toInt().toString() else String.format(java.util.Locale.US, "%.1f", newVal)
        saveCustomSetData(date, dayId, exerciseId, setIndex, formatted, curR)
        return formatted
    }

    // Single-click progressive overload: bumps all working sets of today's workout by deltaKg (+2.5, +5, custom)
    fun bumpAllWeightsForDay(date: LocalDate, dayId: String, deltaKg: Float) {
        val dayWorkout = getDayWorkout(dayId) ?: return
        val editor = prefs.edit()
        dayWorkout.exercises.forEach { ex ->
            ex.workingSets.forEach { s ->
                val prefix = "set_val_${date}_${dayId}_${ex.id}_${s.set}"
                val curW = prefs.getString("${prefix}_w", "") ?: ""
                val effectiveDef = getEffectiveDefaultWeight(date, s.defaultWeight)
                val baseStr = curW.ifEmpty { effectiveDef }.filter { it.isDigit() || it == '.' }
                val baseVal = baseStr.toFloatOrNull() ?: 0f
                val newVal = (baseVal + deltaKg).coerceAtLeast(0f)
                val formatted = if (newVal % 1.0f == 0f) newVal.toInt().toString() else String.format(java.util.Locale.US, "%.1f", newVal)
                editor.putString("${prefix}_w", formatted)
            }
        }
        editor.apply()
        autoSyncIfConnected()
    }

    // -------------------------------------------------------------
    // GYM IN & OUT SESSION TIMING (Morning window only: 05:00 AM – 10:00 AM)
    // -------------------------------------------------------------
    private fun isMorningGymWindow(time: java.time.LocalTime = java.time.LocalTime.now()): Boolean {
        val minuteOfDay = time.hour * 60 + time.minute
        return minuteOfDay in (5 * 60)..(10 * 60)
    }

    fun recordGymInTimeIfEmpty(date: LocalDate): Boolean {
        val now = java.time.LocalTime.now()
        if (!isMorningGymWindow(now)) return false
        val dateStr = date.toString()
        val existing = prefs.getString("gym_in_$dateStr", null)
        if (existing.isNullOrEmpty()) {
            val nowTime = now.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a"))
            val nowMillis = System.currentTimeMillis()
            prefs.edit()
                .putString("gym_in_$dateStr", nowTime)
                .putLong("gym_in_millis_$dateStr", nowMillis)
                .apply()
            refreshStateForDate(date)
            return true
        }
        return false
    }

    fun recordGymOutTime(date: LocalDate): GymSessionTime {
        val dateStr = date.toString()
        val now = java.time.LocalTime.now()
        val inTimeStr = prefs.getString("gym_in_$dateStr", null)

        // Only capture OUT time automatically inside the morning 05:00–10:00 gym window.
        // Outside 05:00–10:00, preserve any existing morning IN/OUT times and just save completion.
        if (!isMorningGymWindow(now)) {
            val existingOut = prefs.getString("gym_out_$dateStr", null)
            val existingMins = if (prefs.contains("gym_duration_min_$dateStr")) prefs.getInt("gym_duration_min_$dateStr", 0) else null
            prefs.edit().putBoolean("gym_session_done_$dateStr", true).apply()
            val updated = GymSessionTime(
                inTime = inTimeStr,
                outTime = existingOut,
                totalMinutes = existingMins,
                isCompleted = true
            )
            if (date == _selectedDate.value) {
                _gymSessionTime.value = updated
            }
            autoSyncIfConnected()
            return updated
        }

        val outTime = now.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a"))
        val outMillis = System.currentTimeMillis()
        val inMillis = prefs.getLong("gym_in_millis_$dateStr", outMillis)
        val minutes = ((outMillis - inMillis) / (1000 * 60)).toInt().coerceAtLeast(1)

        prefs.edit()
            .putString("gym_out_$dateStr", outTime)
            .putInt("gym_duration_min_$dateStr", minutes)
            .putBoolean("gym_session_done_$dateStr", true)
            .apply()

        val updated = GymSessionTime(
            inTime = inTimeStr ?: outTime,
            outTime = outTime,
            totalMinutes = minutes,
            isCompleted = true
        )
        if (date == _selectedDate.value) {
            _gymSessionTime.value = updated
        }
        autoSyncIfConnected()
        return updated
    }

    fun updateGymInTimeManually(date: LocalDate, inTimeStr: String) {
        val dateStr = date.toString()
        prefs.edit().putString("gym_in_$dateStr", inTimeStr).apply()
        refreshStateForDate(date)
    }

    // -------------------------------------------------------------
    // PROTEIN TRACKING FOR DATE
    // -------------------------------------------------------------
    fun addProtein(grams: Int) {
        val dateStr = _selectedDate.value.toString()
        val current = prefs.getInt("protein_$dateStr", 0)
        val newTotal = (current + grams).coerceAtLeast(0)
        prefs.edit().putInt("protein_$dateStr", newTotal).apply()
        _proteinGrams.value = newTotal
        autoSyncIfConnected()
    }

    fun resetProtein() {
        val dateStr = _selectedDate.value.toString()
        prefs.edit().putInt("protein_$dateStr", 0).apply()
        _proteinGrams.value = 0
    }

    // -------------------------------------------------------------
    // MOBILITY TRACKING FOR DATE
    // -------------------------------------------------------------
    fun toggleMobility() {
        val dateStr = _selectedDate.value.toString()
        val current = prefs.getBoolean("mobility_$dateStr", false)
        val next = !current
        prefs.edit().putBoolean("mobility_$dateStr", next).apply()
        _mobilityCompleted.value = next
    }

    // -------------------------------------------------------------
    // CALENDAR & HISTORY LOGIC (MISSED / COMPLETED DAYS)
    // -------------------------------------------------------------
    fun getDayCalendarStatus(date: LocalDate): DayCalendarStatus {
        val dayKey = getDayKeyForDate(date)
        val dayWorkout = getDayWorkout(dayKey)
        val isSunday = (dayKey == "sunday")
        val today = LocalDate.now()

        val dateStr = date.toString()
        val completed = prefs.getStringSet("sets_$dateStr", emptySet()) ?: emptySet()
        val completedCount = completed.size
        val manualStatus = prefs.getString("day_status_$dateStr", null)
        val deloadHere = getDeloadState(date).isDeloadActive

        var totalSets = 0
        dayWorkout?.exercises?.forEach { ex ->
            totalSets += ex.workingSets.size
        }

        val status = when {
            isSunday -> WorkoutDayStatusType.REST_DAY
            manualStatus == "rescheduled" -> WorkoutDayStatusType.RESCHEDULED
            manualStatus == "missed" -> WorkoutDayStatusType.MISSED
            manualStatus == "done" -> WorkoutDayStatusType.COMPLETED
            date > today -> WorkoutDayStatusType.FUTURE
            date == today -> {
                if (completedCount == 0) {
                    if (deloadHere) WorkoutDayStatusType.DELOAD else WorkoutDayStatusType.TODAY_PENDING
                } else if (completedCount >= totalSets && totalSets > 0) WorkoutDayStatusType.COMPLETED
                else WorkoutDayStatusType.PARTIAL
            }
            else -> { // Past date (date < today)
                when {
                    completedCount >= totalSets && totalSets > 0 -> WorkoutDayStatusType.COMPLETED
                    completedCount > 0 -> WorkoutDayStatusType.PARTIAL
                    deloadHere -> WorkoutDayStatusType.DELOAD
                    else -> WorkoutDayStatusType.UNLOGGED // Fix List #4: never silently mark unlogged as missed!
                }
            }
        }

        return DayCalendarStatus(
            date = date,
            dayKey = dayKey,
            status = status,
            completedSetsCount = completedCount,
            totalSetsCount = totalSets,
            title = dayWorkout?.sessionName ?: dayWorkout?.title ?: dayKey.replaceFirstChar { it.uppercase() }
        )
    }

    fun getMonthDaysStatus(yearMonth: YearMonth): List<DayCalendarStatus> {
        val daysInMonth = yearMonth.lengthOfMonth()
        val list = mutableListOf<DayCalendarStatus>()
        for (day in 1..daysInMonth) {
            val date = yearMonth.atDay(day)
            list.add(getDayCalendarStatus(date))
        }
        return list
    }

    // Month summary metrics (Single source of truth adherence & streak — Fix List #3, #4, #5)
    fun getMonthMetrics(yearMonth: YearMonth): MonthMetrics {
        val days = getMonthDaysStatus(yearMonth)
        val today = LocalDate.now()
        val pastOrToday = days.filter { it.date <= today && it.status != WorkoutDayStatusType.REST_DAY }

        val completed = pastOrToday.count { it.status == WorkoutDayStatusType.COMPLETED }
        val rescheduled = pastOrToday.count { it.status == WorkoutDayStatusType.RESCHEDULED }
        val partial = pastOrToday.count { it.status == WorkoutDayStatusType.PARTIAL }
        val missed = pastOrToday.count { it.status == WorkoutDayStatusType.MISSED }
        val unlogged = pastOrToday.count { it.status == WorkoutDayStatusType.UNLOGGED }
        // Exclude unresolved UNLOGGED days from adherence denominator until user taps Done/Missed/Backfill
        val resolvedScheduled = completed + rescheduled + partial + missed

        val adherencePct = PlanEngine.computeAdherencePercent(
            doneCount = completed,
            partialCount = partial,
            rescheduledDoneCount = rescheduled,
            scheduledTrainingDays = resolvedScheduled
        )

        val streak = PlanEngine.computeStreak(today) { d -> getDayCalendarStatus(d).status }

        return MonthMetrics(
            completedWorkouts = completed + rescheduled,
            partialWorkouts = partial,
            missedWorkouts = missed,
            totalWorkoutsExpected = resolvedScheduled,
            adherencePercentage = adherencePct,
            currentStreakDays = streak,
            unloggedWorkouts = unlogged
        )
    }

    fun markDayManualStatus(date: LocalDate, status: String) {
        val dateStr = date.toString()
        val ed = prefs.edit()
        when (status) {
            "clear" -> ed.remove("day_status_$dateStr")
            else -> ed.putString("day_status_$dateStr", status)
        }
        ed.apply()
        refreshStateForDate(_selectedDate.value)
    }

    fun getRecentUnloggedDates(daysBack: Int = 14): List<LocalDate> {
        val today = LocalDate.now()
        return (1L..daysBack.toLong())
            .map { today.minusDays(it) }
            .filter { getDayCalendarStatus(it).status == WorkoutDayStatusType.UNLOGGED }
            .sorted()
    }

    // -------------------------------------------------------------
    // WEEKLY PROGRESS LOGS (Week 1 to 24)
    // -------------------------------------------------------------
    fun getWeeklyLog(weekNumber: Int): WeeklyLog {
        val prefix = "week_log_$weekNumber"
        val bw = prefs.getString("${prefix}_bw", "") ?: ""
        val belly = prefs.getString("${prefix}_belly", "") ?: ""
        val sleep = prefs.getString("${prefix}_sleep", "") ?: ""
        val notes = prefs.getString("${prefix}_notes", "") ?: ""

        val lifts = mutableMapOf<String, List<String>>()
        database.trackingLifts.forEach { lift ->
            val setList = mutableListOf<String>()
            for (s in 0..3) {
                setList.add(prefs.getString("${prefix}_${lift.name}_s$s", "") ?: "")
            }
            lifts[lift.name] = setList
        }

        return WeeklyLog(bw, belly, sleep, notes, lifts)
    }

    fun saveWeeklyLog(weekNumber: Int, log: WeeklyLog) {
        val prefix = "week_log_$weekNumber"
        val editor = prefs.edit()
            .putString("${prefix}_bw", log.bodyweight)
            .putString("${prefix}_belly", log.belly)
            .putString("${prefix}_sleep", log.sleep)
            .putString("${prefix}_notes", log.notes)

        log.lifts.forEach { (liftName, sets) ->
            sets.forEachIndexed { sIdx, valStr ->
                editor.putString("${prefix}_${liftName}_s$sIdx", valStr)
            }
        }
        editor.apply()
    }

    // Rest timer sound mute preference
    fun isTimerSoundMuted(): Boolean {
        return prefs.getBoolean("timer_sound_muted", false)
    }

    fun setTimerSoundMuted(muted: Boolean) {
        prefs.edit().putBoolean("timer_sound_muted", muted).apply()
    }

    // -------------------------------------------------------------
    // OPENGYM STATS, VOLUME & TILL-DATE PROGRESS ENGINE
    // -------------------------------------------------------------
    fun getCompletedSetKeysForDate(date: LocalDate): Set<String> {
        return prefs.getStringSet("sets_$date", emptySet()) ?: emptySet()
    }

    private fun parseNumericWeight(raw: String): Double {
        val cleaned = raw.replace(",", ".").trim()
        if (cleaned.equals("BW", ignoreCase = true) || cleaned.contains("body", ignoreCase = true)) {
            return 0.0
        }
        val match = Regex("(\\d+(?:\\.\\d+)?)").find(cleaned) ?: return 0.0
        return match.groupValues[1].toDoubleOrNull() ?: 0.0
    }

    private fun parseNumericReps(raw: String): Int {
        val cleaned = raw.trim()
        val range = Regex("(\\d+)\\s*[-–]\\s*(\\d+)").find(cleaned)
        if (range != null) {
            val lo = range.groupValues[1].toIntOrNull() ?: 10
            val hi = range.groupValues[2].toIntOrNull() ?: lo
            return ((lo + hi) / 2)
        }
        val single = Regex("(\\d+)").find(cleaned) ?: return 10
        return (single.groupValues[1].toIntOrNull() ?: 10).coerceIn(1, 100)
    }

    fun getPlannedDayVolumeKg(dayKey: String): Double {
        val day = getDayWorkout(dayKey) ?: return 0.0
        var vol = 0.0
        day.exercises.forEach { ex ->
            ex.workingSets.forEach { ws ->
                val w = parseNumericWeight(ws.defaultWeight)
                val r = parseNumericReps(ws.defaultReps.ifBlank { ws.target })
                vol += w * r
            }
        }
        return vol
    }

    fun getPlannedWeeklyVolumeKg(): Double {
        return database.days.sumOf { getPlannedDayVolumeKg(it.id) }
    }

    fun getDayVolumeKg(date: LocalDate): Double {
        val dayKey = getDayKeyForDate(date)
        val day = getDayWorkout(dayKey) ?: return 0.0
        val completed = getCompletedSetKeysForDate(date)
        if (completed.isEmpty()) return 0.0

        var vol = 0.0
        day.exercises.forEach { ex ->
            ex.workingSets.forEach { ws ->
                val key = "${day.id}_${ex.id}_${ws.set}"
                if (completed.contains(key)) {
                    val (customW, customR) = getCustomSetData(date, day.id, ex.id, ws.set)
                    val w = parseNumericWeight(customW.ifBlank { getEffectiveDefaultWeight(date, ws.defaultWeight) })
                    val r = parseNumericReps(customR.ifBlank { ws.defaultReps.ifBlank { ws.target } })
                    vol += w * r
                }
            }
        }
        return vol
    }

    fun getWeekDayStatuses(weekOffset: Int = 0): List<DayCalendarStatus> {
        val today = LocalDate.now()
        val monday = today.with(DayOfWeek.MONDAY).plusWeeks(weekOffset.toLong())
        return (0..6).map { offset ->
            getDayCalendarStatus(monday.plusDays(offset.toLong()))
        }
    }

    fun getRecentActivityWeeks(weeksCount: Int = 12): List<List<DayCalendarStatus>> {
        val today = LocalDate.now()
        val currentMonday = today.with(DayOfWeek.MONDAY)
        val startMonday = currentMonday.minusWeeks((weeksCount - 1).toLong())
        return (0 until weeksCount).map { w ->
            val weekMon = startMonday.plusWeeks(w.toLong())
            (0..6).map { d -> getDayCalendarStatus(weekMon.plusDays(d.toLong())) }
        }
    }

    fun getAggregateStats(): AggregateStats {
        val today = LocalDate.now()
        val baselineDate = LocalDate.of(2026, 12, 13)
        val baselineDay = database.progress?.dayNumber ?: 175
        val baselineOverall = database.progress?.overallPercent ?: 50
        val totalDaysGoal = database.progress?.totalDaysOriginal ?: 180

        val daysElapsedSinceBaseline = java.time.temporal.ChronoUnit.DAYS
            .between(baselineDate, today)
            .toInt()
            .coerceAtLeast(0)
        val tillDateDayNumber = baselineDay + daysElapsedSinceBaseline
        val weeksSinceBaseline = daysElapsedSinceBaseline / 7.0
        val dynamicOverallPct = (baselineOverall + kotlin.math.round(weeksSinceBaseline * 1.5).toInt())
            .coerceIn(baselineOverall, 99)

        val recordedDates = prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet()
        var phoneCompletedWorkouts = 0
        var phoneThisMonthWorkouts = 0
        var phoneTotalSets = 0
        var phoneTotalVolumeKg = 0.0
        var phoneThisMonthVolumeKg = 0.0
        var totalGymMinutes = 0
        val currentYm = YearMonth.from(today)

        val sortedRecorded = recordedDates.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sortedDescending()
        sortedRecorded.forEach { d ->
            val status = getDayCalendarStatus(d)
            if (status.completedSetsCount > 0) {
                phoneCompletedWorkouts++
                phoneTotalSets += status.completedSetsCount
                val vol = getDayVolumeKg(d)
                phoneTotalVolumeKg += vol
                if (YearMonth.from(d) == currentYm) {
                    phoneThisMonthWorkouts++
                    phoneThisMonthVolumeKg += vol
                }
                val mins = prefs.getInt("gym_duration_min_$d", 0)
                totalGymMinutes += if (mins > 0) mins else (status.completedSetsCount * 3)
            }
        }

        // Latest logged bodyweight from WeeklyLogs or fallback to V6.2 athlete baseline (~74 kg)
        var latestBw: Double? = null
        for (w in 24 downTo 1) {
            val bw = prefs.getString("week_log_${w}_bw", "") ?: ""
            val parsed = parseNumericWeight(bw)
            if (parsed > 25.0) {
                latestBw = parsed
                break
            }
        }
        val latestWeighIn = _weighIns.value.lastOrNull()?.weightKg
        val baselineAthleteBw = parseNumericWeight(database.athlete?.weight ?: "65.65")
        val displayWeightKg = latestWeighIn ?: latestBw ?: if (baselineAthleteBw > 25.0) baselineAthleteBw else 65.65

        // Baseline training sessions accrued prior to phone telemetry based on ~5.2 sessions/week across tillDateDayNumber
        val estimatedHistoricalSessions = ((tillDateDayNumber / 7.0) * 5.2).toInt()
        val monthMetrics = getMonthMetrics(currentYm)

        val recentRows = sortedRecorded.take(15).map { d ->
            val status = getDayCalendarStatus(d)
            val mins = prefs.getInt("gym_duration_min_$d", 0).let {
                if (it > 0) it else (status.completedSetsCount * 3).coerceAtLeast(15)
            }
            WorkoutHistoryItem(
                date = d,
                dayKey = status.dayKey,
                title = status.title,
                completedSets = status.completedSetsCount,
                totalSets = status.totalSetsCount,
                volumeKg = getDayVolumeKg(d),
                durationMinutes = mins,
                inTime = prefs.getString("gym_in_$d", null),
                outTime = prefs.getString("gym_out_$d", null)
            )
        }

        val likeness = volumeLikenessLabel(phoneTotalVolumeKg)

        return AggregateStats(
            today = today,
            tillDateDayNumber = tillDateDayNumber,
            totalDaysOriginal = totalDaysGoal,
            daysRemainingTo180 = (totalDaysGoal - tillDateDayNumber).coerceAtLeast(0),
            tillDateOverallPercent = dynamicOverallPct,
            baselinePercent = baselineOverall,
            baselineDateLabel = database.progress?.lastUpdated ?: "December 13, 2026",
            phoneWorkouts = phoneCompletedWorkouts,
            estimatedProgramWorkouts = estimatedHistoricalSessions + phoneCompletedWorkouts,
            thisMonthWorkouts = phoneThisMonthWorkouts,
            thisMonthExpected = monthMetrics.totalWorkoutsExpected,
            monthAdherencePct = monthMetrics.adherencePercentage,
            currentStreakDays = monthMetrics.currentStreakDays,
            totalSetsLogged = phoneTotalSets,
            totalLiftedKg = phoneTotalVolumeKg,
            thisMonthLiftedKg = phoneThisMonthVolumeKg,
            totalHoursLogged = totalGymMinutes / 60.0,
            totalMinutesLogged = totalGymMinutes,
            displayWeightKg = displayWeightKg,
            hasCustomWeight = latestBw != null,
            plannedWeeklyVolumeKg = getPlannedWeeklyVolumeKg(),
            volumeLikeness = likeness,
            recentWorkouts = recentRows
        )
    }

    fun getTillDateMuscleAudits(): List<TillDateMuscleAudit> {
        val today = LocalDate.now()
        val baselineDate = LocalDate.of(2026, 12, 13)
        val daysElapsed = java.time.temporal.ChronoUnit.DAYS.between(baselineDate, today).toInt().coerceAtLeast(0)
        val weeksElapsed = daysElapsed / 7.0
        val baseList = database.progress?.muscles ?: emptyList()

        return baseList.map { m ->
            val ratePerWeek = if (m.percent < 45) 1.8 else 1.4
            val tillDatePct = (m.percent + kotlin.math.round(weeksElapsed * ratePerWeek).toInt()).coerceIn(m.percent, 96)
            TillDateMuscleAudit(
                muscle = m.muscle,
                baselinePercent = m.percent,
                tillDatePercent = tillDatePct,
                deltaPercent = tillDatePct - m.percent,
                note = m.note
            )
        }
    }

    private fun volumeLikenessLabel(kg: Double): String {
        val t = kg / 1000.0
        return when {
            kg <= 0.0 -> "Log your first set today to start tracking total tonnage"
            t < 0.25 -> "About 1 grand piano"
            t < 1.0 -> "About 1 small hatchback"
            t < 2.2 -> "About 1 compact sedan"
            t < 5.5 -> "About 1 African elephant"
            t < 12.0 -> "About 1 T. rex"
            t < 42.0 -> "About 1 humpback whale"
            t < 160.0 -> "About 1 blue whale"
            t < 450.0 -> "About 1 Space Shuttle"
            else -> "More than the Eiffel Tower's iron"
        }
    }

    // -------------------------------------------------------------
    // OPENGYM SETTINGS, CUSTOM SOUNDS & LOCAL BACKUP
    // -------------------------------------------------------------
    private fun readAppSettings(): AppSettings {
        return AppSettings(
            restSoundId = prefs.getString("set_rest_sound_id", "suraj_default") ?: "suraj_default",
            warningCountdownEnabled = prefs.getBoolean("set_warning_countdown", true),
            vibrationEnabled = prefs.getBoolean("set_vibrate_enabled", true),
            autoStartRest = prefs.getBoolean("set_auto_start_rest", true),
            liveNotificationCard = prefs.getBoolean("set_live_notif_card", true),
            keepScreenAwake = prefs.getBoolean("set_keep_screen_awake", true),
            defaultWeightStep = prefs.getFloat("set_weight_step", 2.5f),
            defaultListView = prefs.getBoolean("set_default_list_view", false),
            expandCuesDefault = prefs.getBoolean("set_expand_cues", false),
            autoAdvanceExercise = prefs.getBoolean("set_auto_advance", false),
            christmasTheme = prefs.getBoolean("set_christmas_theme", true),
            snowAnimation = prefs.getBoolean("set_snow_animation", true),
            accentChoice = prefs.getString("set_accent_choice", "lime") ?: "lime",
            forceDeloadMode = prefs.getBoolean("set_force_deload", false),
            appIconId = prefs.getString("set_app_icon_id", "lime") ?: "lime",
            useCustomPhotoBadge = prefs.getBoolean("set_custom_photo_badge", false),
            cloudDriveUri = prefs.getString("set_cloud_drive_uri", null),
            cloudAutoSync = prefs.getBoolean("set_cloud_auto_sync", true),
            cloudLastSync = prefs.getString("set_cloud_last_sync", "") ?: "",
            notifEnabled = prefs.getBoolean("set_notif_enabled", true),
            notifGymTime = prefs.getString("set_notif_gym_time", "06:15") ?: "06:15",
            notifQuietStart = prefs.getString("set_notif_quiet_start", "22:30") ?: "22:30",
            notifQuietEnd = prefs.getString("set_notif_quiet_end", "05:00") ?: "05:00",
            notifPreWorkoutEnabled = prefs.getBoolean("set_notif_pre_enabled", true),
            notifPostWorkoutEnabled = prefs.getBoolean("set_notif_post_enabled", true),
            notifPostWorkoutTime = prefs.getString("set_notif_post_time", "07:45") ?: "07:45",
            notifLunchEnabled = prefs.getBoolean("set_notif_lunch_enabled", true),
            notifLunchTime = prefs.getString("set_notif_lunch_time", "13:00") ?: "13:00",
            notifDinnerEnabled = prefs.getBoolean("set_notif_dinner_enabled", true),
            notifDinnerTime = prefs.getString("set_notif_dinner_time", "19:45") ?: "19:45",
            notifWalkEnabled = prefs.getBoolean("set_notif_walk_enabled", true),
            notifWalkTime = prefs.getString("set_notif_walk_time", "20:30") ?: "20:30",
            notifSleepEnabled = prefs.getBoolean("set_notif_sleep_enabled", true),
            notifSleepTime = prefs.getString("set_notif_sleep_time", "21:50") ?: "21:50",
            notifSundayReviewEnabled = prefs.getBoolean("set_notif_sun_enabled", true),
            notifSundayReviewTime = prefs.getString("set_notif_sun_time", "20:00") ?: "20:00",
            notifCheckInEnabled = prefs.getBoolean("set_notif_checkin_enabled", true),
            notifCheckInTime = prefs.getString("set_notif_checkin_time", "06:30") ?: "06:30",
            deloadAnchor = prefs.getString("set_deload_anchor", AppVersion.DEFAULT_DELOAD_ANCHOR) ?: AppVersion.DEFAULT_DELOAD_ANCHOR,
            pullupDeloadMethod = prefs.getString("set_pullup_deload_method", "reps_cut") ?: "reps_cut",
            saturdayLegAddonEnabled = prefs.getBoolean("set_sat_leg_addon", false),
            shortOnTimeMode = prefs.getBoolean("set_short_on_time", false),
            allowSundayMakeup = prefs.getBoolean("set_allow_sun_makeup", false),
            autoAcceptMakeup = prefs.getBoolean("set_auto_accept_makeup", false),
            autoEndThresholdMin = prefs.getInt("set_auto_end_min", 60),
            waterTargetMl = prefs.getInt("set_water_target_ml", AppVersion.DEFAULT_WATER_TARGET_ML),
            waterWindowStart = prefs.getString("set_water_win_start", "07:00") ?: "07:00",
            waterWindowEnd = prefs.getString("set_water_win_end", "20:30") ?: "20:30",
            waterSmartMode = prefs.getBoolean("set_water_smart_mode", true),
            walkDurationMin = prefs.getInt("set_walk_duration_min", AppVersion.DEFAULT_WALK_MINUTES),
            creatineEnabled = prefs.getBoolean("set_creatine_enabled", false),
            animationsEnabled = prefs.getBoolean("set_animations_enabled", true),
            barbellPlatesCsv = prefs.getString("set_barbell_plates", "20,10,5,2.5,1.25") ?: "20,10,5,2.5,1.25",
            soundSetDoneEnabled = prefs.getBoolean("set_sound_set_done", true),
            soundPrEnabled = prefs.getBoolean("set_sound_pr", true),
            soundCompleteEnabled = prefs.getBoolean("set_sound_complete", true),
            playInSilentMode = prefs.getBoolean("set_play_in_silent", false)
        )
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_appSettings.value)
        prefs.edit()
            .putString("set_rest_sound_id", next.restSoundId)
            .putBoolean("set_warning_countdown", next.warningCountdownEnabled)
            .putBoolean("set_vibrate_enabled", next.vibrationEnabled)
            .putBoolean("set_auto_start_rest", next.autoStartRest)
            .putBoolean("set_live_notif_card", next.liveNotificationCard)
            .putBoolean("set_keep_screen_awake", next.keepScreenAwake)
            .putFloat("set_weight_step", next.defaultWeightStep)
            .putBoolean("set_default_list_view", next.defaultListView)
            .putBoolean("set_expand_cues", next.expandCuesDefault)
            .putBoolean("set_auto_advance", next.autoAdvanceExercise)
            .putBoolean("set_christmas_theme", next.christmasTheme)
            .putBoolean("set_snow_animation", next.snowAnimation)
            .putString("set_accent_choice", next.accentChoice)
            .putBoolean("set_force_deload", next.forceDeloadMode)
            .putString("set_app_icon_id", next.appIconId)
            .putBoolean("set_custom_photo_badge", next.useCustomPhotoBadge)
            .putString("set_cloud_drive_uri", next.cloudDriveUri)
            .putBoolean("set_cloud_auto_sync", next.cloudAutoSync)
            .putString("set_cloud_last_sync", next.cloudLastSync)
            .putBoolean("set_notif_enabled", next.notifEnabled)
            .putString("set_notif_gym_time", next.notifGymTime)
            .putString("set_notif_quiet_start", next.notifQuietStart)
            .putString("set_notif_quiet_end", next.notifQuietEnd)
            .putBoolean("set_notif_pre_enabled", next.notifPreWorkoutEnabled)
            .putBoolean("set_notif_post_enabled", next.notifPostWorkoutEnabled)
            .putString("set_notif_post_time", next.notifPostWorkoutTime)
            .putBoolean("set_notif_lunch_enabled", next.notifLunchEnabled)
            .putString("set_notif_lunch_time", next.notifLunchTime)
            .putBoolean("set_notif_dinner_enabled", next.notifDinnerEnabled)
            .putString("set_notif_dinner_time", next.notifDinnerTime)
            .putBoolean("set_notif_walk_enabled", next.notifWalkEnabled)
            .putString("set_notif_walk_time", next.notifWalkTime)
            .putBoolean("set_notif_sleep_enabled", next.notifSleepEnabled)
            .putString("set_notif_sleep_time", next.notifSleepTime)
            .putBoolean("set_notif_sun_enabled", next.notifSundayReviewEnabled)
            .putString("set_notif_sun_time", next.notifSundayReviewTime)
            .putBoolean("set_notif_checkin_enabled", next.notifCheckInEnabled)
            .putString("set_notif_checkin_time", next.notifCheckInTime)
            .putString("set_deload_anchor", next.deloadAnchor)
            .putString("set_pullup_deload_method", next.pullupDeloadMethod)
            .putBoolean("set_sat_leg_addon", next.saturdayLegAddonEnabled)
            .putBoolean("set_short_on_time", next.shortOnTimeMode)
            .putBoolean("set_allow_sun_makeup", next.allowSundayMakeup)
            .putBoolean("set_auto_accept_makeup", next.autoAcceptMakeup)
            .putInt("set_auto_end_min", next.autoEndThresholdMin)
            .putInt("set_water_target_ml", next.waterTargetMl)
            .putString("set_water_win_start", next.waterWindowStart)
            .putString("set_water_win_end", next.waterWindowEnd)
            .putBoolean("set_water_smart_mode", next.waterSmartMode)
            .putInt("set_walk_duration_min", next.walkDurationMin)
            .putBoolean("set_creatine_enabled", next.creatineEnabled)
            .putBoolean("set_animations_enabled", next.animationsEnabled)
            .putString("set_barbell_plates", next.barbellPlatesCsv)
            .putBoolean("set_sound_set_done", next.soundSetDoneEnabled)
            .putBoolean("set_sound_pr", next.soundPrEnabled)
            .putBoolean("set_sound_complete", next.soundCompleteEnabled)
            .putBoolean("set_play_in_silent", next.playInSilentMode)
            .apply()
        _appSettings.value = next
    }

    // -------------------------------------------------------------
    // DELOAD WEEK ENGINE (Every 6th Week from Jun 22, 2026 -> Week 30 = Jan 11-17, 2027)
    // -------------------------------------------------------------
    fun getProgramWeekNumber(date: LocalDate = LocalDate.now()): Int {
        val programStartMonday = LocalDate.of(2026, 6, 22)
        val weekMonday = date.with(DayOfWeek.MONDAY)
        val daysBetween = java.time.temporal.ChronoUnit.DAYS.between(programStartMonday, weekMonday)
        return ((daysBetween / 7L).toInt() + 1).coerceAtLeast(1)
    }

    fun isPreWorkoutSkippedCycleWeek(date: LocalDate = LocalDate.now()): Boolean {
        val wk = getProgramWeekNumber(date)
        return getDeloadState(date).isDeloadActive || (wk % 4 == 0)
    }

    fun getPreWorkoutStatus(date: LocalDate, dayWorkout: DayWorkout?): PreWorkoutStatusInfo {
        if (dayWorkout == null || !dayWorkout.preWorkout || date.dayOfWeek == DayOfWeek.WEDNESDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
            return PreWorkoutStatusInfo(shouldTake = false, label = "NO PRE-WORKOUT TODAY", note = "Wednesday & Sunday skip pre-workout to keep sleep & tolerance clean.")
        }
        val deload = getDeloadState(date)
        if (deload.isDeloadActive) {
            return PreWorkoutStatusInfo(shouldTake = false, label = "DELOAD: SKIP PRE-WORKOUT", note = "Deload week (${deload.activeRangeLabel}): weights −40%, zero pre-workout.")
        }
        val wk = getProgramWeekNumber(date)
        if (wk % 4 == 0) {
            return PreWorkoutStatusInfo(shouldTake = false, label = "4TH WEEK RESET: SKIP PRE-WORKOUT", note = "Week $wk is every 4th week — skip Karnage all week to reset caffeine receptors.")
        }
        val preTime = shiftTimeMinusMinutes(_appSettings.value.notifGymTime, 35)
        return PreWorkoutStatusInfo(
            shouldTake = true,
            label = "YES — 1 SCOOP (100 MG) AT $preTime",
            note = "Take 20–30 min before gym (${_appSettings.value.notifGymTime}). Never take 2, never after 4 PM, skip every 4th week."
        )
    }

    fun getDeloadState(date: LocalDate = LocalDate.now()): DeloadStatus {
        val anchor = runCatching { LocalDate.parse(_appSettings.value.deloadAnchor) }.getOrDefault(PlanEngine.DEFAULT_ANCHOR)
        val overrides = readDeloadOverrides()
        val eval = PlanEngine.evaluateDeload(
            selectedDate = date,
            anchorMonday = anchor,
            weekOverrides = overrides,
            forceDeloadMode = _appSettings.value.forceDeloadMode
        )
        return DeloadStatus(
            isDeloadActive = eval.isDeloadActive,
            isScheduledWeek = eval.isScheduledWeek,
            isManualPreview = eval.isManualOverride,
            reductionPercent = 40,
            activeRangeLabel = eval.activeRangeLabel,
            nextDeloadStart = eval.nextDeloadStart,
            nextDeloadRangeLabel = eval.nextDeloadRangeLabel,
            daysUntilNextDeload = eval.daysUntilNextDeload
        )
    }

    fun readDeloadOverrides(): Map<String, Boolean> {
        val raw = prefs.getString("deload_week_overrides_json", null) ?: return emptyMap()
        return runCatching {
            val o = org.json.JSONObject(raw)
            val m = mutableMapOf<String, Boolean>()
            o.keys().forEach { k -> m[k] = o.getBoolean(k) }
            m
        }.getOrDefault(emptyMap())
    }

    fun setDeloadWeekOverride(mondayDate: LocalDate, isDeload: Boolean?) {
        val map = readDeloadOverrides().toMutableMap()
        val key = mondayDate.with(DayOfWeek.MONDAY).toString()
        if (isDeload == null) map.remove(key) else map[key] = isDeload
        val o = org.json.JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        prefs.edit().putString("deload_week_overrides_json", o.toString()).apply()
    }

    fun getEffectiveDefaultWeight(date: LocalDate, rawDefaultWeight: String): String {
        val st = getDeloadState(date)
        if (!st.isDeloadActive) return rawDefaultWeight
        val cleaned = rawDefaultWeight.trim()
        if (cleaned.isEmpty() || cleaned.equals("BW", ignoreCase = true) || cleaned.contains("body", ignoreCase = true)) {
            return rawDefaultWeight
        }
        val m = Regex("(\\d+(?:\\.\\d+)?)").find(cleaned) ?: return rawDefaultWeight
        val orig = m.groupValues[1].toFloatOrNull() ?: return rawDefaultWeight
        val reduced = kotlin.math.round((orig * 0.60f) * 2f) / 2f
        val numStr = if (reduced % 1f == 0f) reduced.toInt().toString() else String.format(java.util.Locale.US, "%.1f", reduced)
        return cleaned.replaceRange(m.range, numStr)
    }

    // -------------------------------------------------------------
    // CUSTOM PROTEIN SOURCES & PROTEIN PARSER
    // -------------------------------------------------------------
    private fun readCustomProteinSources(): List<CustomProteinSource> {
        val raw = prefs.getString("custom_protein_sources_json", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                CustomProteinSource(
                    id = obj.optString("id"),
                    food = obj.optString("food"),
                    serving = obj.optString("serving"),
                    grams = obj.optInt("grams", 0)
                ).takeIf { it.id.isNotEmpty() && it.food.isNotEmpty() && it.grams > 0 }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCustomProteinSources(list: List<CustomProteinSource>) {
        val arr = org.json.JSONArray()
        list.forEach { item ->
            arr.put(org.json.JSONObject().apply {
                put("id", item.id)
                put("food", item.food)
                put("serving", item.serving)
                put("grams", item.grams)
            })
        }
        prefs.edit().putString("custom_protein_sources_json", arr.toString()).apply()
        _customProteinSources.value = list
    }

    fun addCustomProteinSource(food: String, serving: String, grams: Int): CustomProteinSource? {
        val cleanFood = food.trim()
        if (cleanFood.isEmpty() || grams <= 0) return null
        val item = CustomProteinSource(
            id = "cp_${System.currentTimeMillis()}",
            food = cleanFood,
            serving = serving.trim().ifEmpty { "1 serving" },
            grams = grams
        )
        persistCustomProteinSources(_customProteinSources.value + item)
        autoSyncIfConnected()
        return item
    }

    fun deleteCustomProteinSource(id: String) {
        persistCustomProteinSources(_customProteinSources.value.filterNot { it.id == id })
        autoSyncIfConnected()
    }

    fun parseProteinGrams(proteinStr: String): Int {
        val range = Regex("(\\d+)\\s*[-–]\\s*(\\d+)").find(proteinStr)
        if (range != null) {
            val lo = range.groupValues[1].toIntOrNull() ?: 0
            val hi = range.groupValues[2].toIntOrNull() ?: lo
            return (lo + hi) / 2
        }
        val single = Regex("(\\d+)").find(proteinStr) ?: return 0
        return single.groupValues[1].toIntOrNull() ?: 0
    }

    // -------------------------------------------------------------
    // GOOGLE DRIVE / SAF CLOUD SYNC & AUTO-RESTORE
    // -------------------------------------------------------------
    fun linkCloudDriveUri(uri: android.net.Uri): Boolean {
        return try {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            updateSettings { it.copy(cloudDriveUri = uri.toString(), cloudAutoSync = true) }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun unlinkCloudDrive() {
        updateSettings { it.copy(cloudDriveUri = null, cloudLastSync = "") }
    }

    fun syncToCloudDriveNow(): Boolean {
        val uriStr = _appSettings.value.cloudDriveUri ?: return false
        return try {
            val uri = android.net.Uri.parse(uriStr)
            val payload = exportBackupJson().toByteArray(Charsets.UTF_8)
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(payload)
                out.flush()
            } ?: return false
            val stamp = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a"))
            updateSettings { it.copy(cloudLastSync = "Synced ${LocalDate.now()} $stamp") }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun checkAndRestoreFromCloudDrive(uriOverride: android.net.Uri? = null): Boolean {
        val targetUri = uriOverride ?: _appSettings.value.cloudDriveUri?.let { android.net.Uri.parse(it) } ?: return false
        return try {
            val raw = context.contentResolver.openInputStream(targetUri)?.bufferedReader()?.use { it.readText() } ?: return false
            if (raw.isBlank()) return false
            val ok = importBackupJson(raw)
            if (ok) {
                val stamp = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a"))
                updateSettings { it.copy(cloudDriveUri = targetUri.toString(), cloudLastSync = "Restored ${LocalDate.now()} $stamp") }
            }
            ok
        } catch (_: Exception) {
            false
        }
    }

    fun autoSyncIfConnected() {
        val st = _appSettings.value
        if (st.cloudAutoSync && !st.cloudDriveUri.isNullOrEmpty()) {
            syncExecutor.execute {
                syncToCloudDriveNow()
            }
        }
    }

    private fun readCustomSounds(): List<CustomSoundItem> {
        val raw = prefs.getString("custom_sounds_json", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                CustomSoundItem(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    fileName = obj.optString("fileName")
                ).takeIf { it.id.isNotEmpty() && it.fileName.isNotEmpty() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCustomSounds(list: List<CustomSoundItem>) {
        val arr = org.json.JSONArray()
        list.forEach { item ->
            arr.put(org.json.JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("fileName", item.fileName)
            })
        }
        prefs.edit().putString("custom_sounds_json", arr.toString()).apply()
        _customSounds.value = list
    }

    fun getCustomSoundFile(soundId: String): java.io.File? {
        val item = readCustomSounds().firstOrNull { it.id == soundId } ?: return null
        val f = java.io.File(java.io.File(context.filesDir, "custom_sounds"), item.fileName)
        return if (f.exists()) f else null
    }

    fun importCustomSound(uri: android.net.Uri, displayName: String): CustomSoundItem? {
        return try {
            val dir = java.io.File(context.filesDir, "custom_sounds")
            if (!dir.exists()) dir.mkdirs()
            val id = "u_${System.currentTimeMillis()}"
            val cleanName = displayName.substringBeforeLast('.').ifBlank { "Custom Sound" }.take(32)
            val ext = displayName.substringAfterLast('.', "mp3").lowercase().take(5)
            val fileName = "$id.$ext"
            val dest = java.io.File(dir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (dest.length() == 0L || dest.length() > 8L * 1024 * 1024) {
                dest.delete()
                return null
            }
            val item = CustomSoundItem(id = id, name = cleanName, fileName = fileName)
            val updated = _customSounds.value + item
            persistCustomSounds(updated)
            updateSettings { it.copy(restSoundId = id) }
            item
        } catch (_: Exception) {
            null
        }
    }

    fun deleteCustomSound(soundId: String) {
        val current = _customSounds.value
        val victim = current.firstOrNull { it.id == soundId }
        if (victim != null) {
            val f = java.io.File(java.io.File(context.filesDir, "custom_sounds"), victim.fileName)
            runCatching { f.delete() }
        }
        persistCustomSounds(current.filterNot { it.id == soundId })
        if (_appSettings.value.restSoundId == soundId) {
            updateSettings { it.copy(restSoundId = "suraj_default") }
        }
    }

    fun getSoundDisplayName(soundId: String): String {
        return when (soundId) {
            "suraj_default" -> "Suraj Default"
            "chime" -> "Chime"
            "classic" -> "Classic Beeps"
            "bell" -> "Gym Bell"
            "beep" -> "Watch Beep"
            "whistle" -> "Coach Whistle"
            "soft" -> "Soft Rise"
            else -> _customSounds.value.firstOrNull { it.id == soundId }?.name ?: "Suraj Default"
        }
    }

    fun exportBackupJson(): String {
        val root = org.json.JSONObject()
        root.put("app", "SurajRoutineV64")
        root.put("schemaVersion", AppVersion.SCHEMA_VERSION)
        root.put("appVersion", AppVersion.VERSION_NAME)
        root.put("exportedAt", LocalDate.now().toString())
        val prefsObj = org.json.JSONObject()
        prefs.all.forEach { (k, v) ->
            when (v) {
                is Set<*> -> prefsObj.put(k, org.json.JSONArray(v.toList()))
                is Boolean, is Int, is Long, is Float, is Double, is String -> prefsObj.put(k, v)
            }
        }
        root.put("prefs", prefsObj)
        return root.toString(2)
    }

    fun importBackupJson(raw: String): Boolean {
        return try {
            val root = org.json.JSONObject(raw)
            val prefsObj = root.optJSONObject("prefs") ?: return false
            val ed = prefs.edit()
            val keys = prefsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = prefsObj.get(k)
                when (v) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Double -> ed.putFloat(k, v.toFloat())
                    is String -> ed.putString(k, v)
                    is org.json.JSONArray -> {
                        val set = mutableSetOf<String>()
                        for (i in 0 until v.length()) set.add(v.getString(i))
                        ed.putStringSet(k, set)
                    }
                }
            }
            ed.apply()
            _appSettings.value = readAppSettings()
            _customSounds.value = readCustomSounds()
            _customProteinSources.value = readCustomProteinSources()
            _weighIns.value = readWeighIns()
            _photoCheckIns.value = readPhotoCheckIns()
            refreshStateForDate(_selectedDate.value)
            true
        } catch (_: Exception) {
            false
        }
    }

    // -------------------------------------------------------------
    // DAILY MINI-CUT HABITS CHECKLIST (E5)
    // -------------------------------------------------------------
    private fun readDailyHabits(date: LocalDate): DailyHabitsState {
        val raw = prefs.getString("habits_$date", null) ?: return DailyHabitsState(date = date.toString())
        return try {
            val o = org.json.JSONObject(raw)
            DailyHabitsState(
                date = date.toString(),
                eggs5 = o.optBoolean("eggs5", false),
                soya38g = o.optBoolean("soya38g", false),
                milk = o.optBoolean("milk", false),
                proteinMet = o.optBoolean("proteinMet", false),
                proteinLoggedG = o.optInt("proteinLoggedG", _proteinGrams.value),
                water3to4L = o.optBoolean("water3to4L", false),
                nightWalk = o.optBoolean("nightWalk", false),
                noFoodAfter9Pm = o.optBoolean("noFoodAfter9Pm", false),
                sleepHours = o.optString("sleepHours", "")
            )
        } catch (_: Exception) {
            DailyHabitsState(date = date.toString())
        }
    }

    fun updateDailyHabits(date: LocalDate = _selectedDate.value, transform: (DailyHabitsState) -> DailyHabitsState) {
        val cur = readDailyHabits(date)
        val next = transform(cur).copy(date = date.toString())
        val o = org.json.JSONObject().apply {
            put("eggs5", next.eggs5)
            put("soya38g", next.soya38g)
            put("milk", next.milk)
            put("proteinMet", next.proteinMet)
            put("proteinLoggedG", next.proteinLoggedG)
            put("water3to4L", next.water3to4L)
            put("nightWalk", next.nightWalk)
            put("noFoodAfter9Pm", next.noFoodAfter9Pm)
            put("sleepHours", next.sleepHours)
        }
        prefs.edit().putString("habits_$date", o.toString()).apply()
        if (date == _selectedDate.value) _dailyHabits.value = next
    }

    fun getWeeklyHabitCompletionPct(endDate: LocalDate = LocalDate.now()): Int {
        var checked = 0
        var total = 0
        for (i in 0..6) {
            val d = endDate.minusDays(i.toLong())
            val h = readDailyHabits(d)
            val sleepOk = (h.sleepHours.toDoubleOrNull() ?: 0.0) >= 7.5
            val flags = listOf(h.eggs5, h.soya38g, h.milk, h.proteinMet, h.water3to4L, h.nightWalk, h.noFoodAfter9Pm, sleepOk)
            checked += flags.count { it }
            total += flags.size
        }
        return if (total > 0) ((checked * 100f) / total).toInt() else 0
    }

    // -------------------------------------------------------------
    // MONDAY WEIGH-INS, WAIST TREND & SECTION 6 GATE RULE (E4)
    // -------------------------------------------------------------
    private fun readWeighIns(): List<WeeklyCheckEntry> {
        val raw = prefs.getString("weekly_weighins_json", null)
        if (raw == null) {
            val seeded = listOf(
                WeeklyCheckEntry(date = "2026-12-13", weightKg = 66.0, waistCm = null, sleepHours = 7.5),
                WeeklyCheckEntry(date = "2026-12-27", weightKg = 65.65, waistCm = null, sleepHours = null)
            )
            persistWeighIns(seeded)
            return seeded
        }
        return try {
            val arr = org.json.JSONArray(raw)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WeeklyCheckEntry(
                    date = o.optString("date"),
                    weightKg = if (o.has("weightKg") && !o.isNull("weightKg")) o.optDouble("weightKg") else null,
                    waistCm = if (o.has("waistCm") && !o.isNull("waistCm")) o.optDouble("waistCm") else null,
                    sleepHours = if (o.has("sleepHours") && !o.isNull("sleepHours")) o.optDouble("sleepHours") else null
                )
            }.toMutableList()
            if (list.none { it.date == "2026-12-27" } && !prefs.getBoolean("seed_20261227_done", false)) {
                list.add(WeeklyCheckEntry(date = "2026-12-27", weightKg = 65.65, waistCm = null, sleepHours = null))
                prefs.edit().putBoolean("seed_20261227_done", true).apply()
                persistWeighIns(list)
            }
            list.sortedBy { it.date }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistWeighIns(list: List<WeeklyCheckEntry>) {
        val arr = org.json.JSONArray()
        list.sortedBy { it.date }.forEach { e ->
            val o = org.json.JSONObject().apply {
                put("date", e.date)
                if (e.weightKg != null) put("weightKg", e.weightKg) else put("weightKg", org.json.JSONObject.NULL)
                if (e.waistCm != null) put("waistCm", e.waistCm) else put("waistCm", org.json.JSONObject.NULL)
                if (e.sleepHours != null) put("sleepHours", e.sleepHours) else put("sleepHours", org.json.JSONObject.NULL)
            }
            arr.put(o)
        }
        prefs.edit().putString("weekly_weighins_json", arr.toString()).apply()
        _weighIns.value = list.sortedBy { it.date }
    }

    fun addWeighInEntry(date: String, weightKg: Double?, waistCm: Double?, sleepHours: Double?) {
        val current = _weighIns.value.filterNot { it.date == date }.toMutableList()
        current.add(WeeklyCheckEntry(date = date, weightKg = weightKg, waistCm = waistCm, sleepHours = sleepHours))
        persistWeighIns(current)
    }

    fun deleteWeighInEntry(date: String) {
        persistWeighIns(_weighIns.value.filterNot { it.date == date })
    }

    fun getGateRuleStatus(): GateRuleEvaluation {
        val entries = _weighIns.value.filter { it.weightKg != null || it.waistCm != null }.sortedBy { it.date }
        val twoWeekAvgWeight = entries.takeLast(2).mapNotNull { it.weightKg }.let {
            if (it.isNotEmpty()) it.average() else null
        }
        val twoWeekAvgWaist = entries.takeLast(2).mapNotNull { it.waistCm }.let {
            if (it.isNotEmpty()) it.average() else null
        }
        if (entries.size < 2) {
            return GateRuleEvaluation(
                state = GateState.INSUFFICIENT_DATA,
                twoWeekAvgWeightKg = twoWeekAvgWeight,
                twoWeekAvgWaistCm = twoWeekAvgWaist,
                bannerTitle = "Weekly Monday Check-In",
                bannerMessage = "Log body weight, waist at navel, and sleep each Monday AM toward 64–64.5 kg."
            )
        }
        // Compare recent 2-entry average vs previous pair (or earliest vs latest when 2-3 entries logged)
        val recentPair = entries.takeLast(2)
        val prevPair = if (entries.size >= 4) entries.dropLast(2).takeLast(2) else listOf(entries.first())
        val d1 = runCatching { LocalDate.parse(entries.first().date) }.getOrNull()
        val d2 = runCatching { LocalDate.parse(entries.last().date) }.getOrNull()
        val weeksSpan = if (d1 != null && d2 != null) (java.time.temporal.ChronoUnit.DAYS.between(d1, d2) / 7.0).coerceAtLeast(1.0) else 2.0

        val curW = recentPair.mapNotNull { it.weightKg }.takeIf { it.isNotEmpty() }?.average()
        val oldW = prevPair.mapNotNull { it.weightKg }.takeIf { it.isNotEmpty() }?.average()
        val curWaist = recentPair.mapNotNull { it.waistCm }.takeIf { it.isNotEmpty() }?.average()
        val oldWaist = prevPair.mapNotNull { it.waistCm }.takeIf { it.isNotEmpty() }?.average()

        val wDelta = if (curW != null && oldW != null) curW - oldW else 0.0
        val waistDelta = if (curWaist != null && oldWaist != null) curWaist - oldWaist else 0.0
        val weeklyDropRate = if (curW != null && oldW != null) (oldW - curW) / weeksSpan else 0.0

        return when {
            weeklyDropRate > 0.5 -> GateRuleEvaluation(
                state = GateState.TOO_FAST,
                twoWeekAvgWeightKg = twoWeekAvgWeight,
                twoWeekAvgWaistCm = twoWeekAvgWaist,
                bannerTitle = "Weight Dropping > 0.5 kg/wk",
                bannerMessage = "Fast drop (${String.format(java.util.Locale.US, "%.2f", weeklyDropRate)} kg/wk): Eat 1 extra roti at dinner for two weeks to protect muscle."
            )
            wDelta > -0.2 && (curWaist == null || waistDelta > -0.5) && (d1 != null && d2 != null && java.time.temporal.ChronoUnit.DAYS.between(d1, d2) >= 7) -> GateRuleEvaluation(
                state = GateState.GATE_TRIGGERED,
                twoWeekAvgWeightKg = twoWeekAvgWeight,
                twoWeekAvgWaistCm = twoWeekAvgWaist,
                bannerTitle = "Section 6 Gate Rule Triggered",
                bannerMessage = "2-wk avg flat (Weight Δ ${String.format(java.util.Locale.US, "%+.2f", wDelta)} kg, Waist Δ ${String.format(java.util.Locale.US, "%+.1f", waistDelta)} cm). Pick ONE option only: (A) cut 150 kcal (lunch roti 2→1.5 or milk), OR (B) add two 20-min incline walks Tue/Fri after lifting."
            )
            else -> GateRuleEvaluation(
                state = GateState.ON_TRACK,
                twoWeekAvgWeightKg = twoWeekAvgWeight,
                twoWeekAvgWaistCm = twoWeekAvgWaist,
                bannerTitle = "Mini-Cut On Track (0.2–0.5 kg/wk)",
                bannerMessage = "2-wk avg ${twoWeekAvgWeight?.let { String.format(java.util.Locale.US, "%.1f kg", it) } ?: "—"}. Keep dinner 1 roti + night walk unchanged."
            )
        }
    }

    // -------------------------------------------------------------
    // PHOTO CHECK-INS (E4, H9)
    // -------------------------------------------------------------
    private fun readPhotoCheckIns(): List<PhotoCheckIn> {
        val raw = prefs.getString("photo_checkins_json", null)
        if (raw == null) {
            val seeded = listOf(
                PhotoCheckIn(
                    id = "seed_nov15",
                    date = "2026-11-15",
                    overallPercent = 44,
                    weightKg = 66.0,
                    waistCm = null,
                    notes = "Program V6.2 baseline audit (+5% from Oct 27).",
                    photoUris = emptyList()
                ),
                PhotoCheckIn(
                    id = "seed_dec13",
                    date = "2026-12-13",
                    overallPercent = 50,
                    weightKg = 66.0,
                    waistCm = null,
                    notes = "Day 175 (Week 25) halfway mark. Mini-cut V6.3 begins Mon Dec 14.",
                    photoUris = emptyList()
                )
            )
            persistPhotoCheckIns(seeded)
            return seeded
        }
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val urisArr = o.optJSONArray("photoUris") ?: org.json.JSONArray()
                val uris = (0 until urisArr.length()).map { idx -> urisArr.getString(idx) }
                PhotoCheckIn(
                    id = o.optString("id"),
                    date = o.optString("date"),
                    overallPercent = o.optInt("overallPercent", 50),
                    weightKg = if (o.has("weightKg") && !o.isNull("weightKg")) o.optDouble("weightKg") else null,
                    waistCm = if (o.has("waistCm") && !o.isNull("waistCm")) o.optDouble("waistCm") else null,
                    notes = o.optString("notes"),
                    photoUris = uris
                )
            }.sortedBy { it.date }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPhotoCheckIns(list: List<PhotoCheckIn>) {
        val arr = org.json.JSONArray()
        list.sortedBy { it.date }.forEach { c ->
            val o = org.json.JSONObject().apply {
                put("id", c.id)
                put("date", c.date)
                put("overallPercent", c.overallPercent)
                if (c.weightKg != null) put("weightKg", c.weightKg) else put("weightKg", org.json.JSONObject.NULL)
                if (c.waistCm != null) put("waistCm", c.waistCm) else put("waistCm", org.json.JSONObject.NULL)
                put("notes", c.notes)
                put("photoUris", org.json.JSONArray(c.photoUris))
            }
            arr.put(o)
        }
        prefs.edit().putString("photo_checkins_json", arr.toString()).apply()
        _photoCheckIns.value = list.sortedBy { it.date }
    }

    fun addPhotoCheckIn(date: String, overallPercent: Int, weightKg: Double?, waistCm: Double?, notes: String, photoUris: List<String>) {
        val entry = PhotoCheckIn(
            id = "chk_${System.currentTimeMillis()}",
            date = date,
            overallPercent = overallPercent.coerceIn(0, 100),
            weightKg = weightKg,
            waistCm = waistCm,
            notes = notes,
            photoUris = photoUris
        )
        persistPhotoCheckIns(_photoCheckIns.value + entry)
    }

    // -------------------------------------------------------------
    // OFFLINE SCHEDULED NOTIFICATIONS (Section G: max 6/day, quiet hours)
    // -------------------------------------------------------------
    fun shiftTimeMinusMinutes(hhmm: String, minusMinutes: Int): String {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 6
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 15
        val total = ((h * 60 + m - minusMinutes) % 1440 + 1440) % 1440
        return String.format(java.util.Locale.US, "%02d:%02d", total / 60, total % 60)
    }

    private fun toMinutesOfDay(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = (parts.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 23)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        return h * 60 + m
    }

    fun isInQuietHours(hhmm: String, quietStart: String, quietEnd: String): Boolean {
        val t = toMinutesOfDay(hhmm)
        val qs = toMinutesOfDay(quietStart)
        val qe = toMinutesOfDay(quietEnd)
        return if (qs < qe) {
            t in qs until qe
        } else {
            // Spans midnight (e.g., 22:30 -> 05:00)
            t >= qs || t < qe
        }
    }

    fun buildDailyNotificationsForDate(date: LocalDate): List<ScheduledNotificationSpec> {
        val cfg = _appSettings.value
        if (!cfg.notifEnabled) return emptyList()

        val dayKey = getDayKeyForDate(date)
        val workout = getDayWorkout(dayKey)
        val deload = getDeloadState(date)
        val sessionName = workout?.sessionName ?: workout?.title ?: dayKey
        val morningTime = shiftTimeMinusMinutes(cfg.notifGymTime, 35)
        val isSunday = date.dayOfWeek == DayOfWeek.SUNDAY
        val isWednesday = date.dayOfWeek == DayOfWeek.WEDNESDAY
        val isMonday = date.dayOfWeek == DayOfWeek.MONDAY
        val isCheckInDay = (date.toString() == "2027-01-10" || date.toString() == "2027-02-14")

        val list = mutableListOf<ScheduledNotificationSpec>()

        if (cfg.notifPreWorkoutEnabled) {
            val morningText = when {
                deload.isDeloadActive -> "Deload week. Weights −40%. No pre-workout."
                isSunday -> "Rest day. 5 min mobility only."
                isWednesday -> "No pre-workout today. Couch stretch 60 s per side, then abs first."
                else -> {
                    val base = "Pre-workout scoop now. 5 min mobility. Gym at ${cfg.notifGymTime}. Today: $sessionName."
                    if (isMonday) "$base Weigh in and measure waist before food." else base
                }
            }
            list.add(ScheduledNotificationSpec(id = 101, timeHHmm = morningTime, title = "Morning Brief", body = morningText))
        }

        if (cfg.notifPostWorkoutEnabled) {
            list.add(ScheduledNotificationSpec(id = 102, timeHHmm = cfg.notifPostWorkoutTime, title = "Post-Workout Meal", body = "Post-workout meal. Protein 25–30 g within 90 min."))
        }

        if (isCheckInDay && cfg.notifCheckInEnabled) {
            list.add(ScheduledNotificationSpec(id = 107, timeHHmm = cfg.notifCheckInTime, title = "Progress Check-In Day", body = "Check-in day. Take relaxed front, side, back, stretched back and flexed biceps photos."))
        }

        if (cfg.notifLunchEnabled) {
            list.add(ScheduledNotificationSpec(id = 103, timeHHmm = cfg.notifLunchTime, title = "Lunch", body = "Lunch. Protein first."))
        }

        if (isSunday) {
            if (cfg.notifSundayReviewEnabled) {
                list.add(ScheduledNotificationSpec(id = 108, timeHHmm = cfg.notifSundayReviewTime, title = "Weekly Review", body = "Weekly review: log weight, waist, sleep."))
            }
        } else {
            if (cfg.notifDinnerEnabled) {
                list.add(ScheduledNotificationSpec(id = 104, timeHHmm = cfg.notifDinnerTime, title = "Dinner", body = "Dinner now. 1 roti, dal, soya, sabzi. Kitchen closes 9:00 PM."))
            }
            if (cfg.notifWalkEnabled) {
                list.add(ScheduledNotificationSpec(id = 105, timeHHmm = cfg.notifWalkTime, title = "Night Walk", body = "Walk 25–30 min."))
            }
            if (cfg.notifSleepEnabled) {
                list.add(ScheduledNotificationSpec(id = 106, timeHHmm = cfg.notifSleepTime, title = "Wind Down", body = "Wind down. Lights out around 22:15 for 7.5 h sleep."))
            }
        }

        // Strict Section 2.1: quiet hours suppress everything EXCEPT winddown itself.
        // Driven by user-editable NotificationRecord list (water reminders + dynamic date text + deepLinks).
        val records = getNotificationRecords()
        val checkInDates = database.checkInDates.ifEmpty { listOf("2027-01-10", "2027-02-14", "2027-03-14") }
        val isCheckIn = date.toString() in checkInDates
        val dowIso = date.dayOfWeek.value // 1=Mon..7=Sun
        val yesterdayMissed = getDayCalendarStatus(date.minusDays(1)).let {
            it.status == WorkoutDayStatusType.MISSED
        }
        val waterMlToday = getWaterTotalForDate(date)
        val outList = mutableListOf<ScheduledNotificationSpec>()

        for ((idx, rec) in records.withIndex()) {
            if (!rec.enabled) continue
            // Deload overrides pre_workout & pre_workout_wed cleanly
            if (rec.id == "deload_notice" && !deload.isDeloadActive) continue
            if ((rec.id == "pre_workout" || rec.id == "pre_workout_wed") && deload.isDeloadActive) continue
            if (rec.id == "checkin_photos" && !isCheckIn) continue
            if (rec.id == "missed_day" && !yesterdayMissed) continue
            if (rec.days.isNotEmpty() && dowIso !in rec.days) continue

            val fireTime = if (rec.id == "pre_workout" || rec.id == "pre_workout_wed" || rec.id == "deload_notice") {
                if (rec.timeHHmm != rec.recommendedTime) rec.timeHHmm else morningTime
            } else rec.timeHHmm

            if (rec.id != "winddown" && isInQuietHours(fireTime, cfg.notifQuietStart, cfg.notifQuietEnd)) continue

            val body = when (rec.category) {
                "water" -> {
                    val parts = fireTime.split(":")
                    val t = java.time.LocalTime.of(
                        (parts.getOrNull(0)?.toIntOrNull() ?: 9).coerceIn(0, 23),
                        (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
                    )
                    NotificationDefaults.evaluateWaterSmartMessage(
                        loggedMl = waterMlToday,
                        targetMl = cfg.waterTargetMl,
                        nowTime = t,
                        windowStartHHmm = cfg.waterWindowStart,
                        windowEndHHmm = cfg.waterWindowEnd,
                        smartMode = cfg.waterSmartMode
                    ) ?: continue
                }
                else -> rec.bodyTemplate
                    .replace("{gymTime}", cfg.notifGymTime)
                    .replace("{session}", sessionName)
                    .replace("{missedDay}", date.minusDays(1).dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() })
            }

            outList.add(
                ScheduledNotificationSpec(
                    id = 200 + idx,
                    recordId = rec.id,
                    timeHHmm = fireTime,
                    title = rec.title,
                    body = body,
                    deepLink = NotificationDefaults.resolveDeepLink(rec.deepLink, date),
                    isWater = rec.category == "water",
                    soundOn = rec.soundOn
                )
            )
        }
        return outList.sortedBy { toMinutesOfDay(it.timeHHmm) }
    }

    // -------------------------------------------------------------
    // SETTINGS-DRIVEN NOTIFICATION RECORDS (Section 2)
    // -------------------------------------------------------------
    private fun readNotificationRecords(): List<NotificationRecord> {
        val defaults = NotificationDefaults.recommendedRecords()
        val raw = prefs.getString("notif_records_v64_json", null) ?: return defaults
        return try {
            val arr = org.json.JSONArray(raw)
            val overrideMap = mutableMapOf<String, org.json.JSONObject>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                overrideMap[o.optString("id")] = o
            }
            defaults.map { def ->
                val ov = overrideMap[def.id]
                if (ov == null) def else def.copy(
                    enabled = ov.optBoolean("enabled", def.enabled),
                    timeHHmm = ov.optString("timeHHmm", def.timeHHmm),
                    soundOn = ov.optBoolean("soundOn", def.soundOn)
                )
            }
        } catch (_: Exception) {
            defaults
        }
    }

    fun getNotificationRecords(): List<NotificationRecord> = _notificationRecords.value

    private fun persistNotificationRecords(list: List<NotificationRecord>) {
        val arr = org.json.JSONArray()
        list.forEach { r ->
            arr.put(org.json.JSONObject().apply {
                put("id", r.id)
                put("enabled", r.enabled)
                put("timeHHmm", r.timeHHmm)
                put("soundOn", r.soundOn)
            })
        }
        prefs.edit().putString("notif_records_v64_json", arr.toString()).apply()
        _notificationRecords.value = list
    }

    fun updateNotificationRecord(id: String, transform: (NotificationRecord) -> NotificationRecord) {
        persistNotificationRecords(_notificationRecords.value.map { if (it.id == id) transform(it) else it })
    }

    fun resetNotificationRecord(id: String) {
        val rec = NotificationDefaults.recommendedRecords().firstOrNull { it.id == id } ?: return
        persistNotificationRecords(_notificationRecords.value.map { if (it.id == id) rec else it })
    }

    fun resetAllNotificationsToRecommended() {
        persistNotificationRecords(NotificationDefaults.recommendedRecords())
    }

    // -------------------------------------------------------------
    // WATER TRACKER (Section 3: 3.5L target, edit/delete, undo, 14-day history)
    // -------------------------------------------------------------
    private fun readWaterEntries(): List<WaterEntry> {
        val raw = prefs.getString("water_entries_json", null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WaterEntry(
                    id = o.optString("id"),
                    date = o.optString("date"),
                    ml = o.optInt("ml", 250),
                    timeHHmm = o.optString("timeHHmm", "09:00")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistWaterEntries(list: List<WaterEntry>) {
        val arr = org.json.JSONArray()
        list.forEach { w ->
            arr.put(org.json.JSONObject().apply {
                put("id", w.id); put("date", w.date); put("ml", w.ml); put("timeHHmm", w.timeHHmm)
            })
        }
        prefs.edit().putString("water_entries_json", arr.toString()).apply()
        _waterEntries.value = list
        // Sync water_target checklist item automatically
        val today = LocalDate.now()
        if (getWaterTotalForDate(today) >= _appSettings.value.waterTargetMl) {
            setChecklistItemDone(today, "water_target", true)
            updateDailyHabits(today) { it.copy(water3to4L = true) }
        }
    }

    fun addWaterEntry(ml: Int, date: LocalDate = _selectedDate.value) {
        val nowTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        val item = WaterEntry("w_${System.currentTimeMillis()}", date.toString(), ml.coerceIn(50, 2000), nowTime)
        persistWaterEntries(_waterEntries.value + item)
    }

    fun deleteWaterEntry(id: String) {
        persistWaterEntries(_waterEntries.value.filterNot { it.id == id })
    }

    fun undoLastWater(date: LocalDate = _selectedDate.value) {
        val last = _waterEntries.value.lastOrNull { it.date == date.toString() } ?: return
        deleteWaterEntry(last.id)
    }

    fun getWaterTotalForDate(date: LocalDate = _selectedDate.value): Int =
        _waterEntries.value.filter { it.date == date.toString() }.sumOf { it.ml }

    fun getWaterEntriesForDate(date: LocalDate = _selectedDate.value): List<WaterEntry> =
        _waterEntries.value.filter { it.date == date.toString() }.reversed()

    fun getWaterHistory14Days(endDate: LocalDate = LocalDate.now()): List<Pair<LocalDate, Int>> =
        (13L downTo 0L).map { off ->
            val d = endDate.minusDays(off)
            d to getWaterTotalForDate(d)
        }

    // -------------------------------------------------------------
    // CHECKLIST SECTION (Section 4: user-editable items + 7-day strip)
    // -------------------------------------------------------------
    fun getChecklistItems(): List<ChecklistItemDef> {
        val defaults = listOf(
            ChecklistItemDef("night_walk", "Night walk (${_appSettings.value.walkDurationMin} min)", true, false),
            ChecklistItemDef("water_target", "Water target hit (${_appSettings.value.waterTargetMl / 1000.0} L)", true, false),
            ChecklistItemDef("protein_target", "Protein target hit (${AppVersion.DEFAULT_PROTEIN_TARGET_G} g)", true, false),
            ChecklistItemDef("mobility_5m", "5-min mobility", true, false),
            ChecklistItemDef("creatine", "Creatine (3–5 g)", _appSettings.value.creatineEnabled, false),
            ChecklistItemDef("sleep_2230", "Sleep by 22:30", true, false),
            ChecklistItemDef("no_food_2100", "No food after 21:00", true, false),
            ChecklistItemDef("checkin_photos", "Check-in photos", LocalDate.now().toString() in (database.checkInDates.ifEmpty { listOf("2027-01-10", "2027-02-14", "2027-03-14") }), false)
        )
        val raw = prefs.getString("custom_checklist_items_json", null) ?: return defaults.filter { it.visible }
        val extras = runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChecklistItemDef(o.optString("id"), o.optString("title"), o.optBoolean("visible", true), true)
            }
        }.getOrDefault(emptyList())
        return (defaults + extras).filter { it.visible }
    }

    fun addCustomChecklistItem(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val raw = prefs.getString("custom_checklist_items_json", "[]") ?: "[]"
        val arr = runCatching { org.json.JSONArray(raw) }.getOrDefault(org.json.JSONArray())
        arr.put(org.json.JSONObject().apply {
            put("id", "chk_${System.currentTimeMillis()}"); put("title", clean); put("visible", true)
        })
        prefs.edit().putString("custom_checklist_items_json", arr.toString()).apply()
        _checklistTickVersion.value++
    }

    fun renameCustomChecklistItem(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val raw = prefs.getString("custom_checklist_items_json", "[]") ?: "[]"
        val arr = runCatching { org.json.JSONArray(raw) }.getOrDefault(org.json.JSONArray())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("id") == id) o.put("title", clean)
        }
        prefs.edit().putString("custom_checklist_items_json", arr.toString()).apply()
        _checklistTickVersion.value++
    }

    fun hideCustomChecklistItem(id: String) {
        val raw = prefs.getString("custom_checklist_items_json", "[]") ?: "[]"
        val arr = runCatching { org.json.JSONArray(raw) }.getOrDefault(org.json.JSONArray())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("id") == id) o.put("visible", false)
        }
        prefs.edit().putString("custom_checklist_items_json", arr.toString()).apply()
        _checklistTickVersion.value++
    }

    fun moveCustomChecklistItem(id: String, delta: Int) {
        val raw = prefs.getString("custom_checklist_items_json", "[]") ?: "[]"
        val arr = runCatching { org.json.JSONArray(raw) }.getOrDefault(org.json.JSONArray())
        val list = (0 until arr.length()).map { arr.getJSONObject(it) }.toMutableList()
        val idx = list.indexOfFirst { it.optString("id") == id }
        val target = idx + delta
        if (idx >= 0 && target in list.indices) {
            val tmp = list[idx]; list[idx] = list[target]; list[target] = tmp
            val next = org.json.JSONArray()
            list.forEach { next.put(it) }
            prefs.edit().putString("custom_checklist_items_json", next.toString()).apply()
            _checklistTickVersion.value++
        }
    }

    fun isChecklistItemDone(date: LocalDate, itemId: String): Boolean {
        if (itemId == "water_target" && getWaterTotalForDate(date) >= _appSettings.value.waterTargetMl) return true
        if (itemId == "protein_target" && prefs.getInt("protein_$date", 0) >= AppVersion.DEFAULT_PROTEIN_TARGET_G) return true
        if (itemId == "mobility_5m" && prefs.getBoolean("mobility_$date", false)) return true
        return prefs.getBoolean("cl_${date}_$itemId", false)
    }

    fun setChecklistItemDone(date: LocalDate, itemId: String, done: Boolean) {
        prefs.edit().putBoolean("cl_${date}_$itemId", done).apply()
        if (itemId == "mobility_5m") prefs.edit().putBoolean("mobility_$date", done).apply()
        if (itemId == "night_walk") updateDailyHabits(date) { it.copy(nightWalk = done) }
        _checklistTickVersion.value++
    }

    fun getChecklist7DayDots(itemId: String, endDate: LocalDate = LocalDate.now()): List<Boolean> =
        (6L downTo 0L).map { isChecklistItemDone(endDate.minusDays(it), itemId) }

    // -------------------------------------------------------------
    // WORKOUT LAST-ACTIVITY, AUTO-END & REOPEN (Section 8.1)
    // -------------------------------------------------------------
    fun recordWorkoutActivity(date: LocalDate, lastRestSec: Int = 90) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong("last_activity_ms_$date", now)
            .putInt("last_rest_sec_$date", lastRestSec)
            .apply()
    }

    fun checkAndAutoEndIfInactive(date: LocalDate = LocalDate.now()): GymSessionTime? {
        val dateStr = date.toString()
        if (prefs.getBoolean("gym_session_done_$dateStr", false)) return null
        val inMs = prefs.getLong("gym_in_millis_$dateStr", 0L)
        val lastMs = prefs.getLong("last_activity_ms_$dateStr", 0L)
        if (inMs <= 0L || lastMs <= 0L) return null
        val setsCount = (prefs.getStringSet("sets_$dateStr", emptySet()) ?: emptySet()).size
        if (setsCount == 0) return null
        val thresholdMs = _appSettings.value.autoEndThresholdMin.coerceIn(15, 180) * 60_000L
        if (System.currentTimeMillis() - lastMs < thresholdMs) return null

        val lastRestSec = prefs.getInt("last_rest_sec_$dateStr", 90)
        val endMs = lastMs + lastRestSec * 1000L
        val excludedGap = prefs.getLong("gym_excluded_gap_ms_$dateStr", 0L)
        val durationMin = (((endMs - inMs - excludedGap).coerceAtLeast(60_000L)) / 60_000L).toInt()
        val endFmt = java.time.Instant.ofEpochMilli(endMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        prefs.edit()
            .putString("gym_out_$dateStr", endFmt)
            .putLong("gym_out_millis_$dateStr", endMs)
            .putInt("gym_duration_min_$dateStr", durationMin)
            .putBoolean("gym_session_done_$dateStr", true)
            .putString("gym_end_reason_$dateStr", "auto_inactivity")
            .apply()
        refreshStateForDate(date)
        return _gymSessionTime.value
    }

    fun getSessionEndReason(date: LocalDate): String =
        prefs.getString("gym_end_reason_$date", "manual") ?: "manual"

    fun reopenWorkoutSession(date: LocalDate) {
        val dateStr = date.toString()
        val oldEndMs = prefs.getLong("gym_out_millis_$dateStr", 0L)
        val gap = if (oldEndMs > 0L) (System.currentTimeMillis() - oldEndMs).coerceAtLeast(0L) else 0L
        val prevGap = prefs.getLong("gym_excluded_gap_ms_$dateStr", 0L)
        prefs.edit()
            .remove("gym_out_$dateStr")
            .remove("gym_out_millis_$dateStr")
            .putLong("gym_excluded_gap_ms_$dateStr", prevGap + gap)
            .putBoolean("gym_session_done_$dateStr", false)
            .putLong("last_activity_ms_$dateStr", System.currentTimeMillis())
            .remove("gym_end_reason_$dateStr")
            .apply()
        refreshStateForDate(date)
    }

    // -------------------------------------------------------------
    // PR DETECTION (Weight PR, Rep PR, e1RM PR — Section 8.4)
    // -------------------------------------------------------------
    fun detectPrsForDate(date: LocalDate): List<String> {
        val dayKey = getDayKeyForDate(date)
        val workout = getDayWorkout(dayKey) ?: return emptyList()
        val doneSet = prefs.getStringSet("sets_$date", emptySet()) ?: emptySet()
        if (doneSet.isEmpty()) return emptyList()
        val pastDates = (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet())
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .filter { it < date && getDayKeyForDate(it) == dayKey }
        if (pastDates.isEmpty()) return emptyList()

        val prs = mutableListOf<String>()
        for (ex in workout.exercises) {
            var bestPastWeight = 0.0
            var bestPastE1rm = 0.0
            for (pd in pastDates) {
                for (ws in ex.workingSets) {
                    val (pw, pr) = getCustomSetData(pd, dayKey, ex.id, ws.set)
                    val w = parseNumericWeight(pw)
                    val r = parseNumericReps(pr)
                    if (w > bestPastWeight) bestPastWeight = w
                    val e = PlanEngine.estimate1RM(w, r)
                    if (e > bestPastE1rm) bestPastE1rm = e
                }
            }
            var hitWeight = false
            var hitE1rm = false
            for (ws in ex.workingSets) {
                if (!doneSet.contains("${dayKey}_${ex.id}_${ws.set}")) continue
                val (tw, tr) = getCustomSetData(date, dayKey, ex.id, ws.set)
                val w = parseNumericWeight(tw)
                val r = parseNumericReps(tr)
                val e = PlanEngine.estimate1RM(w, r)
                if (bestPastWeight > 0 && w > bestPastWeight) hitWeight = true
                if (bestPastE1rm > 0 && e > bestPastE1rm) hitE1rm = true
            }
            if (hitWeight) prs.add("${ex.name.substringBefore(" (")} • Weight PR")
            else if (hitE1rm) prs.add("${ex.name.substringBefore(" (")} • e1RM PR")
        }
        return prs
    }

    // -------------------------------------------------------------
    // NEAREST MEASURED PROGRESS POINT (Fix List #2)
    // -------------------------------------------------------------
    fun getNearestMeasuredProgress(date: LocalDate = LocalDate.now()): Pair<String, Int> {
        val hist = database.progress?.overallHistory ?: emptyList()
        val chosen = hist.filter { runCatching { LocalDate.parse(it.date) <= date }.getOrDefault(false) }
            .maxByOrNull { it.date }
            ?: hist.lastOrNull()
        return if (chosen != null) chosen.date to chosen.percent else "2026-12-13" to 50
    }

    // -------------------------------------------------------------
    // MISSED-DAY COMPENSATION QUEUE (Section 7)
    // -------------------------------------------------------------
    fun getMakeupProposal(referenceDate: LocalDate = LocalDate.now()): MakeupEngine.MakeupProposal {
        val missedDates = (-7L..0L).map { referenceDate.plusDays(it) }
            .filter { getDayCalendarStatus(it).status == WorkoutDayStatusType.MISSED }
        val anchor = runCatching { LocalDate.parse(_appSettings.value.deloadAnchor) }.getOrDefault(PlanEngine.DEFAULT_ANCHOR)
        return MakeupEngine.computeProposal(
            database = database,
            missedDates = missedDates,
            referenceDate = referenceDate,
            deloadAnchor = anchor,
            allowSundayMakeup = _appSettings.value.allowSundayMakeup
        )
    }

    fun getMakeupItemDecision(itemId: String): String =
        prefs.getString("makeup_dec_$itemId", if (_appSettings.value.autoAcceptMakeup) "accepted" else "pending") ?: "pending"

    fun setMakeupItemDecision(itemId: String, decision: String) {
        prefs.edit().putString("makeup_dec_$itemId", decision).apply()
    }

    // -------------------------------------------------------------
    // COMPLETE v2 ZIP BACKUP + AUTO ROLLING BACKUPS (Section 5.3)
    // -------------------------------------------------------------
    fun exportCompleteBackupZipBytes(): ByteArray {
        val root = org.json.JSONObject()
        val prefsObj = org.json.JSONObject()
        prefs.all.forEach { (k, v) ->
            when (v) {
                is Set<*> -> prefsObj.put(k, org.json.JSONArray(v.toList()))
                is Boolean, is Int, is Long, is Float, is Double, is String -> prefsObj.put(k, v)
            }
        }
        root.put("prefs", prefsObj)
        root.put("weights", org.json.JSONArray(prefs.getString("weekly_weighins_json", "[]") ?: "[]"))
        root.put("checkins", org.json.JSONArray(prefs.getString("photo_checkins_json", "[]") ?: "[]"))
        root.put("water", org.json.JSONArray(prefs.getString("water_entries_json", "[]") ?: "[]"))
        val sessionsArr = org.json.JSONArray()
        (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet()).sorted().forEach { d ->
            sessionsArr.put(org.json.JSONObject().put("date", d))
        }
        root.put("sessions", sessionsArr)
        val deviceId = prefs.getString("device_id", "and-local") ?: "and-local"
        val photosDir = java.io.File(context.filesDir, "checkin_photos")
        return BackupManager.createBackupZip(root, deviceId, photosDir)
    }

    fun createAutoLocalBackup(prefix: String = "auto"): java.io.File? {
        return runCatching {
            val bytes = exportCompleteBackupZipBytes()
            BackupManager.saveRollingBackup(java.io.File(context.filesDir, "backups"), bytes, prefix)
        }.getOrNull()
    }

    fun getLastLocalBackupLabel(): String {
        val summary = BackupManager.getLastBackupSummary(java.io.File(context.filesDir, "backups"))
        val sessCount = (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet()).size
        return if (summary == null) "No local backup yet"
        else "Last backup: ${summary.first} • ${summary.second / 1024} KB • $sessCount sessions"
    }

    fun restoreFromBackupPreview(preview: BackupManager.BackupPreview, replaceAll: Boolean): Boolean {
        return try {
            // Auto-backup first (Ground Rule 4)
            createAutoLocalBackup("pre-restore")
            val dObj = org.json.JSONObject(preview.dataJsonString)
            val prefsObj = dObj.optJSONObject("prefs") ?: return false
            val ed = prefs.edit()
            if (replaceAll) ed.clear()
            val keys = prefsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = prefsObj.get(k)
                when (v) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Double -> ed.putFloat(k, v.toFloat())
                    is String -> ed.putString(k, v)
                    is org.json.JSONArray -> {
                        val set = mutableSetOf<String>()
                        for (i in 0 until v.length()) set.add(v.getString(i))
                        ed.putStringSet(k, set)
                    }
                }
            }
            ed.apply()
            // Restore photo files
            if (preview.photoFiles.isNotEmpty()) {
                val pDir = java.io.File(context.filesDir, "checkin_photos")
                if (!pDir.exists()) pDir.mkdirs()
                preview.photoFiles.forEach { (name, bytes) ->
                    java.io.File(pDir, name).writeBytes(bytes)
                }
            }
            _appSettings.value = readAppSettings()
            _customSounds.value = readCustomSounds()
            _customProteinSources.value = readCustomProteinSources()
            _weighIns.value = readWeighIns()
            _photoCheckIns.value = readPhotoCheckIns()
            _waterEntries.value = readWaterEntries()
            _notificationRecords.value = readNotificationRecords()
            refreshStateForDate(_selectedDate.value)
            true
        } catch (_: Exception) {
            false
        }
    }
}

data class AppSettings(
    val restSoundId: String = "suraj_default",
    val warningCountdownEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val autoStartRest: Boolean = true,
    val liveNotificationCard: Boolean = true,
    val keepScreenAwake: Boolean = true,
    val defaultWeightStep: Float = 2.5f,
    val defaultListView: Boolean = false,
    val expandCuesDefault: Boolean = false,
    val autoAdvanceExercise: Boolean = false,
    val christmasTheme: Boolean = true,
    val snowAnimation: Boolean = true,
    val accentChoice: String = "lime",
    val forceDeloadMode: Boolean = false,
    val appIconId: String = "lime",
    val useCustomPhotoBadge: Boolean = false,
    val cloudDriveUri: String? = null,
    val cloudAutoSync: Boolean = true,
    val cloudLastSync: String = "",
    val notifEnabled: Boolean = true,
    val notifGymTime: String = "06:15",
    val notifQuietStart: String = "22:30",
    val notifQuietEnd: String = "05:00",
    val notifPreWorkoutEnabled: Boolean = true,
    val notifPostWorkoutEnabled: Boolean = true,
    val notifPostWorkoutTime: String = "07:45",
    val notifLunchEnabled: Boolean = true,
    val notifLunchTime: String = "13:00",
    val notifDinnerEnabled: Boolean = true,
    val notifDinnerTime: String = "19:45",
    val notifWalkEnabled: Boolean = true,
    val notifWalkTime: String = "20:30",
    val notifSleepEnabled: Boolean = true,
    val notifSleepTime: String = "21:50",
    val notifSundayReviewEnabled: Boolean = true,
    val notifSundayReviewTime: String = "20:00",
    val notifCheckInEnabled: Boolean = true,
    val notifCheckInTime: String = "06:30",
    val deloadAnchor: String = AppVersion.DEFAULT_DELOAD_ANCHOR,
    val pullupDeloadMethod: String = "reps_cut",
    val saturdayLegAddonEnabled: Boolean = false,
    val shortOnTimeMode: Boolean = false,
    val allowSundayMakeup: Boolean = false,
    val autoAcceptMakeup: Boolean = false,
    val autoEndThresholdMin: Int = 60,
    val waterTargetMl: Int = AppVersion.DEFAULT_WATER_TARGET_ML,
    val waterWindowStart: String = "07:00",
    val waterWindowEnd: String = "20:30",
    val waterSmartMode: Boolean = true,
    val walkDurationMin: Int = AppVersion.DEFAULT_WALK_MINUTES,
    val creatineEnabled: Boolean = false,
    val animationsEnabled: Boolean = true,
    val barbellPlatesCsv: String = "20,10,5,2.5,1.25",
    val soundSetDoneEnabled: Boolean = true,
    val soundPrEnabled: Boolean = true,
    val soundCompleteEnabled: Boolean = true,
    val playInSilentMode: Boolean = false
)

data class CustomSoundItem(
    val id: String,
    val name: String,
    val fileName: String
)

data class CustomProteinSource(
    val id: String,
    val food: String,
    val serving: String,
    val grams: Int
)

data class DeloadStatus(
    val isDeloadActive: Boolean,
    val isScheduledWeek: Boolean,
    val isManualPreview: Boolean,
    val reductionPercent: Int,
    val activeRangeLabel: String,
    val nextDeloadStart: LocalDate,
    val nextDeloadRangeLabel: String,
    val daysUntilNextDeload: Int
)

data class MonthMetrics(
    val completedWorkouts: Int,
    val partialWorkouts: Int,
    val missedWorkouts: Int,
    val totalWorkoutsExpected: Int,
    val adherencePercentage: Int,
    val currentStreakDays: Int,
    val unloggedWorkouts: Int = 0
)

data class WorkoutHistoryItem(
    val date: LocalDate,
    val dayKey: String,
    val title: String,
    val completedSets: Int,
    val totalSets: Int,
    val volumeKg: Double,
    val durationMinutes: Int,
    val inTime: String? = null,
    val outTime: String? = null
)

data class TillDateMuscleAudit(
    val muscle: String,
    val baselinePercent: Int,
    val tillDatePercent: Int,
    val deltaPercent: Int,
    val note: String
)

data class AggregateStats(
    val today: LocalDate,
    val tillDateDayNumber: Int,
    val totalDaysOriginal: Int,
    val daysRemainingTo180: Int,
    val tillDateOverallPercent: Int,
    val baselinePercent: Int,
    val baselineDateLabel: String,
    val phoneWorkouts: Int,
    val estimatedProgramWorkouts: Int,
    val thisMonthWorkouts: Int,
    val thisMonthExpected: Int,
    val monthAdherencePct: Int,
    val currentStreakDays: Int,
    val totalSetsLogged: Int,
    val totalLiftedKg: Double,
    val thisMonthLiftedKg: Double,
    val totalHoursLogged: Double,
    val totalMinutesLogged: Int,
    val displayWeightKg: Double,
    val hasCustomWeight: Boolean,
    val plannedWeeklyVolumeKg: Double,
    val volumeLikeness: String,
    val recentWorkouts: List<WorkoutHistoryItem>
)

enum class ProgressionType { MOVE_UP, STEP_BACK, DELOAD }

data class ProgressionSuggestion(
    val type: ProgressionType,
    val message: String
)

data class PreWorkoutStatusInfo(
    val shouldTake: Boolean,
    val label: String,
    val note: String
)

data class DailyHabitsState(
    val date: String = "",
    val eggs5: Boolean = false,
    val soya38g: Boolean = false,
    val milk: Boolean = false,
    val proteinMet: Boolean = false,
    val proteinLoggedG: Int = 0,
    val water3to4L: Boolean = false,
    val nightWalk: Boolean = false,
    val noFoodAfter9Pm: Boolean = false,
    val sleepHours: String = ""
)

data class WeeklyCheckEntry(
    val date: String,
    val weightKg: Double?,
    val waistCm: Double?,
    val sleepHours: Double?
)

enum class GateState { INSUFFICIENT_DATA, ON_TRACK, GATE_TRIGGERED, TOO_FAST }

data class GateRuleEvaluation(
    val state: GateState,
    val twoWeekAvgWeightKg: Double?,
    val twoWeekAvgWaistCm: Double?,
    val bannerTitle: String,
    val bannerMessage: String
)

data class PhotoCheckIn(
    val id: String,
    val date: String,
    val overallPercent: Int,
    val weightKg: Double?,
    val waistCm: Double?,
    val notes: String,
    val photoUris: List<String> = emptyList()
)

data class ScheduledNotificationSpec(
    val id: Int,
    val recordId: String = "",
    val timeHHmm: String,
    val title: String,
    val body: String,
    val deepLink: String = "/workout/today",
    val isWater: Boolean = false,
    val soundOn: Boolean = true
)

data class WaterEntry(
    val id: String,
    val date: String,
    val ml: Int,
    val timeHHmm: String
)

data class ChecklistItemDef(
    val id: String,
    val title: String,
    val visible: Boolean = true,
    val isCustom: Boolean = false
)
