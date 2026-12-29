# Play Console draft: Age Signal Checker 0.0.6

- Application ID: `com.baijiahu.test.age.signal.v06`
- Track: internal testing only, if separately authorized
- Live build version: `4` / `1.0.3`

Requires Android 7.0 (API 24), as declared by the SDK 0.0.6 AAR.

**Short description**: View age-range signals shared by Google Play for SDK testing.

**Full description**: Age Signal Checker 0.0.6 tests the Google Play Age Signals
SDK. It requests access through Google Play and displays the age range and
related signals Google Play shares with the app. Results depend on eligibility
and sharing settings. The app does not independently verify your age or display
your exact age or date of birth.

**Assets**: `play_store_icon_512.png`, `feature_graphic_1024x500.png`, and two
1080 × 1920 English phone screenshots featuring cropped views of the 1.0.3
release build. Each includes a short caption and the unbadged app icon:

1. `play-store/screenshots/01-main-idle.png` — main screen before requesting access.
2. `play-store/screenshots/02-privacy-policy.png` — how the in-app privacy policy describes results and storage.

**Privacy policy URL**: `https://stoning1980.github.io/AgeSignalChecker/privacy-policy-0.0.6.html`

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
