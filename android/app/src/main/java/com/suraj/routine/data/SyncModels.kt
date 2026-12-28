package com.suraj.routine.data

import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant

/**
 * Shared canonical SyncRecord model (schemaVersion = 2).
 * Matches web `syncCore.js` byte-for-byte on UUID derivation, conflict rules,
 * clock-skew guard, and digest hashing.
 */
data class SyncRecord(
    val id: String,
    val type: String,
    val payloadJson: String,
    val schemaVersion: Int = SyncModels.SCHEMA_VERSION,
    val updatedAt: String,
    val deleted: Boolean = false,
    val deviceId: String,
    val rev: Int = 1,
    val identityId: String? = null
)

data class ConflictEntry(
    val at: String,
    val id: String,
    val type: String,
    val winner: String,
    val reason: String,
    val localUpdatedAt: String,
    val remoteUpdatedAt: String,
    val localDeviceId: String,
    val remoteDeviceId: String
)

data class ConflictResolution(
    val winner: String,
    val record: SyncRecord,
    val conflictEntry: ConflictEntry?
)

object SyncModels {
    const val SCHEMA_VERSION = 2
    const val NAMESPACE = "suraj-routine:v2"
    const val MAX_PAYLOAD_BYTES = 300 * 1024
    const val MAX_FUTURE_SKEW_MS = 5L * 60L * 1000L

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Exact parity with JS `SurajSyncCore.deterministicUuid(type, naturalKey)`.
     */
    fun deterministicUuid(type: String, naturalKey: String): String {
        val hash = sha256Hex("$NAMESPACE:$type:$naturalKey")
        val variantNibble = ((hash[16].digitToInt(16) and 0x3) or 0x8).toString(16)
        return "${hash.substring(0, 8)}-${hash.substring(8, 12)}-5${hash.substring(13, 16)}-$variantNibble${hash.substring(17, 20)}-${hash.substring(20, 32)}"
    }

    fun isPayloadWithinLimit(payloadJson: String): Boolean =
        payloadJson.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES

    fun resolveConflict(
        localRec: SyncRecord?,
        remoteRec: SyncRecord?,
        serverOffsetMs: Long = 0L
    ): ConflictResolution {
        if (localRec == null && remoteRec == null) {
            throw IllegalArgumentException("At least one record must be non-null")
        }
        if (localRec == null) return ConflictResolution("remote", remoteRec!!, null)
        if (remoteRec == null) return ConflictResolution("local", localRec, null)

        val localMs = runCatching { Instant.parse(localRec.updatedAt).toEpochMilli() }.getOrDefault(0L)
        val rawRemoteMs = runCatching { Instant.parse(remoteRec.updatedAt).toEpochMilli() }.getOrDefault(0L)
        val maxAllowedMs = System.currentTimeMillis() + serverOffsetMs + MAX_FUTURE_SKEW_MS
        val remoteMs = if (rawRemoteMs > maxAllowedMs) 0L else rawRemoteMs

        if (localRec.payloadJson == remoteRec.payloadJson && localRec.deleted == remoteRec.deleted) {
            val winner = if (remoteMs >= localMs) "remote" else "local"
            return ConflictResolution(winner, if (winner == "remote") remoteRec else localRec, null)
        }

        val (winner, reason) = when {
            remoteMs > localMs -> "remote" to when {
                remoteRec.deleted -> "remote_tombstone_newer"
                localRec.deleted -> "remote_update_beats_tombstone"
                else -> "remote_newer"
            }
            remoteMs == localMs -> {
                if (remoteRec.deviceId > localRec.deviceId) "remote" to "tiebreak_deviceId_remote"
                else "local" to "tiebreak_deviceId_local"
            }
            else -> "local" to when {
                localRec.deleted -> "local_tombstone_newer"
                remoteRec.deleted -> "local_update_beats_tombstone"
                else -> "local_newer"
            }
        }

        val chosen = if (winner == "remote") remoteRec else localRec
        val entry = ConflictEntry(
            at = Instant.ofEpochMilli(System.currentTimeMillis() + serverOffsetMs).toString(),
            id = chosen.id,
            type = chosen.type,
            winner = winner,
            reason = reason,
            localUpdatedAt = localRec.updatedAt,
            remoteUpdatedAt = remoteRec.updatedAt,
            localDeviceId = localRec.deviceId,
            remoteDeviceId = remoteRec.deviceId
        )
        return ConflictResolution(winner, chosen, entry)
    }

    fun toJson(rec: SyncRecord): JSONObject = JSONObject().apply {
        put("id", rec.id)
        put("type", rec.type)
        put("payload", rec.payloadJson)
        put("schemaVersion", rec.schemaVersion)
        put("updatedAt", rec.updatedAt)
        put("deleted", rec.deleted)
        put("deviceId", rec.deviceId)
        put("rev", rec.rev)
        if (!rec.identityId.isNullOrEmpty()) put("identityId", rec.identityId)
    }
}

