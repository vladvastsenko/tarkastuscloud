# Tarkastus Cloud

## Premium without a Tarkastus account

Cloud opens directly after language and the guide reminder. Google Play buys/restores
`tarkastus_cloud_premium` (base plan `monthly`); the app does not load Firebase or register
a Tarkastus account. A completed purchase must be signed by Play and acknowledged.
Enable actual checkout explicitly with `-PpremiumCheckout=true` and the Cloud Play
Console public RSA key in `-PcloudPlayLicenseKey=...`. Configure the matching
subscription/base plan and a Play test track before exercising purchase, restore and refund.
Private signed debug builds use `-PcloudDeveloperTest=true -PpremiumCheckout=false`:
no signup, real payment or production ads. Do not distribute that build in Play.

A confirmed online purchase provides up to seven days of local offline work, not
a promise that the subscription remains active for seven more days. A completed
Play check with no active purchase revokes it; network failures do not extend it.
Drive needs a fresh online entitlement and Android file picker grants. Users choose
the shared and personal folders again after upgrading from the retired account flow;
ordinary reports and photos stay on the device. Shared folders expose only finished
PDFs; the offline installation trial does not unlock Drive. Local personal ZIP and private Drive backups are Premium-only and live outside inspector settings. Free can save a generated PDF locally without opening Drive. Old Firebase server source remains historical and unmodified;
no server accounts or data are removed by this update.

## Google Play release candidate 0.1.16 (17)

- App identity: `fi.vladi.tarkastuscloud`, Android 8 (API 26) minimum, target API 36.
  The candidate starts from QA 0.1.15's exact feature commit and includes the
  later inspector/PDF and Premium-only backup changes. It does not contain
  the development trial override or Google sample advertising IDs in the Play build.
- The [Cloud Play AAB workflow](.github/workflows/cloud-play-aab-0116.yml)
  validates an unsigned R8 build with no production credentials. It does **not**
  publish that build as an artifact. For a signed bundle it requires the existing
  Cloud upload-keystore secrets plus `CLOUD_PLAY_LICENSE_KEY`: the Base64 RSA
  public licensing key from the **Cloud** entry in Play Console. Do not copy
  a key from another app or share signing credentials in chat.
- The workflow verifies the package, version, API, 16 KB bundle and ELF
  alignment, and the known Cloud signing certificate before staging the AAB.
  It never edits or uploads to Play Console.
- Before first upload, confirm the expected upload certificate in Play App
  Signing. Create the Cloud-specific Premium subscription and monthly base plan
  using the identifiers above, then validate purchase, acknowledgement, restore,
  expiration, and Drive/Premium access with Play license testers. The Play
  service and production AdMob consent/live ads were not exercised by CI.
- Listing: **Business**; declare **contains ads**. Use
  [Cloud privacy policy](https://vladi.fi/tarkastus-cloud/privacy/) and
  [app-ads.txt](https://vladi.fi/app-ads.txt). Complete Data safety using
  the actual build, including the
  [Google Mobile Ads disclosures](https://developers.google.com/admob/android/privacy/play-data-disclosure).
  The app has no separate Tarkastus account. User-selected file sharing through
  the system picker does not create one.
- [Google Play target API policy](https://developer.android.com/google/play/requirements/target-sdk)
  and [16 KB guidance](https://developer.android.com/guide/practices/page-sizes).
