# AWS Setup & Operations Guide — Suraj Routine (V6.4)

> **Privacy note:** Never paste your AWS account ID, email address, password, session token, or one-time `aws login` URL into this repo or any log file.

## 1. Environment & Windows PATH Fix

AWS CLI v2 (`2.44.8`) is installed at:
```text
C:\Users\Admin\AppData\Local\Programs\Amazon\AWSCLIV2\aws.exe
```
A broken Python shim (`C:\Users\Admin\AppData\Local\Programs\Python\Python311\Scripts\aws.cmd`) currently precedes it on `PATH`. Either invoke the full `aws.exe` path above, or move `C:\Users\Admin\AppData\Local\Programs\Amazon\AWSCLIV2` **above** `Python311\Scripts` in **Windows Settings → System → About → Advanced system settings → Environment Variables → User `Path`**, then open a new terminal.

All regional resources live in your selected Region **`ap-south-1`**. Confirm anytime in **AWS Settings → View all projects → Overview → Additional Info → Region**.

## 2. Signing In & Renewing `aws login`

Credentials from `aws login` last **12 hours** and can be renewed for up to **90 days** without re-authenticating in the browser:

```powershell
& "C:\Users\Admin\AppData\Local\Programs\Amazon\AWSCLIV2\aws.exe" login --region ap-south-1 --profile suraj-aws
& "C:\Users\Admin\AppData\Local\Programs\Amazon\AWSCLIV2\aws.exe" sts get-caller-identity --profile suraj-aws
```

## 3. One-Time User Setup (Username + Password, No Email Required)

Self-sign-up is disabled (`allowAdminCreateUserOnly = true`). Create your single private user once after Phase 2 deploys:

1. Find your User Pool ID from the deployed Amplify outputs (or AWS Console → Cognito → User Pools in `ap-south-1`):
   ```powershell
   $aws = "C:\Users\Admin\AppData\Local\Programs\Amazon\AWSCLIV2\aws.exe"
   $poolId = (& $aws cognito-idp list-user-pools --max-results 10 --region ap-south-1 --profile suraj-aws --query "UserPools[?contains(Name, 'amplify')].Id | [0]" --output text).Trim()
   ```
2. Create your user (replace `<YOUR_USERNAME>` — do **not** pass `--user-attributes email=...`):
   ```powershell
   & $aws cognito-idp admin-create-user `
     --user-pool-id $poolId `
     --username "<YOUR_USERNAME>" `
     --message-action SUPPRESS `
     --region ap-south-1 `
     --profile suraj-aws
   ```
3. Set your permanent password (**12+ characters**, uppercase, lowercase, number, and symbol). Use `Read-Host -AsSecureString` so it is never saved in shell history:
   ```powershell
   $sec = Read-Host -Prompt "Enter new password (12+ chars, A-Z, a-z, 0-9, symbol)" -AsSecureString
   $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
   $pw = [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
   [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)

   & $aws cognito-idp admin-set-user-password `
     --user-pool-id $poolId `
     --username "<YOUR_USERNAME>" `
     --password $pw `
     --permanent `
     --region ap-south-1 `
     --profile suraj-aws
   Remove-Variable pw, sec
   ```

*(Optional TOTP MFA is supported and off by default; you can enable it from the app once signed in.)*

## 4. Forgot Password / Recovery

Email recovery is intentionally disabled (`admin_only`). To reset your password:
1. Run step 3 (`admin-set-user-password --permanent`) above using your `suraj-aws` login.
2. Offline fallback: your local database and local `.zip` export (**Settings → Advanced → Export a file**) always stay accessible even if you cannot sign in.

## 5. Attaching Alert Recipients (Budget & Operational Alarms)

Both topics are created in `ap-south-1` with **no email attached**:
- **Budget alerts ($3 / $5 / $10 per month):** SNS topic `suraj-routine-budget-alerts` (linked to AWS Budget `suraj-routine-monthly-budget`).
- **Lambda error & AppSync 4XX alarms:** SNS topic `suraj-routine-alarms`.

To attach an email or SMS recipient later:
1. Open the AWS Management Console → **Amazon SNS** (Region: `ap-south-1`).
2. Open **Topics** → select `suraj-routine-budget-alerts` (and/or `suraj-routine-alarms`).
3. Click **Create subscription** → choose Protocol (`Email` or `SMS`), enter your endpoint, and confirm the subscription.

## 6. Rolling Back a Web / OTA Release

- **Web hosting rollback (Git):**
  ```powershell
  git revert HEAD --no-edit
  git push origin main
  ```
  Amplify Hosting automatically rebuilds and publishes the reverted commit.
- **OTA rollback (Phase 4+):** Repoint `/ota/latest.json` at one of the 5 retained prior bundles under `/ota/bundles/<version>.zip` and re-sign the manifest (detailed in `docs/OTA.md`).

## 7. On-Demand Snapshot & Integrity Check

Both Lambdas run automatically on schedule:
- `snapshot-builder`: daily at **03:00 IST** (`cron(30 21 * * ? *)`). Retains the **latest 30** snapshots regardless of age, and prunes snapshots older than 60 days beyond those 30.
- `integrity-check`: weekly on **Sunday 03:30 IST** (`cron(0 22 ? * SAT *)`).

To invoke manually from the CLI:
```powershell
$aws = "C:\Users\Admin\AppData\Local\Programs\Amazon\AWSCLIV2\aws.exe"
$fn = (& $aws lambda list-functions --region ap-south-1 --profile suraj-aws --query "Functions[?contains(FunctionName, 'snapshot-builder')].FunctionName | [0]" --output text).Trim()
& $aws lambda invoke --function-name $fn --payload '{}' --region ap-south-1 --profile suraj-aws response.json
Get-Content response.json
Remove-Item response.json
```

## 8. Tearing Everything Down

To remove all AWS resources created for Suraj Routine:
1. Delete the Amplify app (this deletes connected hosting branches and triggers cleanup of Amplify-managed Gen 2 stacks):
   ```powershell
   & $aws amplify delete-app --app-id d3gh9cnja15i1d --region ap-south-1 --profile suraj-aws
   ```
2. Verify any remaining CloudFormation stacks tagged `app=suraj-routine` in `ap-south-1` and delete them if present.
3. Delete the AWS Budget `suraj-routine-monthly-budget` (Billing & Cost Management → Budgets) and SNS topic `suraj-routine-budget-alerts` (`ap-south-1`).
4. Remove the IAM role `AmplifyBackendRole-d3gh9cnja15i1d` after deleting the Amplify app.
5. Note: your local phone data, web `localStorage`, and local `.zip` exports remain untouched.

