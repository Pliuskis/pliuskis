# Kept scans: keep a scan on the phone and send it when online
**Last verified**: 2026-12-29 (know_what_happens_to_my_photos_and_data STORY-1 / PLIUS-122, the 30-day expiry, also before a notification tap or a cold start opens a ready scan, and the deletion with the account); 2026-12-13 (ios_app_attest_with_each_scan STORY-3 / PLIUS-190, each kept-scan send on iOS carries an App Attest assertion; 2026-12-08: only_the_real_app_can_scan_plants STORY-2 / PLIUS-189, the not-genuine failure `UNAVAILABLE_ON_DEVICE`; only_the_real_app_can_scan_plants STORY-4 / PLIUS-189, each kept-scan send on Android carries a new Play Integrity proof; scan_progress_offline_queue / PLIUS-167, shared kept scans, iOS and Android; sign_in_before_scanning / PLIUS-187, the start screens)
**Scope**: when a scan is kept, the kept-scan store on Android and iOS, the shared sending (order, waits, ready
results), the "result ready" announcement and opening a ready result; on each platform the background sending, the
notification permission, the notification and its tap, and the cold start.

## Summary
A scan that can't be identified now is not lost. With no connection at "Identify", a network failure or timeout
during the scan, or the scan API answering 503 `identification_unavailable` (also what the app gets when both
identification services fail, PLIUS-79), the photos are kept on the phone with the time they were kept, and the scan
shows `ScanState.Kept`. When a connection is available, waiting scans are sent by themselves, oldest first, one at a
time. An answer or a final error makes the scan ready and is announced once; opening the ready result shows the same
result state as a live scan and then deletes the scan and its photos.

The shared logic is `KeptScanSender` (`core/domain`) and `ScanViewModel` (`core/presentation`); the platforms give
the file store, the connectivity and the clock. The UI state holds meanings only: `KeptVariant` (`OFFLINE`,
`UNAVAILABLE`), the photo count and the first photo.

### How it works
1. **Keeping.** `ScanViewModel.scan(photos)` reads `ScanConnectivity.isOnline.first()`. Offline: no request and no
   `Analysing`; the scan is kept with variant `OFFLINE`. Online: the request runs (see
   [plant-identification.md](plant-identification.md)); `ScanNetworkException` (no connection, connect or request
   timeout) keeps it as `OFFLINE`, `IdentificationUnavailableException` (503) as `UNAVAILABLE`. Keeping is
   `KeptScanStore.add(photos, clock.nowMillis())`, then `ScanState.Kept(variant, photoCount, firstPhoto)`, and
   `OFFLINE` is recorded in `ScanAttempts` (the camera keeps its photos and its failed count). A cancelled scan is
   not kept. If the store can't write, the scan ends in `Error FAILED`.
2. **The store.** `KeptScanStore` (`core/domain`): `add`, `all` (oldest first by kept time), `markReady`, `delete`. A
   `KeptScan` is `id`, `photos` (1 to 3 processed photos, in order), `keptAtMillis` and `state`: `Waiting` or
   `Ready(outcome)`, where the outcome is `Answer(ScanResult)` or `Failure(KeptScanFailure)`. `FileKeptScanStore`
   writes one JSON file per scan, `<id>.kept.json` (photos in Base64, the outcome with every candidate field the
   result screens need), through `KeptScanEntries` (`core/data` commonMain) under a mutex on the IO dispatcher.
   Android: `keptScanDirectory(noBackupFilesDir)` (`kept-scans` under the no-backup folder; written to
   `<name>.partial` and renamed). iOS: `keptScanDirectory(applicationSupportPath())` (`kept-scans` under Application
   Support, `NSURLIsExcludedFromBackupKey` set; atomic writes). An unreadable file is skipped.
3. **Sending.** `KeptScanSender(store, repository, connectivity, announcer, scope, clock)`; `start()` runs it once (a
   second call does nothing), `stop()` cancels it. Each change of `isOnline` from offline to online (and the first
   value when it is online) wakes it; a wake-up sends the waiting scans one at a time, oldest first, with the same
   photos in the same order:

   | Send ends with | The scan | Then |
   |---|---|---|
   | An answer (identified or no plant) | `Ready(Answer)`, announced | the next waiting scan |
   | 413, 415, any other error | `Ready(Failure PHOTO_TOO_LARGE / UNSUPPORTED_PHOTO / FAILED)`, announced | the next waiting scan |
   | `AppNotGenuineException` (403 `app_not_genuine`) | `Ready(Failure UNAVAILABLE_ON_DEVICE)`, announced; opened, it is `Error(UNAVAILABLE_ON_DEVICE)` | the next waiting scan |
   | `ScanNetworkException` (no connection, timeout) | stays `Waiting` | stops until the next offline-to-online change |
   | 503 | stays `Waiting` | the same scan again after 1, 2, 4, 8, 16, 32, then every 60 minutes while online, or at once on an offline-to-online change; the scans behind it wait |

   `sendWaitingNow()` is one pass for platform background work: it sends the waiting scans the same way until none
   is left (`KeptScanRound.Sent(readyScanIds)`), a network failure (`Offline`) or a 503 (`Unavailable`), with no
   waits. Both take each scan under one mutex, so the running sender and a pass never send a scan at the same time.
4. **Announcing.** `ScanReadyAnnouncer.announce(scanId)` runs once per scan, right after `markReady`.
   `ReadyScanAnnouncements` (`core/domain`) is an announcer that replays the latest ready scan IDs as a `SharedFlow`.
5. **Opening.** `ScanViewModel.openReady(scanId)` and `openOldestReady()` take that ready scan (or the oldest one)
   from the store, delete it with its photos, and show its result: an answer through the same mapping as a live scan
   (`Identified`, `LowConfidence`, `NoPlantFound`, the first photo as the user photo), a failure as `Error` with the
   same reason. No outcome is recorded in `ScanAttempts`. With no such scan the state stays `Capturing`.
6. **30-day expiry.** A kept scan lives 30 days from `keptAtMillis` (`KEPT_SCAN_LIFETIME_MILLIS`,
   `KeptScan.isExpired(nowMillis)`: older than 30 x 24 h, so exactly 30 days stays and one millisecond more is
   deleted; a scan kept "in the future" because the clock was set back is kept). `KeptScanStore.deleteExpired(now)`
   runs before every send (`KeptScanSender`, with its `ScanClock`, on every path: the running sender,
   `sendWaitingNow()` from `KeptScanWork` and the iOS background task), before `openReady` / `openOldestReady`
   pick a ready scan, and before each app decides to open the scan screen for a ready scan (iOS `ReadyScans.open`,
   Android `PliuskisAppState.openReadyScan`, both with the bound `ScanClock`), so an expired scan is never sent,
   never shown and never opens an empty scan screen; it is deleted with its photos, with no analytics event.
   `KeptScanSender` has no default clock: every caller passes one.
7. **Account deletion.** `DeleteAccountUseCase` deletes every kept scan (`all()` and `delete(id)`, waiting and ready)
   after `DeleteUser` succeeded and the session is removed; if that local deletion fails, the account deletion still
   succeeds. A failed or cancelled account deletion deletes nothing; sign-out keeps the kept scans.
8. **Wiring.** Koin binds `KeptScanStore`, `ScanConnectivity` and `ScanClock` in `androidDataModule` and
   `iosDataModule`. Android's `AndroidScanConnectivity` starts with the active network's state (the network callback
   says nothing while offline); iOS uses `NetworkScanConnectivity` over `NWPathMonitor`. `shared`
   (`KeptScanEntryPoint.kt`) binds `ScanReadyAnnouncer` (`ReadyScanAnnouncements`) and one `KeptScanSender` (on
   `Dispatchers.Default`, stopped with the graph), and gives Swift `createReadyScanViewModel(scanId:)`,
   `createOldestReadyScanViewModel()`, `readyScans()` (`ReadyScans.open(scanId)`: deletes the expired scans first,
   then a `ScanViewModel` opening that ready scan, or the oldest with `nil`, or `nil` when there is no such ready
   scan), `startKeptScanSending()`,
   `sendWaitingKeptScans()` (one `sendWaitingNow()` pass as `KeptScanSendRound(outcome, readyScanIds)`) and
   `readyKeptScanIds()` (the announced scan IDs as a flow).

### iOS
1. **At launch** (`PliuskisApp.init`): `KeptScanApp.registerAtLaunch()` sets the `UNUserNotificationCenter` delegate
   (`KeptScanNotificationDelegate`) and registers the one background task, `KeptScanBackgroundTask.identifier`
   (`lt.setkus.pliuskis.keptScans`), listed in Info.plist `BGTaskSchedulerPermittedIdentifiers`, with the
   `processing` background mode (both from `iosApp/project.yml`). After `initShared`, `KeptScanApp.startSending()`
   starts the shared sender (foreground and while iOS lets the app run in the background) and posts a notification
   for each ID of `readyKeptScanIds()`.
2. **A kept scan** (`LiveScanScreen` sees its state become `Kept`, `onScanKept` of `WelcomeFlow`):
   `KeptScanBackgroundTask.scanKept()` asks for notification authorisation (`.alert`) only while it is
   `.notDetermined`, then submits a `BGProcessingTaskRequest` for the identifier with `requiresNetworkConnectivity`
   (a new request replaces the waiting one). Refused authorisation changes nothing else.
3. **The background task**: iOS launches the app with a connection when it allows it; the handler runs
   `run(task)`: one `sendWaitingKeptScans()` pass (`SharedWaitingScanSender`). Sent: a notification per ready scan,
   the task completes with success. 503 or no connection: a new request is submitted and the task completes. On
   expiry the pass is cancelled, which ends it as no connection.
4. **The notification** (`KeptScanNotifications.scanReady`): title "Your plant scan is ready", body "Tap to see the
   result.", `userInfo["scanId"]`, identifier `keptScan.<scanId>`, at most once per scan per app run (the sender's
   announcement and the background task's ready IDs can name the same scan). The delegate presents it as a banner
   (and in the list) in the foreground too.
5. **The tap**: the delegate hands the scan ID to `KeptScanApp.taps` (`ReadyScanTaps`); `LiveSession`'s
   `ReadyScanCoordinator` opens it with `ReadyScans.open(scanId)` and shows it in a full-screen cover over the start
   screen (the landing screen or the signed-in home): a `WelcomeFlow` with the ready result as its root (`readyRoot`). "Close"
   (leading) leaves it; "Back to camera" (trailing, a camera icon) and "Retake photo" open an empty camera in the
   cover; closing that camera, or "Back to home" of a kept scan, leaves the cover. A tap for a result already shown,
   or for a scan older than 30 days (deleted by `ReadyScans.open`), finds nothing and the start screen stays.
6. **Cold start**: `LiveSession` calls `openOldest()` once, so a ready result that was not opened from its
   notification opens at the next app start, oldest first; ready scans older than 30 days are deleted first and
   never open the cover. Requests run one after another; a later one replaces the shown result.

### Android
1. **A kept scan** (`ScanFlow` shows `ScanState.Kept` and calls its `keptScanEffects` slot, which `PliuskisNavHost`
   fills with `KeptScanEffects` in `app`): `KeptScanWork.schedule(context)` enqueues the unique work
   `KeptScanWork.UNIQUE_NAME` (`ExistingWorkPolicy.KEEP`) with a `NetworkType.CONNECTED` constraint, and
   `NotificationPermissionRequest` asks for `POST_NOTIFICATIONS` once (see 4). Both run in a `DisposableEffect`, so a
   rotation adds nothing. `MyApplication` also schedules the work at app start when the store holds a waiting scan.
2. **The work** (`KeptScanWork`, a `CoroutineWorker` made by WorkManager's default factory, its dependencies from
   Koin): WorkManager runs it whenever the phone has a connection, with the app on screen, in the background or
   closed, and keeps it across an app restart, an update and a phone restart. It runs one
   `KeptScanSender.sendWaitingNow()` pass (oldest first, one at a time, with `ScanRepository`, never asking
   `ScanConnectivity`): sent ends in success; no connection or a timeout in `Result.retry()` (WorkManager backs off
   and waits for the network again); 503 enqueues the same unique work again with `APPEND_OR_REPLACE`, an initial
   delay of 1, 2, 4 … 60 minutes (`unavailableWaitMillis`, the attempt in the work's input data) and ends in success,
   so the next attempt starts when this one ends. Unique work means two passes never run at once.
3. **The notification** (`ScanReadyNotifications`, the `ScanReadyAnnouncer` of `notificationModule`): on the channel
   `scan_results`, named "Scan results", title "Your plant scan is ready", text "Tap to see the result.", the small
   icon `ic_notification_scan`, tag the scan ID (one notification per scan), auto-cancelled. Its content intent is
   `readyScanIntent(context, scanId)`: `MainActivity` with the scan ID as an extra, in a new, cleared task. On API 33
   and later nothing is posted without the permission.
4. **The permission**: `NotificationPermissionRequest(apiLevel, memory)` launches the `RequestPermission` contract
   for `POST_NOTIFICATIONS` through `LocalActivityResultRegistryOwner` when `AndroidApiLevel.sdkInt()` is 33 or more
   and `NotificationPermissionMemory.hasAsked()` is false, then `markAsked()` (a `SharedPreferences` flag), whatever
   the answer. Below 33 there is no runtime permission and nothing is asked. Refusing changes nothing else.
5. **The tap and the cold start**: `MainActivity.onCreate` (not after a configuration change) reads
   `intent.readyScanOpening()`: `Scan(scanId)` from the notification, otherwise `Oldest`. `PliuskisApp`'s
   `ReadyScanOpener`, composed after `ScreenForSession` so the start screen is settled first, calls
   `PliuskisAppState.openReadyScan` with the bound `ScanClock`: it deletes the kept scans older than 30 days, then,
   when the store has that ready scan (or any ready scan for `Oldest`), it navigates to `SCAN_ROUTE` over the start
   screen with `navigateToReadyScan`, and the scan's `ScanViewModel` runs `openReady(scanId)` or `openOldestReady()`
   (which deletes the scan). A scan that was already shown, or that expired, finds nothing and the start screen
   stays. On that result the system Back returns to the start screen (`backGoesHome` is true
   when the scan wasn't opened from the camera), and "Back to camera" or "Retake photo" open an empty camera in
   place of the scan.

### Debug
- iOS `-scanOffline YES` (Debug only, `PliuskisApp`): `useOfflineScanConnectivity()` binds an always-offline
  `ScanConnectivity`, so "Identify" keeps the scan at once and nothing is sent in that run.
- iOS `-uiTestScenario readyScanNotification` (a welcome flow over `ScriptedReadyScans.inMemory()` with a ready sure
  Monstera scan and the control `uiTestScenario.deliverNotificationTap`, which goes through
  `KeptScanNotificationDelegate.handleTap`) and `-uiTestScenario readyScanColdStart` (`ScriptedReadyScans.inFolder`,
  a `FileKeptScanStore` in `ui-test-ready-scans` under Application Support, apart from the app's store; the cold-start
  check runs before the welcome screen shows; `-uiTestResetKeptScans YES` empties the folder first and
  `-uiTestSeedReadyScan noPlant` stores a ready no-plant scan after the check).
- The Simulator can't be put offline and doesn't run scheduled background tasks by itself; in the debugger,
  `e -l objc -- (void)[[BGTaskScheduler sharedScheduler] _simulateLaunchForTaskWithIdentifier:@"lt.setkus.pliuskis.keptScans"]`
  launches the task.

```mermaid
flowchart LR
    VM[ScanViewModel.scan] -- "offline, network error, 503" --> S[(KeptScanStore)]
    C[ScanConnectivity] -- "offline to online" --> KS[KeptScanSender]
    KS -- "oldest waiting" --> S
    KS -- "identify" --> R[ScanRepository]
    KS -- "markReady" --> S
    KS -- "announce(scanId)" --> A[ScanReadyAnnouncer]
    O[openReady / openOldestReady] -- "take and delete" --> S
```

## Key files
- `core/domain/.../core/scan/`: `KeptScan.kt`, `KeptScanPorts.kt` (`KeptScanStore`, `ScanConnectivity`,
  `ScanClock`, `ScanReadyAnnouncer`), `KeptScanSender.kt`, `ReadyScanAnnouncements.kt`
- `core/data/.../data/scan/`: `KeptScanEntries.kt`, `KeptScanJson.kt`, `KeptScanConnectivity.kt`
  (`NetworkScanConnectivity`, `SystemScanClock`); `FileKeptScanStore.kt` in androidMain and iosMain,
  `AndroidScanConnectivity.kt` (androidMain)
- `core/presentation/.../presentation/scan/`: `ScanViewModel` (`openReady`, `openOldestReady`), `ScanState.Kept`,
  `KeptVariant`
- `shared/.../KeptScanEntryPoint.kt`, `ScriptedReadyScans.kt` (UI test scenarios)
- iOS (`iosApp/iosApp`): `KeptScanNotifications.swift` (`NotificationCenterAccess`, `KeptScanNotifications`,
  `ReadyScanTaps`, `KeptScanNotificationDelegate`), `KeptScanBackgroundTask.swift` (`BackgroundTaskScheduling`,
  `BackgroundTaskHandle`, `WaitingScanSending`, `KeptScanBackgroundTask`, `KeptScanApp`), `ReadyScanCover.swift`
  (`ReadyScanCoordinator`, `readyScanCover`), `PliuskisApp.swift`, `LiveSession.swift`, `WelcomeFlow.swift`
  (`readyRoot`, `onScanKept`)
- Android (`app`): `work/KeptScanWork.kt`; `notification/`: `NotificationPermissionRequest.kt` (`AndroidApiLevel`,
  `NotificationPermissionMemory`), `ScanReadyNotifications.kt`, `ReadyScanIntent.kt` (`readyScanIntent`,
  `ReadyScanOpening`), `NotificationModule.kt`; `scan/KeptScanEffects.kt`; `ui/PliuskisApp.kt` (`ReadyScanOpener`),
  `ui/PliuskisAppState.kt` (`openReadyScan`), `navigation/PliuskisNavHost.kt`, `main/MainActivity.kt`,
  `MyApplication.kt` (`Configuration.Provider`); `feature/scan` `ScanStart.handReady`, `navigateToReadyScan`
- Tests: `Story2KeptScanSendingTest` (`core/domain`, virtual time), `Story2KeptScanCreationTest`,
  `Story2KeptScanOpenReadyTest` (`core/presentation`), `Story2KeptScanFileStoreTest` (`core/data` androidHostTest and
  iosTest over `Story2KeptScanStoreContract`), `Story2KeptScanSharedApiTest` and `Story1ExpiredReadyScansSharedApiTest` (`shared` iosTest);
  iOS `Story6KeptScanAuthorizationTests`, `Story6KeptScanBackgroundTaskTests`, `Story6KeptScanNotificationTests`
  (`iosAppTests`, over the fakes in `Story6KeptScanFakes.swift`: notification center, scheduler, background task,
  sender) and `Story6ReadyScanUITests` (`iosAppUITests`); Android `Story5KeptScanWorkTest` (WorkManager's
  `TestDriver` over the app fakes), `Story5NotificationPermissionTest` (a recording `ActivityResultRegistry` and a
  fake `AndroidApiLevel`), `Story5ReadyNotificationTest`, `Story5ReadyScanOpenTest` and `Story1ExpiredReadyScanOpenTest` (`AppReadyScanHarness`), in
  `app/src/androidTest`, with the fakes of `AppScanFakes.kt`

## Gotchas & decisions
- **A request in flight is never doubled or cut.** Wake-ups are a conflated channel read between sends, so the
  connection flapping during a send changes nothing; the send's own answer decides.
- **A timeout counts as no connection.** Ktor's timeouts are `IOException`s, which `ScanApiRepository` maps to
  `ScanNetworkException`, so a slow scan that times out is kept `OFFLINE` and waits for the next connection.
- **What wakes the sender.** Only an offline-to-online change, its start while online, and the 503 timer. A scan kept
  while online (503 or timeout during a live scan) waits for the next of these, so starting the sender (app start,
  background work) sends it.
- **Order.** By kept time, then ID. The 503 wait count belongs to the current pass; a new pass starts at 1 minute.
- **A live scan is memory only.** Only kept scans are written; closing the app during `Analysing` loses that scan.
- **Debug entries** (`ScanDebugActivity`) use an in-memory store and an always-online connectivity for their fixed
  scenarios, so they never write to the app's store; `live` uses the app's bindings.
- **Never sent twice by two senders.** Each app must run one `KeptScanSender`; `start()` on the same instance is
  idempotent, a second instance is not coordinated. Background work uses the same instance's `sendWaitingNow()`,
  which shares the per-scan mutex with the running sender.
- **Each send carries its own integrity proof.** On iOS every kept-scan send, also from the background task, fetches
  a new challenge and an App Attest assertion with the attested key (see plant-identification.md); without App Attest
  (the Simulator) it carries platform and challenge only. On Android every kept-scan send through `ScanApiRepository` fetches a
  new challenge and a new Play Integrity token (see plant-identification.md); a network problem during the check is a
  `ScanNetworkException`, so the scan stays kept and WorkManager retries, and "not genuine" is a final failure.
- **Android sends with WorkManager only.** The app starts no running `KeptScanSender`: each work run makes its own
  and only calls `sendWaitingNow()`, the work's network constraint covers the foreground too, and unique work keeps
  one pass at a time.
- **WorkManager starts on demand.** `MyApplication` is a `Configuration.Provider` and the manifest removes
  `androidx.work.WorkManagerInitializer` from `InitializationProvider`. In `app` instrumented tests the runner
  `PliuskisTestRunner` installs a test WorkManager before `Application.onCreate`, because the app UI tests fake "no
  connection" with `ScanConnectivity` while the emulator is online: real work would send their kept scans at once.
- **iOS registers once, before launch ends.** `BGTaskScheduler.register` must run during launch and only once per
  identifier (a second registration crashes), so it lives in `PliuskisApp.init`, and an identifier missing from
  `BGTaskSchedulerPermittedIdentifiers` crashes it too. The unit test host runs it as well.
- **iOS UI test scenarios never ask for authorisation.** `WelcomeFlow.onScanKept` is a no-op by default; only
  `LiveSession` passes `KeptScanApp.scanKept`, so the system prompt never covers a scenario.
