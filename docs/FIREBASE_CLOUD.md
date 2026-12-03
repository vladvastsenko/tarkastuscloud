# Tarkastus Cloud Firebase configuration

The Cloud project is `tarkastus-cloud` (project number `425303240003`), Android package `fi.vladi.tarkastuscloud`. The app uses Firebase for identity and Premium verification. User-selected report folders are synchronized through Android's Storage Access Framework and Google Drive.

The `CLOUD_GOOGLE_SERVICES_JSON` GitHub Actions secret must contain the Cloud Android configuration and Google's web OAuth client. The local equivalent is `app/google-services.json`. Both are validated by `scripts/check-firebase.py` during preflight. Keep the existing Cloud signing key. Compare the permanent certificate and the Play App Signing certificate separately. After authorization, register any missing release SHA-1 and SHA-256 fingerprints and verify Google sign-in and Play Integrity with an installation from Play. The offline preview compiles with `-PofflinePreview=true` without Firebase configuration.

## Read-only verification

The December 3, 2026 run confirmed package registration and permanent signing fingerprints, Email/Password and Google sign-in, and disabled anonymous sign-in. It reported Firebase Auth without Identity Platform, client sign-up enabled and zero blocking triggers. App Check, Firestore database metadata, and Cloud Functions returned HTTP 403. The Firestore rules release returned HTTP 404. See the [audit job](https://github.com/vladvastsenko/tarkastuscloud/actions/runs/47112392363/job/144274267201).

An authorized project administrator can extend metadata verification with the existing short-lived federation:

1. In Google Cloud Console select `tarkastus-cloud`, then open **IAM & Admin → Roles → Create role**.
2. Create a project-level role named `Tarkastus Cloud audit metadata`. Add only `firebaseappcheck.playIntegrityConfig.get`, `firebaseappcheck.services.get`, `datastore.databases.getMetadata`, `firebaserules.releases.get`, `firebaserules.rulesets.get`, and `cloudfunctions.functions.list`. Review the permission list before saving.
3. In **IAM & Admin → IAM**, grant that custom role to the existing principal `tarkastus-cloud-audit@tarkastus-cloud.iam.gserviceaccount.com`. Keep the existing repository and branch restriction on GitHub Workload Identity Federation. Leave the existing Auth and Firebase Android metadata permissions in place.
4. In GitHub Actions, run **Firebase read-only connection check** from `main`. Read the individual metadata checks in the log. If a service still returns 403, inspect that API's reason in Cloud Console. If the rules release still returns 404, inspect **Firestore Database → Rules** and confirm that the default database and an active rules release exist. API activation, database creation and deployment require separate approval.
5. Remove the added role binding when temporary verification is complete. There is no need to issue a long-lived service account key or grant access to Firestore documents.

## Release verification

In a separately authorized test project or test environment, verify Email/Password and Google registration through the intended Premium path, existing-account sign-in, explicit deletion and web-request deletion. Check that the registration guard matches whichever release features are enabled. The repository's blocking trigger requires Identity Platform and should be activated only once the intended registration path is ready. Test individual account deletion so the cleanup trigger runs, then verify registration data cleanup and the purchase hash marker retention policy. For App Check, verify Play Integrity on a Play-installed build, the callable functions in `europe-west1`, and the active Firestore rules. Review deployment and billing changes separately from these checks.

References: [App Check IAM permissions](https://docs.cloud.google.com/iam/docs/roles-permissions/firebaseappcheck), [Firestore IAM permissions](https://firebase.google.com/docs/firestore/security/iam), [Firebase Rules IAM permissions](https://docs.cloud.google.com/iam/docs/roles-permissions/firebaserules), [Identity Platform blocking functions](https://firebase.google.com/docs/auth/extend-with-blocking-functions).
