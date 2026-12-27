package com.suraj.routine

import com.suraj.routine.data.RoutineDatabase
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RoutineDataTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun testRoutineJsonDeserialization() {
        val file = File("src/main/res/raw/routine_data.json")
        assertTrue("routine_data.json should exist", file.exists())

        val content = file.readText()
        val db = json.decodeFromString<RoutineDatabase>(content)

        assertNotNull("Athlete should not be null", db.athlete)
        assertEquals("Suraj", db.athlete?.name)
        assertEquals(7, db.days.size)

        val monday = db.days.find { it.id == "monday" }
        assertNotNull("Monday workout must exist", monday)
        assertTrue("Monday must have exercises", monday!!.exercises.isNotEmpty())

        assertNotNull("Nutrition should not be null", db.nutrition)
        assertTrue("Protein sources should not be empty", db.nutrition!!.proteinSources.isNotEmpty())
        assertTrue("Meal plan should not be empty", db.nutrition!!.mealPlan.isNotEmpty())

        assertNotNull("Mobility should not be null", db.mobility)
        assertNotNull("Mobility baseBlock should not be null", db.mobility?.baseBlock)
        assertEquals(5, db.mobility?.baseBlock?.exercises?.size)

        assertEquals("6.4", db.programVersion)
        assertEquals("2026-12-21", db.deloadAnchor)
        assertTrue("Saturday should have new Cable Lateral Raise (V6.4)", db.days.find { it.id == "saturday" }!!.exercises.any { it.id == "ex_sat_cable_lat" })
        assertTrue("Archived exercises should exist", db.archivedExercises.size >= 3)
        assertNotNull("Progress should not be null", db.progress)
        assertEquals(50, db.progress!!.overallPercent)
        assertEquals(7, db.progress!!.overallHistory.size)
        assertEquals(11, db.progress!!.muscleHistory.size)
        assertEquals(33, db.progress!!.absSummary?.totalSetsPerWeek)
        assertTrue("Progress muscles should not be empty", db.progress!!.muscles.isNotEmpty())

        assertTrue("Terminology should not be empty", db.terminology.isNotEmpty())
        assertNotNull("Pre-Workout should not be null", db.preWorkout)
        assertNotNull("Deload should not be null", db.deload)
        assertTrue("Monthly progression should not be empty", db.monthlyProgression.isNotEmpty())

        assertNotNull("Warmup should not be null", db.warmup)
        assertNotNull("Warmup push should not be null", db.warmup?.push)

        val thu = db.days.find { it.id == "thursday" }!!
        assertTrue("Thursday should have Close Grip Bench Press", thu.exercises.any { it.id == "ex_thu_cgbp" })
        assertTrue("Thursday should have Leaning Cable Lateral Raise", thu.exercises.any { it.id == "ex_thu_leaning_lat" })
        assertTrue("Thursday should NOT show EZ Bar Skull Crusher", thu.exercises.none { it.name.contains("Skull Crusher", ignoreCase = true) })

        val fri = db.days.find { it.id == "friday" }!!
        val rowIdx = fri.exercises.indexOfFirst { it.id == "ex_29_wide" }
        val chinIdx = fri.exercises.indexOfFirst { it.id == "ex_31" }
        val abIdx = fri.exercises.indexOfFirst { it.id == "ex_36" }
        assertTrue("Friday has Wide-Grip Seated Cable Row", rowIdx >= 0)
        assertTrue("Friday abs come after Chin-Ups", chinIdx >= 0 && abIdx > chinIdx)

        val sat = db.days.find { it.id == "saturday" }!!
        assertTrue("Saturday has no Seated Calf Raise", sat.exercises.none { it.name.contains("Calf Raise", ignoreCase = true) })
        assertTrue("Saturday has no Wrist Curl", sat.exercises.none { it.name.contains("Wrist Curl", ignoreCase = true) })
        assertTrue("Saturday has no Skull Crusher", sat.exercises.none { it.name.contains("Skull Crusher", ignoreCase = true) })

        println("SUCCESS: Deserialized all V6.3 data & verified H1-H4 checks (${db.terminology.size} terms)!")
    }
}
