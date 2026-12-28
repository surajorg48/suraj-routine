package com.suraj.routine.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.amplifyframework.AmplifyException
import com.amplifyframework.api.aws.AWSApiPlugin
import com.amplifyframework.api.graphql.SimpleGraphQLRequest
import com.amplifyframework.auth.cognito.AWSCognitoAuthPlugin
import com.amplifyframework.auth.cognito.AWSCognitoAuthSession
import com.amplifyframework.auth.result.step.AuthSignInStep
import com.amplifyframework.core.Amplify
import com.amplifyframework.core.configuration.AmplifyOutputs
import com.amplifyframework.storage.StoragePath
import com.amplifyframework.storage.s3.AWSS3StoragePlugin
import com.suraj.routine.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Native Kotlin AWS Amplify Gen 2 Cloud Sync Engine (offline-first).
 *
 * Uses the exact same SyncRecord v2 schema, deterministic UUIDs, LWW conflict rules,
 * clock-skew guard, and migration verification as the PWA (`syncCore.js` / `pwaCloudSync.js`).
 */
object CloudSyncManager {
    private const val META_PREFS = "suraj_cloud_sync_meta_v2"
    private const val CONFLICTS_KEY = "conflicts_json"
    private const val PUSH_BATCH_SIZE = 25

    val RECORD_TYPES = listOf(
        "session", "set", "weight", "water", "checklist",
        "meal", "mobility", "cardio", "setting", "plan", "photoMeta", "integrity"
    )

    data class CloudSyncState(
        val initialized: Boolean = false,
        val signedIn: Boolean = false,
        val expired: Boolean = false,
        val username: String? = null,
        val identityId: String? = null,
        val syncing: Boolean = false,
        val paused: Boolean = false,
        val wifiOnly: Boolean = false,
        val migrated: Boolean = false,
        val lastSyncedAt: String? = null,
        val lastError: String = "",
        val lastIntegrityMsg: String = "",
        val deviceId: String = "",
        val pendingCount: Int = 0,
        val conflictCount: Int = 0
    )

    data class SignInOutcome(val ok: Boolean, val needsTotp: Boolean = false, val message: String = "")
    data class SyncOutcome(val ok: Boolean, val pushed: Int = 0, val pulled: Int = 0, val conflicts: Int = 0, val message: String = "")
    data class MigrationOutcome(val verified: Boolean, val totalLocal: Int, val diffs: List<String>)

    private val _state = MutableStateFlow(CloudSyncState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    @Volatile
    private var configured = false

    private fun metaPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)

    private fun getOrCreateDeviceId(prefs: SharedPreferences): String {
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = "android-${UUID.randomUUID()}"
        prefs.edit().putString("device_id", created).apply()
        return created
    }

    fun init(context: Context) {
        val prefs = metaPrefs(context)
        val deviceId = getOrCreateDeviceId(prefs)
        val conflicts = loadConflicts(context)

        if (!configured) {
            try {
                // Only configure if res/raw/amplify_outputs.json is bundled at build time
                val resId = context.resources.getIdentifier("amplify_outputs", "raw", context.packageName)
                if (resId != 0) {
                    Amplify.addPlugin(AWSCognitoAuthPlugin())
                    Amplify.addPlugin(AWSApiPlugin())
                    Amplify.addPlugin(AWSS3StoragePlugin())
                    Amplify.configure(AmplifyOutputs(R.raw.amplify_outputs), context.applicationContext)
                    configured = true
                }
            } catch (_: AmplifyException) {
                // Already configured or invalid config; degrade safely to offline mode
            } catch (_: Exception) {
                configured = false
            }
        }

        _state.value = CloudSyncState(
            initialized = configured,
            paused = prefs.getBoolean("paused", false),
            wifiOnly = prefs.getBoolean("wifi_only", false),
            migrated = prefs.getBoolean("migrated", false),
            lastSyncedAt = prefs.getString("last_synced_at", null),
            lastError = prefs.getString("last_error", "") ?: "",
            lastIntegrityMsg = prefs.getString("last_integrity_msg", "") ?: "",
            deviceId = deviceId,
            conflictCount = conflicts.size
        )

        if (configured) {
            Amplify.Auth.fetchAuthSession(
                { session ->
                    val cognito = session as? AWSCognitoAuthSession
                    val signedIn = session.isSignedIn
                    val idId = cognito?.identityIdResult?.value
                    if (signedIn) {
                        Amplify.Auth.getCurrentUser(
                            { user ->
                                _state.value = _state.value.copy(
                                    signedIn = true,
                                    expired = false,
                                    username = user.username,
                                    identityId = idId,
                                    lastError = ""
                                )
                            },
                            {
                                _state.value = _state.value.copy(signedIn = false, expired = false)
                            }
                        )
                    } else {
                        val wasSignedIn = prefs.getBoolean("was_signed_in", false)
                        _state.value = _state.value.copy(
                            signedIn = false,
                            expired = wasSignedIn,
                            lastError = if (wasSignedIn) "Sign in again to resume cloud backup." else ""
                        )
                    }
                },
                {
                    // Offline or token check failed — never block local usage
                }
            )
        }
    }

    fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun setPaused(context: Context, paused: Boolean) {
        metaPrefs(context).edit().putBoolean("paused", paused).apply()
        _state.value = _state.value.copy(paused = paused)
    }

    fun setWifiOnly(context: Context, wifiOnly: Boolean) {
        metaPrefs(context).edit().putBoolean("wifi_only", wifiOnly).apply()
        _state.value = _state.value.copy(wifiOnly = wifiOnly)
    }

    fun loadConflicts(context: Context): List<JSONObject> {
        val raw = metaPrefs(context).getString(CONFLICTS_KEY, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getJSONObject(it) }
        }.getOrDefault(emptyList())
    }

    private fun appendConflicts(context: Context, entries: List<ConflictEntry>) {
        if (entries.isEmpty()) return
        val existing = loadConflicts(context)
        val merged = JSONArray()
        entries.forEach { e ->
            merged.put(JSONObject().apply {
                put("at", e.at); put("id", e.id); put("type", e.type)
                put("winner", e.winner); put("reason", e.reason)
                put("localUpdatedAt", e.localUpdatedAt); put("remoteUpdatedAt", e.remoteUpdatedAt)
                put("localDeviceId", e.localDeviceId); put("remoteDeviceId", e.remoteDeviceId)
            })
        }
        existing.take(100 - entries.size.coerceAtMost(100)).forEach { merged.put(it) }
        metaPrefs(context).edit().putString(CONFLICTS_KEY, merged.toString()).apply()
        _state.value = _state.value.copy(conflictCount = merged.length())
    }

    private fun plainError(err: Throwable?): String {
        val msg = err?.message.orEmpty()
        return when {
            msg.contains("network", true) || msg.contains("unknownhost", true) || msg.contains("timeout", true) ->
                "Offline — changes stay saved locally and will sync when back online."
            msg.contains("notauthorized", true) || msg.contains("incorrect username", true) || msg.contains("password", true) ->
                "Invalid username or password."
            msg.contains("expired", true) || msg.contains("unauth", true) || msg.contains("signed out", true) ->
                "Sign in again to resume cloud backup."
            else -> "Sync paused temporarily — your local data is safe."
        }
    }

    suspend fun signIn(context: Context, username: String, password: String): SignInOutcome =
        withContext(Dispatchers.IO) {
            if (!configured) init(context)
            if (!configured) return@withContext SignInOutcome(false, message = "Cloud config not bundled in this build.")
            suspendCancellableCoroutine { cont ->
                Amplify.Auth.signIn(
                    username.trim(),
                    password,
                    { res ->
                        if (res.isSignedIn) {
                            refreshSessionAndSave(context, username.trim()) {
                                if (cont.isActive) cont.resume(SignInOutcome(true, message = "Signed in to Cloud Sync!"))
                            }
                        } else if (res.nextStep.signInStep == AuthSignInStep.CONFIRM_SIGN_IN_WITH_TOTP_CODE) {
                            if (cont.isActive) cont.resume(SignInOutcome(false, needsTotp = true, message = "Enter your 6-digit authenticator code."))
                        } else {
                            if (cont.isActive) cont.resume(SignInOutcome(false, message = "Sign-in needs step: ${res.nextStep.signInStep}"))
                        }
                    },
                    { err ->
                        if (cont.isActive) cont.resume(SignInOutcome(false, message = plainError(err)))
                    }
                )
            }
        }

    suspend fun confirmTotp(context: Context, code: String): SignInOutcome =
        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { cont ->
                Amplify.Auth.confirmSignIn(
                    code.trim(),
                    { res ->
                        if (res.isSignedIn) {
                            refreshSessionAndSave(context, null) {
                                if (cont.isActive) cont.resume(SignInOutcome(true, message = "Signed in to Cloud Sync!"))
                            }
                        } else {
                            if (cont.isActive) cont.resume(SignInOutcome(false, message = "Invalid authenticator code."))
                        }
                    },
                    { err ->
                        if (cont.isActive) cont.resume(SignInOutcome(false, message = plainError(err)))
                    }
                )
            }
        }

    private fun refreshSessionAndSave(context: Context, fallbackUsername: String?, done: () -> Unit) {
        Amplify.Auth.fetchAuthSession(
            { session ->
                val idId = (session as? AWSCognitoAuthSession)?.identityIdResult?.value
                metaPrefs(context).edit().putBoolean("was_signed_in", true).apply()
                _state.value = _state.value.copy(
                    signedIn = true,
                    expired = false,
                    username = fallbackUsername ?: _state.value.username,
                    identityId = idId,
                    lastError = ""
                )
                done()
            },
            {
                _state.value = _state.value.copy(signedIn = true, expired = false, username = fallbackUsername ?: _state.value.username)
                done()
            }
        )
    }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        if (configured) {
            suspendCancellableCoroutine { cont ->
                Amplify.Auth.signOut {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
        // Never wipe local SharedPreferences data on sign-out!
        metaPrefs(context).edit().putBoolean("was_signed_in", false).apply()
        _state.value = _state.value.copy(signedIn = false, expired = false, username = null, identityId = null, lastError = "")
    }

    /**
     * Converts local SharedPreferences data into canonical SyncRecord v2 items
     * matching web `syncCore.js` byte-for-byte.
     */
    fun exportLocalRecords(context: Context, repository: RoutineRepository): List<SyncRecord> {
        val prefs = context.getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)
        val deviceId = getOrCreateDeviceId(metaPrefs(context))
        val nowIso = Instant.now().toString()
        val out = mutableListOf<SyncRecord>()

        fun addRec(type: String, naturalKey: String, payload: JSONObject) {
            val payloadStr = payload.toString()
            if (!SyncModels.isPayloadWithinLimit(payloadStr)) return
            out.add(
                SyncRecord(
                    id = SyncModels.deterministicUuid(type, naturalKey),
                    type = type,
                    payloadJson = payloadStr,
                    updatedAt = nowIso,
                    deleted = false,
                    deviceId = deviceId,
                    rev = 1
                )
            )
        }

        val allKeys = prefs.all.keys
        val sessionDates = allKeys.filter { it.startsWith("gym_in_") && !it.startsWith("gym_in_millis_") }
            .map { it.removePrefix("gym_in_") }
            .union(allKeys.filter { it.startsWith("gym_session_done_") }.map { it.removePrefix("gym_session_done_") })

        for (d in sessionDates) {
            val p = JSONObject().apply {
                put("date", d)
                put("inTime", prefs.getString("gym_in_$d", null) ?: JSONObject.NULL)
                put("outTime", prefs.getString("gym_out_$d", null) ?: JSONObject.NULL)
                put("inMs", if (prefs.contains("gym_in_millis_$d")) prefs.getLong("gym_in_millis_$d", 0L) else JSONObject.NULL)
                put("outMs", if (prefs.contains("gym_out_millis_$d")) prefs.getLong("gym_out_millis_$d", 0L) else JSONObject.NULL)
                put("durationMinutes", if (prefs.contains("gym_duration_min_$d")) prefs.getInt("gym_duration_min_$d", 0) else JSONObject.NULL)
                put("done", prefs.getBoolean("gym_session_done_$d", false))
                put("endReason", prefs.getString("gym_end_reason_$d", "manual") ?: "manual")
                put("excludedGapMs", prefs.getLong("gym_excluded_gap_ms_$d", 0L))
                put("lastActivityAt", if (prefs.contains("last_activity_ms_$d")) prefs.getLong("last_activity_ms_$d", 0L) else JSONObject.NULL)
            }
            addRec("session", d, p)
        }

        val setDates = allKeys.filter { it.startsWith("sets_") }.map { it.removePrefix("sets_") }
        val dayIdRegex = Regex("^([a-z]+)_(.+)_(\\d+)$")
        for (d in setDates) {
            val setKeys = prefs.getStringSet("sets_$d", emptySet()) ?: emptySet()
            for (k in setKeys) {
                val m = dayIdRegex.matchEntire(k) ?: continue
                val (dayId, exId, setIdxStr) = m.destructured
                val setIdx = setIdxStr.toIntOrNull() ?: continue
                val baseVal = "set_val_${d}_$k"
                val w = prefs.getString("${baseVal}_w", null)
                val r = prefs.getString("${baseVal}_r", null)
                val rir = prefs.getString("${baseVal}_rir", null)
                addRec("set", "$d|$dayId|$exId|$setIdx", JSONObject().apply {
                    put("date", d)
                    put("dayId", dayId)
                    put("exerciseId", exId)
                    put("setIndex", setIdx)
                    put("checked", true)
                    put("weight", w ?: JSONObject.NULL)
                    put("reps", r ?: JSONObject.NULL)
                    put("rir", rir ?: JSONObject.NULL)
                })
            }
        }

        // Weigh-ins
        repository.weighIns.value.forEach { w ->
            addRec("weight", w.date, JSONObject().apply {
                put("date", w.date)
                put("weightKg", w.weightKg ?: JSONObject.NULL)
                put("waistCm", w.waistCm ?: JSONObject.NULL)
                put("sleepHours", w.sleepHours ?: JSONObject.NULL)
                put("note", "")
                put("estimated", false)
            })
        }

        // Habits / Checklist & Water
        allKeys.filter { it.startsWith("habits_") }.forEach { hk ->
            val d = hk.removePrefix("habits_")
            val raw = prefs.getString(hk, null) ?: return@forEach
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@forEach
            val items = JSONObject()
            val itKeys = obj.keys()
            while (itKeys.hasNext()) {
                val key = itKeys.next()
                val v = obj.opt(key)
                if (v is Boolean) items.put(key, v)
            }
            if (items.length() > 0) addRec("checklist", d, JSONObject().apply { put("date", d); put("items", items) })
            if (obj.has("waterLiters")) {
                addRec("water", d, JSONObject().apply {
                    put("date", d)
                    put("liters", obj.optDouble("waterLiters", 0.0))
                    put("targetLiters", 3.5)
                })
            }
        }

        // Protein meals
        allKeys.filter { it.startsWith("protein_") }.forEach { pk ->
            val d = pk.removePrefix("protein_")
            val grams = prefs.getInt(pk, 0)
            if (grams > 0) addRec("meal", d, JSONObject().apply { put("date", d); put("proteinGrams", grams) })
        }

        // Mobility & Cardio
        allKeys.filter { it.startsWith("mobility_") }.forEach { mk ->
            val d = mk.removePrefix("mobility_")
            if (prefs.getBoolean(mk, false)) addRec("mobility", d, JSONObject().apply { put("date", d); put("done", true) })
        }
        allKeys.filter { it.startsWith("cardio_done_") }.forEach { ck ->
            val d = ck.removePrefix("cardio_done_")
            if (prefs.getBoolean(ck, false)) addRec("cardio", d, JSONObject().apply { put("date", d); put("done", true) })
        }

        // Identity mapping meta record for Lambda snapshotBuilder
        val idId = _state.value.identityId
        if (!idId.isNullOrBlank()) {
            addRec("meta", "identity", JSONObject().apply { put("identityId", idId) })
        }

        return out
    }

    /** Applies incoming remote SyncRecords back into local SharedPreferences cleanly. */
    fun applyIncomingRecords(context: Context, repository: RoutineRepository, records: List<SyncRecord>) {
        if (records.isEmpty()) return
        val prefs = context.getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)
        val ed = prefs.edit()
        val recordedDates = (prefs.getStringSet("recorded_workout_dates", emptySet()) ?: emptySet()).toMutableSet()

        for (rec in records) {
            val p = runCatching { JSONObject(rec.payloadJson) }.getOrNull() ?: continue
            val d = p.optString("date", "")
            when (rec.type) {
                "session" -> if (d.isNotEmpty()) {
                    if (rec.deleted) {
                        ed.remove("gym_in_$d").remove("gym_out_$d").remove("gym_duration_min_$d").remove("gym_session_done_$d")
                    } else {
                        if (!p.isNull("inTime")) ed.putString("gym_in_$d", p.getString("inTime"))
                        if (!p.isNull("outTime")) ed.putString("gym_out_$d", p.getString("outTime"))
                        if (!p.isNull("inMs")) ed.putLong("gym_in_millis_$d", p.getLong("inMs"))
                        if (!p.isNull("outMs")) ed.putLong("gym_out_millis_$d", p.getLong("outMs"))
                        if (!p.isNull("durationMinutes")) ed.putInt("gym_duration_min_$d", p.getInt("durationMinutes"))
                        ed.putBoolean("gym_session_done_$d", p.optBoolean("done", false))
                        ed.putString("gym_end_reason_$d", p.optString("endReason", "manual"))
                        ed.putLong("gym_excluded_gap_ms_$d", p.optLong("excludedGapMs", 0L))
                    }
                }
                "set" -> if (d.isNotEmpty()) {
                    val key = "${p.optString("dayId")}_${p.optString("exerciseId")}_${p.optInt("setIndex")}"
                    val cur = (prefs.getStringSet("sets_$d", emptySet()) ?: emptySet()).toMutableSet()
                    val base = "set_val_${d}_$key"
                    if (rec.deleted || !p.optBoolean("checked", false)) {
                        cur.remove(key)
                    } else {
                        cur.add(key)
                        recordedDates.add(d)
                    }
                    ed.putStringSet("sets_$d", cur)
                    if (!p.isNull("weight")) ed.putString("${base}_w", p.getString("weight"))
                    if (!p.isNull("reps")) ed.putString("${base}_r", p.getString("reps"))
                    if (!p.isNull("rir")) ed.putString("${base}_rir", p.getString("rir"))
                }
                "meal" -> if (d.isNotEmpty()) {
                    if (rec.deleted) ed.remove("protein_$d")
                    else ed.putInt("protein_$d", p.optInt("proteinGrams", 0))
                }
                "mobility" -> if (d.isNotEmpty()) ed.putBoolean("mobility_$d", !rec.deleted && p.optBoolean("done", false))
                "cardio" -> if (d.isNotEmpty()) ed.putBoolean("cardio_done_$d", !rec.deleted && p.optBoolean("done", false))
                "checklist" -> if (d.isNotEmpty() && !rec.deleted) {
                    val existing = runCatching { JSONObject(prefs.getString("habits_$d", "{}") ?: "{}") }.getOrDefault(JSONObject())
                    val items = p.optJSONObject("items")
                    if (items != null) {
                        val ks = items.keys()
                        while (ks.hasNext()) { val k = ks.next(); existing.put(k, items.optBoolean(k, false)) }
                    }
                    ed.putString("habits_$d", existing.toString())
                }
                "water" -> if (d.isNotEmpty() && !rec.deleted) {
                    val existing = runCatching { JSONObject(prefs.getString("habits_$d", "{}") ?: "{}") }.getOrDefault(JSONObject())
                    existing.put("waterLiters", p.optDouble("liters", 0.0))
                    ed.putString("habits_$d", existing.toString())
                }
            }
        }
        ed.putStringSet("recorded_workout_dates", recordedDates)
        ed.apply()
        repository.refreshStateForDate(repository.selectedDate.value)
    }

    private suspend fun upsertRecord(rec: SyncRecord, identityId: String?) {
        val input = mapOf(
            "id" to rec.id,
            "type" to rec.type,
            "payload" to rec.payloadJson,
            "schemaVersion" to rec.schemaVersion,
            "updatedAt" to rec.updatedAt,
            "deleted" to rec.deleted,
            "deviceId" to rec.deviceId,
            "rev" to rec.rev,
            "identityId" to (identityId ?: rec.identityId)
        ).filterValues { it != null }

        val updateDoc = """
            mutation UpdateSyncRecord(${'$'}input: UpdateSyncRecordInput!) {
              updateSyncRecord(input: ${'$'}input) { id }
            }
        """.trimIndent()
        val createDoc = """
            mutation CreateSyncRecord(${'$'}input: CreateSyncRecordInput!) {
              createSyncRecord(input: ${'$'}input) { id }
            }
        """.trimIndent()

        suspend fun runMutation(doc: String): String = suspendCancellableCoroutine { cont ->
            val req = SimpleGraphQLRequest<String>(
                doc,
                mapOf("input" to input),
                String::class.java,
                Amplify.API.let { com.amplifyframework.api.aws.GsonVariablesSerializer() }
            )
            Amplify.API.mutate(
                req,
                { resp ->
                    if (resp.hasErrors()) {
                        if (cont.isActive) cont.resumeWithException(RuntimeException(resp.errors.first().message))
                    } else {
                        if (cont.isActive) cont.resume(resp.data ?: "")
                    }
                },
                { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
            )
        }

        try {
            runMutation(updateDoc)
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("ConditionalCheckFailed", true) || msg.contains("not found", true) || msg.contains("Unauthorized", true)) {
                runMutation(createDoc)
            } else {
                throw e
            }
        }
    }

    private suspend fun listByType(type: String, sinceIso: String?): List<SyncRecord> {
        val result = mutableListOf<SyncRecord>()
        var nextToken: String? = null
        val queryDoc = """
            query ListSync(${'$'}type: String!, ${'$'}updatedAt: ModelStringKeyConditionInput, ${'$'}limit: Int, ${'$'}nextToken: String) {
              listSyncRecordsByTypeAndUpdatedAt(type: ${'$'}type, updatedAt: ${'$'}updatedAt, limit: ${'$'}limit, nextToken: ${'$'}nextToken) {
                items { id type payload schemaVersion updatedAt deleted deviceId rev identityId }
                nextToken
              }
            }
        """.trimIndent()
        do {
            val vars = mutableMapOf<String, Any>("type" to type, "limit" to 200)
            if (!sinceIso.isNullOrBlank()) vars["updatedAt"] = mapOf("gt" to sinceIso)
            if (!nextToken.isNullOrBlank()) vars["nextToken"] = nextToken
            val raw = suspendCancellableCoroutine<String> { cont ->
                val req = SimpleGraphQLRequest<String>(
                    queryDoc, vars, String::class.java,
                    com.amplifyframework.api.aws.GsonVariablesSerializer()
                )
                Amplify.API.query(
                    req,
                    { resp ->
                        if (resp.hasErrors()) {
                            if (cont.isActive) cont.resumeWithException(RuntimeException(resp.errors.first().message))
                        } else {
                            if (cont.isActive) cont.resume(resp.data ?: "{}")
                        }
                    },
                    { err -> if (cont.isActive) cont.resumeWithException(err) }
                )
            }
            val page = runCatching { JSONObject(raw).optJSONObject("listSyncRecordsByTypeAndUpdatedAt") }.getOrNull()
            val items = page?.optJSONArray("items")
            if (items != null) {
                for (i in 0 until items.length()) {
                    val o = items.optJSONObject(i) ?: continue
                    result.add(
                        SyncRecord(
                            id = o.getString("id"),
                            type = o.getString("type"),
                            payloadJson = o.optString("payload", "{}"),
                            schemaVersion = o.optInt("schemaVersion", 2),
                            updatedAt = o.optString("updatedAt", Instant.now().toString()),
                            deleted = o.optBoolean("deleted", false),
                            deviceId = o.optString("deviceId", "cloud"),
                            rev = o.optInt("rev", 1),
                            identityId = if (o.isNull("identityId")) null else o.optString("identityId")
                        )
                    )
                }
            }
            nextToken = if (page != null && !page.isNull("nextToken")) page.optString("nextToken") else null
        } while (!nextToken.isNullOrBlank())
        return result
    }

    suspend fun syncNow(context: Context, repository: RoutineRepository, fullPull: Boolean = false): SyncOutcome =
        withContext(Dispatchers.IO) {
            val st = _state.value
            if (!st.initialized || !st.signedIn || st.paused || st.syncing) {
                return@withContext SyncOutcome(false, message = "Sync skipped.")
            }
            if (!isNetworkAvailable(context)) {
                return@withContext SyncOutcome(false, message = "Offline — changes stay saved locally.")
            }
            if (st.wifiOnly && !isWifiConnected(context)) {
                return@withContext SyncOutcome(false, message = "Waiting for Wi-Fi (Wi-Fi-only enabled).")
            }

            _state.value = st.copy(syncing = true)
            try {
                val localRecs = exportLocalRecords(context, repository)
                val localById = localRecs.associateBy { it.id }

                // Batch push with exponential backoff
                var pushed = 0
                localRecs.chunked(PUSH_BATCH_SIZE).forEach { batch ->
                    var attempt = 0
                    while (true) {
                        try {
                            batch.forEach { upsertRecord(it, st.identityId) }
                            pushed += batch.size
                            break
                        } catch (e: Exception) {
                            attempt++
                            if (attempt > 4) throw e
                            delay((1000L shl attempt).coerceAtMost(60_000L))
                        }
                    }
                }

                // Delta pull per type
                val prefs = metaPrefs(context)
                val incoming = mutableListOf<SyncRecord>()
                val newConflicts = mutableListOf<ConflictEntry>()
                var integrityMsg = st.lastIntegrityMsg

                for (t in RECORD_TYPES) {
                    val since = if (fullPull) null else prefs.getString("cursor_$t", null)
                    val rows = listByType(t, since)
                    var maxIso = since
                    for (r in rows) {
                        if (maxIso == null || r.updatedAt > maxIso) maxIso = r.updatedAt
                        if (t == "integrity") {
                            integrityMsg = runCatching { JSONObject(r.payloadJson).optString("message", integrityMsg) }.getOrDefault(integrityMsg)
                            continue
                        }
                        val resolved = SyncModels.resolveConflict(localById[r.id], r)
                        if (resolved.conflictEntry != null) newConflicts.add(resolved.conflictEntry)
                        if (resolved.winner == "remote") incoming.add(resolved.record)
                    }
                    if (!maxIso.isNullOrBlank()) prefs.edit().putString("cursor_$t", maxIso).apply()
                }

                if (incoming.isNotEmpty()) applyIncomingRecords(context, repository, incoming)
                if (newConflicts.isNotEmpty()) appendConflicts(context, newConflicts)

                val syncedIso = Instant.now().toString()
                prefs.edit()
                    .putString("last_synced_at", syncedIso)
                    .putString("last_error", "")
                    .putString("last_integrity_msg", integrityMsg)
                    .apply()
                _state.value = _state.value.copy(
                    syncing = false,
                    lastSyncedAt = syncedIso,
                    lastError = "",
                    lastIntegrityMsg = integrityMsg,
                    pendingCount = 0
                )
                SyncOutcome(true, pushed = pushed, pulled = incoming.size, conflicts = newConflicts.size, message = "Synced ($pushed up, ${incoming.size} down)")
            } catch (e: Exception) {
                val msg = plainError(e)
                metaPrefs(context).edit().putString("last_error", msg).apply()
                _state.value = _state.value.copy(syncing = false, lastError = msg)
                SyncOutcome(false, message = msg)
            }
        }

    /** First-sign-in migration: local backup FIRST, idempotent upload, verify counts. */
    suspend fun migrateAndVerify(context: Context, repository: RoutineRepository): MigrationOutcome =
        withContext(Dispatchers.IO) {
            // 1. Always take a local backup zip FIRST before uploading anything
            runCatching { repository.createAutoLocalBackup("pre_cloud_migration") }
            val localRecs = exportLocalRecords(context, repository)
            val localCounts = localRecs.filter { !it.deleted && it.type != "integrity" }
                .groupingBy { it.type }.eachCount()

            // 2. Push everything idempotently
            syncNow(context, repository, fullPull = true)

            // 3. Verify cloud counts per type
            val diffs = mutableListOf<String>()
            for ((type, localCount) in localCounts) {
                if (type == "meta") continue
                val cloudCount = listByType(type, null).count { !it.deleted }
                if (cloudCount < localCount) diffs.add("$type: local=$localCount, cloud=$cloudCount")
            }
            val verified = diffs.isEmpty()
            if (verified) {
                metaPrefs(context).edit().putBoolean("migrated", true).apply()
                _state.value = _state.value.copy(migrated = true)
            }
            MigrationOutcome(verified, localRecs.size, diffs)
        }

    /** Compresses a local progress photo (~1600 px long edge, JPEG q=82) and uploads to S3 owner-only path. */
    suspend fun uploadCompressedPhoto(file: File, remoteName: String): String = withContext(Dispatchers.IO) {
        val original = BitmapFactory.decodeFile(file.absolutePath)
            ?: throw IllegalArgumentException("Could not decode image")
        val maxEdge = 1600f
        val scale = (maxEdge / maxOf(original.width, original.height)).coerceAtMost(1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(original, (original.width * scale).toInt(), (original.height * scale).toInt(), true)
        } else original
        val outFile = File.createTempFile("upload_", ".jpg")
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        outFile.writeBytes(baos.toByteArray())
        if (scaled != original) scaled.recycle()
        original.recycle()

        val key = suspendCancellableCoroutine<String> { cont ->
            Amplify.Storage.uploadFile(
                StoragePath.fromIdentityId { id -> "photos/$id/$remoteName" },
                outFile,
                { res ->
                    outFile.delete()
                    if (cont.isActive) cont.resume(res.path)
                },
                { err ->
                    outFile.delete()
                    if (cont.isActive) cont.resumeWithException(err)
                }
            )
        }
        key
    }
}

