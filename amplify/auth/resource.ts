import { defineAuth } from '@aws-amplify/backend';

/**
 * Single-user private auth for Suraj Routine.
 * NOTE: amplify/backend.ts overrides the underlying Cognito UserPool so that:
 *  - Plain username + password is used (no email/phone required)
 *  - Self-sign-up is disabled (allowAdminCreateUserOnly = true)
 *  - Account recovery is admin_only (no email recovery)
 *  - Password policy enforces 12+ chars with upper/lower/number/symbol
 *  - Refresh token validity is 90 days
 *  - Identity Pool guest access (allowUnauthenticatedIdentities) is OFF
 */
export const auth = defineAuth({
  loginWith: {
    email: true,
  },
  multifactor: {
    mode: 'OPTIONAL',
    totp: true,
  },
});

