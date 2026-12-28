import { existsSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { build } from 'esbuild';

const ROOT = resolve(process.cwd());
const entry = join(ROOT, 'src', 'awsClientEntry.js');
const outfile = join(ROOT, 'dist', 'awsClient.js');

if (!existsSync(entry)) {
  throw new Error('Missing src/awsClientEntry.js');
}

await build({
  entryPoints: [entry],
  bundle: true,
  minify: true,
  format: 'iife',
  platform: 'browser',
  target: ['es2020'],
  outfile,
});

console.log(`  bundled awsClient.js (${statSync(outfile).size.toLocaleString('en-US')} bytes)`);
