# AWS Cost Notes — Suraj Routine (V6.4)

## Architecture Cost Profile (Single User, `ap-south-1`)

All services are strictly **pay-per-request / serverless** — zero EC2 instances, zero RDS databases, zero NAT gateways, zero provisioned DynamoDB capacity, and zero always-on resources.

| Service | Usage Estimate (1 user / month) | Estimated Monthly Cost (USD) |
|---|---|---|
| **Amplify Hosting** | ~2–5 builds/mo (~2 min each), <1 GB served | **$0.00 – $0.25** (usually within Free Tier) |
| **Amazon Cognito** | 1 MAU (`allowSelfSignUp = false`) | **$0.00** (Free Tier: 10,000 MAUs for Essentials / 50,000 legacy) |
| **AWS AppSync** | ~5,000–15,000 GraphQL ops/mo | **$0.00 – $0.06** |
| **Amazon DynamoDB** (`PAY_PER_REQUEST`) | <10 MB storage, ~10k writes / 20k reads | **$0.00 – $0.05** |
| **Amazon S3** | Photos (~200 MB) + 30–60 zip snapshots (~50 MB) | **$0.01 – $0.03** |
| **AWS Lambda** (arm64, 256 MB, concurrency 5) | ~30 daily snapshots + ~4 weekly checks (~60 GB-s/mo) | **$0.00** (within 400,000 GB-s free tier) |
| **Amazon CloudWatch** (14-day logs + 3 alarms) | <10 MB logs/mo + 3 standard alarms | **$0.00 – $0.30** |
| **Amazon SNS** | Near-zero notifications (alerts only) | **$0.00** |
| **AWS Budgets** | 1 budget (`suraj-routine-monthly-budget`) | **$0.00** (first 2 budgets free) |
| **Estimated Total** | | **~$0.01 – $0.70 / month** |

*(Actual charges are covered by your project's $100 Free Tier credits while active.)*

## Guardrails Configured

- **AWS Budget:** `suraj-routine-monthly-budget` ($10/month limit) with `ACTUAL` alerts at **30% ($3)**, **50% ($5)**, and **100% ($10)** publishing to SNS topic `suraj-routine-budget-alerts`.
- **DynamoDB:** Explicit `PAY_PER_REQUEST` billing mode (no idle WCU/RCU charges).
- **Lambda:** `arm64`, 256 MB memory, `reservedConcurrentExecutions = 5`, 60 s timeout, no VPC/NAT.
- **CloudWatch Logs:** 14-day retention on both Lambda log groups.
- **S3 Lifecycle:** `AbortIncompleteMultipartUploads7d` aborts orphaned uploads after 7 days. `snapshot-builder` deletes snapshots older than 60 days **only when more than 30 snapshots exist** (keeps the latest 30 snapshots safe even during long breaks; photos are kept forever).
- **Tagging:** All resources tagged `app=suraj-routine`.

## After Free Credits Expire (`2027-06-28`)

Your project is on the **FREE** plan with **$100.00 USD** credits expiring **2027-06-28**.
- Before or around `2027-06-28`, review **AWS Settings → Billing** to decide whether to upgrade to the paid plan (~<$1/month at single-user usage) or keep a spend limit / tear down AWS resources.
- If the plan expires or pauses your project, **Suraj Routine keeps working 100% offline** — logging workouts, timers, habits, water, diet, progress, and local `.zip` exports do not depend on AWS.

