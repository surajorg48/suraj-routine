# AWS Cost Notes — Suraj Routine (V6.4)

> Architecture rule: **pay-per-request / serverless services only** — no EC2, no RDS, no NAT gateways, no provisioned DynamoDB capacity, and no always-on resources.

## Account Plan Terms

- **Current project plan:** `FREE` plan with **$100.00 USD** credits expiring **`2027-06-28`**.
- Under AWS's new Free Plan, usage draws from the credit pool and the plan pauses/suspends if credits are depleted or expire (up to 6 months or credits exhausted, whichever comes first). On a Paid Plan, credits apply first and standard pay-as-you-go rates apply thereafter.
- **Offline guarantee:** Whether the AWS project is active, paused, or expired, **Suraj Routine keeps working fully offline** (workouts, timers, habits, water, diet, progress, and local `.zip` exports do not depend on AWS).

## Service-by-Service Allowances & Billing

*(Pricing checked against official `aws.amazon.com` pages on 2026-12-28. Exact `ap-south-1` per-unit rates where not confirmed directly are marked `unverified`.)*

| Service | No-duration-limit monthly free allowance | Time-limited / Free Plan allowance | Billed after allowance |
|---|---|---|---|
| **Amplify Hosting (Gen 2)** | `unverified` (note: AWS docs publish a $0 Basic plan for Gen 3 — 5 vCPU-hr, 400 GB-hr, 100 GB transfer, 1M requests; Gen 2 build-minute / GB-served free tier terms in `ap-south-1` were not confirmed directly) | Covered by Free Plan credits until `2027-06-28` | Build minutes + GB served + storage (`unverified` exact `ap-south-1` Gen 2 rate) |
| **Amazon Cognito (User Pools — Lite / Essentials)** | 10,000 MAUs/mo (direct/social sign-in; 50 MAUs for SAML/OIDC federation) | Same | **$0.015 / MAU** beyond 10,000 (Essentials); SMS MFA billed separately via SNS (not used here) |
| **AWS AppSync** | None confirmed | 12-month free tier on new accounts (exact Gen 2/2026 block count `unverified`) | **$4.00 / million** queries/mutations; **$2.00 / million** real-time updates; **$0.08 / million** connection minutes |
| **Amazon DynamoDB (On-Demand)** | 25 GB Standard storage (note: the 25 WCU/25 RCU allowance is for *provisioned* mode; this app uses **On-Demand** `PAY_PER_REQUEST`) | 15 GB data transfer out (12 months); 1 GB/mo thereafter | **~$1.25 / million** WRUs, **~$0.25 / million** RRUs, **~$0.25 / GB-month** storage (`unverified` exact `ap-south-1` rate) |
| **AWS Lambda** (arm64, 256 MB, concurrency 5) | 1M requests/mo + 400,000 GB-seconds/mo + 512 MB `/tmp` | Same | Standard per-request + GB-second compute rate (`unverified` exact `ap-south-1` rate) |
| **Amazon S3** | None confirmed | 12-month free tier: 5 GB S3 Standard, 20,000 GET, 2,000 PUT/COPY/POST/LIST | **~$0.023 / GB-month** Standard storage (first 50 TB); request + data transfer out tiers (`unverified` exact `ap-south-1` rate) |
| **Amazon EventBridge (Scheduler)** | Up to 14M scheduler invocations/mo | Same | Custom event bus ingress/egress rates (`unverified` for cron rules used by Amplify `schedule`) |
| **Amazon CloudWatch Logs** | 5 GB ingestion/archive/Logs Insights scan + 1M API requests + 10 custom metrics | Same | Standard per-GB ingestion & storage (log retention set to **14 days**) |

## Existing Guardrails

- Existing budget `suraj-routine-monthly-budget` and SNS topic `suraj-routine-budget-alerts` are left unchanged (no additional budgets or cost alerts added per Amendment 1).
- DynamoDB uses `PAY_PER_REQUEST`.
- Lambdas use `arm64`, 256 MB memory, 60 s timeout, 14-day log retention, no VPC/NAT. (`reservedConcurrentExecutions` omitted because this project's Free Plan regional Lambda concurrency quota is already capped at 10, the minimum unreserved floor.)
- S3 aborts incomplete multipart uploads after 7 days; `snapshot-builder` keeps the latest 30 snapshots and prunes older snapshots past 60 days beyond those 30.
