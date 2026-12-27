package com.suraj.routine

import com.suraj.routine.data.PlanEngine
import com.suraj.routine.data.WeeklyCheckEntry
import com.suraj.routine.data.WorkoutDayStatusType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanEngineV64Test {

    @Test
    fun testSingleAdherenceFormula() {
        assertEquals(82, PlanEngine.computeAdherencePercent(19, 0, 0, 23))
        assertEquals(50, PlanEngine.computeAdherencePercent(1, 2, 0, 4))
        assertEquals(100, PlanEngine.computeAdherencePercent(2, 0, 1, 3))
        assertEquals(100, PlanEngine.computeAdherencePercent(0, 0, 0, 0))
    }

    @Test
    fun testStreakIgnoresRestAndDeload() {
        val today = LocalDate.of(2026, 12, 28)
        val statuses = mapOf(
            LocalDate.of(2026, 12, 28) to WorkoutDayStatusType.COMPLETED,
            LocalDate.of(2026, 12, 27) to WorkoutDayStatusType.REST_DAY, // Sunday
            LocalDate.of(2026, 12, 26) to WorkoutDayStatusType.DELOAD,   // Deload week
            LocalDate.of(2026, 12, 25) to WorkoutDayStatusType.DELOAD,
            LocalDate.of(2026, 12, 24) to WorkoutDayStatusType.COMPLETED,
            LocalDate.of(2026, 12, 23) to WorkoutDayStatusType.MISSED
        )
        val streak = PlanEngine.computeStreak(today) { statuses[it] ?: WorkoutDayStatusType.MISSED }
        assertEquals(2, streak)
    }

    @Test
    fun testDeloadScheduleReanchoredDec21() {
        val dec21 = PlanEngine.evaluateDeload(LocalDate.of(2026, 12, 21))
        assertTrue(dec21.isDeloadActive)
        assertTrue(dec21.isScheduledWeek)
        assertEquals(LocalDate.of(2027, 2, 1), dec21.nextDeloadStart)

        val dec28 = PlanEngine.evaluateDeload(LocalDate.of(2026, 12, 28))
        assertFalse(dec28.isDeloadActive)
        assertEquals(LocalDate.of(2027, 2, 1), dec28.nextDeloadStart)
        assertEquals("Feb 1 – Feb 7", dec28.nextDeloadRangeLabel)

        val feb1 = PlanEngine.evaluateDeload(LocalDate.of(2027, 2, 1))
        assertTrue(feb1.isDeloadActive)
        assertEquals(LocalDate.of(2027, 3, 15), feb1.nextDeloadStart)
    }

    @Test
    fun testDeloadWarmupScalingRules() {
        // Incline BB: 37.5 * 0.6 = 22.5 -> ONE bar-only set (20 kg x 8)
        val incWu = PlanEngine.scaleWarmupSets(22.5, isBarbell = true, isDumbbell = false)
        assertEquals(1, incWu.size)
        assertEquals("20 kg × 8", incWu[0].label)

        // Squat: 57.5 * 0.6 = 34.5 -> 35 -> 20 / 25 / 30 (< 35)
        val sqWu = PlanEngine.scaleWarmupSets(35.0, isBarbell = true, isDumbbell = false)
        assertEquals(3, sqWu.size)
        assertTrue(sqWu.all { it.label.startsWith("20 ") || it.label.startsWith("25 ") || it.label.startsWith("30 ") })

        // Flat Bench 45 -> 27.5 & Row 47.5 -> 27.5 (never >= working weight!)
        val fbWu = PlanEngine.scaleWarmupSets(27.5, isBarbell = true, isDumbbell = false)
        assertTrue(fbWu.isNotEmpty() && fbWu.all { it.label.substringBefore(" ").toDouble() < 27.5 })

        // Sat DB Press 16 -> 10 (<= 12 kg DB) -> ONE light set only
        val dbWu = PlanEngine.scaleWarmupSets(10.0, isBarbell = false, isDumbbell = true)
        assertEquals(1, dbWu.size)
    }

    @Test
    fun testPullupDeloadAdviceAndPlateMathAndE1rm() {
        assertTrue(PlanEngine.deloadPullupInstruction("reps_cut").contains("40%"))
        assertTrue(PlanEngine.deloadPullupInstruction("set_cut").contains("2 sets"))
        assertTrue(PlanEngine.deloadPullupInstruction("assistance").contains("band"))

        assertEquals(listOf(10.0), PlanEngine.calculatePlatesPerSide(40.0))
        assertEquals(listOf(20.0), PlanEngine.calculatePlatesPerSide(60.0))
        assertEquals(50.7, PlanEngine.estimate1RM(40.0, 8), 0.1)
    }

    @Test
    fun testRecompDecisionRules() {
        val trim = PlanEngine.evaluateRecompDecision(
            listOf(
                WeeklyCheckEntry("2026-12-13", 66.0, 81.0, 7.5),
                WeeklyCheckEntry("2026-12-27", 66.1, 81.7, 7.5)
            )
        )
        assertEquals("trim", trim.status)

        val addCarbs = PlanEngine.evaluateRecompDecision(
            listOf(
                WeeklyCheckEntry("2026-12-13", 66.5, 81.0, 7.5),
                WeeklyCheckEntry("2026-12-27", 65.5, 80.5, 7.5)
            ),
            anyMainLiftStalled = true
        )
        assertEquals("add_carbs", addCarbs.status)
    }
}

