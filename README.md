# Age Signal Checker 0.0.6

`com.baijiahu.test.age.signal.v06` is a standalone Android test harness for the
Google Play Age Signals API. It can be installed alongside the published
[0.0.3](https://play.google.com/store/apps/details?id=com.baijiahu.test.age.signal.legacy)
and [0.0.4](https://play.google.com/store/apps/details?id=com.baijiahu.test.age.signal)
apps. Those apps exercise the older single-check and access-plus-check APIs,
respectively, and are not a baseline for current Play regional coverage.

## Synthetic scenarios

The app calls the SDK's `FakeAgeSignalsManager`, not the real Play backend.
Select a synthetic scenario, then run the actions independently:

1. **Get applicable age features** is optional. An empty feature set or a lookup
   error does not prevent an access request; `MANDATORY_SHARING` does not grant access.
2. **Request age signals access** clears any old grant. Only `SHARED` enables the check.
   `NOT_SHARED` and `VERIFICATION_REQUIRED` leave it disabled. The fake does not show a Play prompt.
3. **Check age signals** shows age bounds, the source tier, approval status and the
   last approved change's effective UTC date, and whether an install ID is present.
   A null upper bound can indicate an open-ended range; a present install ID is not a
   revocation. Changing the scenario clears all previous output.

Compare mandatory and voluntary Digital ID adult fixtures (`TIER_D` vs `TIER_A`)
and the assessed `TIER_C` fixture. Supervised `TIER_B` fixtures exercise approval,
pending and declined, including the older approval date and redacted install ID.
Other fixtures exercise denial, verification, nullable results, feature lookup
network errors, unknown feature codes and `DEVICE_NOT_SUPPORTED`.

## Build and verify

Use JDK 17, Android SDK 36, and Gradle 8.11.1. The SDK 0.0.6 AAR manifest requires
Android 7.0 (API 24), despite the integration guide currently saying API 23.
The wrapper JAR is ignored by Git;
use a provisioned matching wrapper or an installed Gradle 8.11.1 distribution.

```sh
./gradlew :app:assembleDebug :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease :app:bundleRelease
```

The release outputs use the `-0.0.6` suffix and R8 emits `mapping.txt`. Use local
release signing for on-device verification, then launch the minified APK on API 36
and exercise each action. Use synthetic results only for screenshots and reports.
Never share the signing key, store passwords, or live age data.

## Live verification is a separate step

Passing the synthetic tests does not validate real Play prompts, account eligibility,
regional rollout or backend responses. Do not bind a real manager or upload before
confirming the test-only use with Google Play and getting separate approval. See the
[Age Signals terms](https://developer.android.com/google/play/age-signals/overview#terms-service)
and the [Play checklist](play-store/listing.md). This harness does not submit
significant changes, consume revocation reports, or use tracking IDs.
