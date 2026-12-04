# Age Signal Checker 0.0.6

`com.baijiahu.test.age.signal.v06` is a standalone Android test harness for the
Google Play Age Signals API. It can be installed alongside the published
[0.0.3](https://play.google.com/store/apps/details?id=com.baijiahu.test.age.signal.legacy)
and [0.0.4](https://play.google.com/store/apps/details?id=com.baijiahu.test.age.signal)
apps. Those apps exercise the older single-check and access-plus-check APIs,
respectively, and are not a baseline for current Play regional coverage.

## Live Google Play flow

The app uses the real manager from `AgeSignalsManagerFactory`. It makes no Age
Signals calls at startup. Each action runs only when explicitly selected:

1. **Get applicable age features** is optional. An empty feature set or a lookup
   error does not prevent an access request; `MANDATORY_SHARING` does not grant access.
2. **Request age signals access** clears any old grant. Only `SHARED` enables the check.
   `NOT_SHARED` and `VERIFICATION_REQUIRED` leave it disabled. Google Play decides
   whether to show a sharing prompt or require verification.
3. **Check age signals** shows age bounds, the source tier, approval status and the
   last approved change's effective UTC date, and whether an install ID is present.
   A null upper bound can indicate an open-ended range. The raw install ID is never
   rendered or retained. The app keeps results in memory and does not log or export
   them.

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
release signing for on-device verification. The instrumentation suite injects the
SDK fake; the app itself has no fake mode. A sideloaded release can exercise the
real SDK error path but may return `APP_NOT_OWNED` (`-9`). Never share signing
credentials or live age data in screenshots or reports.

## Google Play verification

Before distribution or testing with real account data, confirm that the planned
use satisfies the [Age Signals terms](https://developer.android.com/google/play/age-signals/overview#terms-service).
Successful responses and Play prompts must be verified separately on an eligible
Play-installed build with authorized test accounts. See the
[Play checklist](play-store/listing.md). This harness does not submit significant
changes or consume revocation reports.
