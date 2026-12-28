import { defineStorage } from '@aws-amplify/backend';

/**
 * Owner-only S3 bucket for progress photos and daily full-backup zip snapshots.
 * All public access is explicitly blocked in amplify/backend.ts.
 */
export const storage = defineStorage({
  name: 'surajRoutineStorage',
  access: (allow) => ({
    'photos/{entity_id}/*': [allow.entity('identity').to(['read', 'write', 'delete'])],
    'snapshots/{entity_id}/*': [allow.entity('identity').to(['read', 'write', 'delete'])],
  }),
});

