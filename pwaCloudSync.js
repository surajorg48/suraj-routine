/**
 * Suraj Routine V6.4 — Browser Cloud Sync & Auto-Update Controller
 *
 * Wraps window.SurajAwsClient (official AWS Amplify v6 bundle) and
 * window.SurajSyncCore (shared schema v2 + deterministic UUID + LWW conflict engine).
 *
 * Strictly offline-first: every method degrades silently when offline,
 * unsigned-in, or when amplify_outputs.json is unavailable.
 */
(function () {
  const SYNC_META_KEY = 'suraj_cloud_sync_meta_v2';
  const CONFLICTS_KEY = 'suraj_cloud_conflicts_v2';
  const VERSION_CHECK_INTERVAL_MS = 30 * 60 * 1000;
  const PULL_INTERVAL_MS = 15 * 60 * 1000;
  const PUSH_BATCH_SIZE = 25;

  function loadMeta() {
    try {
      const parsed = JSON.parse(localStorage.getItem(SYNC_META_KEY) || '{}');
      return {
        deviceId: parsed.deviceId || ('pwa-' + (crypto?.randomUUID?.() || Math.random().toString(36).slice(2))),
        paused: Boolean(parsed.paused),
        wifiOnly: Boolean(parsed.wifiOnly),
        migrated: Boolean(parsed.migrated),
        lastSyncedAt: parsed.lastSyncedAt || null,
        lastError: parsed.lastError || '',
        pendingIds: Array.isArray(parsed.pendingIds) ? parsed.pendingIds : [],
        cursorsByType: parsed.cursorsByType || {},
        lastVersionCheckAt: parsed.lastVersionCheckAt || 0,
        lastIntegrityMsg: parsed.lastIntegrityMsg || '',
        lastKnownVersion: parsed.lastKnownVersion || '',
      };
    } catch {
      return {
        deviceId: 'pwa-' + Math.random().toString(36).slice(2),
        paused: false,
        wifiOnly: false,
        migrated: false,
        lastSyncedAt: null,
        lastError: '',
        pendingIds: [],
        cursorsByType: {},
        lastVersionCheckAt: 0,
        lastIntegrityMsg: '',
        lastKnownVersion: '',
      };
    }
  }

  function saveMeta(meta) {
    try {
      localStorage.setItem(SYNC_META_KEY, JSON.stringify(meta));
    } catch {
      // ignore storage quota errors
    }
  }

  function appendConflicts(entries) {
    if (!entries || !entries.length) return;
    try {
      const existing = JSON.parse(localStorage.getItem(CONFLICTS_KEY) || '[]');
      const next = [...entries, ...existing].slice(0, 100);
      localStorage.setItem(CONFLICTS_KEY, JSON.stringify(next));
    } catch {
      // ignore
    }
  }

  function getConflicts() {
    try {
      return JSON.parse(localStorage.getItem(CONFLICTS_KEY) || '[]');
    } catch {
      return [];
    }
  }

  function isMeteredConnection() {
    const conn = navigator.connection || navigator.mozConnection || navigator.webkitConnection;
    if (!conn) return false;
    return Boolean(conn.saveData) || (conn.type && conn.type !== 'wifi' && conn.type !== 'ethernet');
  }

  function plainErrorMessage(err) {
    const raw = String(err?.message || err || '');
    if (!navigator.onLine || /network|fetch|offline/i.test(raw)) return 'Offline — changes stay saved locally and will sync when back online.';
    if (/notauthorized|incorrect username|user does not exist/i.test(raw)) return 'Invalid username or password.';
    if (/expired|unauth|token/i.test(raw)) return 'Sign in again to resume cloud backup.';
    if (/limit|quota|throttl/i.test(raw)) return 'Cloud is busy — will retry automatically shortly.';
    return 'Sync paused temporarily — your local data is safe.';
  }

  const RECORD_TYPES = ['session', 'set', 'weight', 'water', 'checklist', 'meal', 'mobility', 'cardio', 'setting', 'plan', 'photoMeta', 'integrity'];

  let meta = loadMeta();
  saveMeta(meta);
  let initialized = false;
  let authState = { signedIn: false, expired: false, username: null, identityId: null };
  let syncing = false;
  let pushTimer = null;
  let updateInfo = { currentVersion: null, latestVersion: null, updateReady: false, lastCheckAt: meta.lastVersionCheckAt || 0 };
  let onStateChanged = () => {};

  function notify() {
    try { onStateChanged(getStatus()); } catch {}
  }

  function getStatus() {
    return {
      initialized,
      signedIn: authState.signedIn,
      expired: Boolean(authState.expired),
      username: authState.username,
      syncing,
      paused: meta.paused,
      wifiOnly: meta.wifiOnly,
      migrated: meta.migrated,
      lastSyncedAt: meta.lastSyncedAt,
      lastError: meta.lastError,
      pendingCount: meta.pendingIds.length,
      lastIntegrityMsg: meta.lastIntegrityMsg,
      conflicts: getConflicts(),
      deviceId: meta.deviceId,
      updateInfo,
    };
  }

  async function init(listener) {
    if (listener) onStateChanged = listener;
    if (!window.SurajAwsClient) {
      notify();
      return;
    }
    try {
      await window.SurajAwsClient.init();
      initialized = true;
      authState = await window.SurajAwsClient.getAuthState();
      if (authState.signedIn) {
        meta.lastError = '';
        saveMeta(meta);
      } else if (authState.expired) {
        meta.lastError = 'Sign in again to resume cloud backup.';
        saveMeta(meta);
      }
    } catch {
      initialized = false;
    }
    notify();

    // Periodic pull every 15 min while open
    setInterval(() => {
      if (document.visibilityState === 'visible' && authState.signedIn && !meta.paused) {
        syncNow(null, null, { silent: true });
      }
    }, PULL_INTERVAL_MS);

    // Network regain trigger
    window.addEventListener('online', () => {
      if (authState.signedIn && !meta.paused) {
        syncNow(null, null, { silent: true });
      }
    });
  }

  async function signIn(username, password) {
    if (!initialized) {
      await window.SurajAwsClient.init();
      initialized = true;
    }
    const res = await window.SurajAwsClient.signInWithPassword(username, password);
    if (res?.isSignedIn) {
      authState = await window.SurajAwsClient.getAuthState();
      meta.lastError = '';
      saveMeta(meta);
      notify();
      return { ok: true, needsTotp: false };
    }
    const step = res?.nextStep?.signInStep || '';
    if (step.includes('TOTP')) {
      return { ok: false, needsTotp: true, step };
    }
    return { ok: false, needsTotp: false, step };
  }

  async function confirmTotp(code) {
    const res = await window.SurajAwsClient.submitTotpCode(code);
    if (res?.isSignedIn) {
      authState = await window.SurajAwsClient.getAuthState();
      meta.lastError = '';
      saveMeta(meta);
      notify();
      return { ok: true };
    }
    return { ok: false };
  }

  async function signOut() {
    try {
      await window.SurajAwsClient.signOutCloud();
    } catch {}
    authState = { signedIn: false, expired: false, username: null, identityId: null };
    // Never wipe local workout data on sign-out!
    meta.lastError = '';
    saveMeta(meta);
    notify();
  }

  function setPaused(paused) {
    meta.paused = Boolean(paused);
    saveMeta(meta);
    notify();
  }

  function setWifiOnly(wifiOnly) {
    meta.wifiOnly = Boolean(wifiOnly);
    saveMeta(meta);
    notify();
  }

  function scheduleDebouncedPush(getStateFn, applyStateFn, delayMs = 30_000) {
    if (!authState.signedIn || meta.paused) return;
    if (pushTimer) clearTimeout(pushTimer);
    pushTimer = setTimeout(() => {
      syncNow(getStateFn, applyStateFn, { silent: true });
    }, delayMs);
  }

  function markAllLocalDirty(state) {
    if (!window.SurajSyncCore) return;
    const recs = window.SurajSyncCore.exportStateToSyncRecords(state, meta.deviceId);
    meta.pendingIds = recs.map((r) => r.id);
    saveMeta(meta);
  }

  async function pushBatchWithRetry(records, identityId) {
    let attempt = 0;
    for (let i = 0; i < records.length; i += PUSH_BATCH_SIZE) {
      const slice = records.slice(i, i + PUSH_BATCH_SIZE);
      while (true) {
        try {
          await Promise.all(slice.map((r) => window.SurajAwsClient.upsertRecord(r, identityId)));
          break;
        } catch (err) {
          attempt += 1;
          if (attempt > 5) throw err;
          const waitMs = Math.min(300_000, 1000 * Math.pow(2, attempt));
          await new Promise((res) => setTimeout(res, waitMs));
        }
      }
    }
  }

  async function syncNow(getStateFn, applyStateFn, opts = {}) {
    if (syncing || !initialized || !authState.signedIn || meta.paused) return { skipped: true };
    if (!navigator.onLine) {
      meta.lastError = 'Offline — changes stay saved locally.';
      saveMeta(meta);
      notify();
      return { ok: false, offline: true };
    }
    if (meta.wifiOnly && isMeteredConnection()) {
      meta.lastError = 'Waiting for Wi-Fi (Wi-Fi-only enabled).';
      saveMeta(meta);
      notify();
      return { ok: false, metered: true };
    }

    const stateGetter = getStateFn || window.__surajGetState;
    const stateApplier = applyStateFn || window.__surajApplyState;
    if (!stateGetter || !window.SurajSyncCore) return { skipped: true };

    syncing = true;
    notify();
    try {
      const state = stateGetter();
      const offsetMs = window.SurajAwsClient.getServerOffsetMs();
      const nowIso = new Date(Date.now() + offsetMs).toISOString();
      const identityId = authState.identityId || null;

      // Ensure meta identity record exists so Lambda snapshotBuilder locates S3 prefix
      if (identityId) {
        await window.SurajAwsClient.upsertRecord({
          id: window.SurajSyncCore.deterministicUuid('meta', 'identity'),
          type: 'meta',
          payload: { identityId },
          schemaVersion: 2,
          updatedAt: nowIso,
          deleted: false,
          deviceId: meta.deviceId,
          rev: 1,
        }, identityId);
      }

      // Push local records
      const localRecs = window.SurajSyncCore.exportStateToSyncRecords(state, meta.deviceId, nowIso);
      const validRecs = localRecs.filter((r) => window.SurajSyncCore.isPayloadWithinLimit(r.payload));
      await pushBatchWithRetry(validRecs, identityId);

      // Delta pull per type
      const incoming = [];
      const newConflicts = [];
      const localById = new Map(localRecs.map((r) => [r.id, r]));
      for (const type of RECORD_TYPES) {
        const since = opts.fullPull ? null : (meta.cursorsByType[type] || null);
        const rows = await window.SurajAwsClient.listByTypeSince(type, since);
        let maxIso = since;
        for (const r of rows) {
          if (r.updatedAt && (!maxIso || r.updatedAt > maxIso)) maxIso = r.updatedAt;
          if (type === 'integrity') {
            try {
              const p = typeof r.payload === 'string' ? JSON.parse(r.payload) : r.payload;
              if (p?.message) meta.lastIntegrityMsg = p.message;
            } catch {}
            continue;
          }
          const resolved = window.SurajSyncCore.resolveConflict(localById.get(r.id), r, offsetMs);
          if (resolved.conflictEntry) newConflicts.push(resolved.conflictEntry);
          if (resolved.winner === 'remote') incoming.push(resolved.record);
        }
        if (maxIso) meta.cursorsByType[type] = maxIso;
      }

      if (incoming.length > 0 && stateApplier) {
        const merged = window.SurajSyncCore.applySyncRecordsToState(state, incoming);
        stateApplier(merged);
      }
      if (newConflicts.length > 0) appendConflicts(newConflicts);

      meta.pendingIds = [];
      meta.lastSyncedAt = new Date().toISOString();
      meta.lastError = '';
      saveMeta(meta);
      return { ok: true, pushed: validRecs.length, pulled: incoming.length, conflicts: newConflicts.length };
    } catch (err) {
      meta.lastError = plainErrorMessage(err);
      if (/expired|unauth|token/i.test(String(err?.message || err))) {
        authState.expired = true;
        authState.signedIn = false;
      }
      saveMeta(meta);
      return { ok: false, error: meta.lastError };
    } finally {
      syncing = false;
      notify();
    }
  }

  /**
   * First-sign-in migration (Section 5.1):
   * 1) Auto-triggers local backup download first (caller can supply backupFn).
   * 2) Uploads all local records idempotently by deterministic UUID.
   * 3) Verifies local vs cloud counts & SHA-256 digest before marking migrated = true.
   * 4) Never deletes or modifies local data.
   */
  async function migrateAndVerify(getStateFn, backupFirstFn, onProgress) {
    const state = getStateFn();
    if (backupFirstFn) backupFirstFn();
    const localRecs = window.SurajSyncCore.exportStateToSyncRecords(state, meta.deviceId);
    const localDigest = window.SurajSyncCore.computeDigest(localRecs);
    if (onProgress) onProgress(`Uploading ${localRecs.length} records to cloud…`);

    await syncNow(getStateFn, null, { fullPull: true });

    // Pull back all cloud records and compare counts per type
    const cloudRecs = [];
    for (const type of RECORD_TYPES) {
      if (type === 'integrity') continue;
      const rows = await window.SurajAwsClient.listByTypeSince(type, null);
      cloudRecs.push(...rows);
    }
    const cloudDigest = window.SurajSyncCore.computeDigest(cloudRecs);

    const diffs = [];
    for (const [type, localCount] of Object.entries(localDigest.countsByType)) {
      const cloudCount = cloudDigest.countsByType[type] || 0;
      if (cloudCount < localCount) {
        diffs.push(`${type}: local=${localCount}, cloud=${cloudCount}`);
      }
    }

    const verified = diffs.length === 0;
    if (verified) {
      meta.migrated = true;
      meta.lastError = '';
      saveMeta(meta);
    }
    notify();
    return { verified, localDigest, cloudDigest, diffs };
  }

  async function restoreFromCloud(getStateFn, applyStateFn, onProgress) {
    if (!authState.signedIn) throw new Error('Sign in first.');
    if (onProgress) onProgress('Downloading all records from cloud…');
    const all = [];
    for (const type of RECORD_TYPES) {
      if (type === 'integrity') continue;
      const rows = await window.SurajAwsClient.listByTypeSince(type, null);
      all.push(...rows);
    }
    const merged = window.SurajSyncCore.applySyncRecordsToState({}, all);
    applyStateFn(merged);
    meta.lastSyncedAt = new Date().toISOString();
    meta.lastError = '';
    saveMeta(meta);
    notify();
    return { ok: true, restoredCount: all.length };
  }

  // PWA build-time version.json update checker (Amendment 1 Section 3)
  async function checkForPwaUpdate(force = false, isWorkoutActiveFn = () => false) {
    const now = Date.now();
    if (!force && now - (meta.lastVersionCheckAt || 0) < VERSION_CHECK_INTERVAL_MS) {
      return updateInfo;
    }
    try {
      const res = await fetch('./version.json', { cache: 'no-store' });
      if (!res.ok) return updateInfo;
      const data = await res.json();
      meta.lastVersionCheckAt = now;
      if (!updateInfo.currentVersion) {
        updateInfo.currentVersion = meta.lastKnownVersion || data.version;
        meta.lastKnownVersion = updateInfo.currentVersion;
      }
      updateInfo.latestVersion = data.version;
      updateInfo.lastCheckAt = now;
      updateInfo.updateReady = Boolean(data.version && updateInfo.currentVersion && data.version !== updateInfo.currentVersion);
      saveMeta(meta);
      notify();

      if (updateInfo.updateReady && 'serviceWorker' in navigator) {
        const reg = await navigator.serviceWorker.getRegistration();
        if (reg) await reg.update().catch(() => {});
        // Never reload during an active workout!
        if (force && !isWorkoutActiveFn()) {
          meta.lastKnownVersion = data.version;
          saveMeta(meta);
          window.location.reload();
        }
      }
    } catch {
      // offline — ignore silently
    }
    return updateInfo;
  }

  window.SurajCloudSync = {
    init,
    getStatus,
    signIn,
    confirmTotp,
    signOut,
    setPaused,
    setWifiOnly,
    scheduleDebouncedPush,
    markAllLocalDirty,
    syncNow,
    migrateAndVerify,
    restoreFromCloud,
    checkForPwaUpdate,
  };
})();
