/**
 * Browser bundle entry for official AWS Amplify Gen 2 client (v6).
 * Bundled via esbuild into dist/awsClient.js — exposes window.SurajAwsClient.
 * Keeps the vanilla JS PWA intact with full Cognito SRP, 90-day refresh tokens,
 * AppSync owner-only GraphQL, and S3 owner-only uploads/downloads.
 */
import { Amplify } from 'aws-amplify';
import {
  signIn,
  signOut,
  getCurrentUser,
  fetchAuthSession,
  confirmSignIn,
} from 'aws-amplify/auth';
import { generateClient } from 'aws-amplify/data';
import { uploadData, downloadData, list, remove } from 'aws-amplify/storage';

let configured = false;
let dataClient = null;
let lastServerOffsetMs = 0;

function updateClockOffsetFromHeaders(headers) {
  const dateHdr = headers?.get?.('date') || headers?.get?.('Date');
  if (!dateHdr) return lastServerOffsetMs;
  const serverMs = Date.parse(dateHdr);
  if (Number.isFinite(serverMs)) {
    lastServerOffsetMs = serverMs - Date.now();
  }
  return lastServerOffsetMs;
}

async function init(outputsJson) {
  let cfg = outputsJson;
  if (!cfg) {
    const res = await fetch('./amplify_outputs.json', { cache: 'no-store' });
    if (!res.ok) throw new Error('Cloud config not available yet.');
    updateClockOffsetFromHeaders(res.headers);
    cfg = await res.json();
  }
  Amplify.configure(cfg);
  dataClient = generateClient({ authMode: 'userPool' });
  configured = true;
  return {
    configured: true,
    region: cfg.auth?.aws_region || cfg.custom?.region || 'ap-south-1',
    serverOffsetMs: lastServerOffsetMs,
  };
}

async function getAuthState() {
  if (!configured) return { signedIn: false };
  try {
    const user = await getCurrentUser();
    const session = await fetchAuthSession();
    if (!session.tokens?.accessToken) {
      return { signedIn: false, expired: true };
    }
    return {
      signedIn: true,
      username: user.username,
      userId: user.userId,
      identityId: session.identityId || null,
      expired: false,
    };
  } catch {
    return { signedIn: false };
  }
}

async function signInWithPassword(username, password) {
  if (!configured) throw new Error('Cloud client not initialized.');
  const res = await signIn({
    username: String(username || '').trim(),
    password: String(password || ''),
    options: { authFlowType: 'USER_SRP_AUTH' },
  });
  return res;
}

async function submitTotpCode(code) {
  return confirmSignIn({ challengeResponse: String(code || '').trim() });
}

async function signOutCloud() {
  if (!configured) return;
  await signOut();
}

function graphqlEscape(v) {
  return v;
}

const CREATE_SYNC_RECORD = /* GraphQL */ `
  mutation CreateSyncRecord($input: CreateSyncRecordInput!) {
    createSyncRecord(input: $input) {
      id type payload schemaVersion updatedAt deleted deviceId rev identityId
    }
  }
`;

const UPDATE_SYNC_RECORD = /* GraphQL */ `
  mutation UpdateSyncRecord($input: UpdateSyncRecordInput!) {
    updateSyncRecord(input: $input) {
      id type payload schemaVersion updatedAt deleted deviceId rev identityId
    }
  }
`;

const LIST_BY_TYPE_UPDATED = /* GraphQL */ `
  query ListSyncRecordsByTypeAndUpdatedAt(
    $type: String!
    $updatedAt: ModelStringKeyConditionInput
    $limit: Int
    $nextToken: String
  ) {
    listSyncRecordsByTypeAndUpdatedAt(
      type: $type
      updatedAt: $updatedAt
      limit: $limit
      nextToken: $nextToken
    ) {
      items {
        id type payload schemaVersion updatedAt deleted deviceId rev identityId
      }
      nextToken
    }
  }
`;

const GET_SYNC_RECORD = /* GraphQL */ `
  query GetSyncRecord($id: ID!) {
    getSyncRecord(id: $id) {
      id type payload schemaVersion updatedAt deleted deviceId rev identityId
    }
  }
`;

async function upsertRecord(rec, identityId) {
  if (!dataClient) throw new Error('Not initialized');
  const input = {
    id: rec.id,
    type: rec.type,
    payload: typeof rec.payload === 'string' ? rec.payload : JSON.stringify(rec.payload),
    schemaVersion: rec.schemaVersion || 2,
    updatedAt: rec.updatedAt,
    deleted: Boolean(rec.deleted),
    deviceId: rec.deviceId,
    rev: rec.rev || 1,
    ...(identityId ? { identityId } : {}),
  };
  try {
    const res = await dataClient.graphql({ query: UPDATE_SYNC_RECORD, variables: { input } });
    if (res.errors?.length) throw new Error(res.errors[0].message);
    return res.data.updateSyncRecord;
  } catch (err) {
    const msg = String(err?.message || err?.errors?.[0]?.message || '');
    if (msg.includes('ConditionalCheckFailed') || msg.includes('not found') || msg.includes('Unauthorized')) {
      const res2 = await dataClient.graphql({ query: CREATE_SYNC_RECORD, variables: { input } });
      if (res2.errors?.length) throw new Error(res2.errors[0].message);
      return res2.data.createSyncRecord;
    }
    throw err;
  }
}

async function listByTypeSince(type, sinceIso) {
  if (!dataClient) throw new Error('Not initialized');
  const items = [];
  let nextToken = null;
  do {
    const variables = {
      type,
      limit: 200,
      ...(sinceIso ? { updatedAt: { gt: sinceIso } } : {}),
      ...(nextToken ? { nextToken } : {}),
    };
    const res = await dataClient.graphql({ query: LIST_BY_TYPE_UPDATED, variables });
    if (res.errors?.length) throw new Error(res.errors[0].message);
    const page = res.data?.listSyncRecordsByTypeAndUpdatedAt;
    if (page?.items?.length) items.push(...page.items.filter(Boolean));
    nextToken = page?.nextToken || null;
  } while (nextToken);
  return items;
}

async function getRecord(id) {
  if (!dataClient) throw new Error('Not initialized');
  const res = await dataClient.graphql({ query: GET_SYNC_RECORD, variables: { id } });
  if (res.errors?.length) throw new Error(res.errors[0].message);
  return res.data?.getSyncRecord || null;
}

async function uploadPhotoBytes(filename, blobOrBytes, contentType = 'image/jpeg') {
  const result = await uploadData({
    path: ({ identityId }) => `photos/${identityId}/${filename}`,
    data: blobOrBytes,
    options: { contentType },
  }).result;
  return result.path;
}

async function listSnapshots() {
  const res = await list({
    path: ({ identityId }) => `snapshots/${identityId}/`,
  });
  return (res.items || []).sort((a, b) => new Date(b.lastModified || 0) - new Date(a.lastModified || 0));
}

async function downloadSnapshot(fullPath) {
  const res = await downloadData({ path: fullPath }).result;
  return res.body.blob();
}

async function deleteObject(fullPath) {
  await remove({ path: fullPath });
}

window.SurajAwsClient = {
  init,
  getAuthState,
  signInWithPassword,
  submitTotpCode,
  signOutCloud,
  upsertRecord,
  listByTypeSince,
  getRecord,
  uploadPhotoBytes,
  listSnapshots,
  downloadSnapshot,
  deleteObject,
  getServerOffsetMs: () => lastServerOffsetMs,
};

void graphqlEscape;
