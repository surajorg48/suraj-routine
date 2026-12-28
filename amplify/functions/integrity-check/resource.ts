import { defineFunction } from '@aws-amplify/backend';

/**
 * Weekly cloud integrity check (Sunday 03:30 IST = Saturday 22:00 UTC).
 * Compares live SyncRecord counts per owner against the latest snapshot manifest
 * and writes an `integrity` SyncRecord visible in the app.
 */
export const integrityCheck = defineFunction({
  name: 'integrity-check',
  entry: './handler.ts',
  runtime: 22,
  architecture: 'arm64',
  memoryMB: 256,
  timeoutSeconds: 60,
  schedule: 'cron(0 22 ? * SAT *)',
  logging: {
    retention: '2 weeks',
  },
});

