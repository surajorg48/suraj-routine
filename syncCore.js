/**
 * Suraj Routine V6.4 — Shared Sync Core (browser + Node compatible)
 *
 * Implements the canonical SyncRecord schema (schemaVersion = 2),
 * deterministic UUID derivation (matches Kotlin SyncModels.kt byte-for-byte),
 * conflict resolution with audit log, clock-skew guard, and migration hash check.
 *
 * Pure logic only — zero DOM dependencies, zero network required.
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) {
    module.exports = factory();
  } else {
    root.SurajSyncCore = factory();
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  const SCHEMA_VERSION = 2;
  const NAMESPACE = 'suraj-routine:v2';
  const MAX_PAYLOAD_BYTES = 300 * 1024;
  const MAX_FUTURE_SKEW_MS = 5 * 60 * 1000;

  // Compact pure-JS SHA-256 (works synchronously in both browser & Node without WebCrypto async)
  function sha256Hex(asciiStr) {
    const utf8 = unescape(encodeURIComponent(String(asciiStr)));
    const words = [];
    for (let i = 0; i < utf8.length; i++) {
      words[i >> 2] |= (utf8.charCodeAt(i) & 0xff) << (24 - (i % 4) * 8);
    }
    const bitLen = utf8.length * 8;
    words[bitLen >> 5] |= 0x80 << (24 - (bitLen % 32));
    words[(((bitLen + 64) >> 9) << 4) + 15] = bitLen;

    const K = [
      0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
      0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
      0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
      0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
      0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
      0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
      0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
      0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
    ];
    let h0 = 0x6a09e667, h1 = 0xbb67ae85, h2 = 0x3c6ef372, h3 = 0xa54ff53a;
    let h4 = 0x510e527f, h5 = 0x9b05688c, h6 = 0x1f83d9ab, h7 = 0x5be0cd19;

    const rotr = (n, x) => (x >>> n) | (x << (32 - n));
    const w = new Array(64);
    for (let i = 0; i < words.length; i += 16) {
      for (let t = 0; t < 16; t++) w[t] = words[i + t] | 0;
      for (let t = 16; t < 64; t++) {
        const s0 = rotr(7, w[t - 15]) ^ rotr(18, w[t - 15]) ^ (w[t - 15] >>> 3);
        const s1 = rotr(17, w[t - 2]) ^ rotr(19, w[t - 2]) ^ (w[t - 2] >>> 10);
        w[t] = (w[t - 16] + s0 + w[t - 7] + s1) | 0;
      }
      let a = h0, b = h1, c = h2, d = h3, e = h4, f = h5, g = h6, h = h7;
      for (let t = 0; t < 64; t++) {
        const S1 = rotr(6, e) ^ rotr(11, e) ^ rotr(25, e);
        const ch = (e & f) ^ (~e & g);
        const temp1 = (h + S1 + ch + K[t] + w[t]) | 0;
        const S0 = rotr(2, a) ^ rotr(13, a) ^ rotr(22, a);
        const maj = (a & b) ^ (a & c) ^ (b & c);
        const temp2 = (S0 + maj) | 0;
        h = g; g = f; f = e; e = (d + temp1) | 0;
        d = c; c = b; b = a; a = (temp1 + temp2) | 0;
      }
      h0 = (h0 + a) | 0; h1 = (h1 + b) | 0; h2 = (h2 + c) | 0; h3 = (h3 + d) | 0;
      h4 = (h4 + e) | 0; h5 = (h5 + f) | 0; h6 = (h6 + g) | 0; h7 = (h7 + h) | 0;
    }
    return [h0, h1, h2, h3, h4, h5, h6, h7]
      .map((v) => ((v >>> 0).toString(16)).padStart(8, '0'))
      .join('');
  }

  function deterministicUuid(type, naturalKey) {
    const hash = sha256Hex(`${NAMESPACE}:${type}:${naturalKey}`);
    const variantNibble = ((parseInt(hash[16], 16) & 0x3) | 0x8).toString(16);
    return `${hash.slice(0, 8)}-${hash.slice(8, 12)}-5${hash.slice(13, 16)}-${variantNibble}${hash.slice(17, 20)}-${hash.slice(20, 32)}`;
  }

  function clampUpdatedAt(isoStr, serverOffsetMs = 0) {
    const nowServer = Date.now() + serverOffsetMs;
    const parsed = Date.parse(isoStr);
    if (!Number.isFinite(parsed)) {
      return new Date(nowServer).toISOString();
    }
    if (parsed > nowServer + MAX_FUTURE_SKEW_MS) {
      return new Date(nowServer).toISOString();
    }
    return new Date(parsed).toISOString();
  }

  function isPayloadWithinLimit(payload) {
    const serialized = typeof payload === 'string' ? payload : JSON.stringify(payload);
    return unescape(encodeURIComponent(serialized)).length <= MAX_PAYLOAD_BYTES;
  }

  /**
   * Resolves conflict between a local record and incoming remote record.
   * Rules (docs/SYNC_DESIGN.md Section 4):
   *  - Reject remote timestamps > 5 min in the future relative to server time.
   *  - Tombstone beats older update; newer update beats older tombstone.
   *  - LWW by updatedAt (ms), deterministic tiebreak by deviceId.
   *  - Returns { winner: 'local'|'remote'|'equal', record, conflictEntry }
   */
  function resolveConflict(localRec, remoteRec, serverOffsetMs = 0) {
    if (!localRec) {
      return { winner: 'remote', record: remoteRec, conflictEntry: null };
    }
    if (!remoteRec) {
      return { winner: 'local', record: localRec, conflictEntry: null };
    }
    const localMs = Date.parse(localRec.updatedAt) || 0;
    const rawRemoteMs = Date.parse(remoteRec.updatedAt) || 0;
    const maxAllowedMs = Date.now() + serverOffsetMs + MAX_FUTURE_SKEW_MS;
    const remoteMs = rawRemoteMs > maxAllowedMs ? 0 : rawRemoteMs;

    const localPayloadStr = typeof localRec.payload === 'string' ? localRec.payload : JSON.stringify(localRec.payload);
    const remotePayloadStr = typeof remoteRec.payload === 'string' ? remoteRec.payload : JSON.stringify(remoteRec.payload);

    if (localPayloadStr === remotePayloadStr && Boolean(localRec.deleted) === Boolean(remoteRec.deleted)) {
      return { winner: remoteMs >= localMs ? 'remote' : 'local', record: remoteMs >= localMs ? remoteRec : localRec, conflictEntry: null };
    }

    let winner = 'local';
    let reason = 'local_newer';
    if (remoteMs > localMs) {
      winner = 'remote';
      reason = remoteRec.deleted ? 'remote_tombstone_newer' : (localRec.deleted ? 'remote_update_beats_tombstone' : 'remote_newer');
    } else if (remoteMs === localMs) {
      const ld = String(localRec.deviceId || '');
      const rd = String(remoteRec.deviceId || '');
      if (rd > ld) {
        winner = 'remote';
        reason = 'tiebreak_deviceId_remote';
      } else {
        winner = 'local';
        reason = 'tiebreak_deviceId_local';
      }
    } else {
      reason = localRec.deleted ? 'local_tombstone_newer' : (remoteRec.deleted ? 'local_update_beats_tombstone' : 'local_newer');
    }

    const chosen = winner === 'remote' ? remoteRec : localRec;
    return {
      winner,
      record: chosen,
      conflictEntry: {
        at: new Date(Date.now() + serverOffsetMs).toISOString(),
        id: chosen.id,
        type: chosen.type,
        winner,
        reason,
        localUpdatedAt: localRec.updatedAt,
        remoteUpdatedAt: remoteRec.updatedAt,
        localDeviceId: localRec.deviceId,
        remoteDeviceId: remoteRec.deviceId,
      },
    };
  }

  /**
   * Computes canonical per-type counts + SHA-256 hash over active records
   * for migration verification and round-trip restore testing.
   */
  function computeDigest(records) {
    const active = records
      .filter((r) => !r.deleted && r.type !== 'integrity')
      .sort((a, b) => (a.type !== b.type ? a.type.localeCompare(b.type) : a.id.localeCompare(b.id)));
    const countsByType = {};
    for (const r of active) {
      countsByType[r.type] = (countsByType[r.type] || 0) + 1;
    }
    const canon = active.map((r) => ({
      id: r.id,
      type: r.type,
      payload: typeof r.payload === 'string' ? JSON.parse(r.payload) : r.payload,
      schemaVersion: r.schemaVersion || SCHEMA_VERSION,
    }));
    return {
      totalActive: active.length,
      countsByType,
      sha256: sha256Hex(JSON.stringify(canon)),
    };
  }

  /**
   * Extracts canonical SyncRecords from the PWA's localStorage state object.
   * Never mutates the input state.
   */
  function exportStateToSyncRecords(state, deviceId, nowIso) {
    const ts = nowIso || new Date().toISOString();
    const recs = [];
    const pushRec = (type, naturalKey, payload) => {
      const id = deterministicUuid(type, naturalKey);
      recs.push({
        id,
        type,
        payload,
        schemaVersion: SCHEMA_VERSION,
        updatedAt: ts,
        deleted: false,
        deviceId,
        rev: 1,
      });
    };

    // Sessions
    for (const [date, sess] of Object.entries(state.gymSessions || {})) {
      if (!sess) continue;
      pushRec('session', date, {
        date,
        inTime: sess.inTime || null,
        outTime: sess.outTime || null,
        inMs: sess.inMs || null,
        outMs: sess.outMs || null,
        durationMinutes: sess.durationMinutes || null,
        done: Boolean(sess.done),
        endReason: sess.endReason || 'manual',
        excludedGapMs: sess.excludedGapMs || 0,
        lastActivityAt: sess.lastActivityAt || null,
      });
    }

    // Sets (union of checkedSetsByDate and customSetsByDate)
    const setDates = new Set([
      ...Object.keys(state.checkedSetsByDate || {}),
      ...Object.keys(state.customSetsByDate || {}),
    ]);
    for (const date of setDates) {
      const checkedMap = (state.checkedSetsByDate && state.checkedSetsByDate[date]) || {};
      const customMap = (state.customSetsByDate && state.customSetsByDate[date]) || {};
      const keys = new Set([...Object.keys(checkedMap), ...Object.keys(customMap)]);
      for (const k of keys) {
        const m = k.match(/^([a-z]+)_(.+)_(\d+)$/);
        if (!m) continue;
        const [, dayId, exerciseId, setIndexStr] = m;
        const setIndex = Number(setIndexStr);
        const cust = customMap[k] || {};
        pushRec('set', `${date}|${dayId}|${exerciseId}|${setIndex}`, {
          date,
          dayId,
          exerciseId,
          setIndex,
          checked: Boolean(checkedMap[k]),
          weight: cust.weight != null ? String(cust.weight) : null,
          reps: cust.reps != null ? String(cust.reps) : null,
          rir: cust.rir != null ? String(cust.rir) : null,
        });
      }
    }

    // Weigh-ins (weight + waist)
    for (const w of state.weighIns || []) {
      if (!w || !w.date) continue;
      pushRec('weight', w.date, {
        date: w.date,
        weightKg: w.weightKg ?? null,
        waistCm: w.waistCm ?? null,
        note: w.note || '',
        estimated: Boolean(w.estimated),
      });
    }

    // Daily habits / checklist + water
    for (const [date, h] of Object.entries(state.dailyHabitsByDate || {})) {
      if (!h) continue;
      const items = {};
      for (const [k, v] of Object.entries(h)) {
        if (typeof v === 'boolean') items[k] = v;
      }
      if (Object.keys(items).length > 0) {
        pushRec('checklist', date, { date, items });
      }
      if (h.waterLiters != null) {
        pushRec('water', date, {
          date,
          liters: Number(h.waterLiters) || 0,
          targetLiters: Number(state.settings?.waterTargetL) || 3.5,
        });
      }
    }

    // Protein meals
    for (const [date, grams] of Object.entries(state.proteinByDate || {})) {
      if (grams == null) continue;
      pushRec('meal', date, { date, proteinGrams: Number(grams) || 0 });
    }

    // Mobility & Cardio
    for (const [date, done] of Object.entries(state.mobilityByDate || {})) {
      if (done) pushRec('mobility', date, { date, done: true });
    }
    for (const [date, done] of Object.entries(state.cardioDoneByDate || {})) {
      if (done) pushRec('cardio', date, { date, done: true });
    }

    // Settings (excluding secrets)
    if (state.settings && typeof state.settings === 'object') {
      const safeSettings = Object.assign({}, state.settings);
      delete safeSettings.gistToken;
      delete safeSettings.cloudGistToken;
      pushRec('setting', 'global', safeSettings);
    }

    // Photo check-in metadata (binaries live in S3)
    for (const p of state.photoCheckIns || []) {
      if (!p || !p.date) continue;
      const pose = p.pose || 'front';
      pushRec('photoMeta', `${p.date}|${pose}`, {
        date: p.date,
        pose,
        s3Key: p.s3Key || '',
        sha256: p.sha256 || '',
        width: p.width || 0,
        height: p.height || 0,
        sizeBytes: p.sizeBytes || 0,
      });
    }

    return recs;
  }

  /**
   * Merges incoming SyncRecords back into a cloned PWA state object.
   * Pure function — safe for round-trip testing and cloud restore.
   */
  function applySyncRecordsToState(baseState, records) {
    const next = JSON.parse(JSON.stringify(baseState || {}));
    next.gymSessions = next.gymSessions || {};
    next.checkedSetsByDate = next.checkedSetsByDate || {};
    next.customSetsByDate = next.customSetsByDate || {};
    next.dailyHabitsByDate = next.dailyHabitsByDate || {};
    next.proteinByDate = next.proteinByDate || {};
    next.mobilityByDate = next.mobilityByDate || {};
    next.cardioDoneByDate = next.cardioDoneByDate || {};
    next.weighIns = Array.isArray(next.weighIns) ? next.weighIns : [];
    next.photoCheckIns = Array.isArray(next.photoCheckIns) ? next.photoCheckIns : [];

    const weighInMap = new Map(next.weighIns.filter((e) => e && e.date).map((e) => [e.date, e]));
    const photoMap = new Map(next.photoCheckIns.filter((e) => e && e.date).map((e) => [`${e.date}|${e.pose || 'front'}`, e]));

    for (const rec of records) {
      if (!rec) continue;
      const p = typeof rec.payload === 'string' ? JSON.parse(rec.payload) : rec.payload;
      if (!p) continue;
      switch (rec.type) {
        case 'session':
          if (rec.deleted) delete next.gymSessions[p.date];
          else next.gymSessions[p.date] = {
            inTime: p.inTime,
            outTime: p.outTime,
            inMs: p.inMs,
            outMs: p.outMs,
            durationMinutes: p.durationMinutes,
            done: Boolean(p.done),
            endReason: p.endReason || 'manual',
            excludedGapMs: p.excludedGapMs || 0,
            lastActivityAt: p.lastActivityAt || null,
          };
          break;
        case 'set': {
          const key = `${p.dayId}_${p.exerciseId}_${p.setIndex}`;
          if (!next.checkedSetsByDate[p.date]) next.checkedSetsByDate[p.date] = {};
          if (!next.customSetsByDate[p.date]) next.customSetsByDate[p.date] = {};
          if (rec.deleted) {
            delete next.checkedSetsByDate[p.date][key];
            delete next.customSetsByDate[p.date][key];
          } else {
            if (p.checked) next.checkedSetsByDate[p.date][key] = true;
            else delete next.checkedSetsByDate[p.date][key];
            const cust = {};
            if (p.weight != null) cust.weight = p.weight;
            if (p.reps != null) cust.reps = p.reps;
            if (p.rir != null) cust.rir = p.rir;
            if (Object.keys(cust).length > 0) next.customSetsByDate[p.date][key] = cust;
          }
          break;
        }
        case 'weight':
          if (rec.deleted) weighInMap.delete(p.date);
          else weighInMap.set(p.date, {
            date: p.date,
            weightKg: p.weightKg ?? null,
            waistCm: p.waistCm ?? null,
            note: p.note || '',
            estimated: Boolean(p.estimated),
          });
          break;
        case 'checklist':
          if (rec.deleted) delete next.dailyHabitsByDate[p.date];
          else next.dailyHabitsByDate[p.date] = Object.assign({}, next.dailyHabitsByDate[p.date] || {}, p.items || {});
          break;
        case 'water':
          if (!next.dailyHabitsByDate[p.date]) next.dailyHabitsByDate[p.date] = {};
          if (rec.deleted) delete next.dailyHabitsByDate[p.date].waterLiters;
          else next.dailyHabitsByDate[p.date].waterLiters = p.liters;
          break;
        case 'meal':
          if (rec.deleted) delete next.proteinByDate[p.date];
          else next.proteinByDate[p.date] = p.proteinGrams;
          break;
        case 'mobility':
          if (rec.deleted) delete next.mobilityByDate[p.date];
          else next.mobilityByDate[p.date] = Boolean(p.done);
          break;
        case 'cardio':
          if (rec.deleted) delete next.cardioDoneByDate[p.date];
          else next.cardioDoneByDate[p.date] = Boolean(p.done);
          break;
        case 'setting':
          if (!rec.deleted) next.settings = Object.assign({}, next.settings || {}, p);
          break;
        case 'photoMeta': {
          const pk = `${p.date}|${p.pose || 'front'}`;
          if (rec.deleted) photoMap.delete(pk);
          else photoMap.set(pk, p);
          break;
        }
        default:
          break;
      }
    }

    next.weighIns = Array.from(weighInMap.values()).sort((a, b) => String(a.date).localeCompare(String(b.date)));
    next.photoCheckIns = Array.from(photoMap.values()).sort((a, b) => String(a.date).localeCompare(String(b.date)));
    return next;
  }

  return {
    SCHEMA_VERSION,
    NAMESPACE,
    MAX_PAYLOAD_BYTES,
    MAX_FUTURE_SKEW_MS,
    sha256Hex,
    deterministicUuid,
    clampUpdatedAt,
    isPayloadWithinLimit,
    resolveConflict,
    computeDigest,
    exportStateToSyncRecords,
    applySyncRecordsToState,
  };
});

