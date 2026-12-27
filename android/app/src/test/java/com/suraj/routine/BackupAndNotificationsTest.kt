package com.suraj.routine

import com.suraj.routine.data.BackupManager
import com.suraj.routine.service.NotificationDefaults
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class BackupAndNotificationsTest {

    @Test
    fun testBackupRoundTripHashEqualityAndLegacyMigration() {
        val seed = JSONObject().apply {
            put("prefs", JSONObject().apply {
                put("protein_2026-12-27", 140)
                put("sets_2026-12-27", JSONArray().put("monday_ex_1_1"))
            })
            put("weights", JSONArray().put(JSONObject().put("date", "2026-12-27").put("weightKg", 65.65)))
            put("water", JSONArray().put(JSONObject().put("date", "2026-12-27").put("ml", 500)))
        }

        val zip1 = BackupManager.createBackupZip(seed, "dev-test", null, "2026-12-27T10:00:00Z")
        val preview1 = BackupManager.validateAndPreview(zip1)
        assertTrue("Zip1 must be valid", preview1.valid)
        assertEquals(2, preview1.schemaVersion)
        assertEquals(1, preview1.weightsCount)
        assertEquals(1, preview1.waterEntriesCount)

        // Wipe -> import -> re-export -> canonical data.json SHA-256 must match!
        val restored = JSONObject(preview1.dataJsonString)
        val zip2 = BackupManager.createBackupZip(restored, "dev-test", null, "2026-12-27T11:00:00Z")
        val preview2 = BackupManager.validateAndPreview(zip2)
        assertTrue(preview2.valid)
        assertEquals(preview1.sha256, preview2.sha256)

        // Legacy v1 JSON migration check
        val legacyJson = JSONObject().put("app", "SurajRoutineV62").put("prefs", JSONObject().put("protein_2026-12-13", 130)).toString()
        val migPreview = BackupManager.validateAndPreview(legacyJson.toByteArray(Charsets.UTF_8))
        assertTrue(migPreview.valid)
        assertEquals(2, migPreview.schemaVersion)

        // Corrupt zip detection
        val corrupt = zip1.clone()
        corrupt[corrupt.size / 2] = (corrupt[corrupt.size / 2].toInt() xor 0xFF).toByte()
        assertFalse(BackupManager.validateAndPreview(corrupt).valid)
    }

    @Test
    fun testWaterSmartRemindersAndDeepLinks() {
        val recs = NotificationDefaults.recommendedRecords()
        assertTrue(recs.size >= 16)
        assertTrue(recs.any { it.id == "pre_workout" && it.recommendedTime == "05:40" })
        assertTrue(recs.any { it.id == "night_walk" && it.deepLink == "/checklist/night-walk" })

        // Behind pace at 13:45 (midpoint of 07:00..20:30 -> expected ~1.75L, logged 1.0L)
        val msgBehind = NotificationDefaults.evaluateWaterSmartMessage(1000, 3500, LocalTime.of(13, 45))
        assertNotNull(msgBehind)
        assertTrue(msgBehind!!.contains("behind"))

        // Ahead of pace -> returns null (smart skip!)
        val msgAhead = NotificationDefaults.evaluateWaterSmartMessage(2200, 3500, LocalTime.of(13, 45))
        assertNull(msgAhead)

        // Deep link parser
        assertEquals("workout", NotificationDefaults.parseDeepLink("/workout/2026-12-28").screen)
        assertEquals("mobility", NotificationDefaults.parseDeepLink("/mobility").screen)
        assertEquals("water", NotificationDefaults.parseDeepLink("/water").screen)
        assertEquals("checklist_walk", NotificationDefaults.parseDeepLink("/checklist/night-walk").screen)
        assertEquals("makeup", NotificationDefaults.parseDeepLink("/makeup").screen)
        assertEquals("settings_notifications", NotificationDefaults.parseDeepLink("/settings/notifications").screen)
    }
}

