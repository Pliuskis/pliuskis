# Guided plant camera
**Last verified**: 2026-12-06 (guided_plant_camera / PLIUS-94, shared camera logic; PLIUS-96, photo processing; PLIUS-95, iOS camera; PLIUS-164, Android camera; scan_progress_offline_queue / PLIUS-97, outcomes recorded by the scan; PLIUS-167, kept scans; PLIUS-97, iOS scan connected; PLIUS-97, Android scan connected; sign_in_before_scanning STORY-1 / PLIUS-187: the camera is reachable only when signed in)
**Scope**: the guided camera's shared state (guide, up to 3 photos, flash, Identify, failed-scan tips) for Android and
iOS, and its two seams with identification (PLIUS-98). The camera is reachable only when signed in (see
[first-launch.md](first-launch.md)).

## Summary
A plant owner frames a plant with a guide ("Whole plant" or "Leaf"), takes or chooses up to 3 photos of it, turns the
flash on or off and taps "Identify". After 2 failed scans in a row the camera shows tips for a clearer photo. Both apps
show the same screen, driven by one shared Kotlin `CameraViewModel` (Figma file `nOjjAlAbCtdCXmheQkupqc`: Camera
`10-5`, tips `10-6`, journey J1 `12-2`).

The camera holds meanings, not words: `GuideMode`, `FlashMode`, the photos as byte arrays, `tipsVisible`. Each
platform maps them to its own text. The photos are already processed when they are added (the platforms process them
first), so the camera hands them over as they are.

### How it works
1. **State.** `CameraViewModel` (`core/presentation` commonMain, package `lt.setkus.pliuskis.core.presentation.camera`)
   exposes `state: StateFlow<CameraUiState>`: `guide` (`WHOLE_PLANT` by default, or `LEAF`), `photos` (0 to 3, in the
   order they were added), `flash` (`OFF` by default, or `ON`), `tipsVisible`, and the derived `capacity` (3),
   `canAddPhoto` (fewer than 3) and `canIdentify` (at least 1).
2. **Actions.** `selectGuide(mode)` changes only the guide. `toggleFlash()` changes only the flash. `addPhoto(bytes)`
   adds at the end and is ignored at 3. `removePhoto(position)` removes the 1-based position; a position that does not
   exist changes nothing. A starting photo (`CameraViewModel(scanAttempts, startingPhoto)`) is photo 1.
3. **Identify handoff, `onIdentify`.** `identify(onIdentify)` calls `onIdentify` once with the held photos in order,
   and does nothing with no photos. The photos stay on the camera, so coming back to it shows them again. The platform
   screens take `onIdentify` as a callback: Android `cameraScreen(onIdentify: (List<ByteArray>) -> Unit, ...)`, iOS
   `CameraScreen(onIdentify: ([Data]) -> Void, ...)`, each element one processed JPEG of at most 1,048,576 bytes, which
   is what PLIUS-98's `ScanViewModel.scan(photos)` accepts.
4. **Outcome input, `ScanAttempts.record(ScanAttemptOutcome)`.** One `ScanAttempts` for the app run (Koin `single`)
   counts failed scans in a row and says whether tips are waiting. Every open `CameraViewModel` combines its own
   contents with it. `dismissTips()` ("Try again") hides the tips without changing the count. The outcomes are
   recorded by the scan: `ScanViewModel` gets the same `ScanAttempts` and records one outcome for every scan that
   ends, with the table below; a cancelled scan records nothing (see
   [plant-identification.md](plant-identification.md)).
5. **Swift.** `shared` (iosMain, `CameraEntryPoint.kt`) gives `createCameraViewModel()`,
   `createCameraViewModel(startingPhoto:)`, `scanAttempts()` (the app's one `ScanAttempts`), `toByteArray(data:)`
   (a Swift `Data` to a Kotlin `ByteArray`), `toData(bytes:)` (back) and `processPhoto(data:)` (the photo processing
   below; `nil` when the photo can't be processed). Call `initShared` before the ViewModel factories.

| Outcome (`ScanAttemptOutcome`) | PLIUS-98 state it stands for | Effect on the count | Photos on the camera |
|---|---|---|---|
| `IDENTIFIED` | `Identified`, `LowConfidence` | reset to 0, tips hidden | cleared |
| `NO_PLANT_FOUND` | `NoPlantFound` | +1 | cleared |
| `FAILED` | `Error` (any reason) | +1 | cleared |
| `OFFLINE` | `Kept` (offline or unavailable, see [scan-queue.md](scan-queue.md)) | unchanged | kept |

Tips appear whenever `NO_PLANT_FOUND` or `FAILED` brings the count to 2 or more.

```mermaid
flowchart LR
    P[Platform camera screen] -- "addPhoto / removePhoto / selectGuide / toggleFlash" --> VM[CameraViewModel]
    VM -- "state" --> P
    VM -- "identify(onIdentify)" --> I[onIdentify: processed photos]
    S[Scan outcome] -- "ScanAttempts.record(outcome)" --> SA[ScanAttempts, one per app run]
    SA -- "count, tips waiting, photo clears" --> VM
```

## Photo processing
Every photo the camera holds, taken or chosen, is processed before it is added, with the same rules on both apps
(PLIUS-96): the photos handed to `onIdentify` carry no location or device data.

1. **Decode.** JPEG, PNG and HEIC (Android decodes what its gallery returns). A source that can't be decoded gives
   `null`, and the platform adds no photo.
2. **Upright.** The stored orientation (EXIF Orientation, or the HEIC/PNG equivalent) is applied to the pixels, so
   the output is upright with no orientation tag. Orientations 5 to 8 swap width and height.
3. **Shrink.** Keeping the aspect ratio, the upright size is scaled down so width x height is at most 1,000,000
   pixels (each side rounded down); a smaller source keeps its size, never scaled up. The 3000 x 2000 test photo with
   orientation 6 comes out 816 x 1224 on both apps.
4. **Encode.** A baseline JPEG (starts `FF D8 FF`) at quality 85, then 75, 65 and down to 25 until it is at most
   1,048,576 bytes. An ordinary photo lands at roughly 200 to 400 KB at 85.
5. **Strip.** The JPEG header is rewritten up to the scan: only APP0 (JFIF), APP2 (ICC colour profile) and APP14
   (Adobe colour transform) are kept. APP1 (EXIF, XMP), APP13 (IPTC), every other APPn and comment (`FF FE`) segments
   are dropped, whatever the encoder wrote. A header that can't be read gives no photo.

The rules are one set of code: `PhotoProcessingLimits` (1,000,000 pixels, 1,048,576 bytes, the quality steps),
`PixelSize` (the orientation swap and the size fit), `JpegSegments` (the strip) and `encodeWithinByteCap` (the
quality steps), all in `core/data` commonMain, package `lt.setkus.pliuskis.data.photo`. The platforms only decode,
draw and encode, behind `PhotoProcessor.process(source: ByteArray): ByteArray?`:
- **Android**, `AndroidPhotoProcessor` (androidMain): `ExifInterface` reads the orientation, `BitmapFactory` decodes
  with a power-of-two `inSampleSize` that stays at or above the target, the bitmap is drawn at the exact target size
  on white (transparent PNG pixels become white), a `Matrix` applies the orientation, `Bitmap.compress` encodes.
- **iOS**, `IosPhotoProcessor` (iosMain, ImageIO in Kotlin): `CGImageSource` properties give the size and
  orientation, `CGImageSourceCreateThumbnailAtIndex` (always from the image, with the transform) makes it upright,
  it is drawn at the exact target size on white in sRGB, `CGImageDestination` encodes.

## Android camera
`feature/camera` (package `lt.setkus.pliuskis.feature.camera`, Jetpack Compose) draws the shared state with the words
of `src/main/res/values/strings.xml`: "Close camera", "Flash off"/"Flash on", the hint, "Whole plant"/"Leaf" (the
selected tab is selected in semantics), "Remove photo N", "N of 3 photos", "Choose from gallery", "Take photo",
"Identify", "Identify (1 photo)", "Identify (N photos)", the tips sheet and the camera-unavailable state ("The camera
is off", "You can still choose photos from your gallery.", no shutter and no flash button).

1. **Screen.** `CameraScreen` is stateless: the state, `cameraAvailable`, `flashAvailable` and the preview as a slot,
   so Paparazzi draws it with a plain box. The viewfinder and its control panel always use the dark Flora scheme
   (Figma `10-5`); the tips sheet (`TipsSheet`, Figma `10-6`) is drawn in the same window over a dimmed camera, in the
   app's theme, with no dialog or popup window.
2. **Route.** `CameraRoute(onIdentify, onClose, modifier, startingPhoto, camera, photoProcessor, scanAttempts)` gets
   its `CameraViewModel` from the `LocalViewModelStoreOwner` (`viewModel { CameraViewModel(scanAttempts) }`), so the
   photos, guide and flash survive a configuration change; in the app the owner is the camera's back stack entry, so
   leaving the camera drops its photos. The last three arguments default to Koin (`cameraModule`: the one
   `ScanAttempts`, `AndroidPhotoProcessor` as `PhotoProcessor`, `CameraXCapture` as `CameraCapture`).
3. **Camera source.** `CameraCapture` (`isAvailable(context)`, `hasFlash`, `Preview(modifier)`,
   `takePhoto(flash)`) hides the camera. `CameraXCapture` is CameraX 1.5 (`camera-camera2`, `camera-lifecycle`,
   `camera-view`): it is available with the `CAMERA` permission and a camera (`FEATURE_CAMERA_ANY`), binds a
   `Preview` and an `ImageCapture` to the screen's lifecycle (back camera, else front), shows a `PreviewView`, and saves
   each shot to a temporary file in the cache with the flash of that moment, reads it and deletes it. `hasFlash`
   follows `CameraInfo.hasFlashUnit()`, so a camera without a flash unit hides the flash button.
4. **Processing.** `PhotoIntake` runs every taken or chosen photo through `PhotoProcessor` (PLIUS-96) off the main
   thread, one at a time so the thumbnails keep the shutter's order, and adds it only when processing gives a JPEG; a
   failed capture or an unreadable photo adds nothing. `identify` hands the held, already processed photos to
   `onIdentify`.
5. **Gallery.** `rememberLauncherForActivityResult(PickVisualMedia())` with `ImageOnly`, one photo per pick, read
   through the `ContentResolver`; no storage or media permission. On API 29 the system answers with its documents
   picker filtered to images. A cancelled pick changes nothing.
6. **Navigation.** `cameraScreen(onIdentify, onClose)` and `navigateToCamera(startingPhoto)`
   (`navigation/CameraNavigation.kt`) register `CAMERA_ROUTE` with an optional `photo` argument (the chosen photo's
   `Uri`), loaded once as photo 1. `PliuskisNavHost` opens it from the signed-in home's "Scan a plant", "Allow
   camera", a photo chosen on the explainer or the denied screen, and right after a first sign-in with camera access
   (`startScan`), always over the home (`popUpTo(WELCOME_ROUTE)`), so "Close camera" and the system Back return to the
   home. The landing screen has no way to it, and signing out while it is open leaves only the landing screen.
   `onIdentify` is connected: `PliuskisNavHost` hands the photos, in thumbnail order, to the scan (`navigateToScan`,
   `scanGraph`, see [plant-identification.md](plant-identification.md), Android scan screens), which shows the
   Analysing screen, or the kept-scan screen when offline. "Cancel" and the system Back on Analysing return to the
   camera with its photos kept; a result's outcome clears them; "Back to home" on the kept scan returns to the home.

## iOS camera
`CameraScreen` (`iosApp/iosApp/CameraScreen.swift`, SwiftUI) draws the shared state with the same words as Android:
"Close camera", "Flash off"/"Flash on", the hint, "Whole plant"/"Leaf" (the selected one has the `.isSelected`
trait), "Remove photo N", "N of 3 photos", "Choose from gallery", "Take photo", "Identify", "Identify (1 photo)",
"Identify (N photos)", the tips sheet and the camera-unavailable state ("The camera is off", "You can still choose
photos from your gallery.", no shutter and no flash button).

1. **Model.** `CameraModel` (`CameraModel.swift`, `@MainActor`) wraps one `CameraViewModel` from
   `createCameraViewModel()` and keeps it in its own `IosViewModelStoreOwner`, so the ViewModel is cleared when the
   screen goes away. It collects `state` and turns the photos into thumbnails.
2. **Camera source.** `CameraSource` (`isAvailable`, `hasFlash`, `capture(flash:)`, plus `session`, `start()` and
   `stop()` with default implementations) hides the camera. `SystemCamera` (`SystemCamera.swift`) is AVFoundation:
   the back wide-angle camera, an `AVCaptureSession` with an `AVCapturePhotoOutput`, the flash of that moment for each
   shot, portrait rotation, and `CameraPreview` (an `AVCaptureVideoPreviewLayer`). It is available only with camera
   access and a camera, so the iOS Simulator, which has none, shows the camera-unavailable state. A camera without a
   flash unit hides the flash button.
3. **Processing.** `takePhoto()` and `addGalleryPhoto(_:)` run every photo through `processPhoto(data:)` (`shared`
   iosMain, `IosPhotoProcessor` of PLIUS-96) off the main thread and add it only when processing gives a JPEG; a
   failed capture or an unreadable photo adds nothing. `identify(onIdentify:)` hands the held photos over as `[Data]`
   (`toData(bytes:)`).
4. **Gallery.** `CameraGallery.system` presents `photosPicker(matching: .images)` (one photo per pick, no photo
   library usage description and no library access); a cancelled pick changes nothing. UI tests pass a
   `CameraGallery(pick:)` that answers without the system picker.
5. **Navigation.** The signed-in `WelcomeFlow` shows the camera for `WelcomeRoute.camera` (it replaced `.scanEntry`),
   from "Scan a plant", "Allow camera", or at once after a first sign-in with camera access (`startsScanning`). A
   photo chosen on the explainer or the denied screen is passed as `startingPhoto` and loaded once as photo 1. "Close
   camera" and the back swipe return to the home and drop the photos. Signed out, `LiveSession` shows only the
   landing screen. `onIdentify` is connected: it starts a scan of the photos in thumbnail order and pushes
   `WelcomeRoute.scan` (the Analysing screen, or the kept-scan screen when offline; see
   [plant-identification.md](plant-identification.md), iOS scan screens). Cancel and the back swipe return to the
   camera with its photos kept; a result's outcome clears them.
6. **Tips.** The sheet follows `tipsVisible` while the camera is the visible screen, so it opens when the camera
   comes back after the second failed scan; "Try again", or swiping it down, calls `dismissTips()`.

## Key files
- `core/presentation/src/commonMain/.../camera/CameraViewModel.kt`, `CameraUiState.kt` (`GuideMode`, `FlashMode`,
  `CameraUiState`), `ScanAttempts.kt` (`ScanAttempts`, `ScanAttemptOutcome`)
- `shared/src/iosMain/.../shared/CameraEntryPoint.kt` (the Swift API and the Koin `single` of `ScanAttempts`),
  registered in `startShared` of `SharedEntryPoint.kt`
- `core/data/src/commonMain/.../data/photo/`: `PhotoProcessor.kt`, `PhotoProcessingLimits.kt`, `PixelSize.kt`,
  `JpegSegments.kt`, `JpegEncoding.kt`; `androidMain/.../AndroidPhotoProcessor.kt`; `iosMain/.../IosPhotoProcessor.kt`
- Photo processing tests: `Story2PhotoProcessingLimitsTest` (`core/data` commonTest), `Story2AndroidPhotoProcessorTest`
  (`core/data/src/androidDeviceTest`, instrumented, `./gradlew :core:data:connectedAndroidDeviceTest` or
  `connectedCheck`), `Story2IosPhotoProcessorTest` (`core/data` iosTest, `./gradlew :core:data:iosSimulatorArm64Test`)
- Android: `feature/camera/src/main/kotlin/.../feature/camera/`: `CameraScreen.kt` (`CameraScreen`, the control
  panel), `Viewfinder.kt`, `GuideFrame.kt`, `PhotoStrip.kt`, `TipsSheet.kt`, `CameraIcons.kt`, `CameraRoute.kt`,
  `PhotoIntake.kt`, `CameraCapture.kt`, `CameraXCapture.kt`, `CameraModule.kt` (`cameraModule`, loaded in
  `MyApplication`), `navigation/CameraNavigation.kt`; `app/.../navigation/PliuskisNavHost.kt`; CameraX versions under `androidxCamera` in `gradle/libs.versions.toml`
- Android tests: `Story3CameraScreenSnapshotTest` (`feature/camera` test, Paparazzi, 7 goldens),
  `Story3CameraScreenTest` and `Story3CameraRotationTest` (`feature/camera` androidTest, with `CameraTestFakes.kt`:
  `FakeCameraCapture` returns fixture JPEGs and records the flash of each shot, `FakePhotoPickerRegistry` answers the
  picker with a `file://` fixture or a cancel), `Story3CameraNavigationTest` and `Story3CameraAppPermissionsTest`
  (`app` androidTest, with `AppCameraFakes.kt`: the app's `CameraCapture` is replaced through Koin, the camera
  permission through a `ContextWrapper` in `LocalContext`)
- iOS: `iosApp/iosApp/CameraScreen.swift` (`CameraScreen`, `CameraTipsSheet`),
  `CameraModel.swift` (`CameraSource`, `CameraGallery`, `CameraModel`), `SystemCamera.swift` (`SystemCamera`,
  `CameraPreview`), `BackSwipe.swift`, `WelcomeFlow.swift` (`WelcomeRoute.camera`, `.scan`);
  `processPhoto(data:)` and `toData(bytes:)` in `shared/src/iosMain/.../shared/CameraEntryPoint.kt`
- iOS tests: `Story4CameraHandoffTests` (`iosAppTests`), `Story4CameraScreenUITests` and
  `Story4CameraNavigationUITests` (`iosAppUITests`), with the `UITestScenario` cases `cameraEmpty`, `cameraLeaf`,
  `cameraTwoPhotos`, `cameraThreePhotos`, `cameraFlashOn`, `cameraTips`, `cameraUnavailableOnePhoto`,
  `cameraGalleryCancelled` (a fake camera that records the flash of each shot, a fake gallery, buttons that record
  outcomes) and `welcomeCameraGranted`
- Tests: `Story1CameraStateTest`, `Story1CameraScanAttemptsTest` with `CameraTestHarness` (`core/presentation`
  commonTest); `Story1CameraSharedApiTest` (`shared` iosTest)

## Gotchas & decisions
- **Outcomes outlive the camera.** The count and the waiting tips live in `ScanAttempts`, not in the ViewModel, so
  closing and reopening the camera keeps them; an app restart resets them. A camera opened while tips are waiting
  shows them.
- **Clearing photos is a counter, not an event.** `ScanAttempts` counts the outcomes that clear photos. A camera
  remembers the count its photos belong to; when the count moves on, its photos read as empty and the next edit
  starts from an empty list. So a camera never misses a clear, whenever it starts collecting.
- **"Try again" then `OFFLINE` shows nothing.** `OFFLINE` changes neither the count nor the tips; the next failed
  outcome shows them again because the count is still 2 or more.
- **Names are binding.** `onIdentify` and `ScanAttempts.record(ScanAttemptOutcome)` are the seams the scan connects
  to. `ScanViewModel` maps each terminal `ScanState` to one outcome with the table above and records it.
- **Flash per photo.** The flash state is read by the platform's capture at the moment of each shot; gallery photos
  are not affected.
- **Android: the `CAMERA` permission is declared once, in `feature/welcome`.** `feature/camera` declares no
  permission, so its own instrumented test APK never holds `CAMERA` and `CameraXCapture` reports the camera as
  unavailable there. The app merges both manifests.
- **Android: CameraX 1.5 because of compileSdk 35.** CameraX 1.5.x needs compileSdk 35; 1.6 and later need a newer
  compileSdk, which Paparazzi 1.x can't use (see [testing.md](../testing.md)).
- **Android emulator: no flash unit.** The API 29 emulator's cameras (back `virtualscene`, front `emulated`) report no
  flash unit, so the live camera there shows no flash button; the flash toggle is covered with the fake camera.
- **iOS back swipe on a camera without a navigation bar.** The camera and the scan screens hide the
  navigation bar's back button, which turns off the system back swipe. `keepsBackSwipe()` (`BackSwipe.swift`) takes over the pop
  gesture's delegate only while such a screen is shown and gives it back when it goes.
