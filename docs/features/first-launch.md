# First launch: welcome and camera permission
**Last verified**: 2026-12-06 (first_launch_scan / PLIUS-93; guided_plant_camera / PLIUS-94, the camera replaces the scan entry screen on Android and iOS)
**Scope**: the welcome screen of a signed-out app, the camera explainer, the camera denied screen, the system photo
picker and "Open settings", on Android and iOS, up to the guided camera ([camera.md](camera.md)).

## Summary
A person who just installed Pliuškis lands on a welcome screen that says what the app does, with "Scan a plant". It
asks for nothing: no sign-in and no permission. Before the system camera prompt, an explainer says why the camera is
needed. If camera access is refused, a denied screen offers the gallery and the way to turn the camera on in the
phone's settings. Both apps show the same screens, words and order (Figma file `nOjjAlAbCtdCXmheQkupqc`: Welcome
`10-2`, explainer `10-3`, denied `10-4`, journey J1 `12-2`).

The flow is plain navigation over each platform's permission API. It has no shared ViewModel: the only shared state is
the session (`SessionViewModel`), which picks welcome for `SignedOut`. Sign-in stays reachable from welcome's
"Sign in" for people who want their devices (see [sign-in.md](sign-in.md)).

### How it works
1. **Start.** `SignedOut` shows welcome. Android: `startDestinationFor` in `PliuskisAppState.kt` returns
   `WELCOME_ROUTE`. iOS: `LiveSession` shows `WelcomeFlow` (a `NavigationStack`). `SignedIn` still shows the device
   list, and signing out returns to welcome.
2. **Scan a plant.** The app checks camera access at each tap, so a change in settings counts at once. With access,
   it goes straight to the camera, with no photos; otherwise to the explainer. The system prompt is never shown first.
3. **Allow camera.** The explainer asks the system (Android `RequestPermission(CAMERA)`; iOS
   `AVCaptureDevice.requestAccess(for: .video)`). Granted: the camera. Refused, or the system no longer
   asks (Android "don't ask again", iOS denied or restricted): the denied screen, which replaces the explainer.
4. **Choose from gallery** (explainer and denied screen). The system photo picker, images only, no permission
   (Android `PickVisualMedia(ImageOnly)`; iOS `photosPicker(matching: .images)`). A chosen photo opens the camera with
   that photo as photo 1 (without camera access, in its camera-unavailable state); a cancelled pick changes nothing.
5. **Open settings** (denied screen). The app's own settings page: Android
   `ACTION_APPLICATION_DETAILS_SETTINGS` with `package:<applicationId>`; iOS `UIApplication.openSettingsURLString`.
6. **Back.** From the explainer, the denied screen or the camera, Back returns to welcome (iOS: the back swipe or
   "Close camera"), and the camera's photos are dropped.

```mermaid
flowchart LR
    W[Welcome] -- "Scan a plant, no access" --> E[Camera explainer]
    W -- "Scan a plant, access" --> S[Camera]
    W -- "Sign in" --> SI[Sign-in]
    E -- "Allow camera, granted" --> S
    E -- "Allow camera, refused" --> D[Camera denied]
    E -- "Choose from gallery" --> S
    D -- "Choose from gallery" --> S
    D -- "Open settings" --> OS[App settings]
```

## Key files
- Android: `feature/welcome` (`WelcomeScreen`, `CameraExplainerScreen`, `CameraDeniedScreen`, `CameraAccess.kt` with
  `hasCameraPermission`, `appSettingsIntent`, `openAppSettings`; `navigation/WelcomeNavigation.kt` with
  `welcomeScreens` and `WELCOME_ROUTE`; the camera permission in its `AndroidManifest.xml`),
  `app/.../navigation/PliuskisNavHost.kt` (wiring to `cameraScreen` of `feature/camera`, see [camera.md](camera.md)),
  `app/.../scan/IdentifyPlaceholderScreen.kt`, `app/.../ui/PliuskisAppState.kt` (`startDestinationFor`), icons
  `Camera`, `CameraOff`, `Gallery`, `Lock` in `core/designsystem/.../icon/`
- iOS: `iosApp/iosApp/WelcomeFlow.swift` (`WelcomeFlow`, `WelcomeRoute`, `CameraAccess`, `CameraAccessRule`,
  `AppSettings`), `WelcomeScreens.swift` (welcome, explainer, denied), `CameraScreen.swift` (the camera and the
  identify placeholder, see [camera.md](camera.md)), `LiveSession.swift`, `NSCameraUsageDescription` in `project.yml`
- Tests: `Story1WelcomeScreensSnapshotTest` and `Story1WelcomeScreensTest`, `Story2WelcomeFlowTest`,
  `Story2AppSettingsIntentTest` (`feature/welcome`); `Story2StartDestinationTest`, `Story2FirstLaunchNavigationTest`
  (`app`); `Story3CameraNavigationTest` (`app`, welcome to the camera); `Story3CameraAccessRuleTests` (`iosAppTests`), `Story3WelcomeUITests` (`iosAppUITests`)

## Gotchas & decisions
- **Same words on both apps.** Android keeps them in `feature/welcome/src/main/res/values/strings.xml`, iOS in
  `WelcomeScreens.swift`. Change both together. The button words follow the Jira acceptance criteria ("Allow camera",
  "Choose from gallery", "Open settings"), not the Figma drafts ("Continue", "Use a photo from your gallery",
  "Pick from gallery"); the owner chose this.
- **"Sign in" on welcome is not in Figma.** Signed-out users start at welcome, so existing users need a way to their
  devices; the owner chose a secondary "Sign in" text button. It is optional, so the app never asks anyone to sign in
  before their first care card.
- **The guided camera replaced the scan entry screen (PLIUS-94).** Android: `welcomeScreens(onOpenCamera,
  onPhotoChosen)` is wired in `PliuskisNavHost` to `navigateToCamera` (`feature/camera`), which opens `CAMERA_ROUTE`
  over welcome (`popUpTo(WELCOME_ROUTE)`), with the chosen photo's `Uri` as its optional `photo` argument;
  `SCAN_ENTRY_ROUTE` and `ScanEntryScreen.kt` are gone. iOS: the route
  `WelcomeRoute.camera` in `WelcomeFlow` shows the guided camera (`CameraScreen`, PLIUS-94), which replaced
  `WelcomeRoute.scanEntry` and `ScanEntryScreen`. A photo chosen on the explainer or the denied screen is passed to the
  camera as its starting photo (photo 1); without camera access the camera shows its camera-unavailable state.
- **Android can't tell "not asked" from "don't ask again".** So "Scan a plant" without access always shows the
  explainer, and a refusal the system answers at once still lands on the denied screen. iOS follows the same rule
  (`CameraAccessRule`), so both apps behave the same.
- **The camera is optional hardware on Android.** The manifest declares `android.hardware.camera` with
  `required="false"`, because the `CAMERA` permission would otherwise make it required and hide the app from devices
  without a camera.
- **Tests fake the system.** Android tests replace the permission and picker results with a test
  `ActivityResultRegistry` (`LocalActivityResultRegistryOwner`), and `welcomeScreens` takes `isCameraGranted` and
  `openSettings`. iOS UI tests use the scenarios `welcomeCameraNotDetermined`, `welcomeCameraRefused` and
  `welcomeCameraGranted` (`UITestScenario`, Debug only) with a `FakeCameraAccess`; in `welcomeCameraGranted` the camera
  uses the real camera source (off on the Simulator) and a fake gallery. The photo picker itself runs out of
  process; it is checked by hand on the Simulator and the emulator.
- **The illustration is not drawn yet.** The welcome screen shows a plant icon on a soft card where the Figma frame
  has an illustration placeholder.
