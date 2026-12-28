# Sync Design — Suraj Routine (V6.4)

Both first-class clients — the **vanilla JS PWA** (`./`) and the **native Kotlin/Compose Android app** (`android/`, `com.suraj.routine`) — read and write the **exact same `SyncRecord` format** against one Amplify Gen 2 backend in `ap-south-1`.

> **Offline-first rule:** Local storage (`localStorage` on Web, `SharedPreferences` + `filesDir` on Android) is always the source of truth for the UI. Cloud sync is an asynchronous replica and recovery path. Any cloud error, expired token, or lack of network never blocks logging a workout.

## 1. Deterministic Record IDs (Zero Duplicates Across Devices)

Every logical record gets a deterministic lowercase UUID derived identically on both JS and Kotlin:

```text
input = "suraj-routine:v2:" + type + ":" + naturalKey
hash  = SHA-256(utf8(input))   // lowercase hex
uuid  = hash[0..8] + "-" + hash[8..12] + "-5" + hash[13..16] + "-" + variant(hash[16]) + hash[17..20] + "-" + hash[20..32]
// where variant(hexChar) = ((parseInt(hexChar, 16) & 0x3) | 0x8).toString(16)
```

Because both clients derive the exact same `id` from `(type, naturalKey)`, logging or migrating the same record from both phones, re-running migration, or retrying an interrupted push is **100% idempotent**.

## 2. Record Types (`schemaVersion = 2`)

DynamoDB item fields: `id`, `type`, `payload` (AWSJSON, max 300 KB client-enforced), `schemaVersion` (`2`), `updatedAt` (ISO-8601 ms UTC), `deleted` (boolean tombstone), `deviceId`, `rev` (monotonic int), `identityId` (optional Cognito identity ID for S3 snapshot mapping), `owner` (owner-only auth).

| `type` | `naturalKey` | `payload` keys |
|---|---|---|
| `session` | `YYYY-MM-DD` | `{ date, inTime, outTime, inMs, outMs, durationMinutes, done, endReason, excludedGapMs, lastActivityAt }` |
| `set` | `YYYY-MM-DD\|dayId\|exerciseId\|setIndex` | `{ date, dayId, exerciseId, setIndex, checked, weight, reps, rir }` |
| `weight` | `YYYY-MM-DD` | `{ date, weightKg, waistCm, note, estimated }` |
| `water` | `YYYY-MM-DD` | `{ date, liters, targetLiters }` |
| `checklist` | `YYYY-MM-DD` | `{ date, items: { [habitId]: boolean } }` |
| `meal` | `YYYY-MM-DD` | `{ date, proteinGrams }` |
| `mobility` | `YYYY-MM-DD` | `{ date, done }` |
| `cardio` | `YYYY-MM-DD` | `{ date, done }` |
| `setting` | `global` | `{ deloadAnchor, heavyPhase, pullupDeloadMode, proteinTargetG, waterTargetL, autoEndThresholdMin, shortOnTimeOnly, saturdayLegAddonEnabled, customChecklistItems, customProteinSources, notifSettings }` |
| `plan` | `override` | `{ resolvedDays, makeupItems, dayOverrides }` |
| `photoMeta` | `YYYY-MM-DD\|pose` | `{ date, pose, s3Key, sha256, width, height, sizeBytes }` (photo binary lives in S3 `photos/{entity_id}/*`) |
| `meta` | `identity` | `{ identityId }` |
| `integrity` | *(written by Lambda: `cloud-integrity-latest`)* | `{ status, message, checkedAt, snapshotKey, checksumOk, liveCounts, snapshotCounts, diffs }` |

Shared test fixture loaded by both PWA tests and Android JUnit tests: [tests/fixtures/sync-records.json](file:///e:/suraj%20project/suraj%20routine/tests/fixtures/sync-records.json).

## 3. Outbox, Push, Pull & Clock Skew

1. **Outbox:** Every local create/update/delete marks the record dirty in the local outbox with `updatedAt` (adjusted using cached server clock offset from AppSync HTTP `Date` response header), `deviceId`, and `rev + 1`. Deletes write `deleted = true` tombstones (never hard-deleted until cloud confirms + 30 days).
2. **Clock-skew guard:** Any incoming or outgoing `updatedAt` more than **5 minutes in the future** relative to server time is rejected/clamped.
3. **Push:** Dirty records push in batches of **25** with exponential backoff (`1s → 2s → 4s → ... → 5m`), triggered on app open, network regain, workout finish (debounced 30s), manual "Sync now", and background `WorkManager` (Android) while respecting the Wi-Fi-only toggle.
4. **Pull:** Delta pull via `listSyncRecordsByTypeAndUpdatedAt` (`type` + `updatedAt > cursor`) per record type on app open, resume, and every 15 minutes while open.

## 4. Conflict Resolution & `conflicts.log`

1. **Default:** Last-writer-wins by `updatedAt` (UTC ms), with lexicographical `deviceId` as deterministic tiebreak.
2. **Sets & sessions (append-mostly):** Merged by deterministic `id` so independent sets logged on two devices never overwrite each other.
3. **Tombstones:** A tombstone (`deleted = true`) beats an older update; a newer update beats an older tombstone.
4. **Audit log:** Every conflict where an incoming cloud record overwrote a different local value (or vice versa) is appended to a bounded local `conflicts.log` (visible in **Settings → Cloud → Diagnostics**).

## 5. First-Sign-In Migration (Existing Offline Data)

1. Auto-take a local backup `.zip` **first** before uploading anything.
2. Display counts (`N sessions, N sets, N weights, N photos...`) and let the user tap **"Upload now"** or **"Later"** (never silently upload on metered connections).
3. Assign deterministic UUIDs and upload idempotently record type by record type.
4. Upload compressed progress photos (`~1600 px` long edge, JPEG `q≈0.82`) to S3 `photos/{entity_id}/*` with resume, then push `photoMeta`.
5. **Verify:** Compare local active counts + per-type SHA-256 hash against cloud records. Show `"Verified: everything is in the cloud"` only after verification passes.
6. Local data is **never** modified or deleted during migration.

## 6. Auth Lifecycle & Offline Fallback

- Username + password via Cognito (`allowAdminCreateUserOnly = true`, `admin_only` recovery, 90-day refresh token).
- Refresh token expiry shows a quiet `"Sign in again to resume cloud backup"` banner — never logs the user out of the local app and never wipes local data.
- Sign-out only stops syncing.
- Local `.zip` export/import remains under **Settings → Advanced → Export a file** and uses the exact same restore/merge/replace code path as cloud restore.

