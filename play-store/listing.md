# Play Console draft: Age Signal Checker 0.0.6

- Application ID: `com.baijiahu.test.age.signal.v06`
- Track: internal testing only, if separately authorized
- Initial local version: `1` / `1.0.0`

Requires Android 7.0 (API 24), as declared by the SDK 0.0.6 AAR.

**Short description**: Test the Play Age Signals SDK with simulated responses.

**Full description**: A developer test harness for the Google Play Age Signals SDK.
Compare synthetic mandatory and voluntary sharing, access results, age range tiers,
approval states, and SDK errors. The app shows simulated data only and does not
contact Play to request age signals, ask for real sharing consent, or transmit results.

**Assets**: `play_store_icon_512.png`, `feature_graphic_1024x500.png`, and synthetic
screenshots. Use this app's own verified privacy policy URL rather than reusing the
0.0.3 or 0.0.4 URL. Verify current Console requirements and disclosures before submission.

## If live testing is separately cleared

1. Confirm in writing that Play permits this proposed stand-alone test-only use and
   get separate authorization for a real integration. An internal track is not a
   policy exemption for the use of real signals. Do not publish a third similar app
   to production as a shortcut.
2. Verify the exact package is available in Play Console. Set up a new internal test
   record, its own Play App Signing/upload key registration, test accounts, track
   access, declarations and an unused version code before uploading. The existing
   0.0.3 and 0.0.4 apps stay on their own records.
3. Verify on a certified, updated Android device with an authorized test account and
   a Play-installed build. Compare eligible mandatory and voluntary scenarios and
   actual prompt/no-prompt behavior against the [request guide](https://developer.android.com/google/play/age-signals/request-age-signals).
   Consult [current regional guidance](https://developer.android.com/distribute/age-appropriate-experiences/regional-protections);
   do not infer location from a feature flag or assume reinstall resets consent.
4. A [license tester sideload](https://developer.android.com/google/play/age-signals/test-age-signals-api)
   with the exact configured package and active tester account can supplement, but
   not replace, the Play-installed smoke test. An ordinary sideload may yield
   `APP_NOT_OWNED`; keep environment failures separate from backend coverage.
5. Record non-identifying test outcomes only. Do not log, export, persist or share
   raw age responses or install IDs. Use synthetic screenshots for test deliverables.
   Compare the old apps only with authorization and account for differences in app
   IDs and Play settings. Mark unavailable cases unverified.
