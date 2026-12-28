import { cpSync, existsSync, mkdirSync, rmSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';

const ROOT = resolve(process.cwd());
const DIST = join(ROOT, 'dist');

const STATIC_FILES = [
  'index.html',
  'styles.css',
  'body_paths.js',
  'routineData.js',
  'app.js',
  'sw.js',
  'manifest.json',
  'timer-chime.wav',
  'countdown-warning.mp3',
  'SurajRoutine-v6.4.apk'
];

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

console.log(`Build complete: ${STATIC_FILES.length} files, ${totalBytes.toLocaleString('en-US')} bytes -> dist/`);
