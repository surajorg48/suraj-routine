import { createHash } from 'node:crypto';
import { DynamoDBClient } from '@aws-sdk/client-dynamodb';
import { DynamoDBDocumentClient, PutCommand, ScanCommand } from '@aws-sdk/lib-dynamodb';
import { GetObjectCommand, ListObjectsV2Command, S3Client } from '@aws-sdk/client-s3';
import JSZip from 'jszip';

const TABLE_NAME = process.env.SYNC_TABLE_NAME ?? '';
const BUCKET_NAME = process.env.STORAGE_BUCKET_NAME ?? '';

const ddb = DynamoDBDocumentClient.from(new DynamoDBClient({}));
const s3 = new S3Client({});

interface SyncItem {
  id: string;
  type: string;
  deleted: boolean;
  identityId?: string | null;
  owner?: string | null;
}

interface SnapshotManifest {
  createdAt?: string;
  activeCountsByType?: Record<string, number>;
  totalCountsByType?: Record<string, number>;
  sha256?: string;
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

export const handler = async () => {
  if (!TABLE_NAME || !BUCKET_NAME) {
    throw new Error('Missing SYNC_TABLE_NAME or STORAGE_BUCKET_NAME environment variable.');
  }

  const allItems = await scanAllRecords();
  const byOwner = new Map<string, SyncItem[]>();
  for (const item of allItems) {
    if (!item.owner) continue;
    const list = byOwner.get(item.owner) ?? [];
    list.push(item);
    byOwner.set(item.owner, list);
  }

  const now = new Date();
  const dayName = now.toLocaleDateString('en-US', { weekday: 'long', timeZone: 'Asia/Kolkata' });
  const summary: Array<{ status: string; sets: number; diffs: number }> = [];

  for (const [owner, records] of byOwner.entries()) {
    const identityId = records.find((r) => typeof r.identityId === 'string' && r.identityId.length > 0)?.identityId;
    const liveCounts: Record<string, number> = {};
    for (const rec of records) {
      if (rec.type === 'integrity' || rec.deleted) continue;
      liveCounts[rec.type] = (liveCounts[rec.type] ?? 0) + 1;
    }

    let status = 'NO_SNAPSHOT';
    let snapshotKey = '';
    let snapshotCounts: Record<string, number> = {};
    let checksumOk: boolean | null = null;
    const diffs: string[] = [];

    if (identityId) {
      const listed = await s3.send(
        new ListObjectsV2Command({
          Bucket: BUCKET_NAME,
          Prefix: `snapshots/${identityId}/`,
        }),
      );
      const latest = (listed.Contents ?? [])
        .filter((o) => o.Key && o.Key.endsWith('.zip'))
        .sort((a, b) => (b.LastModified?.getTime() ?? 0) - (a.LastModified?.getTime() ?? 0))[0];

      if (latest?.Key) {
        snapshotKey = latest.Key;
        const obj = await s3.send(new GetObjectCommand({ Bucket: BUCKET_NAME, Key: latest.Key }));
        const bodyBytes = await obj.Body?.transformToByteArray();
        if (bodyBytes) {
          const zip = await JSZip.loadAsync(bodyBytes);
          const manifestStr = await zip.file('manifest.json')?.async('string');
          const dataStr = await zip.file('data.json')?.async('string');
          if (manifestStr && dataStr) {
            const manifest = JSON.parse(manifestStr) as SnapshotManifest;
            const actualSha = createHash('sha256').update(dataStr, 'utf8').digest('hex');
            checksumOk = manifest.sha256 === actualSha;
            if (!checksumOk) {
              diffs.push('snapshot SHA-256 mismatch');
            }
            snapshotCounts = manifest.activeCountsByType ?? {};
            const allTypes = new Set([...Object.keys(liveCounts), ...Object.keys(snapshotCounts)]);
            for (const t of allTypes) {
              const liveVal = liveCounts[t] ?? 0;
              const snapVal = snapshotCounts[t] ?? 0;
              if (liveVal !== snapVal) {
                diffs.push(`${t}: live=${liveVal}, snapshot=${snapVal}`);
              }
            }
            status = diffs.length === 0 ? 'OK' : 'MISMATCH';
          }
        }
      }
    }

    const setsCount = liveCounts['set'] ?? 0;
    const message =
      status === 'OK'
        ? `Cloud integrity: OK, ${setsCount.toLocaleString('en-US')} sets, last checked ${dayName}`
        : status === 'NO_SNAPSHOT'
          ? `Cloud integrity: waiting for first snapshot (${setsCount.toLocaleString('en-US')} sets live)`
          : `Cloud integrity: ${diffs.length} difference(s) found (${diffs.slice(0, 3).join('; ')})`;

    const nowIso = now.toISOString();
    await ddb.send(
      new PutCommand({
        TableName: TABLE_NAME,
        Item: {
          id: 'cloud-integrity-latest',
          type: 'integrity',
          payload: JSON.stringify({
            status,
            message,
            checkedAt: nowIso,
            snapshotKey,
            checksumOk,
            liveCounts,
            snapshotCounts,
            diffs,
          }),
          schemaVersion: 2,
          updatedAt: nowIso,
          createdAt: nowIso,
          deleted: false,
          deviceId: 'aws-integrity-check',
          rev: 1,
          identityId: identityId ?? null,
          owner,
          __typename: 'SyncRecord',
        },
      }),
    );

    summary.push({ status, sets: setsCount, diffs: diffs.length });
    console.log(`Integrity check complete: status=${status}, sets=${setsCount}, diffs=${diffs.length}`);
  }

  return {
    ok: true,
    checkedOwners: summary.length,
    checkedAt: now.toISOString(),
    summary,
  };
};

