# Play Console draft: Age Signal Checker (Jetpack)

- Application ID: `com.baijiahu.test.age.signal.credentials`
- App name: `Age Signal Checker (Jetpack)`
- API library: `androidx.credentials.agesignals:agesignals:1.0.0-alpha01` + `agesignals-provider-play-services:1.0.0-alpha01`
- Initial release version: `versionCode = 1` / `versionName = "1.0.0"`
- Artifact: `app/build/outputs/bundle/release/app-release-credentials-1.0.0-alpha01.aab`
- Deobfuscation mapping: `app/build/outputs/mapping/release/mapping.txt` (auto-embedded in AAB)

Requires Android 7.0 (API 24), as declared by the `androidx.credentials.agesignals` AARs,
and Google Play Services (`GMS Core >= 264400000`) for live responses.

## Store listing copy

**App name** (max 30 chars):
`Age Signal Checker (Jetpack)`

**Short description** (max 80 chars):
`Test Android Jetpack androidx.credentials.agesignals age-range signals.`

**Full description**:
Age Signal Checker (Jetpack) is a standalone developer test utility for the
Android Jetpack `androidx.credentials.agesignals` OS-level API mediated by
Android Credential Manager and Google Play Services (GMS Core).

Tap **Get age range** to call `AgeSignalManager.getAgeRange()` and inspect:
- Returned age range (`lowerAgeBound`, optional open-ended `upperAgeBound`)
- Assurance tier (`ASSURANCE_TIER_UNSPECIFIED`, `ASSURANCE_TIER_A`, `ASSURANCE_TIER_B`)
- Call latency in milliseconds
- Structured `GetAgeRangeException` types and troubleshooting hints

The app makes no API calls at startup, keeps results strictly in memory, does not
receive exact age or date of birth, and contains no ads, analytics, accounts, or
data collection.

## Ready-to-upload Play Console assets

- App icon (512x512 PNG): `play-store/play_store_icon_512.png` (cobalt/blue theme, `J` badge top-right)
- Feature graphic (1024x500 PNG): `play-store/feature_graphic_1024x500.png` (`J` badge bottom-right)
- Phone screenshots (1080x2340 PNG, captured from release APK on Android 17 device):
  - `play-store/screenshots/01-main-idle.png` — initial launch screen (`Not run`)
  - `play-store/screenshots/02-api-response.png` — live `Get age range` invocation result
  - `play-store/screenshots/03-privacy-policy.png` — in-app privacy policy dialog
- Privacy policy HTML: `privacy-policy.html` (host at a public HTTPS URL for Play Console)
- Category: Tools · Content rating: Everyone · Ads: No · In-app purchases: No
- Contact email: `stoning@gmail.com`

## Data Safety form summary

- Does your app collect or share any of the required user data types? **No**
- Results returned by `androidx.credentials.agesignals` are rendered transiently in
  memory only and never written to disk, logged, or transmitted off-device.

## Play Console release checklist

1. Create a brand-new app record in Play Console for `com.baijiahu.test.age.signal.credentials`
   (completely separate from the `0.0.3`, `0.0.4`, and `0.0.6` app records).
2. Host `privacy-policy.html` at a public HTTPS URL and link it under **App content → Privacy policy**.
3. Upload `play_store_icon_512.png`, `feature_graphic_1024x500.png`, and the screenshots under
   `play-store/screenshots/`.
4. Upload `app-release-credentials-1.0.0-alpha01.aab` (`versionCode = 1`, `versionName = "1.0.0"`).
5. For every subsequent upload on this branch, bump `versionCode` by 1 and update `versionName`.
