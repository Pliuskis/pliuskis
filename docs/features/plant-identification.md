# Plant identification: scan a plant and confirm it
**Last verified**: 2026-12-08 (find_my_plant_by_name STORY-1 / PLIUS-90, shared plant list and name matching; find_my_plant_by_name STORY-3 / PLIUS-99, Android search by name; find_my_plant_by_name STORY-4 / PLIUS-99, iOS search by name, test plants Debug-only; see_what_my_plant_is_and_confirm_it / PLIUS-98, PLIUS-92, PLIUS-168; scan_progress_offline_queue / PLIUS-97, shared scan progress; PLIUS-167, kept scans; PLIUS-97, iOS scan screens; PLIUS-97, Android scan screens; PLIUS-167, iOS ready results; sign_in_before_scanning STORY-1 / PLIUS-187: a scan uses only the signed-in identity)
**Scope**: the scan API contract, the signed-in scan identity, the shared scan logic, the result screens (confident, low
confidence, no plant found, garden plant), the Not my plant sheet, the care card placeholder, search by name, the interim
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

A person whose plant was not recognised can search for it by name instead (PLIUS-99): from the 2nd letter the app
suggests plants from a list of about 300 houseplants that ships in the shared Kotlin code, and small typos still find
the plant. Care cards (PLIUS-57) are not built yet: a confirmed result and a plant chosen in the search open the care
card placeholder. The result screens open from the camera's Identify (see [camera.md](camera.md)) and from the Debug
entries.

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
   tapped option open the care card placeholder; "Search by name" opens the search screen.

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
- **Search by name** (`SearchByNameScreen.swift`, pushed as `ScanRoute.searchByName` in both stacks): the back button,
  the heading "Search by name", a field (placeholder "Plant name", focused when the screen opens, a "Clear search"
  button while it holds text), "Common or Latin name. Small typos are fine." and the suggestions in one card. The
  screen owns a `PlantSearchViewModel` (`IosViewModelStoreOwner`, created by the `plantSearchFactory` environment
  value, by default `createPlantSearchViewModel()`) and sends each text change to `onQueryChange`. A row is one
  accessibility element labelled "<heading>, <Latin name>" (the Latin name alone when there is no common name); a
  tapped row pushes the care card placeholder from `choose(speciesId)`, and Back returns to the search with its
  text and rows. With no match it shows "No match", "Try the Latin name or retake the photo." and "Retake photo",
  which calls the host's retake (`ScanRouteScreen.onRetake`). Back from a search opened in the Not my plant sheet
  shows the sheet again (`ScanPane.reopenSheetOnReturn`); from No plant found it shows that screen again.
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
- `core/domain/.../core/plantsearch/`: `Plant`, `PlantCatalogue`, `PlantSuggestion`, `SearchPlantsByNameUseCase`,
  `PlantNameMatcher`, `PlantNameNormaliser`, `PlantEditDistance`; tests `Story1PlantSearchMatchingTest`,
  `Story1SearchPlantsByNameUseCaseTest`
- `core/data/.../data/plantsearch/`: `BundledPlantCatalogue`, `BundledPlantParser`, `BundledPlantRecords` (the
  shipped list); test `Story1BundledPlantListTest`
- `core/presentation/.../presentation/plantsearch/`: `PlantSearchViewModel`, `PlantSearchState`, `PlantSuggestionRow`; Swift
  gets it through `createPlantSearchViewModel()` in `SharedEntryPoint.kt`; Android binds it in `scanModule`
- `app/.../scan/ScanSettingsModule.kt` (dev or prod settings), `app/src/debug/.../debug/ScanDebugActivity.kt`
- `feature/scan/`: `ScanFlow`, `ScanScreen`, `ScanProgressScreens` (Analysing, kept scan), `ScanResultScreens`,
  `ScanInterimScreens` (errors), `NotMyPlantSheet`, `ScanPlaceholders` (care card), `search/PlantSearchScreen.kt`, `search/PlantSearchRoute.kt`,
  `KoinModule` (`scanModule`),
  `navigation/ScanNavigation.kt` (`scanGraph`, `ScanStart`, `navigateToScan`); Android tests
  `Story3ScanScreensSnapshotTest` (Paparazzi), `Story3PlantSearchSnapshotTest` (search goldens), `Story3PlantSearch*Test`
  (Compose UI tests over a 10-plant test catalogue, `Story3SearchSupport.kt`) and, in `app` androidTest, `Story3ScanScreensProgressTest`,
  `Story3ScanScreensKeptTest`, `Story3ScanScreensRotationTest` over `AppScanFakes.kt` and `AppScanHarness.kt`
- `iosApp/iosApp/`: `ScanFlow.swift` (`ScanFlow`, `ScanPane`, `ScanRouteScreen`), `ScanScreens.swift`, `SearchByNameScreen.swift`,
  `WelcomeFlow.swift` (`LiveScanScreen`), `LiveScanEntry.swift`, `UITestScenario.swift`;
  `shared/.../ScriptedScan.kt`, `shared/.../SearchablePlant.kt`; iOS tests `Story4SearchByNameUITests`, `Story4ScanProgressUITests`, `Story4KeptScanUITests`,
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
