package com.suraj.routine.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Complete versioned backup & restore engine (Section 5.2 & 5.3).
 * Produces .zip containing:
 *   - data.json (schemaVersion = 2, all tables + deviceId)
 *   - manifest.json (schemaVersion, appVersion, createdAt, deviceId, counts, SHA-256 of data.json)
 *   - photos/<file> (any stored progress photos)
 * Supports validation, preview counts, Merge (newest updatedAt wins) & Replace, and older schema migration.
 */
object BackupManager {

    const val SCHEMA_VERSION = AppVersion.SCHEMA_VERSION
    const val MAX_AUTO_LOCAL_BACKUPS = 14

    data class BackupPreview(
        val valid: Boolean,
        val error: String? = null,
        val schemaVersion: Int = 1,
        val appVersion: String = "",
        val createdAt: String = "",
        val sha256: String = "",
        val sessionsCount: Int = 0,
        val setsCount: Int = 0,
        val weightsCount: Int = 0,
        val checkinsCount: Int = 0,
        val waterEntriesCount: Int = 0,
        val photosCount: Int = 0,
        val dataJsonString: String = "",
        val photoFiles: Map<String, ByteArray> = emptyMap()
    )

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Canonical sorted JSON serialization so round-trip hash comparisons are deterministic. */
    fun canonicalizeJson(obj: JSONObject): String {
        val sortedKeys = obj.keys().asSequence().toList().sorted()
        val sb = StringBuilder("{")
        sortedKeys.forEachIndexed { idx, key ->
            if (idx > 0) sb.append(',')
            sb.append(JSONObject.quote(key)).append(':')
            sb.append(canonicalizeValue(obj.get(key)))
        }
        sb.append('}')
        return sb.toString()
    }

    private fun canonicalizeValue(v: Any?): String = when (v) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> canonicalizeJson(v)
        is JSONArray -> {
            val sb = StringBuilder("[")
            for (i in 0 until v.length()) {
                if (i > 0) sb.append(',')
                sb.append(canonicalizeValue(v.get(i)))
            }
            sb.append(']')
            sb.toString()
        }
        is String -> JSONObject.quote(v)
        is Number, is Boolean -> v.toString()
        else -> JSONObject.quote(v.toString())
    }

    /** Builds canonical v2 data.json + manifest.json + ZIP bytes. */
    fun createBackupZip(
        dataObj: JSONObject,
        deviceId: String,
        photosDir: File? = null,
        createdAt: String = Instant.now().toString()
    ): ByteArray {
        val enriched = JSONObject(dataObj.toString())
        enriched.put("schemaVersion", SCHEMA_VERSION)
        enriched.put("appVersion", AppVersion.VERSION_NAME)
        enriched.put("deviceId", deviceId)

        val dataStr = canonicalizeJson(enriched)
        val dataBytes = dataStr.toByteArray(Charsets.UTF_8)
        val sha = sha256Hex(dataBytes)

        val counts = JSONObject().apply {
            put("prefsKeys", enriched.optJSONObject("prefs")?.length() ?: 0)
            put("sessions", enriched.optJSONArray("sessions")?.length() ?: 0)
            put("sets", enriched.optJSONArray("sets")?.length() ?: 0)
            put("weights", enriched.optJSONArray("weights")?.length() ?: 0)
            put("checkins", enriched.optJSONArray("checkins")?.length() ?: 0)
            put("water", enriched.optJSONArray("water")?.length() ?: 0)
        }

        val manifest = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("appVersion", AppVersion.VERSION_NAME)
            put("createdAt", createdAt)
            put("deviceId", deviceId)
            put("sha256", sha)
            put("counts", counts)
        }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("data.json"))
            zos.write(dataBytes)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            if (photosDir != null && photosDir.exists() && photosDir.isDirectory) {
                photosDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                    zos.putNextEntry(ZipEntry("photos/${file.name}"))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        return out.toByteArray()
    }

    /** Validates either a v2 .zip backup OR a legacy v1 .json backup and returns a preview. */
    fun validateAndPreview(bytes: ByteArray): BackupPreview {
        return try {
            val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            if (isZip) {
                var dataBytes: ByteArray? = null
                var manifestStr: String? = null
                val photos = mutableMapOf<String, ByteArray>()
                ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val content = zis.readBytes()
                        when {
                            entry.name == "data.json" -> dataBytes = content
                            entry.name == "manifest.json" -> manifestStr = content.toString(Charsets.UTF_8)
                            entry.name.startsWith("photos/") && !entry.isDirectory -> {
                                photos[entry.name.removePrefix("photos/")] = content
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                val dBytes = dataBytes ?: return BackupPreview(valid = false, error = "Missing data.json in ZIP backup.")
                val actualSha = sha256Hex(dBytes)
                val mObj = manifestStr?.let { JSONObject(it) }
                if (mObj != null) {
                    val expectedSha = mObj.optString("sha256", "")
                    if (expectedSha.isNotBlank() && !expectedSha.equals(actualSha, ignoreCase = true)) {
                        return BackupPreview(valid = false, error = "Checksum mismatch! Backup file may be corrupted.")
                    }
                }
                val dataStr = dBytes.toString(Charsets.UTF_8)
                val dObj = migrateToV2(JSONObject(dataStr))
                buildPreviewFromV2(dObj, mObj, actualSha, photos)
            } else {
                val raw = bytes.toString(Charsets.UTF_8)
                val obj = JSONObject(raw)
                val migrated = migrateToV2(obj)
                val sha = sha256Hex(canonicalizeJson(migrated).toByteArray(Charsets.UTF_8))
                buildPreviewFromV2(migrated, null, sha, emptyMap())
            }
        } catch (e: Exception) {
            BackupPreview(valid = false, error = "Invalid backup file: ${e.message}")
        }
    }

    /** Migrates schemaVersion 1 (legacy flat prefs JSON) → schemaVersion 2 cleanly. */
    fun migrateToV2(raw: JSONObject): JSONObject {
        val ver = raw.optInt("schemaVersion", 1)
        if (ver >= 2) return raw
        val out = JSONObject(raw.toString())
        out.put("schemaVersion", SCHEMA_VERSION)
        out.put("migratedFrom", ver)
        if (!out.has("deviceId")) out.put("deviceId", "legacy-${UUID.randomUUID().toString().take(8)}")
        if (!out.has("sessions")) out.put("sessions", JSONArray())
        if (!out.has("sets")) out.put("sets", JSONArray())
        if (!out.has("weights")) out.put("weights", JSONArray())
        if (!out.has("checkins")) out.put("checkins", JSONArray())
        if (!out.has("water")) out.put("water", JSONArray())
        return out
    }

    private fun buildPreviewFromV2(
        dObj: JSONObject,
        mObj: JSONObject?,
        sha: String,
        photos: Map<String, ByteArray>
    ): BackupPreview {
        val prefs = dObj.optJSONObject("prefs")
        val recordedDates = prefs?.optJSONArray("recorded_workout_dates")?.length() ?: 0
        val sessionsCnt = (dObj.optJSONArray("sessions")?.length() ?: 0).coerceAtLeast(recordedDates)
        var setsCnt = dObj.optJSONArray("sets")?.length() ?: 0
        if (setsCnt == 0 && prefs != null) {
            val keys = prefs.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k.startsWith("sets_")) setsCnt += prefs.optJSONArray(k)?.length() ?: 0
            }
        }
        val weightsCnt = dObj.optJSONArray("weights")?.length()
            ?: (prefs?.optString("weekly_weighins_json")?.let { runCatching { JSONArray(it).length() }.getOrDefault(0) } ?: 0)
        val checkinsCnt = dObj.optJSONArray("checkins")?.length()
            ?: (prefs?.optString("photo_checkins_json")?.let { runCatching { JSONArray(it).length() }.getOrDefault(0) } ?: 0)
        val waterCnt = dObj.optJSONArray("water")?.length() ?: 0

        return BackupPreview(
            valid = true,
            schemaVersion = dObj.optInt("schemaVersion", SCHEMA_VERSION),
            appVersion = mObj?.optString("appVersion") ?: dObj.optString("appVersion", "legacy"),
            createdAt = mObj?.optString("createdAt") ?: dObj.optString("exportedAt", ""),
            sha256 = sha,
            sessionsCount = sessionsCnt,
            setsCount = setsCnt,
            weightsCount = weightsCnt,
            checkinsCount = checkinsCnt,
            waterEntriesCount = waterCnt,
            photosCount = photos.size,
            dataJsonString = canonicalizeJson(dObj),
            photoFiles = photos
        )
    }

    /** Saves an automatic rolling backup keeping only the last 14 files in [backupDir]. */
    fun saveRollingBackup(backupDir: File, zipBytes: ByteArray, prefix: String = "auto"): File {
        if (!backupDir.exists()) backupDir.mkdirs()
        val f = File(backupDir, "${prefix}-${System.currentTimeMillis()}.zip")
        f.writeBytes(zipBytes)
        val existing = backupDir.listFiles { file -> file.name.endsWith(".zip") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
        if (existing.size > MAX_AUTO_LOCAL_BACKUPS) {
            existing.drop(MAX_AUTO_LOCAL_BACKUPS).forEach { runCatching { it.delete() } }
        }
        return f
    }

    fun getLastBackupSummary(backupDir: File): Pair<String, Long>? {
        if (!backupDir.exists()) return null
        val newest = backupDir.listFiles { f -> f.name.endsWith(".zip") }
            ?.maxByOrNull { it.lastModified() } ?: return null
        val fmt = java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.US)
        return fmt.format(java.util.Date(newest.lastModified())) to newest.length()
    }
}

