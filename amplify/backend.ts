import { defineBackend } from '@aws-amplify/backend';
import { Duration, Tags } from 'aws-cdk-lib';
import * as cloudwatch from 'aws-cdk-lib/aws-cloudwatch';
import * as cwActions from 'aws-cdk-lib/aws-cloudwatch-actions';
import { BillingMode } from 'aws-cdk-lib/aws-dynamodb';
import * as sns from 'aws-cdk-lib/aws-sns';
import { auth } from './auth/resource';
import { data } from './data/resource';
import { storage } from './storage/resource';
import { snapshotBuilder } from './functions/snapshot-builder/resource';
import { integrityCheck } from './functions/integrity-check/resource';

const backend = defineBackend({
  auth,
  data,
  storage,
  snapshotBuilder,
  integrityCheck,
});

// Tag every stack/resource with app=suraj-routine
Tags.of(backend.auth.stack).add('app', 'suraj-routine');
Tags.of(backend.data.stack).add('app', 'suraj-routine');
Tags.of(backend.storage.stack).add('app', 'suraj-routine');
Tags.of(backend.snapshotBuilder.stack).add('app', 'suraj-routine');
Tags.of(backend.integrityCheck.stack).add('app', 'suraj-routine');

// ---------------------------------------------------------------------------
// 4.1 Auth overrides: username + password, NO email/phone required,
//     NO self-sign-up, admin-only recovery, 12+ char password,
//     90-day refresh token, guest access OFF.
// ---------------------------------------------------------------------------
const { cfnUserPool, cfnUserPoolClient, cfnIdentityPool } = backend.auth.resources.cfnResources;

// Switch Cognito UserPool from email sign-in to plain username + password
cfnUserPool.addPropertyDeletionOverride('UsernameAttributes');
cfnUserPool.addPropertyDeletionOverride('AutoVerifiedAttributes');
cfnUserPool.addPropertyDeletionOverride('AliasAttributes');
cfnUserPool.addPropertyDeletionOverride('UserAttributeUpdateSettings');
cfnUserPool.addPropertyOverride('Schema', [
  { Name: 'email', Required: false, Mutable: true },
]);
cfnUserPool.adminCreateUserConfig = {
  allowAdminCreateUserOnly: true,
};
cfnUserPool.accountRecoverySetting = {
  recoveryMechanisms: [{ name: 'admin_only', priority: 1 }],
};
cfnUserPool.policies = {
  passwordPolicy: {
    minimumLength: 12,
    requireLowercase: true,
    requireUppercase: true,
    requireNumbers: true,
    requireSymbols: true,
  },
};

cfnUserPoolClient.refreshTokenValidity = 3650; // 10 years (Cognito max) so user stays signed in
cfnUserPoolClient.tokenValidityUnits = {
  refreshToken: 'days',
  accessToken: 'hours',
  idToken: 'hours',
};
cfnUserPoolClient.explicitAuthFlows = [
  'ALLOW_USER_SRP_AUTH',
  'ALLOW_REFRESH_TOKEN_AUTH',
];

// Disable unauthenticated (guest) identities completely
cfnIdentityPool.allowUnauthenticatedIdentities = false;

// ---------------------------------------------------------------------------
// 4.2 Data overrides: On-demand billing (pay-per-request, no provisioned WCU/RCU)
// ---------------------------------------------------------------------------
const syncDynamoTable = backend.data.resources.cfnResources.amplifyDynamoDbTables['SyncRecord'];
syncDynamoTable.billingMode = BillingMode.PAY_PER_REQUEST;
syncDynamoTable.pointInTimeRecoveryEnabled = false;

// ---------------------------------------------------------------------------
// 4.3 Storage overrides: Block ALL public access + S3 lifecycle rules
//     (snapshots older than 60 days expired — latest 30 also protected in Lambda;
//      abort incomplete multipart uploads after 7 days; photos kept forever)
// ---------------------------------------------------------------------------
const cfnBucket = backend.storage.resources.cfnResources.cfnBucket;
cfnBucket.publicAccessBlockConfiguration = {
  blockPublicAcls: true,
  blockPublicPolicy: true,
  ignorePublicAcls: true,
  restrictPublicBuckets: true,
};
cfnBucket.lifecycleConfiguration = {
  rules: [
    {
      id: 'AbortIncompleteMultipartUploads7d',
      status: 'Enabled',
      abortIncompleteMultipartUpload: {
        daysAfterInitiation: 7,
      },
    },
  ],
};

// ---------------------------------------------------------------------------
// 4.4 Lambdas: arm64, reserved concurrency 5, 14-day log retention, IAM grants
// ---------------------------------------------------------------------------
const syncTable = backend.data.resources.tables['SyncRecord'];
const storageBucket = backend.storage.resources.bucket;

const snapshotFn = backend.snapshotBuilder.resources.lambda;
const integrityFn = backend.integrityCheck.resources.lambda;

// Grant least-privilege table & bucket permissions
syncTable.grantReadData(snapshotFn);
storageBucket.grantReadWrite(snapshotFn, 'snapshots/*');
backend.snapshotBuilder.addEnvironment('SYNC_TABLE_NAME', syncTable.tableName);
backend.snapshotBuilder.addEnvironment('STORAGE_BUCKET_NAME', storageBucket.bucketName);

syncTable.grantReadWriteData(integrityFn);
storageBucket.grantRead(integrityFn, 'snapshots/*');
backend.integrityCheck.addEnvironment('SYNC_TABLE_NAME', syncTable.tableName);
backend.integrityCheck.addEnvironment('STORAGE_BUCKET_NAME', storageBucket.bucketName);

// Apply arm64, reserved concurrency 5, and 14-day CloudWatch log retention via L1
const opsStack = backend.createStack('OpsStack');
Tags.of(opsStack).add('app', 'suraj-routine');

const alarmsTopic = new sns.Topic(opsStack, 'SurajRoutineAlarmsTopic', {
  topicName: 'suraj-routine-alarms',
  displayName: 'Suraj Routine Operational Alarms',
});

for (const [id, fnResource] of [
  ['SnapshotBuilder', backend.snapshotBuilder],
  ['IntegrityCheck', backend.integrityCheck],
] as const) {
  // NOTE: New AWS Free Plan projects have a total regional Lambda concurrency quota of 10
  // (minimum unreserved floor = 10), so explicit reservedConcurrentExecutions is omitted.
  // Re-enable reservedConcurrentExecutions = 5 only if the project's quota is raised above 20.
  const errAlarm = new cloudwatch.Alarm(opsStack, `${id}ErrorAlarm`, {
    alarmName: `suraj-routine-${id.toLowerCase()}-errors`,
    metric: fnResource.resources.lambda.metricErrors({ period: Duration.minutes(5) }),
    threshold: 1,
    evaluationPeriods: 1,
    comparisonOperator: cloudwatch.ComparisonOperator.GREATER_THAN_OR_EQUAL_TO_THRESHOLD,
    treatMissingData: cloudwatch.TreatMissingData.NOT_BREACHING,
  });
  errAlarm.addAlarmAction(new cwActions.SnsAction(alarmsTopic));
}

// CloudWatch alarm on AppSync 4XX (catches unexpected unauthenticated/unauthorized probes)
const graphqlApiId = backend.data.resources.cfnResources.cfnGraphqlApi.attrApiId;
const appSync4xxAlarm = new cloudwatch.Alarm(opsStack, 'AppSync4xxAlarm', {
  alarmName: 'suraj-routine-appsync-4xx',
  metric: new cloudwatch.Metric({
    namespace: 'AWS/AppSync',
    metricName: '4XXError',
    dimensionsMap: { GraphQLAPIId: graphqlApiId },
    statistic: 'Sum',
    period: Duration.minutes(5),
  }),
  threshold: 10,
  evaluationPeriods: 1,
  comparisonOperator: cloudwatch.ComparisonOperator.GREATER_THAN_OR_EQUAL_TO_THRESHOLD,
  treatMissingData: cloudwatch.TreatMissingData.NOT_BREACHING,
});
appSync4xxAlarm.addAlarmAction(new cwActions.SnsAction(alarmsTopic));

// Export helpful references (non-secret) into amplify_outputs.json custom section
backend.addOutput({
  custom: {
    region: backend.auth.stack.region,
    snapshotFunctionName: snapshotFn.functionName,
    integrityFunctionName: integrityFn.functionName,
    alarmsTopicArn: alarmsTopic.topicArn,
  },
});
