import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import vm from 'node:vm';

const ROOT = resolve(process.cwd());
const lintOnly = process.argv.includes('--lint-only');

const JS_FILES = ['app.js', 'routineData.js', 'body_paths.js', 'sw.js', 'syncCore.js', 'pwaCloudSync.js'];

for (const file of JS_FILES) {
  const fullPath = join(ROOT, file);
  if (!existsSync(fullPath)) {
    throw new Error(`Missing JS file: ${file}`);
  }
  execFileSync(process.execPath, ['--check', fullPath], { stdio: 'inherit' });
}
console.log(`Syntax check passed for ${JS_FILES.length} JS files.`);

if (lintOnly) {
  process.exit(0);
}

// V6.4 Ground Rule 3: Canonical exercise-hash invariance check (mirrors ExerciseHashTest.kt)
const EXPECTED_HASHES = {
  monday: '020b7e1f8de725032d2ead18b836649b54a1538b85a1584e729bfac5221e366b',
  tuesday: '84815146a4db775ff28dc0ce9175d53961dd4304e6966142a0ba835f06a29e3b',
  wednesday: '0d0e8644daaa63f0413910cd53d6ffa2f8c2450ae6efd65060800b05a01771d2',
  thursday: '19dcd69f14e79b457a5dba3b10bdc7629c73395116c41b8c343c454461b0e5c3',
  friday: '5d4cda5dcdd861a0593696f8ac4e38e8c7caddbb9f6113c76da3e069bf27db3f',
  saturday: 'a6dacc4cc6015a796494d40c5d74b6586ae992b16b3008e645c06c33815ca903',
  sunday: '4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945'
};

function sha256(str) {
  return createHash('sha256').update(str, 'utf8').digest('hex');
}

function checkExerciseHashes(db, label) {
  for (const day of db.days) {
    const filtered = day.id === 'saturday'
      ? day.exercises.filter((e) => e.id !== 'ex_sat_cable_lat')
      : day.exercises;
    const canon = '[' + filtered.map((e) => {
      const weights = '[' + (e.workingSets || []).map((ws) => `"${ws.defaultWeight}"`).join(',') + ']';
      return `{"id":"${e.id}","name":"${e.name}","setsReps":"${e.setsReps}","tempo":"${e.tempo}","rir":"${e.rir}","restSeconds":${e.restSeconds},"weights":${weights}}`;
    }).join(',') + ']';
    const actual = sha256(canon);
    if (actual !== EXPECTED_HASHES[day.id]) {
      throw new Error(`[${label}] Day ${day.id} exercise hash mismatch! Expected ${EXPECTED_HASHES[day.id]}, got ${actual}`);
    }
  }
  const sat = db.days.find((d) => d.id === 'saturday');
  const dips = sat?.exercises.find((e) => e.id === 'ex_42');
  if (!dips || dips.name !== 'Dips (forward lean)' || dips.setsReps !== '4 × 12' || dips.workingSets?.length !== 4 || dips.priority !== 'P1') {
    throw new Error(`[${label}] Dips (forward lean) invariant failed!`);
  }
  console.log(`Exercise-hash invariant passed for [${label}] (7 days + Dips check).`);
}

// 1. Check Android routine_data.json
const androidJsonPath = join(ROOT, 'android', 'app', 'src', 'main', 'res', 'raw', 'routine_data.json');
const androidDb = JSON.parse(readFileSync(androidJsonPath, 'utf8'));
checkExerciseHashes(androidDb, 'android/routine_data.json');

// 2. Check Web routineData.js
const webJs = readFileSync(join(ROOT, 'routineData.js'), 'utf8');
const webDb = vm.runInNewContext(`${webJs}\n;ROUTINE_DATA;`, {}, { filename: 'routineData.js', timeout: 2000 });
if (!webDb || !Array.isArray(webDb.days)) {
  throw new Error('Could not load ROUTINE_DATA from routineData.js');
}
checkExerciseHashes(webDb, 'web/routineData.js');
