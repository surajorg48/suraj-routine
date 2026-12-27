package com.suraj.routine.service

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Google Drive REST API v3 client using the least-privilege `drive.appdata` hidden app folder scope (Section 5.4).
 * Handles:
 *  - Upload `backup-YYYYMMDD-HHmm.zip` into appDataFolder
 *  - Keep latest 30 backups, pruning older ones automatically
 *  - List backups (id, name, createdTime, size)
 *  - Download backup bytes for Preview / Merge / Replace restore
 *  - Detects HTTP 401 / `invalid_grant` expiry and signals "Reconnect Drive" cleanly
 *
 * NOTE: No OAuth secrets are hard-coded here. See `docs/DRIVE_SETUP.md` for Google Cloud Console setup.
 */
object DriveBackupManager {

    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    const val MAX_DRIVE_BACKUPS = 30
    private const val PREF_TOKEN = "drive_access_token"
    private const val PREF_ACCOUNT = "drive_account_label"
    private const val PREF_LAST_SUCCESS = "drive_last_success"
    private const val PREF_LAST_ERROR = "drive_last_error"
    private const val PREF_QUEUED = "drive_upload_queued"
    private const val PREF_NEEDS_RECONNECT = "drive_needs_reconnect"
    private const val PREF_WIFI_ONLY = "drive_wifi_only"

    data class DriveBackupEntry(
        val fileId: String,
        val name: String,
        val createdTime: String,
        val sizeBytes: Long
    )

    data class DriveStatus(
        val connected: Boolean,
        val accountLabel: String,
        val needsReconnect: Boolean,
        val lastSuccess: String,
        val lastError: String,
        val queuedOffline: Boolean,
        val wifiOnly: Boolean
    )

    sealed class DriveResult<out T> {
        data class Ok<T>(val data: T) : DriveResult<T>()
        data class AuthExpired(val message: String) : DriveResult<Nothing>()
        data class Error(val message: String) : DriveResult<Nothing>()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)

    fun getStatus(context: Context): DriveStatus {
        val p = prefs(context)
        val token = p.getString(PREF_TOKEN, null)
        val reconnect = p.getBoolean(PREF_NEEDS_RECONNECT, false)
        return DriveStatus(
            connected = !token.isNullOrBlank() && !reconnect,
            accountLabel = p.getString(PREF_ACCOUNT, "") ?: "",
            needsReconnect = reconnect,
            lastSuccess = p.getString(PREF_LAST_SUCCESS, "") ?: "",
            lastError = p.getString(PREF_LAST_ERROR, "") ?: "",
            queuedOffline = p.getBoolean(PREF_QUEUED, false),
            wifiOnly = p.getBoolean(PREF_WIFI_ONLY, true)
        )
    }

    fun saveConnection(context: Context, accessToken: String, accountLabel: String) {
        prefs(context).edit()
            .putString(PREF_TOKEN, accessToken.trim())
            .putString(PREF_ACCOUNT, accountLabel.trim().ifBlank { "Google Drive AppData" })
            .putBoolean(PREF_NEEDS_RECONNECT, false)
            .putString(PREF_LAST_ERROR, "")
            .apply()
    }

    fun disconnect(context: Context) {
        prefs(context).edit()
            .remove(PREF_TOKEN)
            .remove(PREF_ACCOUNT)
            .putBoolean(PREF_NEEDS_RECONNECT, false)
            .putBoolean(PREF_QUEUED, false)
            .apply()
    }

    fun setWifiOnly(context: Context, wifiOnly: Boolean) {
        prefs(context).edit().putBoolean(PREF_WIFI_ONLY, wifiOnly).apply()
    }

    fun markQueuedOffline(context: Context, queued: Boolean) {
        prefs(context).edit().putBoolean(PREF_QUEUED, queued).apply()
    }

    /** Uploads `backup-YYYYMMDD-HHmm.zip` into Drive appDataFolder and prunes older files beyond 30. */
    fun uploadBackupZip(context: Context, zipBytes: ByteArray): DriveResult<DriveBackupEntry> {
        val p = prefs(context)
        val token = p.getString(PREF_TOKEN, null)
        if (token.isNullOrBlank()) {
            return DriveResult.Error("Drive not connected. Connect Google Drive in Settings.")
        }

        val name = "backup-${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))}.zip"
        return try {
            val boundary = "====SurajRoutineBoundary${System.currentTimeMillis()}===="
            val metadataJson = JSONObject().apply {
                put("name", name)
                put("parents", JSONArray().put("appDataFolder"))
                put("mimeType", "application/zip")
            }.toString()

            val body = ByteArrayOutputStream().apply {
                write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
                write(metadataJson.toByteArray(Charsets.UTF_8))
                write("\r\n--$boundary\r\nContent-Type: application/zip\r\n\r\n".toByteArray())
                write(zipBytes)
                write("\r\n--$boundary--\r\n".toByteArray())
            }.toByteArray()

            val conn = (URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,createdTime,size").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            }
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            val respText = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
            conn.disconnect()

            if (code == 401 || respText.contains("invalid_grant", ignoreCase = true)) {
                p.edit().putBoolean(PREF_NEEDS_RECONNECT, true).putString(PREF_LAST_ERROR, "Session expired — Reconnect Drive.").apply()
                return DriveResult.AuthExpired("Google Drive token expired. Tap Reconnect Drive.")
            }
            if (code !in 200..299) {
                p.edit().putBoolean(PREF_QUEUED, true).putString(PREF_LAST_ERROR, "Upload failed (HTTP $code)").apply()
                return DriveResult.Error("Drive upload failed (HTTP $code).")
            }

            val obj = JSONObject(respText)
            val entry = DriveBackupEntry(
                fileId = obj.optString("id"),
                name = obj.optString("name", name),
                createdTime = obj.optString("createdTime", ""),
                sizeBytes = obj.optLong("size", zipBytes.size.toLong())
            )
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
            p.edit()
                .putString(PREF_LAST_SUCCESS, stamp)
                .putString(PREF_LAST_ERROR, "")
                .putBoolean(PREF_QUEUED, false)
                .putBoolean(PREF_NEEDS_RECONNECT, false)
                .apply()

            // Prune older backups beyond MAX_DRIVE_BACKUPS
            pruneOldBackups(token)
            DriveResult.Ok(entry)
        } catch (e: Exception) {
            p.edit().putBoolean(PREF_QUEUED, true).putString(PREF_LAST_ERROR, "Offline — queued to sync later.").apply()
            DriveResult.Error("Offline or network error: ${e.message}")
        }
    }

    fun listBackups(context: Context): DriveResult<List<DriveBackupEntry>> {
        val p = prefs(context)
        val token = p.getString(PREF_TOKEN, null) ?: return DriveResult.Error("Drive not connected.")
        return try {
            val url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&orderBy=createdTime%20desc&pageSize=50&fields=files(id,name,createdTime,size)"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            val resp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
            conn.disconnect()
            if (code == 401 || resp.contains("invalid_grant", ignoreCase = true)) {
                p.edit().putBoolean(PREF_NEEDS_RECONNECT, true).putString(PREF_LAST_ERROR, "Session expired — Reconnect Drive.").apply()
                return DriveResult.AuthExpired("Google Drive token expired. Tap Reconnect Drive.")
            }
            if (code !in 200..299) return DriveResult.Error("Could not list backups (HTTP $code).")
            val files = JSONObject(resp).optJSONArray("files") ?: JSONArray()
            val out = (0 until files.length()).map { i ->
                val o = files.getJSONObject(i)
                DriveBackupEntry(
                    fileId = o.optString("id"),
                    name = o.optString("name"),
                    createdTime = o.optString("createdTime"),
                    sizeBytes = o.optLong("size", 0L)
                )
            }
            DriveResult.Ok(out)
        } catch (e: Exception) {
            DriveResult.Error("Offline or network error: ${e.message}")
        }
    }

    fun downloadBackup(context: Context, fileId: String): DriveResult<ByteArray> {
        val p = prefs(context)
        val token = p.getString(PREF_TOKEN, null) ?: return DriveResult.Error("Drive not connected.")
        return try {
            val conn = (URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            if (code == 401) {
                conn.disconnect()
                p.edit().putBoolean(PREF_NEEDS_RECONNECT, true).apply()
                return DriveResult.AuthExpired("Google Drive token expired. Reconnect Drive.")
            }
            if (code !in 200..299) {
                conn.disconnect()
                return DriveResult.Error("Download failed (HTTP $code).")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            conn.disconnect()
            DriveResult.Ok(bytes)
        } catch (e: Exception) {
            DriveResult.Error("Download error: ${e.message}")
        }
    }

    private fun pruneOldBackups(token: String) {
        runCatching {
            val url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&orderBy=createdTime%20desc&pageSize=100&fields=files(id,name)"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (conn.responseCode in 200..299) {
                val files = JSONObject(conn.inputStream.bufferedReader().readText()).optJSONArray("files") ?: JSONArray()
                for (i in MAX_DRIVE_BACKUPS until files.length()) {
                    val fid = files.getJSONObject(i).optString("id")
                    if (fid.isNotBlank()) {
                        val del = (URL("https://www.googleapis.com/drive/v3/files/$fid").openConnection() as HttpURLConnection).apply {
                            requestMethod = "DELETE"
                            setRequestProperty("Authorization", "Bearer $token")
                        }
                        del.responseCode
                        del.disconnect()
                    }
                }
            }
            conn.disconnect()
        }
    }
}

