package com.suraj.routine

import com.suraj.routine.data.MakeupEngine
import com.suraj.routine.data.RoutineDatabase
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class MakeupEngineTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    private val db: RoutineDatabase by lazy {
        json.decodeFromString(File("src/main/res/raw/routine_data.json").readText())
    }

    @Test
    fun testSingleTripleMissCapsAndIdempotency() {
        // Mon Dec 28 missed -> routes Push A P1 first to Thu Dec 31 (caps overflow safely to next compatible Mon)
        val single = MakeupEngine.computeProposal(db, listOf(LocalDate.of(2026, 12, 28)), LocalDate.of(2026, 12, 29))
        assertTrue(single.items.isNotEmpty())
        assertTrue(single.items.any { it.targetDayKey == "thursday" })
        assertTrue(single.items.all { it.targetDayKey == "thursday" || it.targetDayKey == "monday" })

        // Triple miss Mon+Tue+Wed -> caps enforced, Sat leg addon enabled, P3 excluded
        val triple = MakeupEngine.computeProposal(
            db,
            listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30)),
            LocalDate.of(2026, 12, 31)
        )
        assertTrue("Triple miss should enable Saturday leg addon", triple.enableSaturdayLegAddon)
        assertTrue("All moved items are P1 or P2", triple.items.all { it.priority == "P1" || it.priority == "P2" })

        // Check host caps
        val byHost = triple.items.groupBy { it.targetDate }
        byHost.forEach { (_, list) ->
            assertTrue("Host extra sets <= 8", list.sumOf { it.setsToAdd } <= MakeupEngine.MAX_EXTRA_SETS_PER_HOST)
            assertTrue("Host extra mins <= 20", list.sumOf { it.estimatedMinutes } <= MakeupEngine.MAX_EXTRA_MIN_PER_HOST)
            val dupCheck = list.map { it.exerciseId }
            assertEquals("No duplicate exercise on host", dupCheck.size, dupCheck.toSet().size)
        }

        // Idempotency
        val triple2 = MakeupEngine.computeProposal(
            db,
            listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30)),
            LocalDate.of(2026, 12, 31)
        )
        assertEquals(triple.items, triple2.items)
    }

    @Test
    fun testMissBeforeDeloadDoesNotCarryAcrossDeload() {
        // Mon Jan 25 -> next week is Deload Feb 1-7; Fri Jan 29 missed -> should NOT carry into Feb 1-7 deload
        val prop = MakeupEngine.computeProposal(db, listOf(LocalDate.of(2027, 1, 29)), LocalDate.of(2027, 1, 30))
        assertTrue("No items carried into deload week Feb 1-7", prop.items.none {
            !it.targetDate.isBefore(LocalDate.of(2027, 2, 1)) && !it.targetDate.isAfter(LocalDate.of(2027, 2, 7))
        })
    }
}

