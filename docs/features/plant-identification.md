# Plant identification: scan a plant and confirm it
**Last verified**: 2026-12-29 (PLIUS-122, the X-Photo-Training header, the Android choice kept out of backups; 2026-12-28: save_my_plant STORY-3 / PLIUS-106, the Debug entry saves to an in-memory plant store; 2026-12-25: PLIUS-120, the ScanViewModel analytics events; PLIUS-39, the Debug fixture cards file renamed to `DebugCareCardRepository.kt`; 2026-12-22: ios_care_card STORY-2 and STORY-3 / PLIUS-103, the iOS care card opens from the scan flow, placeholder removed, the report message is announced to VoiceOver; 2026-12-19: android_care_card STORY-3 / PLIUS-169, the Android care card opens from the scan flow, Debug fixture cards, placeholder removed; 2026-12-13: ios_app_attest_with_each_scan STORY-3 / PLIUS-190, the iOS App Attest binding, Keychain key, warm-up and entitlement; 2026-12-08: only_the_real_app_can_scan_plants STORY-2 / PLIUS-189, the UNAVAILABLE_ON_DEVICE error state: title "Scanning isn't available on this device.", no message line, "Try again" calls `retry()`, no "Retake photo" on either app, listed under Interim states; only_the_real_app_can_scan_plants STORY-4 / PLIUS-189, Android Play Integrity proof; only_the_real_app_can_scan_plants STORY-1 / PLIUS-189, shared integrity proof in the scan request; tell_the_app_it_got_my_plant_wrong STORY-1 and STORY-2 / PLIUS-100, shared report sending and the ScanViewModel report state; tell_the_app_it_got_my_plant_wrong STORY-3 / PLIUS-100, Android report section and correction; tell_the_app_it_got_my_plant_wrong STORY-4 / PLIUS-100, iOS report section and correction; find_my_plant_by_name STORY-1 / PLIUS-90, shared plant list and name matching; find_my_plant_by_name STORY-3 / PLIUS-99, Android search by name; find_my_plant_by_name STORY-4 / PLIUS-99, iOS search by name, test plants Debug-only; see_what_my_plant_is_and_confirm_it / PLIUS-98, PLIUS-92, PLIUS-168; scan_progress_offline_queue / PLIUS-97, shared scan progress; PLIUS-167, kept scans; PLIUS-97, iOS scan screens; PLIUS-97, Android scan screens; PLIUS-167, iOS ready results; sign_in_before_scanning STORY-1 / PLIUS-187: a scan uses only the signed-in identity)
**Scope**: the scan API contract, the signed-in scan identity, the shared scan logic, the result screens (confident, low
confidence, no plant found, garden plant), the Not my plant sheet and its wrong-plant report, the care card (both apps),
search by name, the interim states and the Debug entries, on Android and iOS.

## Summary
A person sends 1 to 3 photos of a plant and sees what it is: the common name large, the Latin name small, and how sure
the app is in words ("Very likely", "Probably", "Not sure"), never as a percentage. When the first candidate scores
0.70 or more, "Yes, that's it" opens its care card; below that the screen asks "Is it one of these?" with up to 3
options. "Not my plant" (or "None of these") opens a sheet with "Retake photo", "Search by name" and "Report wrong
plant" (see Wrong-plant report). A photo without a
plant gets tips, and a garden plant gets a note and "Save with basic care". A scan needs a signed-in session: it is
signed with the signed-in user's identity of the Cognito identity pool, and the app never asks for a guest identity. Both apps show the same screens and words (Figma file
`nOjjAlAbCtdCXmheQkupqc`: confident `10-10`, low confidence `10-11`, no plant `10-12`, garden `10-13`, sheet `10-14`,
journey J1 `12-2`).

A person whose plant was not recognised can search for it by name instead (PLIUS-99): from the 2nd letter the app
suggests plants from a list of about 300 houseplants that ships in the shared Kotlin code, and small typos still find
the plant. A confirmed result and a plant chosen in the search open its care card (see [care-card.md](care-card.md)). The result screens open from the
camera's Identify (see [camera.md](camera.md)) and from the Debug entries.

### How it works
1. **Scan API** (`rsetkus/pliuskis-backend`, Terraform output `scan_api_url`): `POST /scan` with
   `{"photos":[{"data":"<base64 JPEG or PNG>"}]}`, 1 to 3 photos of at most 1,048,576 bytes each, signed with SigV4
   (service `execute-api`). Every answer has a `scanId` and a `provider` (`plant_id` or `plantnet`), which a
   wrong-plant report sends back. It answers `outcome` `identified` (1 to 5 `candidates` in display order, each with
   `speciesId`, `latinName`, `commonName` or null, `otherCommonNames`, `score` 0..1, `gardenPlant`,
   `referencePhotos`) or `no_plant`. Errors: 400 `bad_request`, 413 `photo_too_large`, 415 `unsupported_photo`, 503
   `identification_unavailable`, 403 `app_not_genuine` (the integrity proof below was missing or wrong; any other 403
   stays a plain failure). `GET /health` answers 200 for a signed-in caller and 403 `forbidden` for
   any other.
   With an integrity proof bound (Android), `POST /scan/challenge` (body `{}`, SigV4 like `/scan`) first answers
   `{"challenge":"..."}`, single use. The scan then carries `X-Integrity-Platform: android`, `X-Integrity-Challenge`
   and, when the proof gave one, `X-Integrity-Token`; the token is requested for `requestHash`, the base64url
   (no padding) SHA-256 of the UTF-8 challenge followed by the exact `/scan` body bytes. Every identify call, retry
   and kept-scan send fetches a new challenge. A platform with no proof bound (a test graph) sends only `POST /scan`.
   On Android `PlayIntegrityProof` (`core/data` androidMain, bound in `androidDataModule`) answers the port with Play
   Integrity's standard request: `MyApplication` warms the token provider up at app start on `Dispatchers.IO` with
   `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` (from `BuildConfig`, passed as `PlayIntegritySettings` through Koin); a scan
   waits for a running preparation and starts a failed one again. `NETWORK_ERROR` becomes `ScanNetworkException`; an invalid
   provider is prepared again once and the request repeated once; every other Play error gives no token, and the
   backend decides. The app has no bypass: a Debug build on an emulator passes only through the dev stack's backend
   bypass, and with the dummy project number `0` no token is sent.
   On iOS `IosAppAttestProof` (`core/data` iosMain, bound in `iosDataModule` with `DeviceCheckAppAttestService` over
   `DCAppAttestService` and `KeychainAppAttestKeyStore`) sends `X-Integrity-Platform: ios`, `X-Integrity-Challenge` and,
   with an attested key, `X-Integrity-Key-Id` and `X-Integrity-Token` (the standard base64 assertion over the same
   request hash). The key is attested once: a challenge C, `attestKey` over SHA-256 of C, then `POST /scan/attest`
   `{"keyId","challenge","attestation"}` (403 `app_not_genuine`, network and 503 as for the challenge). The key ID and
   its attested flag are one Keychain generic password (service `lt.setkus.pliuskis.appattest`, readable after first
   unlock, this device only); sign-out, account deletion (`KeyDroppingTokenStore`) and a not-genuine answer drop it.
   `AppAttestWarmUp` (created at start by `iosDataModule`) observes the stored session and, whenever it becomes
   signed in (a launch with a stored session, or a sign-in), prepares the key in the background without delaying the
   session state; a scan waits for a running preparation. On the Simulator `DCAppAttestService.isSupported` is false:
   no key, no attest call, and the scan goes out with platform and challenge only, so a Debug build there passes only
   through the dev stack's backend bypass. The entitlement `com.apple.developer.devicecheck.appattest-environment`
   comes from `iosApp/project.yml` (`APP_ATTEST_ENVIRONMENT`: `development` Debug, `production` Release); no secret is
   needed. If Apple refuses the capability for a release archive, enable "App Attest" for the App ID
   `lt.setkus.pliuskis` in the Apple Developer portal.
2. **Signed-in identity only.** `ScanCredentials` (`core/data`) gets temporary credentials from the identity pool for
   the stored session's ID token (`GetId` and `GetCredentialsForIdentity` with the user pool login), keeps them while
   they are valid for the same ID token, and refreshes a rejected session once through the `Authenticator`. Without a
   stored session it calls nothing and the scan fails with `ScanSignInRequiredException`, which `ScanViewModel` shows
   as `Error(FAILED)`. The app reaches the scan only when signed in (see [first-launch.md](first-launch.md)).
3. **Repository and use case.** `ScanApiRepository` posts the photos, calls `onPhotosSent` when the body is sent, and
   maps answers to `ScanResult` and errors to `PhotoTooLargeException`, `UnsupportedPhotoException`,
   `IdentificationUnavailableException` (503), `AppNotGenuineException` (403 `app_not_genuine`) and
   `ScanNetworkException` (no connection, timeout, also for the challenge call). The optional `IntegrityProof` port
   (`core/data` commonMain, `tokenFor(requestHash)`: null for no token, `ScanNetworkException` for a network failure)
   gives the token; a failed challenge call is mapped like a scan answer (503 unavailable, other errors failed).
   `IdentifyPlantUseCase` wraps it in `Flow<Either<Throwable, ScanResult>>`.
4. **ScanViewModel** (`core/presentation`, `ScanViewModel(identifyPlant, scanAttempts, keptScans, connectivity,
   clock, sendWrongPlantReport)`) owns `ScanState`: `Capturing` -> `scan(photos)` -> `Analysing` (the steps and the
   slow flag, see Scan progress) -> `Identified` (first candidate >= 0.70; `gardenPlant` from that candidate),
   `LowConfidence` (first 3 candidates, each with its own band; both with the answer's `scanId` and `provider`),
   `NoPlantFound`, `Kept` (no connection at `scan`, a network failure or
   timeout, or 503; see [scan-queue.md](scan-queue.md)) or `Error` (`PHOTO_TOO_LARGE`, `UNSUPPORTED_PHOTO`,
   `UNAVAILABLE_ON_DEVICE`, `FAILED`). `openReady(scanId)` and `openOldestReady()` show a kept scan's ready result. `retry()` sends the same
   photos again from `Error FAILED` or `Error UNAVAILABLE_ON_DEVICE`, which `AppNotGenuineException` (the scan API did not accept the app as genuine) ends in, live or as a kept scan's opened failure (a kept scan is sent by itself);
   `tryAgain()` sends them again from a slow `Analysing`; `cancel()` and `retake()` stop the scan and return to
   `Capturing`; `confirm()` and `choose(speciesId)` return the `CareCardTarget` to open. A second `scan` while one
   runs is ignored. Every scan that ends records one outcome in the app's `ScanAttempts` (see Outcome recording).
   `ScanViewModel` also sends the funnel events `scan_started`, `scan_result_shown` and `scan_result_confirmed` to its
   `AnalyticsTracker` (consent-gated; see [analytics.md](analytics.md)); a choice in search by name sends none.
5. **Screens.** The UI state holds meanings (`ConfidenceBand`, `ScanError`); each platform maps them to the same
   copy. Android: `ScanFlow` (`feature/scan`) collects the state, shows `ScanScreen` for it, the `NotMyPlantSheet`
   (a `ModalBottomSheet`) and the care card or the search; system Back on those returns to the result (or from a care card opened from the search, to the search), Back on a result
   retakes. `scanGraph` puts it in a navigation graph. iOS: `ScanFlow` (`iosApp`) is a `NavigationStack` with the
   result at its root, the care card and the search pushed on it and the sheet presented over it; its content (`ScanPane`: the
   screen and the sheet) also sits in the welcome flow's stack, see iOS scan screens.
6. **Leaving a result.** The "Back to camera" button and "Retake photo" (screen or sheet) call `retake()` and then
   the host's `onRetake`, which returns to where the scan started. "Yes, that's it", "Save with basic care" and a
   tapped option open the care card; "Search by name" opens the search screen.

### Photo training header
`ScanApiRepository` adds the header `X-Photo-Training: allowed` to `POST /scan` only while the `PhotoTrainingChoice`
(`core/domain`) reads true; with it off the request is the same as without the choice. The header is not in the SigV4
`SignedHeaders`. The choice is off on a new install, stored in SharedPreferences (`SharedPreferencesPhotoTrainingChoice`)
or UserDefaults (`UserDefaultsPhotoTrainingChoice`), and goes back to off whenever the stored session is removed
(`PhotoTrainingResettingTokenStore` wraps the `TokenStore`). On Android the choice is not backed up: `app`'s
`backup_rules.xml` (API < 31) and `data_extraction_rules.xml` (API 31+, cloud backup and device transfer) exclude
`sharedpref/photo_training_choice.xml`, so a reinstall or a new phone starts with it off, like the session in
`noBackupFilesDir`. Swift reads and sets it with `createPhotoTrainingChoice()`.
Kept scans are sent through the same repository, so they carry the header too. The backend must read the header; the
wrong-plant report's own `keepPhotos` is unchanged.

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
nothing; a scan retried from `Error FAILED` or `Error UNAVAILABLE_ON_DEVICE` records again when it ends; an opened kept result records nothing. The camera reads the count (see
[camera.md](camera.md)). The Debug entries use their own `ScanAttempts`.

### Search by name (shared)
One implementation in shared Kotlin serves both apps, so Android and iOS show the same suggestions in the same order.

- **The plant list** (`core/data` commonMain, `lt.setkus.pliuskis.data.plantsearch`): `BundledPlantRecords` holds one
  text line per species, `Latin name|common name|other names|old Latin names|photo path` (names separated by `;`).
  `BundledPlantParser` turns a line into a `Plant`: the species ID is the Latin name in lower case without "×" and
  quote marks, words joined by `-` (the scan API's `speciesId`, so a care card from search and one from a scan are
  the same card), the reviewed flag is false, and the photo path gets the host `https://upload.wikimedia.org/`.
  `BundledPlantCatalogue` (the `PlantCatalogue` bound in `dataModule`) parses the list once, lazily, and needs no
  network. The list holds species only; a cultivar or trade name (e.g. "Thai Constellation", "Audrey") is another
  name of its species. Photos are 330 px Wikimedia Commons images: the lead image of the species' Wikipedia article,
  or its Wikidata or Commons category image when the article image does not show the species. A plant with no
  confirmed image has no photo, and the screens show the leaf placeholder (also offline or when loading fails).
- **Matching** (`core/domain` commonMain, `lt.setkus.pliuskis.core.plantsearch`): `PlantNameNormaliser` lowers case,
  removes accents, drops "×", apostrophes and quote marks, turns other punctuation into spaces and collapses spaces.
  Search starts at 2 letters or digits. `PlantNameMatcher` compares the query with the start of every name (common,
  other, Latin, old Latin) and of every later word of a name; `PlantEditDistance` counts a letter added, missing or
  changed, or two neighbouring letters swapped, as one edit. Allowed edits: 0 for a query of 2-3 characters, 1 for
  4-7, 2 for 8 or more. Each plant appears once, at its best match, ordered by fewer edits, then whole name before
  name start before later word, then reviewed before general, then the heading (common name, else Latin name)
  alphabetically; at most 20 suggestions.
- **Use case:** `SearchPlantsByNameUseCase(catalogue)` returns `Flow<Either<Throwable, List<PlantSuggestion>>>` with
  one value: `Left` when the catalogue throws, otherwise `Right` with the suggestions (species ID, common name,
  Latin name, reviewed flag, photo address).
- **ViewModel:** `PlantSearchViewModel` (`core/presentation`) runs the use case off the main thread for the latest
  text only (`mapLatest`) and exposes `PlantSearchState` `Empty` (below 2 letters or digits), `Suggestions(rows)` or
  `NoMatch`; `choose(speciesId)` returns the `CareCardTarget` (`basicCareOnly = false`).

### Wrong-plant report (shared)
The report part of the Not my plant sheet (PLIUS-100) is one shared implementation; each app only draws it (see the
Android and iOS wrong-plant report entries below). A person sends a report without a correction from the sheet, or with
a correction by choosing a plant in a search opened from the sheet. The photos go with it only when they ticked "Also
keep my photo to improve plant matching", which is unticked for every new result.

- **Report API** (`rsetkus/pliuskis-backend`, the same scan API and base URL `scan_api_url`, so no extra app
  setting): `POST <scan_api_url>/wrong-plant-reports`, `Content-Type: application/json`, signed with SigV4 (service
  `execute-api`) with the signed-in user's identity, exactly like `/scan`. Body:
  ```json
  {
    "scanId": "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
    "provider": "plant_id",
    "suggestions": [{"speciesId": "monstera-deliciosa", "latinName": "Monstera deliciosa"}],
    "correction": {"speciesId": "epipremnum-aureum", "latinName": "Epipremnum aureum"},
    "keepPhotos": true,
    "photos": [{"data": "<base64 of a JPEG or PNG>"}]
  }
  ```
  `scanId` and `provider` (`plant_id` or `plantnet`) come from the scan's answer, also for a kept scan's result.
  `suggestions` are the plants the result showed, in order: the confident or garden result's plant, or the
  low-confidence list's 1 to 3 options. `correction` is the chosen plant or `null`. `photos` are the scan's 1 to 3
  photos (the bytes sent to `/scan`, in the same order) when `keepPhotos` is true, and `[]` when it is false. The
  backend answers 200 `{"status":"received"}` and keeps one report per identity and scan (a later report replaces the
  earlier one); errors are 400 `bad_request`, 413 `photo_too_large`, 415 `unsupported_photo`, 403 `forbidden`
  (not a signed-in identity) and 503 `report_unavailable`. The route, the body and the error codes are a contract with the
  backend: a change needs the same change there.
- **Domain** (`core/domain`, `lt.setkus.pliuskis.core.wrongplant`): `WrongPlantReport(scanId, provider, suggestions,
  correction, keepPhotos, photos)` with `ReportedPlant(speciesId, latinName)`, the port `WrongPlantReportSender` and
  `SendWrongPlantReportUseCase` (`Flow<Either<Throwable, Unit>>`, a `factory` in `coreModule`). The use case drops the
  photos (an empty list) unless `keepPhotos` is true, whatever the caller passes.
- **Sender** (`core/data`, `lt.setkus.pliuskis.data.wrongplant`): `WrongPlantReportApiSender` (`internal`) is the
  `WrongPlantReportSender` `single` in `androidDataModule` and `iosDataModule`, built from the scan's
  `ScanApiSettings`, a `scanHttpClient`, the `TokenStore` and the `Authenticator`. It writes the body with
  `WrongPlantReportJson` (`correction` sent as `null` when there is none), signs it with its own `ScanCredentials`
  (the signed-in identity only, a rejected session refreshed once, as for `/scan`) and posts it. An answer outside 2xx
  throws `WrongPlantReportRejectedException`, no connection or a timeout throws `ScanNetworkException`, and settings
  that are not complete throw before anything is sent; the ViewModel treats every throw as not sent.
- **ScanViewModel report state**: `wrongPlantReport: StateFlow<WrongPlantReportState>` holds `keepPhotos` (false at
  the start), `report` (the sheet's status) and `correction` (the care card's status), each a `ReportStatus` `IDLE`,
  `SENDING`, `SENT` or `FAILED`. The report is built from the current `Identified` or `LowConfidence`; on any other
  state the functions send nothing.
  - `setKeepPhotos(Boolean)` changes the box, except while `report` is `SENDING`.
  - `sendWrongPlantReport()` sends a report without a correction: `report` goes `SENDING`, then `SENT` or `FAILED`.
    A second call while `SENDING` does nothing, so a double tap sends one report.
  - `reportCorrection(CareCardTarget)` sends a report with the target as its correction: `correction` goes
    `SENDING`, then `SENT` or `FAILED`; when several are sent, only the latest sets the status. A plant that is one of
    the report's suggestions is not a correction: it sends nothing and sets `correction` back to `IDLE`, so the care
    card shows no message.
  - Sends go one at a time, in the order they were made (a `Mutex`), so a correction made while the sheet's report is
    sending goes after it. A failed send is not kept to send later.
  - A new scan, `cancel()`, `retake()` or an opened kept result (`openReady`, `openOldestReady`) resets the state to
    `WrongPlantReportState()`; the answer of a send made before the reset changes nothing.
  - Android binds the use case into the `ScanViewModel` of `scanModule`; iOS gets the state and the functions through
    `createScanViewModel()` (the `ScanViewModel` factory in `SharedEntryPoint.kt`), with no factory of its own.

### Interim states
`Analysing` and `Kept(variant, photoCount, firstPhoto)`: the Analysing and kept-scan screens (see Android and iOS
scan screens); the PLIUS-98 offline screen ("Check your connection and try again.") is gone. `Error`: "This photo is too large" / "Try a
smaller photo.", "We can't read this photo" / "Try a JPEG or PNG photo." (both with "Retake photo"), "Something
went wrong" / "Please try again." with "Try again" and "Retake photo", or "Scanning isn't available on this device."
with no message line and "Try again" only (`UNAVAILABLE_ON_DEVICE`; back returns to the camera).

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
  pushes `WelcomeRoute.scan` (`LiveScanScreen`, which keeps the back swipe). The care card and the search are pushed as
  `.scanStep(ScanRoute)`. "Cancel", "Back to camera", "Retake photo" and the back swipe on Analysing or a result
  call `cancel()` and pop to the camera, which keeps its photos after a cancel and was cleared by a result's outcome.
  On the kept scan, "Back to home" and the back swipe return to the welcome screen. The camera's tips sheet presents
  only while the camera is the visible screen.
- **Search by name** (`SearchByNameScreen.swift`, pushed as `ScanRoute.searchByName` in both stacks): the back button,
  the heading "Search by name", a field (placeholder "Plant name", focused when the screen opens, a "Clear search"
  button while it holds text), "Common or Latin name. Small typos are fine." and the suggestions in one card. The
  screen owns a `PlantSearchViewModel` (`IosViewModelStoreOwner`, created by the `plantSearchFactory` environment
  value, by default `createPlantSearchViewModel()`) and sends each text change to `onQueryChange`. A row is one
  accessibility element labelled "<heading>, <Latin name>" (the Latin name alone when there is no common name); a
  tapped row pushes the care card from `choose(speciesId)`, and Back returns to the search with its
  text and rows. With no match it shows "No match", "Try the Latin name or retake the photo." and "Retake photo",
  which calls the host's retake (`ScanRouteScreen.onRetake`). Back from a search opened in the Not my plant sheet
  shows the sheet again (`ScanPane.reopenSheetOnReturn`); from No plant found it shows that screen again.
- **Android wrong-plant report (PLIUS-100)**: `NotMyPlantSheet` (`feature/scan`, `NotMyPlantSheet.kt`) gets the
  `WrongPlantReportState` that `ScanFlow` collects from `ScanViewModel.wrongPlantReport`, and
  `NotMyPlantSheetContent` shows `ReportSection` below "Search by name": the flag icon (`PliuskisIcons.Flag`),
  "Report wrong plant", the checkbox row (one `toggleable` node, `Role.Checkbox`, unticked at start, disabled while
  sending) and the outlined "Send report", which become "Sending…", then "Thanks, report sent" in place of the row and
  button, or the failure sentence above the row and the button. `onKeepPhotosChange` and `onSendReport` are
  `setKeepPhotos` and `sendWrongPlantReport`; the state lives in the ViewModel, so closing the sheet or rotating keeps
  it. `ScanFlowNavigation.searchOpenedFromSheet` decides the correction: only a choice in a search opened from the
  sheet calls `reportCorrection`, then `CareCardRoute(correction = ...)` opens `CareCardScreen` at once, which shows a
  `SnackbarHost` ("Thanks, report sent" or "Couldn't send the report.", `SnackbarDuration.Short`); the status reaches
  it only when the care card was opened from the search. `reportCorrection` with a plant the result suggested sends
  nothing and sets the correction status back to `IDLE`, so a banner of an earlier correction never shows on that
  plain care card. The Debug `ScanDebugActivity` sends through the real sender in its `live` scenario and through `DebugReportSender`
  (always succeeds) in the fixture scenarios. Tests:
  `Story3WrongPlantSnapshotTest` (five sheet goldens), `Story3WrongPlantSheetTest` and
  `Story3WrongPlantCorrectionTest` (`feature/scan/src/androidTest`, over a recording fake `WrongPlantReportSender`),
  `Story3WrongPlantSuggestedChoiceTest` (`core/presentation`).
- **iOS wrong-plant report (PLIUS-100)**: `NotMyPlantSheet` (`ScanScreens.swift`, large detent, scrollable) gets the
  `ScanViewModel` and shows `WrongPlantReportSection` below "Search by name": "Report wrong plant", the toggle row
  `scan.sheet.keepPhotos` (a button with the toggle trait, value "0"/"1", unticked at start) and the outlined
  `scan.sheet.sendReport`, from `wrongPlantReport` (Not sent, "Sending…", "Thanks, report sent" in place of the row
  and button, the failure sentence). Routes: `ScanRoute.searchByName(reportsCorrection:)` is `true` only when the
  search was opened from the sheet; `ScanRouteScreen` then calls `reportCorrection(target:)` on a choice and opens
  `.correctedCareCard`, which overlays `CorrectionBanner` ("Thanks, report sent" or "Couldn't send the report.",
  hidden after 4 seconds and announced to VoiceOver when it appears). A search from No plant found, or a suggested plant, opens `.careCard` and sends nothing.
  Debug scenarios `scanConfident|scanLowConfidence|scanGardenPlant|scanNoPlant` run a real `ScanViewModel` over
  `ScriptedResultScan` (shared iosMain, two photos) with the recording `ScriptedReportSender`; `-wrongPlantReport fail`
  makes it fail; the Debug elements `uiTestScenario.reportCount`, `lastReportKeepPhotos`, `lastReportPhotoCount` and
  `lastReportCorrection` show what it recorded (`Story4WrongPlantReportUITests`).
  `-uiTestScenario scanConfident|scanLowConfidence|scanNoPlant|...` set `plantSearchFactory` to
  `createPlantSearchViewModel(plants:)` (`shared/.../SearchablePlant.kt`, a search over the `SearchablePlant` list it
  is given) with `UITestPlants.tenPlants` (`UITestScenario.swift`, the 10 plants of the feature spec), so row order is
  fixed; the live entries and Release use the shipped list. The 10 plants are Swift inside `#if DEBUG`, so the Release
  app holds no test catalogue.

### Android scan screens
- **Search by name** (`PlantSearchScreen`, `feature/scan` package `search`; `ScanFlow` shows it through
  `PlantSearchRoute` for `ScanDestination.SearchByName`): the same screen, words and rows as iOS. `PlantSearchScreen` is
  stateless (text, `PlantSearchState`, callbacks): the back button ("Back"), the heading, an `OutlinedTextField` with
  a magnifier, the hint "Plant name", a "Clear search" button while it holds text and focus requested on open, the
  help text, the suggestions in one card (a row is one clickable node with content description "<heading>, <Latin
  name>", the leaf placeholder through `ReferencePhoto`) or the No match block with "Retake photo" at the bottom.
  `PlantSearchRoute` gets the `PlantSearchViewModel` with `koinViewModel(key = "plant-search-<session>")`, only on
  this destination; the key changes each time the search is opened from a result or the sheet, so a new search starts
  empty, while Back from the care card keeps the same ViewModel (text and rows). `ScanFlowNavigation` (private, in
  `ScanFlow.kt`) keeps the destination and whether the search was opened from the sheet, so Back shows the sheet
  again. A care card opened from a search returns to the search. The first Back with the soft keyboard up only hides
  the keyboard (Android); tests close it first.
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
- **Android:** `ScanDebugActivity` in `app/src/debug` (the Release build has none), with no session gate of its own
  and an in-memory plant store for "Save to My plants";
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
  `KeptVariant`, `ConfidenceBand`, `ScanError`, `CareCardTarget`, `ReportStatus`, `WrongPlantReportState`)
- `core/domain/.../core/wrongplant/`: `WrongPlantReport` (`ReportedPlant`), `WrongPlantReportSender`,
  `SendWrongPlantReportUseCase`; test `Story1SendWrongPlantReportUseCaseTest`
- `core/data/.../data/wrongplant/`: `WrongPlantReportApiSender`, `WrongPlantReportJson`; tests
  `Story1WrongPlantRequestTest`, `Story1WrongPlantFailureTest`, `Story1WrongPlantCredentialsTest` (Ktor `MockEngine`,
  `WrongPlantTestFixtures.kt`)
- Report state tests: `Story2WrongPlantReport*Test` with `Story2WrongPlantReportHarness.kt` and
  `Story3WrongPlantSuggestedChoiceTest` (`core/presentation` commonTest, package `wrongplant`);
  `Story2WrongPlantReportSharedApiTest` (`shared` iosTest) and `Story2WrongPlantReportSwiftTests` (`shared/swift-test`)
- Scan progress tests: `Story1ScanProgress*Test` with `Story1ScanProgressHarness.kt` (`core/presentation` commonTest,
  virtual time) and `Story1ScanProgressSharedApiTest` (`shared` iosTest)
- `shared/.../ScanConfiguration.kt` and `createScanViewModel()` in `SharedEntryPoint.kt`
- `core/domain/.../core/plantsearch/`: `Plant`, `PlantCatalogue`, `PlantSuggestion`, `SearchPlantsByNameUseCase`,
  `PlantNameMatcher`, `PlantNameNormaliser`, `PlantEditDistance`; tests `Story1PlantSearchMatchingTest`,
  `Story1SearchPlantsByNameUseCaseTest`
- `core/data/.../data/plantsearch/`: `BundledPlantCatalogue`, `BundledPlantParser`, `BundledPlantRecords` (the
  shipped list); test `Story1BundledPlantListTest`
- `core/presentation/.../presentation/plantsearch/`: `PlantSearchViewModel`, `PlantSearchState`, `PlantSuggestionRow`; Swift
  gets it through `createPlantSearchViewModel()` in `SharedEntryPoint.kt`; Android binds it in `scanModule`
- `app/.../scan/ScanSettingsModule.kt` (dev or prod settings), `app/src/debug/.../debug/ScanDebugActivity.kt`,
  `app/src/debug/.../debug/DebugReportSender.kt` (the fixture scenarios' sender, always succeeds),
  `app/src/debug/.../debug/DebugCareCardRepository.kt` (`DebugCareCardRepository`, the fixture cards of the Debug scenarios)
- `feature/scan/`: `ScanFlow`, `ScanScreen`, `ScanProgressScreens` (Analysing, kept scan), `ScanResultScreens`,
  `ScanInterimScreens` (errors), `NotMyPlantSheet`, `carecard/` (`CareCardRoute`, `CareCardScreen`, see [care-card.md](care-card.md)), `search/PlantSearchScreen.kt`, `search/PlantSearchRoute.kt`,
  `KoinModule` (`scanModule`),
  `navigation/ScanNavigation.kt` (`scanGraph`, `ScanStart`, `navigateToScan`); Android tests
  `Story3ScanScreensSnapshotTest` (Paparazzi), `Story3PlantSearchSnapshotTest` (search goldens), `Story3PlantSearch*Test`
  (Compose UI tests over a 10-plant test catalogue, `Story3SearchSupport.kt`) and, in `app` androidTest, `Story3ScanScreensProgressTest`,
  `Story3ScanScreensKeptTest`, `Story3ScanScreensRotationTest` over `AppScanFakes.kt` and `AppScanHarness.kt`
- `iosApp/iosApp/`: `ScanFlow.swift` (`ScanFlow`, `ScanPane`, `ScanRouteScreen`), `ScanScreens.swift`, `SearchByNameScreen.swift`,
  `WelcomeFlow.swift` (`LiveScanScreen`), `LiveScanEntry.swift`, `UITestScenario.swift`;
  `shared/.../ScriptedScan.kt`, `shared/.../ScriptedResultScan.kt`, `shared/.../ScriptedReportSender.kt`,
  `shared/.../SearchablePlant.kt`; iOS tests `Story4WrongPlantReportUITests`, `Story4SearchByNameUITests`, `Story4ScanProgressUITests`, `Story4KeptScanUITests`,
  `Story7ScanResultUITests`

## Gotchas & decisions
- **No percentage anywhere.** Scores never reach a screen; the tests assert that no text contains "%".
- **The 0.40 boundary and the band on list rows** are the owner's defaults for Q1; the Figma list has no band.
- **Reference photos are remote** (Coil on Android, `AsyncImage` on iOS) over a neutral placeholder that stays when
  there is no URL or loading fails. Android skips loading in inspection mode, so Paparazzi goldens show the placeholder.
- **Paparazzi can't capture a modal sheet**, so the golden renders `NotMyPlantSheetContent` alone.
- **The report box is unticked at the start** (PLIUS-100 acceptance: the default is no), although the Figma frame
  `10-14` shows it ticked.
- **A report needs the backend's report route.** A stack without `POST /wrong-plant-reports` answers with an error, so
  "Send report" ends in the failure message while the scan works as before; the backend change is applied to a stack
  before an app build that uses it ships.
- **A report starts only from the result's Not my plant sheet.** The app has no saved plants or plant detail, so
  there is no "Wrong plant" in a plant menu and no "Pick another match" list; the correction comes from search by name
  only. `SendWrongPlantReportUseCase` needs only the scan ID, provider, suggestions, correction, photo choice and
  photos, so any screen can send a report.
- **Both apps reach the scan from the camera's Identify** (see Android and iOS scan screens), and the camera is
  reachable only when signed in; the PLIUS-94 identify placeholder is gone.
- **Guest identities are off in the app (PLIUS-185, decision D2).** An identity ID stored by an earlier version
  (SharedPreferences `scan`, UserDefaults `lt.setkus.pliuskis.scan.guestIdentityId`) is no longer read. Turning guest
  identities off in the identity pool, and refusing unauthenticated `/scan` callers, is PLIUS-188 in
  `Pliuskis/pliuskis-backend`, released after this app change.
- **On Android the care card target survives a configuration change** through a `listSaver`; the scan ViewModel keeps the
  scan state and the `CareCardViewModel` is kept by the navigation entry, so recreating the activity sends no second
  request. Each opening gets its own ViewModel (see [care-card.md](care-card.md)).
- **The Debug `ScanDebugActivity` shows fixture care cards** in every scenario but `live`, behind the real
  `OpenCareCardUseCase` and `CareCardViewModel` over `DebugCareCardRepository`: Monstera (cats and dogs toxic, children
  unknown), Mini monstera (all unknown), Split-leaf philodendron (all toxic) and Hydrangea (general guidance); any other
  plant gets a general card. `live` uses the real care card API. The fixtures are in `app/src/debug` only.
