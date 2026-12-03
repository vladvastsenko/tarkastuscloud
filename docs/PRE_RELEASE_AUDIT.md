# Cloud release audit — 2026-12-03

Scope: Tarkastus Cloud only. No APK/AAB build or Firebase deployment in this audit.
Free: all reports, PDF and local ZIP. Premium: no ads and Drive collaboration.

## Source changes
- Auth deletion trigger scrubs registration records and permits. A minimal purchase hash marker and deletion timestamp prevent purchase reuse; disclose this retention, establish a justified retention schedule and review expired purchase markers before production. Deploy and test the trigger first. Individual Admin SDK deletion emits events; bulk deleteUsers does not. Google Play subscription cancellation is separate from deletion.
- Enforce App Check on verifyPremium; validate Play-installed release App Check before checkout.
- In-app privacy policy link (14 UI languages); report deletion confirmation (14 languages).
- Bound PDF decoding of camera images and logos; originals unchanged. Actual 100+ photo stress test pending.
- Audit workflow covers all app source and test changes, server tests and locale check.

## Verified by code review, not live service test
- Firestore rules deny direct client access; billing 8.1.0; UID-bound short-lived entitlement; debug-only developer override; UMP gate and installation-wide 20-PDF counter; no preview counts.
- ZIP extraction checks normalized paths, entry count, inflated size, CRC and marker; restore retains previous copy. Drive sync compares hashes, retains conflicts and checks Premium.
- App uses API 36; current signed developer APK is debug and not a Play production bundle.

## Open release gates
- Verify live Auth/App Check, individual and web deletion, registration records and purchase retention policy; do not bulk-delete users.
- Play signing decision, release AAB, 16 KB compatibility and release permissions; version and production flags.
- End-to-end billing, cancellation, restore, UMP and AdMob production settings.
- Device tests: Drive two-device conflicts and network interruption, local ZIP round-trip, 100–200 photo PDFs, existing data after upgrade, full language/UI checks. Review long captions, missing photos and PDF filename collisions.
- Data safety declaration, privacy policy, published URLs, review access, listing assets and closed-test eligibility.
