# Tarkastus Cloud Premium verification

The Node.js 22 functions target `tarkastus-cloud` in `europe-west1`. Production deployment status is tracked in the [Firebase audit guide](../docs/FIREBASE_CLOUD.md).

Use `npm ci`, `npm test`, and `npm audit --omit=dev` with the committed lockfile. The tests cover the server's entitlement policy, registration claims and deletion cleanup. Test the live purchase and account flows separately using licensed test accounts after approval.

`verifyPremium` reads the authenticated Firebase UID and validates the subscription with the Google Play Developer API. The client sends the purchase token and uses a SHA-256 hex account or registration-session identifier in Play Billing. The returned entitlement is short-lived. The server requires App Check for callable flows and uses Application Default Credentials for Play subscription reads and acknowledgement. Use a dedicated deploy-time identity, configure `GOOGLE_WEB_CLIENT_ID` for the Cloud OAuth client, and keep credentials out of Git.

Before enabling checkout, verify binding across account switches and reinstalls, pending purchases, acknowledgement, cancellation, expiry, refund and cleanup. Test deletion with an individual Firebase user deletion so the Auth trigger runs. Production Firebase changes and real checkout require separate approval.
