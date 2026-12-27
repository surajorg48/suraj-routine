package com.suraj.routine

import com.suraj.routine.data.RoutineDatabase
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Ground Rule 3 mandatory exercise-hash invariance test:
 * Hashes every day's existing exercises and fails if ANYTHING outside Section 9 (new ex_sat_cable_lat) changed.
 * Verifies Dips (forward lean) stays completely untouched.
 */
class ExerciseHashTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    @Test
    fun testExerciseListHashesMatchV63OutsideSection9() {
        val db = json.decodeFromString<RoutineDatabase>(File("src/main/res/raw/routine_data.json").readText())
        val expected = mapOf(
            "monday" to "020b7e1f8de725032d2ead18b836649b54a1538b85a1584e729bfac5221e366b",
            "tuesday" to "84815146a4db775ff28dc0ce9175d53961dd4304e6966142a0ba835f06a29e3b",
            "wednesday" to "0d0e8644daaa63f0413910cd53d6ffa2f8c2450ae6efd65060800b05a01771d2",
            "thursday" to "19dcd69f14e79b457a5dba3b10bdc7629c73395116c41b8c343c454461b0e5c3",
            "friday" to "5d4cda5dcdd861a0593696f8ac4e38e8c7caddbb9f6113c76da3e069bf27db3f",
            "saturday" to "a6dacc4cc6015a796494d40c5d74b6586ae992b16b3008e645c06c33815ca903",
            "sunday" to "4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945"
        )

        for (day in db.days) {
            val filtered = if (day.id == "saturday") {
                day.exercises.filterNot { it.id == "ex_sat_cable_lat" }
            } else {
                day.exercises
            }
            val canonJson = filtered.joinToString(",", "[", "]") { e ->
                val weights = e.workingSets.joinToString(",", "[", "]") { "\"${it.defaultWeight}\"" }
                """{"id":"${e.id}","name":"${e.name}","setsReps":"${e.setsReps}","tempo":"${e.tempo}","rir":"${e.rir}","restSeconds":${e.restSeconds},"weights":$weights}"""
            }
            val actualHash = sha256(canonJson)
            assertEquals("Day ${day.id} exercises modified outside Section 9!", expected[day.id], actualHash)
        }

        // Explicit Dips forward lean check
        val dips = db.days.find { it.id == "saturday" }!!.exercises.first { it.id == "ex_42" }
        assertEquals("Dips (forward lean)", dips.name)
        assertEquals("4 × 12", dips.setsReps)
        assertTrue(dips.workingSets.size == 4)
        assertEquals("P1", dips.priority)
    }
}

