# First launch: welcome and camera permission
**Last verified**: 2026-12-05 (first_launch_scan / PLIUS-93)
**Scope**: the welcome screen of a signed-out app, the camera explainer, the camera denied screen, the system photo
picker and "Open settings", on Android and iOS, up to the scan entry screen.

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
   it goes straight to the scan entry screen; otherwise to the explainer. The system prompt is never shown first.
3. **Allow camera.** The explainer asks the system (Android `RequestPermission(CAMERA)`; iOS
   `AVCaptureDevice.requestAccess(for: .video)`). Granted: the scan entry screen. Refused, or the system no longer
   asks (Android "don't ask again", iOS denied or restricted): the denied screen, which replaces the explainer.
4. **Choose from gallery** (explainer and denied screen). The system photo picker, images only, no permission
   (Android `PickVisualMedia(ImageOnly)`; iOS `photosPicker(matching: .images)`). A chosen photo opens the scan entry
   screen; a cancelled pick changes nothing.
5. **Open settings** (denied screen). The app's own settings page: Android
   `ACTION_APPLICATION_DETAILS_SETTINGS` with `package:<applicationId>`; iOS `UIApplication.openSettingsURLString`.
6. **Back.** From the explainer, the denied screen or the scan entry screen, Back returns to welcome.

```mermaid
flowchart LR
    W[Welcome] -- "Scan a plant, no access" --> E[Camera explainer]
    W -- "Scan a plant, access" --> S[Scan entry]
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
  `app/.../navigation/PliuskisNavHost.kt` (wiring), `app/.../scan/ScanEntryScreen.kt`, `app/.../ui/PliuskisAppState.kt`
  (`startDestinationFor`), icons `Camera`, `CameraOff`, `Gallery`, `Lock` in `core/designsystem/.../icon/`
- iOS: `iosApp/iosApp/WelcomeFlow.swift` (`WelcomeFlow`, `CameraAccess`, `CameraAccessRule`, `AppSettings`),
  `WelcomeScreens.swift` (the screens and `ScanEntryScreen`), `LiveSession.swift`, `NSCameraUsageDescription` in
  `project.yml`
- Tests: `Story1WelcomeScreensSnapshotTest` and `Story1WelcomeScreensTest`, `Story2WelcomeFlowTest`,
  `Story2AppSettingsIntentTest` (`feature/welcome`); `Story2StartDestinationTest`, `Story2FirstLaunchNavigationTest`
  (`app`); `Story3CameraAccessRuleTests` (`iosAppTests`), `Story3WelcomeUITests` (`iosAppUITests`)

## Gotchas & decisions
- **Same words on both apps.** Android keeps them in `feature/welcome/src/main/res/values/strings.xml`, iOS in
  `WelcomeScreens.swift`. Change both together. The button words follow the Jira acceptance criteria ("Allow camera",
  "Choose from gallery", "Open settings"), not the Figma drafts ("Continue", "Use a photo from your gallery",
  "Pick from gallery"); the owner chose this.
- **"Sign in" on welcome is not in Figma.** Signed-out users start at welcome, so existing users need a way to their
  devices; the owner chose a secondary "Sign in" text button. It is optional, so the app never asks anyone to sign in
  before their first care card.
- **The scan entry screen is the seam for PLIUS-94 and PLIUS-98.** Android: `welcomeScreens(onOpenCamera,
  onPhotoChosen)` is wired in `PliuskisNavHost` to `SCAN_ENTRY_ROUTE` (`ScanEntryScreen.kt`). iOS: the route
  `WelcomeRoute.scanEntry` in `WelcomeFlow` shows `ScanEntryScreen`. The chosen photo is not passed on yet.
- **Android can't tell "not asked" from "don't ask again".** So "Scan a plant" without access always shows the
  explainer, and a refusal the system answers at once still lands on the denied screen. iOS follows the same rule
  (`CameraAccessRule`), so both apps behave the same.
- **The camera is optional hardware on Android.** The manifest declares `android.hardware.camera` with
  `required="false"`, because the `CAMERA` permission would otherwise make it required and hide the app from devices
  without a camera.
- **Tests fake the system.** Android tests replace the permission and picker results with a test
  `ActivityResultRegistry` (`LocalActivityResultRegistryOwner`), and `welcomeScreens` takes `isCameraGranted` and
  `openSettings`. iOS UI tests use the scenarios `welcomeCameraNotDetermined`, `welcomeCameraRefused` and
  `welcomeCameraGranted` (`UITestScenario`, Debug only) with a `FakeCameraAccess`. The photo picker itself runs out of
  process; it is checked by hand on the Simulator and the emulator.
- **The illustration is not drawn yet.** The welcome screen shows a plant icon on a soft card where the Figma frame
  has an illustration placeholder.
