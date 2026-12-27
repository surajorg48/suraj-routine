# Assumptions Log — Suraj Routine V6.4

1. **Dual-platform sync**: The repository houses both the native Kotlin Android app (`android/`) and the live Vercel Web PWA (`index.html`, `app.js`, `routineData.js`, `sw.js`). All V6.4 plan data, logic, fixes, and core features are implemented cleanly across both where applicable (Android native gets `AlarmManager`, foreground walk timer, ZIP backup, and Drive `drive.appdata` + SAF; Web PWA gets mirrored data, fix list, notifications + in-app fallback, water, checklist, share card canvas, and ZIP/JSON backup).
2. **Saturday exercise list (Section 9.2)**: Read verbatim from existing `routine_data.json`:
   - `ex_47` Flat Bench Leg Raise (3×15, BW, 3-0-1-0, RIR 1, 60s)
   - `ex_48` Weighted Crunch (3×15, 7.5 kg, 3-1-1-1, RIR 1, 60s)
   - `ex_sat_plank` Plank (3×60 s, BW, Hold, Stop when hips sag, 45s)
   - `ex_38` Seated Dumbbell Shoulder Press (4×10, 16 kg, 3-0-1-0, S1–2: 2, S3–4: 1, 120s)
   - `ex_41` Leaning Cable Lateral Raise (4×15/side + drop set, 7.5 kg, 3-0-1-1, S1–3: 1, S4: 0, 60s)
   - *(Added in V6.4)* `ex_sat_cable_lat` Cable Lateral Raise (standard, single arm, lowest pulley) (3×20 each side, 7.5 kg, 3-0-1-1, RIR 1, 40s, drop -25% on S3, **P2**)
   - `ex_40` Barbell or EZ Bar Curl (4×10, 22.5 kg, 3-0-1-1, S1–2: 2, S3–4: 1, 90s)
   - `ex_42` Dips (forward lean) (4×12, BW, 3-1-1-0, RIR 1, 120s) — **untouched**
   - `ex_46` Reverse Pec Deck Fly (3×15, 17.5 kg, 2-0-1-2, RIR 1, 60s)
3. **Muscle Load whole-set counting (Section 1 #9 & 9.3)**: Whole sets count each exercise's `workingSets.size` toward its primary muscle(s) so planned weekly counts are integers and align cleanly with Section 9.3:
   - **Lateral delts (`side-delts`)**: Mon `4` (DB Lateral) + Thu `3` (Leaning Cable Lateral) + Sat `4` (Leaning Cable Lateral) + Sat `3` (Cable Lateral, NEW) = **14 sets**.
   - **Rear delts (`rear-delts`)**: Mon `3` (Cable Reverse Fly) + Mon `2` (Face Pull) + Fri `4` (Face Pull) + Sat `3` (Reverse Pec Deck) = **12 sets**.
   - **Upper chest (`chest` upper subset)**: Mon `4` (Incline BB) + `3` (Incline DB) + `3` (Incline DB Fly) + Thu `3` (Incline DB Fly) = **13 sets**.
   - **Abs (`abs`)**: Mon `3` (Hanging Knee Raise) + Wed `12` (Cable Crunch 3 + HLR 3 + Rev Crunch 3 + Ab Wheel 3) + Fri `9` (Rev Crunch 3 + Heel Tap 3 + Plank 3) + Sat `9` (Flat Bench Leg Raise 3 + Weighted Crunch 3 + Plank 3) = **33 sets** (Heel Tap counted under `abs` core block as well as `obliques` so Abs matches the plan's 33/wk).
   - **Legs**: Wed Squat `4` + RDL `3` + Leg Press `3` + Lying Leg Curl `4` + Standing Calf Raise `5` (14 thigh + 5 calves; **19 total leg sets** or 14 non-calf; with Saturday optional add-on: +3 Leg Press + 3 Lying Leg Curl = **20 thigh / 25 total**).
4. **Investigation of "Workouts 167 • 27 on phone" & "0 Day Streak" (Section 1 #5)**:
   - `167` came from `estimatedHistoricalSessions = ((tillDateDayNumber / 7.0) * 5.2).toInt()` added to `phoneWorkouts`, mixing an estimate with actual phone telemetry. Fixed to show **actual logged phone workouts** as primary, with estimated pre-app sessions clearly labeled separately (`~est. pre-app`).
   - `0 Day Streak` & red 12-week heatmap occurred because every past training day without `sets_<date>` was classified as `MISSED` (red) rather than `UNLOGGED`, immediately resetting the streak to `0` on the first gap before app install or unlogged day. Now `UNLOGGED` is grey-hatched, excluded from silent `MISSED` adherence until resolved, and streak counts consecutive scheduled training days completed (skipping Sundays and deload days without breaking the streak).
5. **Deload anchor & phases**: `deloadAnchor` defaults to **Monday `2026-12-21`**. Every 6th week from anchor (`anchor + 42*N days`) is deload: `2026-12-21..27`, `2027-02-01..07`, `2027-03-15..21`, `2027-04-26..05-02`. Heavy phase (`4×6` compounds) runs `2026-12-28..2027-01-31`. Phase 4 volume (`4×8–10`) runs `2027-02-08..2027-03-14`.
6. **Pull-up / Chin-up deload default**: Defaults to `"reps_cut"` (~40% rep reduction: `6–8 → 4`, stop 3+ RIR, no AMRAP), selectable in Settings (`reps_cut`, `set_cut`, `assistance`).
7. **Google Drive Backup (`drive.appdata`)**: Because this repo has no Google Cloud OAuth Client ID committed (and must never hard-code secrets), we implement the full `DriveBackupManager` + `DriveBackupWorker` architecture using standard `AuthorizationClient` / Drive v3 REST API (`drive.appdata` scope) with token-expiry (`invalid_grant`) detection, offline queue retry, and full setup instructions in `docs/DRIVE_SETUP.md`. No OAuth secrets are committed.
8. **Check-in dates**: Updated globally to `2027-01-10`, `2027-02-14`, `2027-03-14`.
9. **Local timezone & week start**: All date computations use local device timezone (`Asia/Kolkata` recommended) and `DayOfWeek.MONDAY` as week start. Storage uses ISO-8601 `YYYY-MM-DD` and 24-hour `HH:mm`.
10. **Storage compatibility**: Existing `SharedPreferences` keys (`suraj_routine_prefs`) and Web `localStorage` (`suraj_gym_storage_v3`) remain the backing store, wrapped by a versioned `schemaVersion = 2` canonical backup/restore schema (`data.json` + `manifest.json` + `photos/` inside `.zip`) with automatic V1 → V2 migration and pre-migration auto-backup. This avoids risking data loss from a disruptive SQLite rewrite while meeting every UUID, backup, merge/replace, and round-trip requirement.
11. **Zero new large third-party dependencies**: No Play Services Auth SDK or WorkManager dependency added blindly without Maven/offline check — instead, let's check Gradle cache / offline availability first; pure Android `AlarmManager`, `HttpURLConnection` (for Drive REST v3 once OAuth token is provided), `java.util.zip`, and `java.security.MessageDigest` (SHA-256) keep builds fast, zero-bloat, and 100% deterministic.

