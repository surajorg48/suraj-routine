package com.suraj.routine

import com.suraj.routine.data.SyncModels
import com.suraj.routine.data.SyncRecord
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

class SyncModelsTest {

    @Test
    fun testSharedFixtureMatchesWebDeterministicUuids() {
        val fixtureFile = File("../../tests/fixtures/sync-records.json")
        assertTrue("Shared fixture missing: ${fixtureFile.absolutePath}", fixtureFile.exists())
        val root = JSONObject(fixtureFile.readText())
        assertEquals(SyncModels.SCHEMA_VERSION, root.getInt("schemaVersion"))
        val arr = root.getJSONArray("records")
        assertTrue(arr.length() >= 6)

        val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-5[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
        val expectedIds = root.getJSONObject("expectedIds")
        val expKeys = expectedIds.keys()
        while (expKeys.hasNext()) {
            val k = expKeys.next()
            val parts = k.split(":", limit = 2)
            assertEquals("Cross-client UUID mismatch for $k!", expectedIds.getString(k), SyncModels.deterministicUuid(parts[0], parts[1]))
        }
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val type = obj.getString("type")
            val key = obj.getString("naturalKey")
            val payload = obj.getJSONObject("payload").toString()
            val id = SyncModels.deterministicUuid(type, key)
            assertTrue("Bad UUID format for $type:$key -> $id", uuidRegex.matches(id))
            assertTrue("Payload exceeds 300KB for $type", SyncModels.isPayloadWithinLimit(payload))
        }
    }

    @Test
    fun testConflictResolutionAndClockSkewGuard() {
        val nowMs = System.currentTimeMillis()
        val id = SyncModels.deterministicUuid("weight", "2026-12-28")
        val local = SyncRecord(
            id = id,
            type = "weight",
            payloadJson = """{"date":"2026-12-28","weightKg":65.4}""",
            updatedAt = Instant.ofEpochMilli(nowMs - 120_000).toString(),
            deleted = false,
            deviceId = "android-1",
            rev = 1
        )
        val remoteNewer = local.copy(
            payloadJson = """{"date":"2026-12-28","weightKg":65.2}""",
            updatedAt = Instant.ofEpochMilli(nowMs - 60_000).toString(),
            deviceId = "pwa-1",
            rev = 2
        )
        val res = SyncModels.resolveConflict(local, remoteNewer)
        assertEquals("remote", res.winner)
        assertNotNull(res.conflictEntry)

        // Tombstone beats older update
        val tomb = local.copy(deleted = true, updatedAt = Instant.ofEpochMilli(nowMs - 30_000).toString())
        assertEquals("remote", SyncModels.resolveConflict(local, tomb).winner)

        // Future timestamp > 5 min rejected
        val future = local.copy(
            payloadJson = """{"date":"2026-12-28","weightKg":99.0}""",
            updatedAt = Instant.ofEpochMilli(nowMs + 30 * 60_000L).toString()
        )
        assertEquals("local", SyncModels.resolveConflict(local, future).winner)
    }
}
