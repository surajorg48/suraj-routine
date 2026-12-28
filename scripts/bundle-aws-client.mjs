import { existsSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { execFileSync } from 'node:child_process';

const ROOT = resolve(process.cwd());
const entry = join(ROOT, 'src', 'awsClientEntry.js');
const outfile = join(ROOT, 'dist', 'awsClient.js');

if (!existsSync(entry)) {
  throw new Error('Missing src/awsClientEntry.js');
}

const esbuildBin = join(ROOT, 'node_modules', 'esbuild', 'bin', 'esbuild');
if (!existsSync(esbuildBin)) {
  throw new Error('esbuild not found in node_modules. Run npm install first.');
}

execFileSync(
  process.execPath,
  [
    esbuildBin,
    entry,
    '--bundle',
    '--minify',
    '--format=iife',
    '--platform=browser',
    '--target=es2020',
    `--outfile=${outfile}`,
  ],
  { stdio: 'inherit', cwd: ROOT },
);

console.log(`  bundled awsClient.js (${statSync(outfile).size.toLocaleString('en-US')} bytes)`);
