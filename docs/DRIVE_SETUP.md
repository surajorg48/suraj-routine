# Google Drive Backup Setup (`drive.appdata`)

Suraj Routine uses the **least-privilege `drive.appdata` scope** (hidden app-only folder inside Google Drive). Your backups are never visible alongside normal Drive files and the app cannot read any other Drive files.

## Step 1: Google Cloud Console Project
1. Go to https://console.cloud.google.com/ and create a project (e.g. `Suraj Routine Backup`).
2. Navigate to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.

## Step 2: OAuth Consent Screen (CRITICAL — Avoid 7-Day Token Expiry)
1. Go to **APIs & Services → OAuth consent screen**.
2. Choose **External** (personal Gmail). Fill in App Name (`Suraj Routine`) and your own support email.
3. Under **Scopes**, add ONLY:
   `https://www.googleapis.com/auth/drive.appdata`
4. Add your personal Google account as a Test User while testing.
5. **Pitfall:** While the publishing status is **"Testing"**, Google expires refresh tokens after **7 days**, causing silent backup failure (`invalid_grant`).
   - Fix: Click **Publish App** to move to **"In production"** (personal unverified use is allowed for your own account; no Google verification review needed just for you when keeping the `drive.appdata` scope).
   - If a token ever expires anyway, the app detects HTTP `401` / `invalid_grant` and displays **"Reconnect Drive"**.

## Step 3: OAuth 2.0 Android Client ID
1. Go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**.
2. Application type: **Android**.
3. Package name: `com.suraj.routine`
4. SHA-1 certificate fingerprint: run from your machine:
   ```cmd
   keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
   (Use your release keystore SHA-1 when publishing a signed release APK.)

## Step 4: Connect in the App
- Open **Settings → Google Drive Backup (`drive.appdata`) → Connect Google Drive**.
- No secrets or client secrets are hard-coded inside the app or committed to git.
- You can also always use the **SAF File Picker Export** fallback (*"Save to any folder / Drive via Files"*) with zero OAuth setup.
- Backups are named `backup-YYYYMMDD-HHmm.zip` (`data.json` + `manifest.json` + `photos/`), keeping the **latest 30** automatically on Drive and **latest 14** locally on device.

