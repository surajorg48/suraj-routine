package com.suraj.routine.data

import kotlinx.serialization.Serializable

@Serializable
data class RoutineDatabase(
    val programVersion: String = AppVersion.VERSION_NAME,
    val effectiveDate: String = AppVersion.EFFECTIVE_DATE,
    val deloadAnchor: String = AppVersion.DEFAULT_DELOAD_ANCHOR,
    val checkInDates: List<String> = emptyList(),
    val saturdayLegAddon: SaturdayLegAddon? = null,
    val athlete: AthleteInfo? = null,
    val terminology: List<TerminologyItem> = emptyList(),
    val preWorkout: PreWorkoutInfo? = null,
    val warmup: WarmupRoutines? = null,
    val deload: DeloadInfo? = null,
    val nutrition: NutritionInfo? = null,
    val monthlyProgression: List<MonthProgressionItem> = emptyList(),
    val trackingLifts: List<TrackedLift> = emptyList(),
    val days: List<DayWorkout> = emptyList(),
    val progress: ProgressData? = null,
    val mobility: MobilityInfo? = null,
    val archivedExercises: List<ArchivedExerciseItem> = emptyList(),
    val changeLog: List<ChangeLogGroup> = emptyList()
)

@Serializable
data class SaturdayLegAddon(
    val title: String = "Optional Saturday Leg Add-on",
    val extraMinutes: Int = 14,
    val note: String = "",
    val exercises: List<WorkoutExercise> = emptyList()
)

@Serializable
data class HeavyPhaseOverride(
    val setsReps: String = "",
    val defaultWeight: String = "",
    val defaultReps: String = "",
    val rir: String = "",
    val restSeconds: Int = 180,
    val rest: String = "3 min"
)

@Serializable
data class ArchivedExerciseItem(
    val id: String = "",
    val day: String = "",
    val name: String = "",
    val reason: String = "",
    val archivedDate: String = ""
)

@Serializable
data class ChangeLogGroup(
    val date: String = "",
    val version: String = "",
    val entries: List<String> = emptyList()
)

@Serializable
data class AthleteInfo(
    val name: String = "",
    val title: String = "",
    val age: Int = 25,
    val height: String = "",
    val weight: String = "",
    val status: String = "",
    val standard: String = "",
    val split: String = "",
    val duration: String = "",
    val version: String = "",
    val date: String = "",
    val theme: AthleteTheme? = null
)

@Serializable
data class AthleteTheme(
    val primary: String = "#F4510B",
    val secondary: String = "#263137",
    val background: String = "#77848D",
    val surface: String = "#C6D0D4",
    val accent: String = "#BC3E0D",
    val textOnDark: String = "#FFFFFF"
)

@Serializable
data class TerminologyItem(
    val term: String = "",
    val meaning: String = ""
)

@Serializable
data class PreWorkoutInfo(
    val brand: String = "",
    val standardScoop: String = "",
    val timing: String = "",
    val rules: List<String> = emptyList(),
    val schedule: List<PreWorkoutScheduleItem> = emptyList()
)

@Serializable
data class PreWorkoutScheduleItem(
    val day: String = "",
    val session: String = "",
    val preWorkout: Boolean = false,
    val amount: String = "",
    val time: String = ""
)

@Serializable
data class WarmupRoutines(
    val push: WarmupRoutine? = null,
    val pull: WarmupRoutine? = null,
    val legs: WarmupRoutine? = null,
    val shoulders: WarmupRoutine? = null
)

@Serializable
data class WarmupRoutine(
    val title: String = "",
    val duration: String = "",
    val steps: List<WarmupStep> = emptyList()
)

@Serializable
data class WarmupStep(
    val text: String = "",
    val youtubeUrl: String = ""
)

@Serializable
data class DeloadInfo(
    val title: String = "",
    val description: String = "",
    val schedule: List<DeloadScheduleItem> = emptyList(),
    val earlyWarningSigns: List<String> = emptyList()
)

@Serializable
data class DeloadScheduleItem(
    val period: String = "",
    val action: String = ""
)

@Serializable
data class NutritionInfo(
    val dailyTarget: String = "130-135g / day",
    val bellyFatPhilosophy: String = "",
    val proteinSources: List<ProteinSourceItem> = emptyList(),
    val mealPlan: List<MealPlanItem> = emptyList(),
    val mealPlanTotal: String = "",
    val bellyFatRules: List<BellyFatRuleItem> = emptyList()
)

@Serializable
data class ProteinSourceItem(
    val food: String = "",
    val serving: String = "",
    val protein: String = "",
    val cost: String = "",
    val costPerGram: String = "",
    val badge: String = "",
    val color: String = ""
)

@Serializable
data class MealPlanItem(
    val meal: String = "",
    val foods: String = "",
    val protein: String = ""
)

@Serializable
data class BellyFatRuleItem(
    val rule: String = "",
    val reason: String = ""
)

@Serializable
data class MonthProgressionItem(
    val month: String = "",
    val focus: String = "",
    val result: String = ""
)

@Serializable
data class TrackedLift(
    val name: String = "",
    val target: String = "",
    val startingWeight: String = ""
)

@Serializable
data class DayWorkout(
    val id: String = "",
    val day: String = "",
    val title: String = "",
    val sessionName: String = "",
    val primaryFocus: String = "",
    val duration: String = "",
    val preWorkout: Boolean = false,
    val preWorkoutTiming: String = "",
    val warmupKey: String = "push",
    val finisher: FinisherItem? = null,
    val cardio: CardioItem? = null,
    val exercises: List<WorkoutExercise> = emptyList()
)

@Serializable
data class FinisherItem(
    val name: String = "",
    val target: String = "",
    val setsReps: String = "",
    val weight: String = "",
    val rest: String = "",
    val restSeconds: Int = 45,
    val note: String = "",
    val youtubeUrl: String = ""
)

@Serializable
data class CardioItem(
    val name: String = "",
    val duration: String = "",
    val timing: String = "",
    val intensity: String = "",
    val note: String = ""
)

@Serializable
data class WorkoutExercise(
    val id: String = "",
    val name: String = "",
    val rawName: String = "",
    val muscleGroup: String = "",
    val target: String = "",
    val equipment: String = "",
    val tempo: String = "",
    val setsReps: String = "",
    val rest: String = "",
    val restSeconds: Int = 90,
    val rir: String = "",
    val priority: String = "P2",
    val muscleGroups: List<String> = emptyList(),
    val compatibleSlots: List<String> = emptyList(),
    val heavyPhase: HeavyPhaseOverride? = null,
    val preWorkRestHint: String = "",
    val warmupSets: List<String> = emptyList(),
    val warmupTimers: List<WarmupTimerItem> = emptyList(),
    val workingSets: List<WorkingSet> = emptyList(),
    val progression: String = "",
    val progressionRule: String = "",
    val dropSetNote: String = "",
    val restPauseNote: String = "",
    val targetWeightKg: String = "",
    val notes: String = "",
    val doThis: List<String> = emptyList(),
    val neverDo: List<String> = emptyList(),
    val youtubeQuery: String = "",
    val youtubeUrl: String = "",
    val originalYoutubeUrl: String = ""
)

@Serializable
data class WarmupTimerItem(
    val label: String = "",
    val restSeconds: Int = 30
)

@Serializable
data class WorkingSet(
    val set: Int = 1,
    val target: String = "",
    val defaultWeight: String = "",
    val defaultReps: String = ""
)

@Serializable
data class ProgressData(
    val lastUpdated: String = "",
    val dayNumber: Int = 0,
    val totalDaysOriginal: Int = 180,
    val extendedDeadline: String = "",
    val overallPercent: Int = 0,
    val assessment: String = "",
    val overallHistory: List<ProgressHistoryPoint> = emptyList(),
    val muscleHistory: List<MuscleHistoryRow> = emptyList(),
    val milestones: List<MilestoneItem> = emptyList(),
    val profileFacts: ProfileFacts? = null,
    val muscles: List<ProgressMuscle> = emptyList(),
    val timeline: List<ProgressTimelineItem> = emptyList(),
    val keyDietRules: List<String> = emptyList(),
    val absSummary: AbsSummary? = null
)

@Serializable
data class ProgressHistoryPoint(
    val date: String = "",
    val percent: Int = 0
)

@Serializable
data class MuscleHistoryRow(
    val muscle: String = "",
    val oct27: Int? = null,
    val nov15: Int? = null,
    val dec13: Int = 0
)

@Serializable
data class MilestoneItem(
    val date: String = "",
    val label: String = "",
    val targetText: String = ""
)

@Serializable
data class ProfileFacts(
    val startDate: String = "2026-06-22",
    val bodyWeightKg: Double = 66.0,
    val weightRangeKg: String = "65–67 kg",
    val targetWeightKg: String = "64–64.5 kg",
    val photoAccuracyNote: String = "",
    val nextCheckIn1: String = "2027-01-10",
    val nextCheckIn2: String = "2027-02-14"
)

@Serializable
data class ProgressMuscle(
    val muscle: String = "",
    val percent: Int = 0,
    val note: String = ""
)

@Serializable
data class ProgressTimelineItem(
    val goal: String = "",
    val original: String = "",
    val realistic: String = "",
    val status: String = ""
)

@Serializable
data class AbsSummary(
    val totalSetsPerWeek: Int = 20,
    val previousSetsPerWeek: String = "",
    val sessionsWithAbsFirst: String = "",
    val structure: List<AbsStructureItem> = emptyList()
)

@Serializable
data class AbsStructureItem(
    val day: String = "",
    val exercises: String = "",
    val sets: String = ""
)

@Serializable
data class MobilityInfo(
    val title: String = "",
    val subtitle: String = "",
    val version: String = "",
    val duration: String = "",
    val howToUse: String = "",
    val goals: List<String> = emptyList(),
    val baseBlock: MobilityBaseBlock? = null,
    val daySpecific: Map<String, DaySpecificMobility> = emptyMap(),
    val shortOnTime: ShortOnTimeInfo? = null,
    val progressionPlan: List<MobilityProgressionItem> = emptyList()
)

@Serializable
data class MobilityBaseBlock(
    val title: String = "",
    val duration: String = "",
    val description: String = "",
    val exercises: List<MobilityExercise> = emptyList()
)

@Serializable
data class MobilityExercise(
    val name: String = "",
    val reps: String = "",
    val cue: String = "",
    val why: String = "",
    val youtubeUrl: String = ""
)

@Serializable
data class DaySpecificMobility(
    val title: String = "",
    val duration: String = "",
    val exercises: List<DaySpecificExercise> = emptyList()
)

@Serializable
data class DaySpecificExercise(
    val name: String = "",
    val reps: String = "",
    val cue: String = "",
    val youtubeUrl: String = ""
)

@Serializable
data class ShortOnTimeInfo(
    val fiveMinutes: String = "",
    val threeMinutes: String = ""
)

@Serializable
data class MobilityProgressionItem(
    val period: String = "",
    val focus: String = ""
)
