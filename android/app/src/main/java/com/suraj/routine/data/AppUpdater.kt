package com.suraj.routine.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64

/**
 * Native Android Signed APK Updater (Amendment 1 Section 3).
 *
 * - Fetches /apk/latest.json over HTTPS
 * - Verifies ECDSA P-256 (SHA256withECDSA) signature with embedded public key (API 26+)
 * - Verifies versionCode > installed versionCode
 * - Downloads APK to cacheDir/updates/ (optional Wi-Fi-only)
 * - Verifies APK SHA-256 before exposing Install action
 * - Never prompts during an active workout or rest timer
 * - Hands off to Android's system installer via FileProvider (final tap is always the user's)
 */
object AppUpdater {
    const val DEFAULT_MANIFEST_URL = "https://suraj-routine-apk-6792eecb.s3.ap-south-1.amazonaws.com/apk/latest.json"
    private const val PREFS_NAME = "suraj_app_updater_v1"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    // Public ECDSA P-256 SPKI key (DER base64). Private key exists ONLY in GitHub Secrets & offline backup.
    const val EMBEDDED_PUBLIC_KEY_SPKI_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEzYS7FYS/2ScjboA3xPosVV0SvtP2x71yBxIyDT6YHAKWaiRtGQpR3kf+dKqGoi+a/qa6ZlFD4B4/M6NqTas1GQ=="

    data class UpdateManifest(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val sha256: String,
        val minVersionCode: Int,
        val notes: String,
        val releasedAt: String,
        val signature: String
    )

    data class UpdaterState(
        val installedVersionName: String = "6.4",
        val installedVersionCode: Int = 4,
        val latestVersionName: String? = null,
        val latestVersionCode: Int? = null,
        val releaseNotes: String = "",
        val lastCheckIso: String? = null,
        val checking: Boolean = false,
        val downloading: Boolean = false,
        val updateAvailable: Boolean = false,
        val readyToInstall: Boolean = false,
        val downloadedApkPath: String? = null,
        val statusMessage: String = ""
    )

    private val _state = MutableStateFlow(UpdaterState())
    val state: StateFlow<UpdaterState> = _state.asStateFlow()

    fun canonicalPayload(
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        sha256: String,
        minVersionCode: Int
    ): String = "$versionCode|$versionName|$apkUrl|${sha256.lowercase()}|$minVersionCode"

    fun verifySignature(
        canonicalPayload: String,
        signatureBase64: String,
        publicKeySpkiBase64: String = EMBEDDED_PUBLIC_KEY_SPKI_B64
    ): Boolean {
        return runCatching {
            val keyBytes = Base64.getDecoder().decode(publicKeySpkiBase64)
            val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
            val sigBytes = Base64.getDecoder().decode(signatureBase64)
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(pubKey)
            verifier.update(canonicalPayload.toByteArray(Charsets.UTF_8))
            verifier.verify(sigBytes)
        }.getOrDefault(false)
    }

    fun validateManifest(
        rawJson: String,
        installedVersionCode: Int,
        publicKeySpkiBase64: String = EMBEDDED_PUBLIC_KEY_SPKI_B64
    ): Result<UpdateManifest> {
        val obj = runCatching { JSONObject(rawJson) }.getOrElse {
            return Result.failure(IllegalArgumentException("Malformed update manifest."))
        }
        val versionCode = obj.optInt("versionCode", -1)
        val versionName = obj.optString("versionName", "")
        val apkUrl = obj.optString("apkUrl", "")
        val sha256 = obj.optString("sha256", "").lowercase()
        val minVersionCode = obj.optInt("minVersionCode", 1)
        val notes = obj.optString("notes", "")
        val releasedAt = obj.optString("releasedAt", "")
        val sig = obj.optString("signature", "")

        if (versionCode <= 0 || versionName.isBlank() || !apkUrl.startsWith("https://") || sha256.length != 64 || sig.isBlank()) {
            return Result.failure(IllegalArgumentException("Update manifest missing required fields or unsigned."))
        }

        val canonical = canonicalPayload(versionCode, versionName, apkUrl, sha256, minVersionCode)
        if (!verifySignature(canonical, sig, publicKeySpkiBase64)) {
            return Result.failure(SecurityException("Update manifest signature verification failed."))
        }
        if (versionCode <= installedVersionCode) {
            return Result.failure(IllegalStateException("Already on the latest version."))
        }
        return Result.success(
            UpdateManifest(versionCode, versionName, apkUrl, sha256, minVersionCode, notes, releasedAt, sig)
        )
    }

    fun verifyFileSha256(file: File, expectedHex: String): Boolean {
        if (!file.exists()) return false
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        val actual = md.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(expectedHex.trim(), ignoreCase = true)
    }

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode.toInt() else @Suppress("DEPRECATION") pkgInfo.versionCode
        val vName = pkgInfo.versionName ?: "6.4"
        _state.value = _state.value.copy(
            installedVersionName = vName,
            installedVersionCode = vCode,
            lastCheckIso = prefs.getString("last_check_iso", null),
            latestVersionName = prefs.getString("latest_version_name", null),
            latestVersionCode = if (prefs.contains("latest_version_code")) prefs.getInt("latest_version_code", 0) else null
        )
    }

    suspend fun checkForUpdate(
        context: Context,
        force: Boolean = false,
        isWorkoutOrTimerActive: Boolean = false,
        wifiOnly: Boolean = false,
        manifestUrl: String = DEFAULT_MANIFEST_URL
    ): UpdaterState = withContext(Dispatchers.IO) {
        init(context)
        if (!force && isWorkoutOrTimerActive) return@withContext _state.value
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("last_check_ms", 0L) < CHECK_INTERVAL_MS) {
            return@withContext _state.value
        }

        _state.value = _state.value.copy(checking = true, statusMessage = "Checking for updates…")
        try {
            val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val msg = if (code == 404) "No release update published yet." else "Update check unavailable (HTTP $code)."
                _state.value = _state.value.copy(checking = false, statusMessage = msg)
                return@withContext _state.value
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val nowIso = Instant.now().toString()
            prefs.edit().putLong("last_check_ms", now).putString("last_check_iso", nowIso).apply()

            val validated = validateManifest(body, _state.value.installedVersionCode)
            if (validated.isFailure) {
                val msg = validated.exceptionOrNull()?.message ?: "Up to date."
                _state.value = _state.value.copy(
                    checking = false,
                    lastCheckIso = nowIso,
                    updateAvailable = false,
                    statusMessage = msg
                )
                return@withContext _state.value
            }

            val m = validated.getOrThrow()
            prefs.edit()
                .putString("latest_version_name", m.versionName)
                .putInt("latest_version_code", m.versionCode)
                .apply()

            _state.value = _state.value.copy(
                checking = false,
                lastCheckIso = nowIso,
                latestVersionName = m.versionName,
                latestVersionCode = m.versionCode,
                releaseNotes = m.notes,
                updateAvailable = true,
                statusMessage = "Update ${m.versionName} (build ${m.versionCode}) available!"
            )

            // Download in background unless Wi-Fi-only blocks metered network
            if (!wifiOnly || CloudSyncManager.isWifiConnected(context)) {
                downloadAndVerify(context, m)
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                checking = false,
                statusMessage = "Offline — could not check for updates."
            )
        }
        _state.value
    }

    private fun downloadAndVerify(context: Context, manifest: UpdateManifest) {
        _state.value = _state.value.copy(downloading = true, statusMessage = "Downloading update…")
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(dir, "SurajRoutine-${manifest.versionCode}.apk")
        try {
            val conn = (URL(manifest.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
            }
            conn.inputStream.use { input ->
                FileOutputStream(apkFile).use { output -> input.copyTo(output) }
            }
            if (!verifyFileSha256(apkFile, manifest.sha256)) {
                apkFile.delete()
                _state.value = _state.value.copy(
                    downloading = false,
                    readyToInstall = false,
                    statusMessage = "Downloaded APK failed SHA-256 verification and was discarded."
                )
                return
            }
            _state.value = _state.value.copy(
                downloading = false,
                readyToInstall = true,
                downloadedApkPath = apkFile.absolutePath,
                statusMessage = "Update ready (${manifest.versionName}). Tap Install to open Android installer."
            )
        } catch (_: Exception) {
            apkFile.delete()
            _state.value = _state.value.copy(
                downloading = false,
                readyToInstall = false,
                statusMessage = "Update download interrupted — will retry later."
            )
        }
    }

    /** Launches Android's system package installer via FileProvider. */
    fun launchInstaller(context: Context): String? {
        val path = _state.value.downloadedApkPath ?: return "No verified update downloaded."
        val file = File(path)
        if (!file.exists()) return "Update file missing — check for updates again."

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return "Allow 'Install unknown apps' for Suraj Routine, then tap Install again."
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return null
    }
}

