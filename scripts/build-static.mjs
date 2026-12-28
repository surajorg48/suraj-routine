import { execSync } from 'node:child_process';
import { cpSync, existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

const ROOT = resolve(process.cwd());
const DIST = join(ROOT, 'dist');

const STATIC_FILES = [
  'index.html',
  'styles.css',
  'body_paths.js',
  'routineData.js',
  'app.js',
  'syncCore.js',
  'manifest.json',
  'timer-chime.wav',
  'countdown-warning.mp3',
  'SurajRoutine-v6.4.apk'
];

function getCommitShort() {
  try {
    return execSync('git rev-parse --short HEAD', { cwd: ROOT, stdio: ['ignore', 'pipe', 'ignore'] })
      .toString()
      .trim() || 'local';
  } catch {
    return process.env.AWS_COMMIT_ID?.slice(0, 7) || 'local';
  }
}

const pkg = JSON.parse(readFileSync(join(ROOT, 'package.json'), 'utf8'));
const baseVersion = pkg.version || '6.4.0';
const majorMinor = baseVersion.split('.').slice(0, 2).join('.');
const buildNum = process.env.AWS_JOB_ID || process.env.GITHUB_RUN_NUMBER || '0';
const commitShort = getCommitShort();
const pwaVersion = `${majorMinor}.${buildNum}`;
const cacheName = `suraj-routine-cache-${pwaVersion}-${commitShort}`;
const builtAt = new Date().toISOString();

rmSync(DIST, { recursive: true, force: true });
mkdirSync(DIST, { recursive: true });

let totalBytes = 0;
for (const file of STATIC_FILES) {
  const src = join(ROOT, file);
  if (!existsSync(src)) {
    throw new Error(`Required static asset missing: ${file}`);
  }
  const dest = join(DIST, file);
  cpSync(src, dest);
  const size = statSync(dest).size;
  totalBytes += size;
  console.log(`  copied ${file} (${size.toLocaleString('en-US')} bytes)`);
}

// Generate sw.js with automatic build-time CACHE_NAME (Amendment 1 Section 3)
const swSrc = readFileSync(join(ROOT, 'sw.js'), 'utf8');
const swOut = swSrc
  .replace(/const CACHE_NAME = ['"][^'"]+['"];/, `const CACHE_NAME = '${cacheName}';`)
  .replace(
    /'\.\/app\.js',/,
    `'./app.js',\n  './syncCore.js',\n  './version.json',`
  );
if (!swOut.includes(cacheName)) {
  throw new Error('Failed to inject automatic CACHE_NAME into dist/sw.js');
}
writeFileSync(join(DIST, 'sw.js'), swOut, 'utf8');
const swSize = statSync(join(DIST, 'sw.js')).size;
totalBytes += swSize;
console.log(`  generated sw.js (${swSize.toLocaleString('en-US')} bytes, cache=${cacheName})`);

// Generate version.json for PWA update checks
const versionPayload = {
  version: pwaVersion,
  cacheName,
  commit: commitShort,
  builtAt,
};
writeFileSync(join(DIST, 'version.json'), JSON.stringify(versionPayload, null, 2) + '\n', 'utf8');
const vSize = statSync(join(DIST, 'version.json')).size;
totalBytes += vSize;
console.log(`  generated version.json (${vSize} bytes, version=${pwaVersion}, commit=${commitShort})`);

console.log(`Build complete: ${STATIC_FILES.length + 2} files, ${totalBytes.toLocaleString('en-US')} bytes -> dist/`);
