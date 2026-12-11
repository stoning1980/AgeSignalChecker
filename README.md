# Age Signal Checker (Jetpack Credentials Age Signals)

`com.baijiahu.test.age.signal.credentials` is a standalone Android app for the
Jetpack `androidx.credentials.agesignals` OS-level API mediated by Android
Credential Manager and Google Play Services (GMS Core).

It lives on an independent branch (`p/junjiang.j/credentials-agesignals`) with
its own `applicationId`, version numbering, `J`-badged icons, Play Store assets,
and build outputs so it can be installed and published alongside the existing
Google Play Age Signals apps (`0.0.3`, `0.0.4`, `0.0.6`) without affecting them.

## API flow

- Dependencies:
  - `androidx.credentials.agesignals:agesignals:1.0.0-alpha01`
  - `androidx.credentials.agesignals:agesignals-provider-play-services:1.0.0-alpha01`
- No calls run at startup. Tapping **Get age range** calls
  `AgeSignalManager.create(activity).getAgeRange(activity, GetAgeRangeRequest())`
  (passing an `Activity` context so `PlayServicesAgeSignalProvider` can launch
  `AgeSignalHiddenActivity` if UI consent is required).
- On success, displays `lowerAgeBound`, `upperAgeBound` (showing `null (open-ended)`
  when open-ended), `assuranceTier` (`ASSURANCE_TIER_UNSPECIFIED`, `ASSURANCE_TIER_A`,
  `ASSURANCE_TIER_B`), and call latency.
- On failure, displays the exception class, `GetAgeRangeException.type`, message,
  call latency, and troubleshooting hints (including GMS Core `>= 264400000`
  requirement for `GetAgeRangeProviderConfigurationException`).
- Results remain strictly in memory; nothing is logged, stored, or exported.

## Build and verify

Use JDK 17, Android SDK 36, Gradle 8.11.1, and Kotlin 2.2.20 (required by the
`agesignals:1.0.0-alpha01` AAR metadata). Minimum SDK is API 24.

```sh
./gradlew :app:assembleDebug :app:lintDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease :app:bundleRelease
```

Release outputs use the `-credentials-1.0.0-alpha01` suffix:
- `app/build/outputs/apk/release/app-release-credentials-1.0.0-alpha01.apk`
- `app/build/outputs/bundle/release/app-release-credentials-1.0.0-alpha01.aab`
- `app/build/outputs/mapping/release/mapping.txt`

See [play-store/listing.md](play-store/listing.md) for Play Store copy, icons,
screenshots, and Data Safety notes.
