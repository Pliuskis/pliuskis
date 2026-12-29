# Analytics
**Last verified**: 2026-12-25 (PLIUS-120: the photo-to-care funnel, Firebase Analytics on both apps)
**Scope**: the 3 funnel events of the scan flow, the consent prompt, the account-menu toggle, and the Firebase setup on Android and iOS.

## Summary
The apps measure how many scans start, show a result and get confirmed. They send three events to Firebase Analytics
through one shared, consent-gated tracker. Collection is off until the user taps "Allow" in the consent dialog, which the
signed-in home shows once. The account menu has a "Share usage data" toggle that changes the answer at any time. No
photo, name, email, user ID, scan ID, species or location is ever sent.

### How it works
1. `core/domain` (`lt.setkus.pliuskis.core.analytics`) holds the ports: `AnalyticsTracker.track(event)`, the sealed
   `AnalyticsEvent`, `AnalyticsConsent` (`answer: StateFlow<ConsentAnswer>`, `set(answer)`; `ConsentAnswer` is
   `UNKNOWN`, `GRANTED`, `DENIED`), `AnalyticsSink` (a tracker that can also `reset()`), `AnalyticsDataReset` and the
   `ConsentGatedAnalyticsTracker`, which forwards an event to the sink only while the answer is `GRANTED`.
2. `ScanViewModel` takes an `AnalyticsTracker` (default: a no-op) and sends the events below.
3. `core/data` `dataModule` binds `AnalyticsTracker` to the gated tracker over the platform `AnalyticsSink`, and
   `AnalyticsDataReset` to that sink. `SignOutUseCase` and `DeleteAccountUseCase` call `reset()` after they clear the
   session, which is Firebase's `resetAnalyticsData`.
4. Android: `SharedPreferencesAnalyticsConsent` stores the answer (not a secret), `FirebaseAnalyticsSink` logs events.
   `firebaseAnalyticsSink(...)` initialises Firebase from `FirebaseSettings` (BuildConfig values) and returns a no-op sink
   when a value is empty or `dummy`. It collects the answer: GRANTED turns collection on and `analytics_storage` to
   granted; anything else turns collection off. `ad_storage`, `ad_user_data` and `ad_personalization` are always denied.
5. iOS: `UserDefaultsAnalyticsConsent` stores the answer. `AnalyticsTransport` (Kotlin protocol, `core/data` iosMain) is
   implemented in Swift by `FirebaseAnalyticsTransport` over FirebaseAnalytics (SwiftPM, the variant without IDFA
   support). `PliuskisApp.init` configures Firebase from the Info.plist keys `FirebaseApiKey`, `FirebaseAppId` and
   `FirebaseProjectId` and hands the transport over with `registerAnalyticsTransport` before `initShared`; with dummy
   values it registers nothing and the sink is a no-op. `IosAnalyticsSink` applies the answer like Android. Swift
   reads and sets the answer through `AnalyticsConsentSetting` (`createAnalyticsConsent()`), as `DomainConsentAnswer`.
6. The consent dialog (Android `AnalyticsConsentDialog`, iOS `analyticsConsentAlert`) shows while the answer is
   `UNKNOWN` on the signed-in home. The toggle sits in the account menu (Android `AccountMenu(consent = ...)`, iOS
   `AccountActions.consent`).

## Events
| Event | Param | Sent when |
| --- | --- | --- |
| `scan_started` | `photo_count` (1 to 3) | `scan(photos)` really starts a scan. A scan ignored while one runs, `retry()` and `tryAgain()` send nothing. |
| `scan_result_shown` | `confidence`: `very_likely`, `probably`, `not_sure` or `no_plant` | A live scan reaches `Identified`, `LowConfidence` (band of the first candidate) or `NoPlantFound`, and when `openReady` or `openOldestReady` shows a kept scan's result. Errors, `Kept` and a cancelled scan send nothing. |
| `scan_result_confirmed` | `confidence`: the band of the confirmed candidate | `confirm()` or `choose(speciesId)` returns a target. A choice in search by name sends nothing. |

No other param is allowed. `setUserId` is never called.

## Consent
- The answer lives on the device (Android SharedPreferences, iOS UserDefaults) and survives restarts.
- Default off: Android manifest `firebase_analytics_collection_enabled=false`, `google_analytics_adid_collection_enabled=false`
  and the `google_analytics_default_allow_*` consent-mode defaults all `false`; the `AD_ID` permission is removed. iOS
  Info.plist `FIREBASE_ANALYTICS_COLLECTION_ENABLED` is false with the matching `GOOGLE_ANALYTICS_DEFAULT_ALLOW_*`
  keys; the app links no AdSupport and has no `NSUserTrackingUsageDescription`.
- Debug UI test scenarios on iOS: `signedInConsentUnknown`, `signedInConsentGranted`, `signedInConsentDenied`, over an
  in-memory consent; `uiTestScenario.consent` shows the stored answer.

## Owner steps
1. Create the Firebase project with the Android app `lt.setkus.pliuskis` and the iOS app.
2. In Google Analytics turn off Google Signals and ads personalisation, and set the data retention.
3. Android: `FIREBASE_API_KEY`, `FIREBASE_APP_ID`, `FIREBASE_PROJECT_ID` in `secrets.properties`. iOS: the same keys in
   `Secrets.xcconfig`. For releases, put the same values in the GitHub environment `release`.
4. Build the dashboard: a funnel exploration `scan_started` to `scan_result_shown` to `scan_result_confirmed`, and a
   cohort retention report for D1, D7 and D30.

## Key files
- `core/domain/.../core/analytics/`
- `core/presentation/.../scan/ScanViewModel.kt`
- `core/data/src/androidMain/.../data/analytics/`, `core/data/src/iosMain/.../data/analytics/`
- `shared/src/iosMain/.../AnalyticsEntryPoint.kt`
- `feature/signin/.../AnalyticsConsentDialog.kt`, `AccountMenu.kt`
- `iosApp/iosApp/AnalyticsConsentModel.swift`, `FirebaseAnalyticsTransport.swift`, `LiveSession.swift`

## Gotchas & decisions
- Firebase is set up from config values, not a committed `google-services.json` or `GoogleService-Info.plist`.
- The seven later funnel steps (plant saved, "Where it lives" answered, reminder done, reminder snoozed, soil still wet,
  Premium offer shown, trial started) each add an `AnalyticsEvent` and send it through the same tracker when the feature exists.
- Events sent while the answer is not `GRANTED` are dropped, not queued.
- `AnalyticsSink` is created at start so a stored answer is applied before the first event.
