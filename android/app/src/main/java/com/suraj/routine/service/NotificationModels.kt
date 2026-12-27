package com.suraj.routine.service

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Settings-driven notification record (Section 2.1).
 * Every notification has independent enabled toggle, editable HH:mm time, reset to recommended,
 * soundOn toggle, days filter, and deep-link URI route.
 */
data class NotificationRecord(
    val id: String,
    val title: String,
    val bodyTemplate: String,
    val enabled: Boolean,
    val timeHHmm: String,
    val days: List<Int>, // ISO dayOfWeek 1=Mon..7=Sun, empty = check-in/dynamic
    val deepLink: String,
    val recommendedTime: String,
    val recommendedEnabled: Boolean = true,
    val soundOn: Boolean = true,
    val category: String = "schedule" // "schedule" | "water" | "event"
)

object NotificationDefaults {

    const val ACTION_LOG_WATER_250 = "com.suraj.routine.ACTION_LOG_WATER_250"
    const val ACTION_LOG_WATER_500 = "com.suraj.routine.ACTION_LOG_WATER_500"

    val ALL_DAYS = listOf(1, 2, 3, 4, 5, 6, 7)
    val MON_TO_SAT = listOf(1, 2, 3, 4, 5, 6)
    val NON_WED_TRAINING = listOf(1, 2, 4, 5, 6)

    /** Section 2.2 recommended defaults. */
    fun recommendedRecords(): List<NotificationRecord> = listOf(
        NotificationRecord(
            id = "pre_workout",
            title = "Pre-Workout & Mobility",
            bodyTemplate = "Pre-workout + 5-min mobility. Train at {gymTime}.",
            enabled = true,
            timeHHmm = "05:40",
            days = NON_WED_TRAINING,
            deepLink = "/workout/{date}",
            recommendedTime = "05:40",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "pre_workout_wed",
            title = "Wednesday Legs Prep",
            bodyTemplate = "No pre-workout today. Couch stretch (2 min/side), then abs first.",
            enabled = true,
            timeHHmm = "05:40",
            days = listOf(3),
            deepLink = "/mobility",
            recommendedTime = "05:40",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "deload_notice",
            title = "Deload Day Notice",
            bodyTemplate = "Deload day: lighter weights, stop 3+ reps short.",
            enabled = true,
            timeHHmm = "05:40",
            days = ALL_DAYS,
            deepLink = "/workout/{date}",
            recommendedTime = "05:40",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "weigh_in",
            title = "Monday Weigh-In",
            bodyTemplate = "Weigh-in + waist measurement before eating.",
            enabled = true,
            timeHHmm = "06:00",
            days = listOf(1),
            deepLink = "/stats/weight",
            recommendedTime = "06:00",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "checkin_photos",
            title = "Check-In Photos",
            bodyTemplate = "Progress photos today (front/side/back, same light).",
            enabled = true,
            timeHHmm = "06:30",
            days = emptyList(), // fires only on check-in dates
            deepLink = "/checkin/{date}",
            recommendedTime = "06:30",
            recommendedEnabled = true,
            category = "event"
        ),
        NotificationRecord(
            id = "post_gym_meal",
            title = "Post-Gym Meal",
            bodyTemplate = "Post-gym meal now. Protein first.",
            enabled = true,
            timeHHmm = "07:45",
            days = MON_TO_SAT,
            deepLink = "/diet/meal/post",
            recommendedTime = "07:45",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "lunch",
            title = "Lunch",
            bodyTemplate = "Lunch. Hit protein.",
            enabled = true,
            timeHHmm = "13:00",
            days = ALL_DAYS,
            deepLink = "/diet/meal/lunch",
            recommendedTime = "13:00",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "dinner",
            title = "Dinner",
            bodyTemplate = "Dinner. 1 roti. No food after 21:00.",
            enabled = true,
            timeHHmm = "19:45",
            days = ALL_DAYS,
            deepLink = "/diet/meal/dinner",
            recommendedTime = "19:45",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "weekly_review",
            title = "Sunday Weekly Review",
            bodyTemplate = "Weekly review: weight, waist, sessions done.",
            enabled = true,
            timeHHmm = "20:00",
            days = listOf(7),
            deepLink = "/review/week",
            recommendedTime = "20:00",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "night_walk",
            title = "Night Walk",
            bodyTemplate = "Night walk — tap to start the 20-minute timer.",
            enabled = true,
            timeHHmm = "20:30",
            days = ALL_DAYS,
            deepLink = "/checklist/night-walk",
            recommendedTime = "20:30",
            recommendedEnabled = true
        ),
        NotificationRecord(
            id = "missed_day",
            title = "Missed Session Make-Up",
            bodyTemplate = "You missed {missedDay}. Open the make-up plan.",
            enabled = true,
            timeHHmm = "21:00",
            days = ALL_DAYS,
            deepLink = "/makeup",
            recommendedTime = "21:00",
            recommendedEnabled = true,
            category = "event"
        ),
        NotificationRecord(
            id = "winddown",
            title = "Wind Down",
            bodyTemplate = "Wind down. Phone away, sleep.",
            enabled = true,
            timeHHmm = "21:50",
            days = ALL_DAYS,
            deepLink = "/checklist/night-walk",
            recommendedTime = "21:50",
            recommendedEnabled = true
        ),
        // Water smart reminders (Section 3): editable individually + simple fixed-time mode
        NotificationRecord(
            id = "water_0900",
            title = "Water Check (09:00)",
            bodyTemplate = "{waterStatus}",
            enabled = true,
            timeHHmm = "09:00",
            days = ALL_DAYS,
            deepLink = "/water",
            recommendedTime = "09:00",
            recommendedEnabled = true,
            category = "water"
        ),
        NotificationRecord(
            id = "water_1100",
            title = "Water Check (11:00)",
            bodyTemplate = "{waterStatus}",
            enabled = true,
            timeHHmm = "11:00",
            days = ALL_DAYS,
            deepLink = "/water",
            recommendedTime = "11:00",
            recommendedEnabled = true,
            category = "water"
        ),
        NotificationRecord(
            id = "water_1400",
            title = "Water Check (14:00)",
            bodyTemplate = "{waterStatus}",
            enabled = true,
            timeHHmm = "14:00",
            days = ALL_DAYS,
            deepLink = "/water",
            recommendedTime = "14:00",
            recommendedEnabled = true,
            category = "water"
        ),
        NotificationRecord(
            id = "water_1600",
            title = "Water Check (16:00)",
            bodyTemplate = "{waterStatus}",
            enabled = true,
            timeHHmm = "16:00",
            days = ALL_DAYS,
            deepLink = "/water",
            recommendedTime = "16:00",
            recommendedEnabled = true,
            category = "water"
        ),
        NotificationRecord(
            id = "water_1800",
            title = "Water Check (18:00)",
            bodyTemplate = "{waterStatus}",
            enabled = true,
            timeHHmm = "18:00",
            days = ALL_DAYS,
            deepLink = "/water",
            recommendedTime = "18:00",
            recommendedEnabled = true,
            category = "water"
        ),
        NotificationRecord(
            id = "water_2000",
            title = "Water Check (20:00)",
            bodyTemplate = "{waterStatus}",
            enabled = true,
            timeHHmm = "20:00",
            days = ALL_DAYS,
            deepLink = "/water",
            recommendedTime = "20:00",
            recommendedEnabled = true,
            category = "water"
        )
    )

    /**
     * Section 3 water pace line calculation:
     * Expected intake = targetMl * elapsedFraction between [windowStart] (07:00) and [windowEnd] (20:30).
     * Returns null if currently ahead of pace (so smart reminder skips cleanly!).
     */
    fun evaluateWaterSmartMessage(
        loggedMl: Int,
        targetMl: Int,
        nowTime: LocalTime,
        windowStartHHmm: String = "07:00",
        windowEndHHmm: String = "20:30",
        smartMode: Boolean = true
    ): String? {
        val loggedL = String.format(java.util.Locale.US, "%.2f", loggedMl / 1000.0).trimEnd('0').trimEnd('.')
        val targetL = String.format(java.util.Locale.US, "%.2f", targetMl / 1000.0).trimEnd('0').trimEnd('.')
        if (!smartMode) {
            return "Water check: $loggedL L / $targetL L logged. Drink a glass now."
        }
        val startMin = hhmmToMin(windowStartHHmm)
        val endMin = hhmmToMin(windowEndHHmm)
        val nowMin = nowTime.hour * 60 + nowTime.minute
        if (nowMin < startMin || nowMin > endMin || endMin <= startMin) return null
        val frac = ((nowMin - startMin).toDouble() / (endMin - startMin).toDouble()).coerceIn(0.0, 1.0)
        val expectedMl = (targetMl * frac).roundToInt()
        val behindMl = expectedMl - loggedMl
        if (behindMl <= 100) return null // on or ahead of pace!
        val behindL = String.format(java.util.Locale.US, "%.2f", behindMl / 1000.0).trimEnd('0').trimEnd('.')
        return "You're at $loggedL L, $behindL L behind. Drink a glass now."
    }

    fun hhmmToMin(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = (parts.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 23)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        return h * 60 + m
    }

    fun resolveDeepLink(template: String, date: LocalDate = LocalDate.now()): String =
        template.replace("{date}", date.toString())

    /**
     * Parses a deep link into a structured destination for cold & warm start routing (Section 2.3).
     */
    fun parseDeepLink(route: String): DeepLinkTarget = when {
        route.startsWith("/workout/") -> DeepLinkTarget("workout", route.removePrefix("/workout/"))
        route.startsWith("/mobility") -> DeepLinkTarget("mobility", "")
        route.startsWith("/diet/meal/") -> DeepLinkTarget("diet", route.removePrefix("/diet/meal/"))
        route.startsWith("/water") -> DeepLinkTarget("water", "")
        route.startsWith("/checklist/night-walk") -> DeepLinkTarget("checklist_walk", "")
        route.startsWith("/checklist") -> DeepLinkTarget("checklist", "")
        route.startsWith("/stats/weight") -> DeepLinkTarget("stats_weight", "")
        route.startsWith("/checkin/") -> DeepLinkTarget("checkin", route.removePrefix("/checkin/"))
        route.startsWith("/review/week") -> DeepLinkTarget("review_week", "")
        route.startsWith("/makeup") -> DeepLinkTarget("makeup", "")
        route.startsWith("/settings/notifications") -> DeepLinkTarget("settings_notifications", "")
        else -> DeepLinkTarget("home", "")
    }

    data class DeepLinkTarget(val screen: String, val param: String)
}

