import { createHash } from 'node:crypto';
import { DynamoDBClient } from '@aws-sdk/client-dynamodb';
import { DynamoDBDocumentClient, ScanCommand } from '@aws-sdk/lib-dynamodb';
import {
  DeleteObjectsCommand,
  ListObjectsV2Command,
  PutObjectCommand,
  S3Client,
} from '@aws-sdk/client-s3';
import JSZip from 'jszip';

const TABLE_NAME = process.env.SYNC_TABLE_NAME ?? '';
const BUCKET_NAME = process.env.STORAGE_BUCKET_NAME ?? '';
const SNAPSHOT_MAX_AGE_DAYS = 60;
const SNAPSHOT_MIN_KEEP = 30;

const ddb = DynamoDBDocumentClient.from(new DynamoDBClient({}));
const s3 = new S3Client({});

interface SyncItem {
  id: string;
  type: string;
  payload: unknown;
  schemaVersion: number;
  updatedAt: string;
  deleted: boolean;
  deviceId: string;
  rev: number;
  identityId?: string | null;
  owner?: string | null;
}

function sha256Hex(content: string | Buffer): string {
  return createHash('sha256').update(content).digest('hex');
}

async function scanAllRecords(): Promise<SyncItem[]> {
  const items: SyncItem[] = [];
  let exclusiveStartKey: Record<string, unknown> | undefined;
  do {
    const res = await ddb.send(
      new ScanCommand({
        TableName: TABLE_NAME,
        ExclusiveStartKey: exclusiveStartKey,
      }),
    );
    if (res.Items) {
      items.push(...(res.Items as SyncItem[]));
    }
    exclusiveStartKey = res.LastEvaluatedKey as Record<string, unknown> | undefined;
  } while (exclusiveStartKey);
  return items;
}

async function pruneOldSnapshots(prefix: string): Promise<number> {
  const listed = await s3.send(
    new ListObjectsV2Command({
      Bucket: BUCKET_NAME,
      Prefix: prefix,
    }),
  );
  const objects = (listed.Contents ?? [])
    .filter((o) => o.Key && o.Key.endsWith('.zip'))
    .sort((a, b) => (b.LastModified?.getTime() ?? 0) - (a.LastModified?.getTime() ?? 0));

  if (objects.length <= SNAPSHOT_MIN_KEEP) {
    return 0;
  }
  const cutoffMs = Date.now() - SNAPSHOT_MAX_AGE_DAYS * 24 * 60 * 60 * 1000;
  const toDelete = objects
    .slice(SNAPSHOT_MIN_KEEP)
    .filter((o) => (o.LastModified?.getTime() ?? Date.now()) < cutoffMs && o.Key);

  if (toDelete.length === 0) {
    return 0;
  }
  await s3.send(
    new DeleteObjectsCommand({
      Bucket: BUCKET_NAME,
      Delete: {
        Objects: toDelete.map((o) => ({ Key: o.Key! })),
        Quiet: true,
      },
    }),
  );
  return toDelete.length;
}

function formatTimestamp(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getUTCFullYear()}-${pad(date.getUTCMonth() + 1)}-${pad(date.getUTCDate())}-${pad(date.getUTCHours())}${pad(date.getUTCMinutes())}`;
}

export const handler = async (event?: { owner?: string }) => {
  if (!TABLE_NAME || !BUCKET_NAME) {
    throw new Error('Missing SYNC_TABLE_NAME or STORAGE_BUCKET_NAME environment variable.');
  }

  const allItems = await scanAllRecords();
  const byOwner = new Map<string, SyncItem[]>();
  for (const item of allItems) {
    const owner = item.owner;
    if (!owner) continue;
    if (event?.owner && owner !== event.owner) continue;
    const list = byOwner.get(owner) ?? [];
    list.push(item);
    byOwner.set(owner, list);
  }

  const now = new Date();
  const results: Array<{ key: string; totalRecords: number; activeRecords: number; pruned: number }> = [];

  for (const [, records] of byOwner.entries()) {
    const identityRecord = records.find((r) => typeof r.identityId === 'string' && r.identityId.length > 0);
    const identityId = identityRecord?.identityId;
    if (!identityId) {
      console.log('Skipping snapshot: no identityId mapping recorded for owner yet.');
      continue;
    }

    const sortedRecords = [...records].sort((a, b) => {
      if (a.type !== b.type) return a.type.localeCompare(b.type);
      return a.id.localeCompare(b.id);
    });

    const activeCountsByType: Record<string, number> = {};
    const totalCountsByType: Record<string, number> = {};
    let activeRecords = 0;

    for (const rec of sortedRecords) {
      if (rec.type === 'integrity') continue;
      totalCountsByType[rec.type] = (totalCountsByType[rec.type] ?? 0) + 1;
      if (!rec.deleted) {
        activeCountsByType[rec.type] = (activeCountsByType[rec.type] ?? 0) + 1;
        activeRecords += 1;
      }
    }

    const dataPayload = {
      app: 'SurajRoutineV64',
      schemaVersion: 2,
      exportedAt: now.toISOString(),
      source: 'aws-snapshot-builder',
      records: sortedRecords.map((r) => ({
        id: r.id,
        type: r.type,
        payload: r.payload,
        schemaVersion: r.schemaVersion,
        updatedAt: r.updatedAt,
        deleted: r.deleted,
        deviceId: r.deviceId,
        rev: r.rev,
      })),
    };

    const dataJson = JSON.stringify(dataPayload);
    const dataSha256 = sha256Hex(dataJson);

    const manifest = {
      app: 'SurajRoutineV64',
      schemaVersion: 2,
      createdAt: now.toISOString(),
      source: 'aws-snapshot-builder',
      totalRecords: sortedRecords.length,
      activeRecords,
      activeCountsByType,
      totalCountsByType,
      sha256: dataSha256,
    };

    const zip = new JSZip();
    zip.file('data.json', dataJson);
    zip.file('manifest.json', JSON.stringify(manifest, null, 2));
    const zipBuffer = await zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });

    const prefix = `snapshots/${identityId}/`;
    const key = `${prefix}snapshot-${formatTimestamp(now)}.zip`;
    await s3.send(
      new PutObjectCommand({
        Bucket: BUCKET_NAME,
        Key: key,
        Body: zipBuffer,
        ContentType: 'application/zip',
        ServerSideEncryption: 'AES256',
      }),
    );

    const pruned = await pruneOldSnapshots(prefix);
    results.push({ key, totalRecords: sortedRecords.length, activeRecords, pruned });
    console.log(`Snapshot created: ${key} (active=${activeRecords}, total=${sortedRecords.length}, pruned=${pruned})`);
  }

  return {
    ok: true,
    snapshotsCreated: results.length,
    checkedAt: now.toISOString(),
    results,
  };
};

