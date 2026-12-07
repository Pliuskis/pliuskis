# Plant identification: scan a plant and confirm it
**Last verified**: 2026-12-06 (see_what_my_plant_is_and_confirm_it / PLIUS-98, PLIUS-92, PLIUS-168); 2026-12-06
(sign_in_before_scanning STORY-1 / PLIUS-187: a scan uses only the signed-in identity)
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
4. **ScanViewModel** (`core/presentation`) owns `ScanState`: `Capturing` -> `scan(photos)` -> `Uploading` ->
   `Analysing` -> `Identified` (first candidate >= 0.70; `gardenPlant` from that candidate), `LowConfidence` (first 3
   candidates, each with its own band), `NoPlantFound`, `QueuedOffline` (503 or any network failure) or `Error`
   (`PHOTO_TOO_LARGE`, `UNSUPPORTED_PHOTO`, `FAILED`). `retry()` sends the same photos again from `QueuedOffline` and
   `Error FAILED`; `retake()` cancels and returns to `Capturing`; `confirm()` and `choose(speciesId)` return the
   `CareCardTarget` to open. A second `scan` while one runs is ignored.
5. **Screens.** The UI state holds meanings (`ConfidenceBand`, `ScanError`); each platform maps them to the same
   copy. Android: `ScanFlow` (`feature/scan`) collects the state, shows `ScanScreen` for it, the `NotMyPlantSheet`
   (a `ModalBottomSheet`) and the placeholders; system Back on a placeholder returns to the result, Back on a result
   retakes. `scanGraph` puts it in a navigation graph. iOS: `ScanFlow` (`iosApp`) is a `NavigationStack` with the
   result at its root, the placeholders pushed on it and the sheet presented over it.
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

### Interim states
`Uploading`/`Analysing`: a progress indicator with "Identifying your plant…". `QueuedOffline`: "You're offline",
"Check your connection and try again.", "Try again" and "Retake photo". `Error`: "This photo is too large" / "Try a
smaller photo.", "We can't read this photo" / "Try a JPEG or PNG photo." (both with "Retake photo"), or "Something
went wrong" / "Please try again." with "Try again" and "Retake photo".

### Debug entries
- **Android:** `ScanDebugActivity` in `app/src/debug` (the Release build has none), with no session gate of its own;
  the `live` scenario needs a signed-in session (sign in in the app first), the fixtures don't:
  `adb shell am start -n lt.setkus.pliuskis.debug/lt.setkus.pliuskis.debug.ScanDebugActivity --es scenario <name>`, name
  `confident`, `lowConfidence`, `noPlant`, `gardenPlant`, `queuedOffline`, `error` (fixtures over a fake repository;
  retake closes the activity) or `live` (the system photo picker, the picked photo scaled to fit 1,048,576 bytes as a
  JPEG, a real scan against the Debug stack; retake opens the picker again).
- **iOS:** `-uiTestScenario scanConfident|scanLowConfidence|scanNoPlant|scanGardenPlant|scanQueuedOffline|scanError`
  (`UITestScenario.swift`, fixed states with retake and retry counters) and `-scanLive YES` (`LiveScanEntry`,
  `PhotosPicker` and `createScanViewModel()`; it needs a session stored by an earlier sign-in), both inside
  `#if DEBUG`.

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
- `core/presentation/.../presentation/scan/`: `ScanViewModel`, `ScanState` (`ConfidenceBand`, `ScanError`,
  `CareCardTarget`)
- `shared/.../ScanConfiguration.kt` and `createScanViewModel()` in `SharedEntryPoint.kt`
- `app/.../scan/ScanSettingsModule.kt` (dev or prod settings), `app/src/debug/.../debug/ScanDebugActivity.kt`
- `feature/scan/`: `ScanFlow`, `ScanScreen`, `ScanResultScreens`, `ScanInterimScreens`, `NotMyPlantSheet`,
  `ScanPlaceholders`, `KoinModule` (`scanModule`), `navigation/ScanNavigation.kt` (`scanGraph`)
- `iosApp/iosApp/`: `ScanFlow.swift`, `ScanScreens.swift`, `LiveScanEntry.swift`, `UITestScenario.swift`

## Gotchas & decisions
- **No percentage anywhere.** Scores never reach a screen; the tests assert that no text contains "%".
- **The 0.40 boundary and the band on list rows** are the owner's defaults for Q1; the Figma list has no band.
- **Reference photos are remote** (Coil on Android, `AsyncImage` on iOS) over a neutral placeholder that stays when
  there is no URL or loading fails. Android skips loading in inspection mode, so Paparazzi goldens show the placeholder.
- **The Not my plant sheet has no "Report wrong plant"** section: that is PLIUS-100.
- **Paparazzi can't capture a modal sheet**, so the golden renders `NotMyPlantSheetContent` alone.
- **The main app does not reach the scan yet.** The camera's Identify opens a placeholder; PLIUS-98 connects
  `scanGraph` behind the camera, which is reachable only when signed in.
- **Guest identities are off in the app (PLIUS-185, decision D2).** An identity ID stored by an earlier version
  (SharedPreferences `scan`, UserDefaults `lt.setkus.pliuskis.scan.guestIdentityId`) is no longer read. Turning guest
  identities off in the identity pool, and refusing unauthenticated `/scan` callers, is PLIUS-188 in
  `Pliuskis/pliuskis-backend`, released after this app change.
- **On Android the care card target survives a configuration change** through a `listSaver`; the ViewModel keeps the
  scan state.
