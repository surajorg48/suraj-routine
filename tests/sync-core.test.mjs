import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import vm from 'node:vm';

const sandbox = { console, Date, Math, JSON, Object, Array, Map, Set, Number, String, Boolean, RegExp, Error, parseInt, encodeURIComponent, unescape };
sandbox.globalThis = sandbox;
vm.runInNewContext(readFileSync(resolve(process.cwd(), 'syncCore.js'), 'utf8'), sandbox, { filename: 'syncCore.js' });
const SyncCore = sandbox.SurajSyncCore;

const fixture = JSON.parse(readFileSync(join(process.cwd(), 'tests', 'fixtures', 'sync-records.json'), 'utf8'));

// 1. Cross-client deterministic UUID sanity & shared fixture validation
const sessionUuid = SyncCore.deterministicUuid('session', '2026-12-28');
const setUuid = SyncCore.deterministicUuid('set', '2026-12-28|monday|ex_1|1');
assert.match(sessionUuid, /^[0-9a-f]{8}-[0-9a-f]{4}-5[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
assert.match(setUuid, /^[0-9a-f]{8}-[0-9a-f]{4}-5[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
assert.equal(sessionUuid, SyncCore.deterministicUuid('session', '2026-12-28'));
assert.notEqual(sessionUuid, setUuid);
assert.equal(fixture.schemaVersion, 2);
for (const [k, expected] of Object.entries(fixture.expectedIds)) {
  const sep = k.indexOf(':');
  const type = k.slice(0, sep);
  const naturalKey = k.slice(sep + 1);
  assert.equal(SyncCore.deterministicUuid(type, naturalKey), expected, `UUID mismatch for ${k}`);
}
for (const rec of fixture.records) {
  const id = SyncCore.deterministicUuid(rec.type, rec.naturalKey);
  assert.ok(SyncCore.isPayloadWithinLimit(rec.payload), `Payload too big for ${rec.type}`);
  assert.equal(typeof id, 'string');
}

// 2. Conflict resolution: LWW, tiebreak, tombstone, and clock-skew guard
const baseMs = Date.parse('2026-12-28T05:00:00.000Z');
const localW = {
  id: SyncCore.deterministicUuid('weight', '2026-12-28'),
  type: 'weight',
  payload: { date: '2026-12-28', weightKg: 65.4, waistCm: 79.5 },
  schemaVersion: 2,
  updatedAt: new Date(baseMs).toISOString(),
  deleted: false,
  deviceId: 'android-1',
  rev: 1,
};
const remoteWNewer = {
  ...localW,
  payload: { date: '2026-12-28', weightKg: 65.2, waistCm: 79.2 },
  updatedAt: new Date(baseMs + 60_000).toISOString(),
  deviceId: 'pwa-1',
  rev: 2,
};
const c1 = SyncCore.resolveConflict(localW, remoteWNewer, 0);
assert.equal(c1.winner, 'remote');
assert.equal(c1.record.payload.weightKg, 65.2);
assert.ok(c1.conflictEntry, 'Expected conflict log entry on divergent edit');

// Tiebreak by deviceId when updatedAt identical
const remoteTie = { ...remoteWNewer, updatedAt: localW.updatedAt, deviceId: 'pwa-z' };
const cTie = SyncCore.resolveConflict(localW, remoteTie, 0);
assert.equal(cTie.winner, 'remote');
assert.equal(cTie.conflictEntry.reason, 'tiebreak_deviceId_remote');

// Tombstone beats older update; newer update beats older tombstone
const tombNewer = { ...localW, deleted: true, updatedAt: new Date(baseMs + 120_000).toISOString() };
const cTomb = SyncCore.resolveConflict(localW, tombNewer, 0);
assert.equal(cTomb.winner, 'remote');
assert.equal(cTomb.record.deleted, true);

const updateAfterTomb = { ...localW, deleted: false, updatedAt: new Date(baseMs + 240_000).toISOString() };
const cResurrect = SyncCore.resolveConflict(tombNewer, updateAfterTomb, 0);
assert.equal(cResurrect.winner, 'remote');
assert.equal(cResurrect.record.deleted, false);

// Reject remote timestamp >5 min in future
const futureRec = {
  ...localW,
  payload: { date: '2026-12-28', weightKg: 99.9 },
  updatedAt: new Date(Date.now() + 30 * 60_000).toISOString(),
};
const cFuture = SyncCore.resolveConflict(localW, futureRec, 0);
assert.equal(cFuture.winner, 'local');

// 3. Large migration fixture (160 sessions, 4,200 sets, 10 photos) round-trip + idempotency
const bigState = {
  gymSessions: {},
  checkedSetsByDate: {},
  customSetsByDate: {},
  dailyHabitsByDate: {},
  proteinByDate: {},
  mobilityByDate: {},
  cardioDoneByDate: {},
  weighIns: [],
  photoCheckIns: [],
  settings: { proteinTargetG: 140, waterTargetL: 3.5, deloadAnchor: '2026-12-21' },
};

let totalSets = 0;
for (let i = 0; i < 160; i++) {
  const d = new Date(Date.UTC(2026, 6, 1 + i)).toISOString().slice(0, 10);
  bigState.gymSessions[d] = { inTime: '06:15 AM', outTime: '07:40 AM', inMs: 1000 + i, outMs: 5000 + i, durationMinutes: 85, done: true, endReason: 'manual', excludedGapMs: 0 };
  bigState.checkedSetsByDate[d] = {};
  bigState.customSetsByDate[d] = {};
  const setsForDay = i < 40 ? 27 : 26; // 40*27 + 120*26 = 1080 + 3120 = 4200 sets
  for (let s = 1; s <= setsForDay; s++) {
    const key = `monday_ex_${Math.ceil(s / 4)}_${((s - 1) % 4) + 1}`;
    bigState.checkedSetsByDate[d][key] = true;
    bigState.customSetsByDate[d][key] = { weight: String(30 + (s % 5) * 2.5), reps: '8', rir: '1' };
    totalSets += 1;
  }
  bigState.dailyHabitsByDate[d] = { eggs5: true, soya38g: true, waterLiters: 3.5 };
  bigState.proteinByDate[d] = 140;
  if (i % 7 === 0) bigState.weighIns.push({ date: d, weightKg: 65 + (i % 5) * 0.1, waistCm: 80 - i * 0.01, note: '', estimated: false });
}
for (let p = 0; p < 10; p++) {
  const d = new Date(Date.UTC(2026, 7, 1 + p * 14)).toISOString().slice(0, 10);
  bigState.photoCheckIns.push({ date: d, pose: 'front', s3Key: `photos/id/${d}-front.jpg`, sha256: 'abc' + p, width: 1200, height: 1600, sizeBytes: 150000 });
}

const recs1 = SyncCore.exportStateToSyncRecords(bigState, 'pwa-test', '2026-12-28T06:00:00.000Z');
const recs2 = SyncCore.exportStateToSyncRecords(bigState, 'android-test', '2026-12-28T06:00:00.000Z');
const d1 = SyncCore.computeDigest(recs1);
const d2 = SyncCore.computeDigest(recs2);
assert.equal(d1.countsByType.session, 160);
assert.equal(d1.countsByType.set, 4200);
assert.equal(d1.countsByType.photoMeta, 10);
assert.equal(d1.sha256, d2.sha256, 'Same logical data from PWA and Android must produce identical SHA-256');

// Restore into blank state & re-export -> hash must match exactly
const restoredState = SyncCore.applySyncRecordsToState({}, recs1);
const reExported = SyncCore.exportStateToSyncRecords(restoredState, 'fresh-device', '2026-12-28T06:05:00.000Z');
const dRestored = SyncCore.computeDigest(reExported);
assert.equal(dRestored.totalActive, d1.totalActive);
assert.equal(dRestored.sha256, d1.sha256, 'Round-trip restore digest must match original exactly');

console.log(`SYNC_CORE_TESTS_OK sessions=${d1.countsByType.session} sets=${totalSets} photos=${d1.countsByType.photoMeta} totalActive=${d1.totalActive} sha256=${d1.sha256.slice(0, 12)}...`);
console.log(`FIXTURE_UUID_SESSION=${sessionUuid}`);
console.log(`FIXTURE_UUID_SET=${setUuid}`);
