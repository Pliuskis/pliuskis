# Guided plant camera
**Last verified**: 2026-12-05 (guided_plant_camera / PLIUS-94, shared camera logic)
**Scope**: the guided camera's shared state (guide, up to 3 photos, flash, Identify, failed-scan tips) for Android and
iOS, and its two seams with identification (PLIUS-98).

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
   contents with it. `dismissTips()` ("Try again") hides the tips without changing the count.
5. **Swift.** `shared` (iosMain, `CameraEntryPoint.kt`) gives `createCameraViewModel()`,
   `createCameraViewModel(startingPhoto:)`, `scanAttempts()` (the app's one `ScanAttempts`) and `toByteArray(data:)`
   (a Swift `Data` to a Kotlin `ByteArray`). Call `initShared` first.

| Outcome (`ScanAttemptOutcome`) | PLIUS-98 state it stands for | Effect on the count | Photos on the camera |
|---|---|---|---|
| `IDENTIFIED` | `Identified`, `LowConfidence` | reset to 0, tips hidden | cleared |
| `NO_PLANT_FOUND` | `NoPlantFound` | +1 | cleared |
| `FAILED` | `Error` (any reason) | +1 | cleared |
| `OFFLINE` | `QueuedOffline` | unchanged | kept |

Tips appear whenever `NO_PLANT_FOUND` or `FAILED` brings the count to 2 or more.

```mermaid
flowchart LR
    P[Platform camera screen] -- "addPhoto / removePhoto / selectGuide / toggleFlash" --> VM[CameraViewModel]
    VM -- "state" --> P
    VM -- "identify(onIdentify)" --> I[onIdentify: processed photos]
    S[Scan outcome] -- "ScanAttempts.record(outcome)" --> SA[ScanAttempts, one per app run]
    SA -- "count, tips waiting, photo clears" --> VM
```

## Key files
- `core/presentation/src/commonMain/.../camera/CameraViewModel.kt`, `CameraUiState.kt` (`GuideMode`, `FlashMode`,
  `CameraUiState`), `ScanAttempts.kt` (`ScanAttempts`, `ScanAttemptOutcome`)
- `shared/src/iosMain/.../shared/CameraEntryPoint.kt` (the Swift API and the Koin `single` of `ScanAttempts`),
  registered in `startShared` of `SharedEntryPoint.kt`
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
- **Names are binding.** `onIdentify` and `ScanAttempts.record(ScanAttemptOutcome)` are the seams PLIUS-98 connects
  to. This feature never creates or changes `ScanViewModel`, `ScanState` or `feature/scan`; whichever of the two lands
  second maps each terminal `ScanState` to one outcome with the table above.
- **Flash per photo.** The flash state is read by the platform's capture at the moment of each shot; gallery photos
  are not affected.
