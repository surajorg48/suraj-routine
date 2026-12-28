import { type ClientSchema, a, defineData } from '@aws-amplify/backend';

/**
 * Generic owner-only sync table for Suraj Routine.
 * One DynamoDB item per logical app record so app schema changes never need backend changes.
 * Photos are NOT stored here — only their metadata (`type = 'photoMeta'`); binaries live in S3.
 */
const schema = a.schema({
  SyncRecord: a
    .model({
      id: a.id().required(),
      type: a.string().required(),
      payload: a.json().required(),
      schemaVersion: a.integer().required(),
      updatedAt: a.datetime().required(),
      deleted: a.boolean().required(),
      deviceId: a.string().required(),
      rev: a.integer().required(),
      identityId: a.string(),
      owner: a.string(),
    })
    .secondaryIndexes((index) => [
      index('type').sortKeys(['updatedAt']).queryField('listSyncRecordsByTypeAndUpdatedAt'),
    ])
    .authorization((allow) => [allow.owner()]),
});

export type Schema = ClientSchema<typeof schema>;

export const data = defineData({
  schema,
  authorizationModes: {
    defaultAuthorizationMode: 'userPool',
  },
});

