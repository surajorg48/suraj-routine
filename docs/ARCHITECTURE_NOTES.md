# Architecture Notes — Suraj Routine (V6.3 → V6.4)

*Written during Phase A inspection before modifying source code.*

## 1. Dual Stack Overview
- **Native Android App (`android/`)**: Kotlin + Jetpack Compose + Material 3, `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`. Package: `com.suraj.routine`.
  - Dependencies currently installed: `core-ktx`, `lifecycle-runtime-ktx`, `lifecycle-viewmodel-compose`, `activity-compose`, Compose BOM `2024.10.00`, `material3`, `material-icons-extended`, `kotlinx-serialization-json:1.7.3`, `junit:4.13.2`.
  - **No Room / SQLite / WorkManager / Play Services Auth yet** — persistence uses `SharedPreferences` (`suraj_routine_prefs`) + files under `context.filesDir`.
  - Note on version mismatch bug: `android/app/build.gradle.kts` had `versionName = "6.2"` (`versionCode = 2`), while `AppHeader.kt` showed `"V6.3"`, and several screen strings still referenced `V6.2`.
- **Web PWA (`./`)**: Single-page vanilla HTML/CSS/JS app (`index.html`, `styles.css`, `app.js`, `routineData.js`, `body_paths.js`, `sw.js`), deployed on Vercel.
  - Service Worker (`sw.js`): network-first auto-updating cache (`suraj-routine-cache-v18`).
  - Browser-only APK download button serves `SurajRoutine-v6.3.apk` (updated to `SurajRoutine-v6.4.apk`).

## 2. Plan & Data Storage Layers
- **Plan Definition (Single Source of Truth)**:
  - Android: `android/app/src/main/res/raw/routine_data.json` (loaded via `kotlinx.serialization` into `RoutineDatabase` in `data/Models.kt`).
  - Web: `routineData.js` (generated directly from `routine_data.json` so both stay byte-identical).
  - Body SVG regions: `android/app/src/main/res/raw/body_paths.json` and `body_paths.js`.
- **User Sessions, Sets & Logs**:
  - Android (`SharedPreferences` `"suraj_routine_prefs"` in `data/RoutineRepository.kt`):
    - Completed sets per date: `sets_<YYYY-MM-DD>` (StringSet of `${dayId}_${exerciseId}_${setIndex}`)
    - Custom weight/reps/RIR per set: `set_val_<date>_<dayId>_<exerciseId>_<setIndex>_{w,r,rir}`
    - Recorded dates index: `recorded_workout_dates` (StringSet)
    - Gym session times: `gym_in_<date>`, `gym_in_millis_<date>`, `gym_out_<date>`, `gym_duration_min_<date>`, `gym_session_done_<date>`
    - Protein: `protein_<date>`
    - Mobility: `mobility_<date>`
    - Cardio: `cardio_done_<date>`
    - Daily habits: `habits_<date>` (JSON string)
    - Weekly logs: `week_log_<w>_*`
    - Weigh-ins: `weekly_weighins_json` (JSON array)
    - Photo check-ins: `photo_checkins_json` (JSON array)
    - Custom protein sources: `custom_protein_sources_json`
    - Custom sounds metadata: `custom_sounds_json` (files in `filesDir/custom_sounds/`)
    - Custom app icon photo: `filesDir/custom_icon.png` (managed by `AppIconManager.kt`)
  - Web (`localStorage` key `"suraj_gym_storage_v3"`): JSON object with `checkedSetsByDate`, `customSetsByDate`, `gymSessions`, `weeklyLogs`, `proteinByDate`, `mobilityByDate`, `cardioDoneByDate`, `dailyHabitsByDate`, `weighIns`, `photoCheckIns`, `customSoundsMeta`, `customProteinSources`, `settings`.

## 3. Notifications & Lockscreen Tracker
- **Rest Timer Foreground Service (`service/RestTimerService.kt`)**:
  - Foreground service (`mediaPlayback`) with `WakeLock`, ongoing chronometer notification (`TIMER_CHANNEL_ID`), completion high-importance notification (`COMPLETION_CHANNEL_ID`), warning sound (`countdown_warning.mp3`), and chime (`timer_chime.wav`).
  - Actions via `service/TimerActionReceiver.kt`: Pause/Resume, +30s, Stop.
  - Lockscreen active workout card channel: `WORKOUT_CARD_CHANNEL_ID` managed by `TimerManager.kt`.
- **Daily Scheduled Offline Reminders (`service/ReminderScheduler.kt` & `service/ReminderAlarmReceiver.kt`)**:
  - Uses `AlarmManager` (`setExactAndAllowWhileIdle` with `setAndAllowWhileIdle` fallback) + `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `TIME_SET` / `TIMEZONE_CHANGED`.
  - Channel: `DAILY_REMINDER_CHANNEL_ID`.
  - Currently had 8 fixed slots capped at 6/day, no per-notification time editor for all rows, no deep links, no water smart reminders.

## 4. Existing Backup & Cloud Sync
- **Android**:
  - Local export/import: `exportBackupJson()` / `importBackupJson()` dumps raw `SharedPreferences` keys as JSON (`app: "SurajRoutineV62"`). Missing `manifest.json`, SHA-256 checksum, photo files (ZIP), preview/merge/replace, schema versioning, and automatic rolling local backups.
  - Drive SAF export: `linkCloudDriveUri()` / `syncToCloudDriveNow()` / `checkAndRestoreFromCloudDrive()` writes a single JSON file to a user-picked SAF URI. No Drive REST API `drive.appdata` OAuth flow yet.
- **Web**:
  - Local JSON export/import (`suraj-v63-backup-<date>.json`).
  - Optional GitHub Gist auto-sync (`syncToCloudGist`).

## 5. Bugs Confirmed During Inspection (Section 1)
1. **Version string drift**: `build.gradle.kts` (`6.2`), `AppHeader.kt` (`V6.3`), `exportBackupJson()` (`SurajRoutineV62`), `MuscleEngine.kt` comments (`V6.2`).
2. **Progress % interpolation & wrong "was X% on date"**: `getAggregateStats()` computed `dynamicOverallPct = baselineOverall + round(weeks * 1.5)` without marking it estimated, and `ProgressScreen` hardcoded `"was 50% Nov 15"` instead of nearest measured point (`Nov 15: 44%`, `Dec 13: 50%`).
3. **Adherence inconsistency**: `getMonthMetrics()` included missed/partial inconsistently, and `Stats` vs `Calendar` mixed denominators.
4. **No `UNLOGGED` state**: `getDayCalendarStatus()` marked every past training day with 0 sets as `MISSED`, never distinguishing unlogged days from confirmed missed days.
5. **Streak & "Workouts 167" confusion**: `estimatedHistoricalSessions` fabricated `((dayNumber / 7) * 5.2)` (`167`) alongside `phoneWorkouts`. Streak logic broke on past `UNLOGGED`/deload days.
6. **Weekday / deload banner bug**: `SettingsScreen` & some badges used `LocalDate.now()` instead of `selectedDate`; deload anchor was old `2026-06-22` (hitting Week 30 = Jan 11–17) instead of `2026-12-21` (next Feb 1–7, Mar 15–21).
7. **Warm-up chips cluttered**: `warmupTimers` labels already contained `(90s then 2m before work set)` AND the UI appended `(${wu.restSeconds}s)` again.
8. **Plan list truncation**: `SplitScreen.kt` used `maxLines = 1`.
9. **Muscle Load fractional sets**: `MuscleEngine.kt` used fractional weights (`0.4f`, `0.5f`, `0.7f`) and mapped `heel tap` to `obliques: 1.0f, abs: 0.4f`, producing `16.2` / non-integer sets instead of whole planned vs done sets (`abs = 33/wk`). Also missing `"close grip bench press"` mapping.
10. **Protein target**: Hardcoded `130g` in `HomeScreen`, `NutritionScreen`, and `app.js` instead of `140 g` (range `135–145 g`).
11. **Keep Screen Awake**: Enabled globally while app is open instead of only while a workout is active.

## 6. V6.4 AWS Cloud Architecture (Replaces Google Drive)
- **Hosting:** AWS Amplify Hosting (`ap-south-1`, app `d3gh9cnja15i1d`, default `*.amplifyapp.com` domain). Vercel (`vercel.json`) continues serving the lightweight offline-first PWA (`--no-aws-bundle`).
- **Backend (`amplify/` Gen 2 TypeScript):**
  - **Auth:** Cognito User Pool (`allowAdminCreateUserOnly = true`, plain username + password, no email required, `admin_only` recovery, 12+ char password, optional TOTP MFA, **3,650-day / 10-year refresh token**), Identity Pool (`allowUnauthenticatedIdentities = false`).
  - **Data:** AppSync + DynamoDB `SyncRecord` (`PAY_PER_REQUEST`, owner-only `userPool`, GSI `listSyncRecordsByTypeAndUpdatedAt`).
  - **Storage:** Private S3 bucket (`BLOCK_ALL`, owner-only `photos/{entity_id}/*` & `snapshots/{entity_id}/*`, `AbortIncompleteMultipartUploads7d`).
  - **Functions:** `snapshot-builder` (daily `03:00 IST`, arm64, 256 MB, 14-day logs) & `integrity-check` (weekly Sunday `03:30 IST`).
  - **Alarms:** `OpsStack` (`suraj-routine-alarms` SNS + Lambda error alarms + AppSync 4XX alarm).
- **Dual First-Class Clients (One Shared `SyncRecord` v2 Format):**
  - **Web PWA:** `syncCore.js` + `awsClient.js` (bundled `aws-amplify@6.22.3` via `esbuild`) + `pwaCloudSync.js` + automatic `sw.js` cache-name & `/version.json` generation.
  - **Native Android:** `SyncModels.kt` + `CloudSyncManager.kt` (`com.amplifyframework:2.27.4`) + `CloudSyncWorker.kt` (`WorkManager`) + `CloudSettingsCard.kt`.
- **APK Distribution & Signed Updates:**
  - Dedicated public-read `/apk/*` S3 bucket (`suraj-routine-apk-6792eecb`) + GitHub Actions `.github/workflows/build-apk.yml` (GitHub OIDC `suraj-routine-gh-apk-publisher`, zero static keys) + `AppUpdater.kt` (ECDSA P-256 `SHA256withECDSA` manifest verification, SHA-256 APK check, `FileProvider` + `REQUEST_INSTALL_PACKAGES`).
  - Google Drive (`docs/DRIVE_SETUP.md`, `DriveBackupManager.kt`) removed completely. Local `.zip`/`.json` export remains under **Settings → Advanced**.

