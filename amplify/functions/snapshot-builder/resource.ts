import { defineFunction } from '@aws-amplify/backend';

/**
 * Daily full-backup snapshot builder (03:00 IST = 21:30 UTC).
 * Produces a V6.4-compatible `.zip` (data.json + manifest.json with per-type counts and SHA-256)
 * under `snapshots/{entity_id}/snapshot-YYYY-MM-DD-HHmm.zip`.
 * Also callable on demand via direct Lambda invoke.
 */
export const snapshotBuilder = defineFunction({
  name: 'snapshot-builder',
  entry: './handler.ts',
  runtime: 22,
  architecture: 'arm64',
  memoryMB: 256,
  timeoutSeconds: 60,
  schedule: 'cron(30 21 * * ? *)',
  logging: {
    retention: '2 weeks',
  },
});

