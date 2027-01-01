# First launch: landing, the signed-in home and camera permission
**Last verified**: 2026-12-31 (the privacy line names the photos of saved plants); 2026-12-30 (PLIUS-106: "My plants" on the iOS home); 2026-12-29 (know_what_happens_to_my_photos_and_data STORY-6 / PLIUS-122: the iOS Settings item and screen; STORY-4 / PLIUS-122: the Android Settings item and screen; merge of master: the privacy line above "My plants" on the Android home); 2026-12-28 (know_what_happens_to_my_photos_and_data STORY-3 / PLIUS-122: the Android privacy line; STORY-5 / PLIUS-122: the iOS privacy line); 2026-12-23 (save_my_plant STORY-2: "My plants" button on the Android home; 2026-12-06: first_launch_scan / PLIUS-93; guided_plant_camera / PLIUS-94; sign_in_before_scanning
STORY-1 / PLIUS-187: sign-in before scanning, the welcome screen becomes the signed-in home)
**Scope**: the landing screen of a signed-out app, the signed-in home (welcome), the camera explainer, the camera
denied screen, the system photo picker and "Open settings", on Android and iOS, up to the guided camera
([camera.md](camera.md)).

## Summary
A person who just installed Pliuškis lands on the landing screen: what the app does, "Sign in with Apple", "Sign in
with Google" and the Terms and Privacy Policy (see [sign-in.md](sign-in.md)). Nothing else is reachable before
sign-in: not the camera, the photo picker, the explainer, the denied screen or a scan. After the first sign-in the app
goes straight on to scanning. Before the system camera prompt, an explainer says why the camera is needed. If camera
access is refused, a denied screen offers the gallery and the way to turn the camera on in the phone's settings. Both
apps show the same screens, words and order (Figma file `nOjjAlAbCtdCXmheQkupqc`: landing `62-2`, sign-in failed
`62-31`, welcome `10-2`, explainer `10-3`, denied `10-4`).

The flow is plain navigation over each platform's permission API. It has no shared ViewModel: the only shared state is
the session (`SessionViewModel`), which picks the landing screen for `SignedOut` and the signed-in home for
`SignedIn`.

### How it works
1. **Start.** `SignedOut` shows the landing screen; `SignedIn` (a relaunch with a stored session) shows the signed-in
   home: the welcome screen with "Scan a plant" and the account menu ("My devices", "Settings", "Share usage data", "Sign out", "Delete account"). On Android "Settings" opens
   `SettingsScreen` (`feature/signin`, `SETTINGS_ROUTE`), pushed over the home or the device list; system Back and the
   top bar "Back" return to the screen it was opened from. On iOS "Settings" pushes `SettingsScreen` (`SettingsDestination`
   in `WelcomeFlow` and `LiveDeviceList`); the back button or swipe returns to the home or the device list.
   The home also shows "My plants", below the privacy line, when there is something to list (see
   [my-plants.md](my-plants.md)).
   Android: `startDestinationFor` in `PliuskisAppState.kt` returns `LANDING_ROUTE` or `WELCOME_ROUTE`, and
   `showScreenFor` resets the back stack on every session change, so signing out from any screen leaves only the
   landing screen. iOS: `LiveSession` shows `LiveLanding` or `WelcomeFlow` (a `NavigationStack`).
2. **First sign-in.** When the session becomes `SignedIn` from the landing screen, the home opens with the scan start
   on top: the camera with camera access, otherwise the explainer. Back returns to the home, never to the landing
   screen.
3. **Scan a plant.** The app checks camera access at each tap, so a change in settings counts at once. With access,
   it goes straight to the camera, with no photos; otherwise to the explainer. The system prompt is never shown first.
4. **Allow camera.** The explainer asks the system (Android `RequestPermission(CAMERA)`; iOS
   `AVCaptureDevice.requestAccess(for: .video)`). Granted: the camera. Refused, or the system no longer
   asks (Android "don't ask again", iOS denied or restricted): the denied screen, which replaces the explainer.
5. **Choose from gallery** (explainer and denied screen). The system photo picker, images only, no permission
   (Android `PickVisualMedia(ImageOnly)`; iOS `photosPicker(matching: .images)`). A chosen photo opens the camera with
   that photo as photo 1 (without camera access, in its camera-unavailable state); a cancelled pick changes nothing.
6. **Open settings** (denied screen). The app's own settings page: Android
   `ACTION_APPLICATION_DETAILS_SETTINGS` with `package:<applicationId>`; iOS `UIApplication.openSettingsURLString`.
7. **Back.** From the explainer, the denied screen or the camera, Back returns to the home (iOS: the back swipe or
   "Close camera"), and the camera's photos are dropped. Back on the landing screen or the home closes the app
   (Android).

```mermaid
flowchart LR
    L[Landing] -- "Sign in, no camera access" --> E[Camera explainer]
    L -- "Sign in, camera access" --> S[Camera]
    H[Home] -- "Scan a plant, no access" --> E
    H -- "Scan a plant, access" --> S
    H -- "Sign out" --> L
    E -- "Allow camera, granted" --> S
    E -- "Allow camera, refused" --> D[Camera denied]
    E -- "Choose from gallery" --> S
    D -- "Choose from gallery" --> S
    D -- "Open settings" --> OS[App settings]
    E -- Back --> H
    S -- Back --> H
```

## Key files
- Android: `feature/welcome` (`WelcomeScreen`, `CameraExplainerScreen`, `CameraDeniedScreen`, `CameraAccess.kt` with
  `hasCameraPermission`, `appSettingsIntent`, `openAppSettings`; `navigation/WelcomeNavigation.kt` with
  `welcomeScreens`, `navigateToCameraExplainer` and `WELCOME_ROUTE`; the camera permission in its
  `AndroidManifest.xml`), `feature/signin` (`LandingScreen`, `LANDING_ROUTE`, `AccountMenu`, `SettingsScreen`, `SETTINGS_ROUTE`,
  `settingsScreen`, `navigateToSettings`),
  `app/.../navigation/PliuskisNavHost.kt` (wiring to `cameraScreen` of `feature/camera`, see [camera.md](camera.md),
  and `startScan` for the first sign-in), `app/.../ui/PliuskisApp.kt` (the home's account menu),
  `app/.../ui/PliuskisAppState.kt` (`startDestinationFor`), icons
  `Camera`, `CameraOff`, `Gallery`, `Lock` in `core/designsystem/.../icon/`
- iOS: `iosApp/iosApp/WelcomeFlow.swift` (`WelcomeFlow` with `account` and `startsScanning`, `WelcomeRoute`,
  `CameraAccess`, `CameraAccessRule`, `AppSettings`), `WelcomeScreens.swift` (home, explainer, denied; `PrivacyLine`, the privacy line with its "Privacy Policy" link under "Scan a plant" and in the explainer, opened through `LandingLinks.handle`; identifiers `welcome.privacy`, `cameraExplainer.privacy`),
  `LandingScreen.swift`, `CameraScreen.swift` (the camera,
  see [camera.md](camera.md)), `LiveSession.swift` (`AccountActions.privacy`, the "Settings" item of `AccountMenu`, identifier `account.settings`),
  `SettingsScreen.swift` (`SettingsScreen`, `SettingsDestination`) and `SettingsPrivacyModel.swift` (the toggle over the shared `PhotoTrainingSetting`,
  the privacy policy link through `LandingLinks`), `NSCameraUsageDescription` in `project.yml`
- Tests: `Story3PrivacyLineTest` and `Story3PrivacyLineSnapshotTest` (`feature/welcome`), `Story1WelcomeScreensSnapshotTest` and `Story1WelcomeScreensTest`, `Story2WelcomeFlowTest`,
  `Story2AppSettingsIntentTest` (`feature/welcome`); `Story1LandingStartDestinationTest`, `Story1LandingGateTest`,
  `Story1LandingGateCameraGrantedTest` (`app`); `Story3CameraNavigationTest` (`app`, the home to the camera);
  `Story3CameraAccessRuleTests` (`iosAppTests`), `Story3WelcomeUITests`, `Story1LandingUITests`, `Story5PrivacyLineUITests`, `Story6SettingsPrivacyUITests` (`iosAppUITests`), `Story5PrivacyLineLinkTests`, `Story6SettingsPrivacyModelTests` (`iosAppTests`)

## Gotchas & decisions
- **The privacy line (PLIUS-122).** Under "Scan a plant" on the home, and in place of the bullet "We don't keep your
  photos unless you say so" on the explainer, both apps show "We use your photo to name your plant and delete it after
  30 days, unless you choose to share it. Plants you save keep their photo on your phone. Privacy Policy". Android: one `Text` built by `privacyLineWithLink`
  (`core/designsystem`, `PrivacyPolicyLink.kt`, which also holds `PRIVACY_POLICY_URL`) from the strings `privacy_line`
  and `privacy_policy_link` in `feature/welcome`; "Privacy Policy" is a `LinkAnnotation.Url` to
  https://setkus.lt/pliuskis-privacy-policy/, opened by `LocalUriHandler`, and wraps with large text. The explainer
  row "Photos are used only to name your plant" was removed on purpose on both apps: the privacy line says the same
  and more, and the explainer keeps one statement about photos.
- **Same words on both apps.** Android keeps them in `feature/welcome/src/main/res/values/strings.xml`, iOS in
  `WelcomeScreens.swift`. Change both together. The button words follow the Jira acceptance criteria ("Allow camera",
  "Choose from gallery", "Open settings"), not the Figma drafts ("Continue", "Use a photo from your gallery",
  "Pick from gallery"); the owner chose this.
- **Sign-in comes first (PLIUS-185, decision D1).** The landing screen replaced the welcome screen as the signed-out
  start, and the welcome screen became the signed-in home: it kept "Scan a plant", lost "Sign in" and "No account
  needed.", and got the account menu. The device list is reachable from that menu as "My devices" until My plants
  (PLIUS-108) replaces the home.
- **The guided camera replaced the scan entry screen (PLIUS-94).** Android: `welcomeScreens(onOpenCamera,
  onPhotoChosen)` is wired in `PliuskisNavHost` to `navigateToCamera` (`feature/camera`), which opens `CAMERA_ROUTE`
  over the home (`popUpTo(WELCOME_ROUTE)`), with the chosen photo's `Uri` as its optional `photo` argument;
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
  `welcomeCameraGranted` (`UITestScenario`, Debug only) with a `FakeCameraAccess` (the home without an account menu),
  and the `landing*` scenarios for the landing screen and the first sign-in; in `welcomeCameraGranted` the camera
  uses the real camera source (off on the Simulator) and a fake gallery. The photo picker itself runs out of
  process; it is checked by hand on the Simulator and the emulator.
- **The illustration is not drawn yet.** The landing and welcome screens show a plant icon on a soft card where the Figma frame
  has an illustration placeholder.
