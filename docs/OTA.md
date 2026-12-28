# Updates & Release Pipeline (OTA + Signed APK) — Suraj Routine (V6.4)

Per **Amendment 1**, updates are tailored to each client:

## 1. Web PWA Auto-Update (`sw.js` + `/version.json`)
- On every Amplify build, `scripts/build-static.mjs` automatically generates:
  - A unique Service Worker cache name (`suraj-routine-cache-<version>-<commit>`) inside `dist/sw.js` — no manual cache-bump edits ever needed.
  - `/version.json` (`{ version, cacheName, commit, builtAt }`), served with `Cache-Control: public, max-age=0, must-revalidate`.
- The PWA checks `/version.json` on launch, on resume (at most every 30 min), and via **Settings → About & Updates → Check for updates**.
- **Workout safety:** Reloads are deferred whenever a workout session is active (`window.__surajIsWorkoutActive()`).

## 2. Native Android Signed APK Updater (`AppUpdater.kt`)
- Native Kotlin/Compose code is compiled AOT, so Android updates ship as signed APKs from a dedicated public-read S3 prefix (`https://<apk-bucket>.s3.ap-south-1.amazonaws.com/apk/`). The private user-data S3 bucket stays `BLOCK_ALL`.
- GitHub Actions workflow (`.github/workflows/build-apk.yml`) runs on push to `main` touching `android/**`, on tags `native-v*`, or manually (`workflow_dispatch`).
  - Uses **GitHub OIDC** to assume `suraj-routine-gh-apk-publisher` (zero long-lived AWS access keys).
  - Sets `versionCode = 100 + github.run_number` so every build is strictly higher than the legacy `versionCode = 4`.
  - Signs the APK with the **release keystore** stored in GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).
  - Computes `sha256` and signs `/apk/latest.json` using **ECDSA P-256 (`SHA256withECDSA`)** (`OTA_MANIFEST_PRIVATE_KEY` secret; public key embedded in `AppUpdater.kt`). Works natively on all Android API 26+.
  - Publishes `latest.json` **last** (impossible to point to an un-uploaded APK) and retains the **last 5 APKs**.
- On the phone: checks on launch, on resume (at most every 6 h), and via **Settings → About & Updates**. Rejects unsigned, wrongly signed, tampered (`sha256` mismatch), or older/equal `versionCode` manifests. Never prompts during an active workout or rest timer.

## 3. Play Protect / "Install unknown apps" Warning
Because this app is installed directly rather than from Google Play:
- The first time you install an update from inside the app, Android opens **Install unknown apps** — toggle **Allow from this source** for Suraj Routine, then tap **Install** again.
- Google Play Protect may display *"Unrecognized app / Install anyway"* on sideloaded builds; verify the release certificate SHA-256 matches your release keystore and tap **Install anyway**.
- Silent background installs are not possible without root — the final Install tap is always yours.

## 4. Key Backup & Rotation (CRITICAL)
Your release keystore and ECDSA manifest signing key live in:
- Local offline folder (outside git): `C:\Users\Admin\.suraj-routine-keys\`
- GitHub repository Secrets (encrypted)

> **Back up `C:\Users\Admin\.suraj-routine-keys\` in a password manager or encrypted drive right away.** If you lose `suraj-routine-release.jks`, Android will refuse future updates over the installed app and you would have to uninstall/reinstall (which wipes local data unless synced to AWS first).

### One-Time Switch From Debug Key → Release Key
The previous `SurajRoutine-v6.4.apk` and `SurajRoutine-v6.4-aws-debug.apk` were signed with the **Android Debug** certificate (`CN=Android Debug`, SHA-256 `366aa48c0c3446f35c5993f02fd7728d337f83d9a98b0d0d312c63e91aeaf753`).
1. Install `SurajRoutine-v6.4-aws-debug.apk` **over** your existing app (keeps 100% of data).
2. Create your Cognito user (`docs/AWS_SETUP.md`), sign in under **Settings → Cloud Sync & Backup**, and tap **Upload Existing Data & Verify**.
3. Uninstall the Debug-signed app, install the first **release-signed APK** from the S3 `/apk/` URL, sign in, and restore everything from AWS cleanly. From that point onward, every release installs directly over the previous release with zero data loss.

## 5. Rollback
To roll back an APK release, point `/apk/latest.json` to one of the 5 retained previous APKs under `apk/`, re-sign with `OTA_MANIFEST_PRIVATE_KEY`, and upload `latest.json`.
To roll back a PWA release, run `git revert HEAD --no-edit && git push origin main`.

