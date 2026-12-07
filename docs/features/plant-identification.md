# Plant identification: scan a plant and confirm it
**Last verified**: 2026-12-07 (see_what_my_plant_is_and_confirm_it / PLIUS-98, PLIUS-92, PLIUS-168; scan_progress_offline_queue / PLIUS-97, shared scan progress; PLIUS-167, kept scans; PLIUS-97, iOS scan screens; PLIUS-97, Android scan screens; PLIUS-167, iOS ready results; sign_in_before_scanning STORY-1 / PLIUS-187: a scan uses only the signed-in identity)
**Scope**: the scan API contract, the signed-in scan identity, the shared scan logic, the result screens (confident, low
confidence, no plant found, garden plant), the Not my plant sheet, the care card and search placeholders, the interim
states and the Debug entries, on Android and iOS.

## Summary
A person sends 1 to 3 photos of a plant and sees what it is: the common name large, the Latin name small, and how sure
the app is in words ("Very likely", "Probably", "Not sure"), never as a percentage. When the first candidate scores
0.70 or more, "Yes, that's it" opens its care card; below that the screen asks "Is it one of these?" with up to 3
options. "Not my plant" (or "None of these") opens a sheet with "Retake photo" and "Search by name". A photo without a
plant gets tips, and a garden plant gets a note and "Save with basic care". A scan needs a signed-in session: it is
signed with the signed-in user's identity of the Cognito identity pool, and the app never asks for a guest identity. Both apps show the same screens and words (Figma file
`nOjjAlAbCtdCXmheQkupqc`: confident `10-10`, low confidence `10-11`, no plant `10-12`, garden `10-13`, sheet `10-14`,
journey J1 `12-2`).

The camera (PLIUS-94), care cards (PLIUS-57), search by name (PLIUS-99), the offline queue (PLIUS-97) and photo
shrinking (PLIUS-96) are not built yet. The result screens are reached only through Debug entries.

### How it works
1. **Scan API** (`rsetkus/pliuskis-backend`, Terraform output `scan_api_url`): `POST /scan` with
   `{"photos":[{"data":"<base64 JPEG or PNG>"}]}`, 1 to 3 photos of at most 1,048,576 bytes each, signed with SigV4
   (service `execute-api`). It answers `outcome` `identified` (1 to 5 `candidates` in display order, each with
   `speciesId`, `latinName`, `commonName` or null, `otherCommonNames`, `score` 0..1, `gardenPlant`,
   `referencePhotos`) or `no_plant`. Errors: 400 `bad_request`, 413 `photo_too_large`, 415 `unsupported_photo`, 503
   `identification_unavailable`. `GET /health` says whether the caller is a guest or signed in.
2. **Signed-in identity only.** `ScanCredentials` (`core/data`) gets temporary credentials from the identity pool for
   the stored session's ID token (`GetId` and `GetCredentialsForIdentity` with the user pool login), keeps them while
   they are valid for the same ID token, and refreshes a rejected session once through the `Authenticator`. Without a
   stored session it calls nothing and the scan fails with `ScanSignInRequiredException`, which `ScanViewModel` shows
   as `Error(FAILED)`. The app reaches the scan only when signed in (see [first-launch.md](first-launch.md)).
3. **Repository and use case.** `ScanApiRepository` posts the photos, calls `onPhotosSent` when the body is sent, and
   maps answers to `ScanResult` and errors to `PhotoTooLargeException`, `UnsupportedPhotoException`,
   `IdentificationUnavailableException` (503) and `ScanNetworkException` (no connection, timeout).
   `IdentifyPlantUseCase` wraps it in `Flow<Either<Throwable, ScanResult>>`.
4. **ScanViewModel** (`core/presentation`, `ScanViewModel(identifyPlant, scanAttempts, keptScans, connectivity,
   clock)`) owns `ScanState`: `Capturing` -> `scan(photos)` -> `Analysing` (the steps and the slow flag, see Scan
   progress) -> `Identified` (first candidate >= 0.70; `gardenPlant` from that candidate), `LowConfidence` (first 3
   candidates, each with its own band), `NoPlantFound`, `Kept` (no connection at `scan`, a network failure or
   timeout, or 503; see [scan-queue.md](scan-queue.md)) or `Error` (`PHOTO_TOO_LARGE`, `UNSUPPORTED_PHOTO`,
   `FAILED`). `openReady(scanId)` and `openOldestReady()` show a kept scan's ready result. `retry()` sends the same
   photos again from `Error FAILED` (a kept scan is sent by itself);
   `tryAgain()` sends them again from a slow `Analysing`; `cancel()` and `retake()` stop the scan and return to
   `Capturing`; `confirm()` and `choose(speciesId)` return the `CareCardTarget` to open. A second `scan` while one
   runs is ignored. Every scan that ends records one outcome in the app's `ScanAttempts` (see Outcome recording).
5. **Screens.** The UI state holds meanings (`ConfidenceBand`, `ScanError`); each platform maps them to the same
   copy. Android: `ScanFlow` (`feature/scan`) collects the state, shows `ScanScreen` for it, the `NotMyPlantSheet`
   (a `ModalBottomSheet`) and the placeholders; system Back on a placeholder returns to the result, Back on a result
   retakes. `scanGraph` puts it in a navigation graph. iOS: `ScanFlow` (`iosApp`) is a `NavigationStack` with the
   result at its root, the placeholders pushed on it and the sheet presented over it; its content (`ScanPane`: the
   screen and the sheet) also sits in the welcome flow's stack, see iOS scan screens.
6. **Leaving a result.** The "Back to camera" button and "Retake photo" (screen or sheet) call `retake()` and then
   the host's `onRetake`, which returns to where the scan started. "Yes, that's it", "Save with basic care" and a
   tapped option open the care card placeholder; "Search by name" opens the search placeholder.

### Confidence bands
| Score of the shown candidate | `ConfidenceBand` | Copy |
|---|---|---|
| >= 0.70 | `VERY_LIKELY` | "Very likely" (the chip on the confident and garden screens) |
| >= 0.40 and < 0.70 | `PROBABLY` | "Probably" (on a list row) |
| < 0.40 | `NOT_SURE` | "Not sure" (on a list row) |

The confident/list decision uses the first candidate in the API's order. A garden plant below 0.70 shows the normal
list, without the garden note.

### Scan progress
`ScanState.Analysing(photos, steps, slow)` holds meanings only: `steps` is a `ScanSteps(upload, matches, care)` of
`StepStatus` (`WAITING`, `ACTIVE`, `DONE`); each platform maps them to its words.

| Moment | `upload` | `matches` | `care` |
|---|---|---|---|
| `scan(photos)`, the photos are being sent | `ACTIVE` | `WAITING` | `WAITING` |
| `onPhotosSent`, waiting for the answer | `DONE` | `ACTIVE` | `WAITING` |
| A plant answer arrived (identified, any confidence) | `DONE` | `DONE` | `ACTIVE` |

- **Checking care.** After a plant answer the care step stays active for 1 second (`CHECKING_CARE_MILLIS`), then
  `Identified` or `LowConfidence` opens. A no-plant answer or an error opens its state at once.
- **Slow.** 10 seconds (`SLOW_AFTER_MILLIS`) after `scan` or the last `tryAgain` without an answer, `slow` turns true
  with the steps of that moment. An answer that arrives later still opens its state.
- **Try again.** `tryAgain()` only acts while slow: it cancels the running request and sends the same photos in the
  same order again, with the steps from the start, `slow` false and the 10 seconds started again. Only the last
  request's answer counts. It does nothing when not slow.
- **Cancel.** `cancel()` cancels the running request (also during the care second) and returns to `Capturing`. A
  cancelled scan records nothing, and a late answer changes nothing.

### Outcome recording
Each scan that ends records exactly one `ScanAttemptOutcome` in the `ScanAttempts` it was built with (the app's Koin
`single`: `cameraModule` on Android, `sharedCameraModule` on iOS): `Identified` and `LowConfidence` `IDENTIFIED`,
`NoPlantFound` `NO_PLANT_FOUND`, `Error` (any reason) `FAILED`, `Kept` `OFFLINE`. A cancelled scan records
nothing; a scan retried from `Error FAILED` records again when it ends; an opened kept result records nothing. The camera reads the count (see
[camera.md](camera.md)). The Debug entries use their own `ScanAttempts`.

### Interim states
`Analysing` and `Kept(variant, photoCount, firstPhoto)`: the Analysing and kept-scan screens (see Android and iOS
scan screens); the PLIUS-98 offline screen ("Check your connection and try again.") is gone. `Error`: "This photo is too large" / "Try a
smaller photo.", "We can't read this photo" / "Try a JPEG or PNG photo." (both with "Retake photo"), or "Something
went wrong" / "Please try again." with "Try again" and "Retake photo".

### iOS scan screens
- **Analysing** (`AnalysingScanScreen`, `ScanScreens.swift`): the first photo large with the second and third as
  small thumbnails over its corner, "Identifying your plant…", a card with the three steps and "Cancel". Step words
  (`ScanText.uploadStep`, `matchesStep`, `careStep`): "Uploading photos…" / "Photos uploaded"; "Finding matches" /
  "Finding matches…" / "Matches found"; "Checking care" / "Checking care…" (waiting / active / done). When `slow`:
  "Taking longer than usual", "Your photos are saved. Try again, or keep waiting." and "Try again" (`tryAgain()`)
  above "Cancel".
- **Kept scan** (`KeptScanScreen`): the first photo, "You're offline" / "We'll identify it when you're back and let
  you know." (`OFFLINE`) or "We can't identify plants right now" / "We'll identify it as soon as we can and let you
  know." (`UNAVAILABLE`), a card "Waiting to identify" with "1 photo saved on your phone" (or 2, 3 "photos"), and
  "Back to home". It replaces the PLIUS-98 offline screen.
- **The toolbar's "Back to camera"** shows on result and error screens only, not on Analysing or the kept scan. A
  ready kept-scan result (`ScanActions.onClose` set) has "Close" leading and "Back to camera" trailing with a
  camera icon (see [scan-queue.md](scan-queue.md)).
- **Navigation** (`WelcomeFlow.swift`): the camera's `onIdentify` calls `scan(photos)` on the flow's
  `ScanViewModel` (owned by an `IosViewModelStoreOwner`, `makeScan`, by default `createScanViewModel()`) and
  pushes `WelcomeRoute.scan` (`LiveScanScreen`, which keeps the back swipe). Placeholders are pushed as
  `.scanStep(ScanRoute)`. "Cancel", "Back to camera", "Retake photo" and the back swipe on Analysing or a result
  call `cancel()` and pop to the camera, which keeps its photos after a cancel and was cleared by a result's outcome.
  On the kept scan, "Back to home" and the back swipe return to the welcome screen. The camera's tips sheet presents
  only while the camera is the visible screen.

### Android scan screens
- **Analysing** (`AnalysingScreen`, `feature/scan` `ScanProgressScreens.kt`): the first photo large with the second
  and third as small thumbnails over its corner, "Identifying your plant…", a card with the three steps (waiting: an
  empty circle; active: a small progress spinner and bold words; done: a check) and "Cancel". Step words come from
  `strings.xml` (`scan_step_*`): "Uploading photos…" / "Photos uploaded"; "Finding matches" / "Finding matches…" /
  "Matches found"; "Checking care" / "Checking care…". When `slow`: a note "Taking longer than usual" / "Your photos
  are saved. Try again, or keep waiting." and "Try again" (`tryAgain()`) above "Cancel". No back arrow.
- **Kept scan** (`KeptScanScreen`): an icon (offline: Wi-Fi off; unavailable: a warning), "You're offline" / "We'll
  identify it when you're back and let you know." (`OFFLINE`) or "We can't identify plants right now" / "We'll
  identify it as soon as we can and let you know." (`UNAVAILABLE`), a card with the first photo, "Waiting to
  identify" and "N photo(s) saved on your phone" (plurals `scan_kept_photos`), and "Back to home". No back arrow.
- **Actions** (`ScanScreenActions`): `onCancel`, `onTryAgain` and `onBackToHome` join the PLIUS-98 actions, all with
  defaults. `ScanFlow(viewModel, onRetake, modifier, onBackToHome)`: "Cancel" and system Back on Analysing run the
  same path as a retake (`retake()`, then `onRetake`); system Back on the kept scan runs `onBackToHome`.
- **Navigation** (`PliuskisNavHost`, `app`): the camera's `onIdentify` hands the photos, in thumbnail order, to a
  `ScanStart` and navigates to `SCAN_ROUTE` (`navigateToScan`); `scanGraph(onRetake, onBackToHome, start)` gets
  the `ScanViewModel` with `koinViewModel()` (scoped to the scan's back stack entry, so a configuration change keeps
  the running scan and its 10 seconds) and calls `scan(photos)` once from what `ScanStart` holds. `onRetake` pops
  back to the camera, which keeps its photos after a cancel and was cleared by a result's outcome; `onBackToHome`
  pops back to the app's start screen (the signed-in home), the camera with it.

### Debug entries
- **Android:** `ScanDebugActivity` in `app/src/debug` (the Release build has none), with no session gate of its own;
  the `live` scenario needs a signed-in session (sign in in the app first), the fixtures don't:
  `adb shell am start -n lt.setkus.pliuskis.debug/lt.setkus.pliuskis.debug.ScanDebugActivity --es scenario <name>`, name
  `confident`, `lowConfidence`, `noPlant`, `gardenPlant`, `queuedOffline`, `error` (fixtures over a fake repository,
  an always-online connectivity and an in-memory kept-scan store, `DebugKeptScans.kt`; retake and "Back to home"
  close the activity) or `live` (the system photo picker, the picked photo scaled to fit 1,048,576 bytes as a
  JPEG, a real scan against the Debug stack; retake opens the picker again).
- **iOS:** `-uiTestScenario scanConfident|scanLowConfidence|scanNoPlant|scanGardenPlant|scanQueuedOffline|scanKeptUnavailable|scanError`
  (`UITestScenario.swift`, fixed states with retake, retry and home counters), `-uiTestScenario
  scanFlowOnline|scanFlowOffline` (the welcome flow with a fake camera and gallery and a real `ScanViewModel` over
  `ScriptedScan`, `shared` iosMain: a scan that answers only when a test control is tapped, counts each request's
  photos, an in-memory kept-scan store, a fixed connectivity, and "Checking care…" held for 4 seconds through
  `ScanViewModel`'s `checkingCareMillis` so XCUITest, which polls about once a second, sees it) and `-scanLive YES` (`LiveScanEntry`,
  `PhotosPicker` and `createScanViewModel()`; it needs a session stored by an earlier sign-in), both inside `#if DEBUG`.

### Owner steps
The scan needs the backend deployed and the app values set: put the Plant.id and Pl@ntNet keys into their Secrets
Manager secrets, apply the dev and prod stacks, then copy `scan_api_url` (Android `DEBUG_SCAN_API_URL`/`SCAN_API_URL`,
iOS `SCAN_API_URL[config=...]`) and the dev identity pool ID and region (`DEBUG_COGNITO_IDENTITY_POOL_ID`,
`DEBUG_AWS_REGION`; iOS `COGNITO_IDENTITY_POOL_ID`/`AWS_REGION` `[config=Debug]`) into the gitignored files, and
`SCAN_API_URL` into the GitHub environment `release` (see `docs/features/sign-in.md` for the configuration table).
With the dummy values both apps build and a live scan ends in an error or offline state.

## Key files
- `core/domain/.../core/scan/`: `ScanResult`, `ScanRepository`, `IdentifyPlantUseCase`, `ScanExceptions`
- `core/data/.../data/scan/`: `ScanApiRepository`, `ScanApiJson`, `ScanCredentials`, `ScanApiSettings`
- `core/presentation/.../presentation/scan/`: `ScanViewModel`, `ScanState` (`StepStatus`, `ScanSteps`,
  `KeptVariant`, `ConfidenceBand`, `ScanError`, `CareCardTarget`)
- Scan progress tests: `Story1ScanProgress*Test` with `Story1ScanProgressHarness.kt` (`core/presentation` commonTest,
  virtual time) and `Story1ScanProgressSharedApiTest` (`shared` iosTest)
- `shared/.../ScanConfiguration.kt` and `createScanViewModel()` in `SharedEntryPoint.kt`
- `app/.../scan/ScanSettingsModule.kt` (dev or prod settings), `app/src/debug/.../debug/ScanDebugActivity.kt`
- `feature/scan/`: `ScanFlow`, `ScanScreen`, `ScanProgressScreens` (Analysing, kept scan), `ScanResultScreens`,
  `ScanInterimScreens` (errors), `NotMyPlantSheet`, `ScanPlaceholders`, `KoinModule` (`scanModule`),
  `navigation/ScanNavigation.kt` (`scanGraph`, `ScanStart`, `navigateToScan`); Android tests
  `Story3ScanScreensSnapshotTest` (Paparazzi) and, in `app` androidTest, `Story3ScanScreensProgressTest`,
  `Story3ScanScreensKeptTest`, `Story3ScanScreensRotationTest` over `AppScanFakes.kt` and `AppScanHarness.kt`
- `iosApp/iosApp/`: `ScanFlow.swift` (`ScanFlow`, `ScanPane`, `ScanRouteScreen`), `ScanScreens.swift`,
  `WelcomeFlow.swift` (`LiveScanScreen`), `LiveScanEntry.swift`, `UITestScenario.swift`;
  `shared/.../ScriptedScan.kt`; iOS tests `Story4ScanProgressUITests`, `Story4KeptScanUITests`,
  `Story7ScanResultUITests`

## Gotchas & decisions
- **No percentage anywhere.** Scores never reach a screen; the tests assert that no text contains "%".
- **The 0.40 boundary and the band on list rows** are the owner's defaults for Q1; the Figma list has no band.
- **Reference photos are remote** (Coil on Android, `AsyncImage` on iOS) over a neutral placeholder that stays when
  there is no URL or loading fails. Android skips loading in inspection mode, so Paparazzi goldens show the placeholder.
- **The Not my plant sheet has no "Report wrong plant"** section: that is PLIUS-100.
- **Paparazzi can't capture a modal sheet**, so the golden renders `NotMyPlantSheetContent` alone.
- **Both apps reach the scan from the camera's Identify** (see Android and iOS scan screens), and the camera is
  reachable only when signed in; the PLIUS-94 identify placeholder is gone.
- **Guest identities are off in the app (PLIUS-185, decision D2).** An identity ID stored by an earlier version
  (SharedPreferences `scan`, UserDefaults `lt.setkus.pliuskis.scan.guestIdentityId`) is no longer read. Turning guest
  identities off in the identity pool, and refusing unauthenticated `/scan` callers, is PLIUS-188 in
  `Pliuskis/pliuskis-backend`, released after this app change.
- **On Android the care card target survives a configuration change** through a `listSaver`; the ViewModel keeps the
  scan state.
