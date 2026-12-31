# Sign-in and session
**Last verified**: 2026-12-30 (PLIUS-106: the iOS delete dialog names the saved plants); 2026-12-29 (know_what_happens_to_my_photos_and_data STORY-7 / PLIUS-122, the link to privacy.md; STORY-6 / PLIUS-122, the iOS Settings item and screen; STORY-4 / PLIUS-122, the Android Settings item and screen; merge of master: account deletion deletes the saved plants and the kept scans); 2026-12-28 (know_what_happens_to_my_photos_and_data STORY-1 / PLIUS-122, account deletion deletes the kept scans); 2026-12-23 (save_my_plant STORY-3: the Android delete dialog names the saved plants;
2026-12-22 save_my_plant STORY-1 / PLIUS-105: account deletion deletes the saved plants;
2026-12-05: kmp_cognito_login STORY-1 / PLIUS-34, app part; STORY-5 / PLIUS-42, the Apple
revoke of account deletion; STORY-6 / PLIUS-43, the public pages; STORY-2 / PLIUS-35, the MQTT connection over the
signed-in identity; see_what_my_plant_is_and_confirm_it STORY-6 / PLIUS-92, the scan API keys); 2026-12-05
(first_launch_scan / PLIUS-93); 2026-12-06 (sign_in_before_scanning STORY-1 / PLIUS-187: the landing screen,
sign-in before scanning, the signed-in home); 2026-12-07 (one black sign-in button design and the same brand icons on both apps);
2026-12-08 (only_the_real_app_can_scan_plants STORY-4 / PLIUS-189: the `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` key);
2026-12-13 (ios_app_attest_with_each_scan STORY-3 / PLIUS-190: iOS App Attest needs no key); 2026-12-19
(care_card_app_logic STORY-2 / PLIUS-101: the end of the session deletes the kept care cards)
**Scope**: the landing screen (sign-in), the session kept across launches, sign-out and "Delete account", on Android
and iOS; the public privacy policy and account-deletion pages.

## Summary
A signed-out app opens on the landing screen (Figma `nOjjAlAbCtdCXmheQkupqc`, nodes `62-2` and `62-31`): what the app
does, "Sign in with Apple", "Sign in with Google" and the Terms and Privacy Policy. Nobody scans, picks a photo or
opens the camera before signing in (see [first-launch.md](first-launch.md)). The user signs in with Google or Apple
through the Cognito user pool's managed login, in the system browser (a Custom Tab on Android, an
`ASWebAuthenticationSession` on iOS). Debug builds sign in to the dev stack, Release builds to the prod stack. The
tokens stay in secure storage, so the next launch skips the landing screen. The signed-in home (the welcome screen
with "Scan a plant") and the device list have an account menu with "Settings", "Share usage data", "Sign out" and "Delete account"; the home's menu
also has "My devices" (above "Settings"). On Android "Settings" opens `SettingsScreen` (`feature/signin`, route
`SETTINGS_ROUTE`): the section "Privacy" with "Your photos", "AI in Pliuškis", the switch "Use my photos to improve plant
identification" (the shared `PhotoTrainingChoice`, off on a new install and after sign-out) and the "Privacy Policy" link.
On iOS "Settings" pushes `SettingsScreen` (`iosApp/iosApp/SettingsScreen.swift`) with the same four items; its toggle is
bound by `SettingsPrivacyModel` (`SettingsPrivacyModel.swift`) to the shared `PhotoTrainingSetting`
(`createPhotoTrainingChoice()` in `shared`), and the link opens the policy through `LandingLinks`. The UI test scenario
`signedInConsentDenied` runs it over `createInMemoryPhotoTrainingChoice(initial:)` and shows the stored value as
`uiTestScenario.photoTraining`.

The flow is shared Kotlin. `core/domain` has the use cases over two ports: `Authenticator` (Cognito) and
`TokenStore` (secure storage). `core/presentation` has `SignInViewModel` and `SessionViewModel`. `core/data` holds
`CognitoAuthenticator`, plain HTTPS to the managed login and the user pool API (Ktor, no AWS SDK), plus the platform
browser and storage. Each app only draws the states: Compose in `feature/signin`, SwiftUI in `iosApp`.

The Cognito user pool, its app client and the identity providers are set up in the private repository
`rsetkus/pliuskis-backend` (Terraform, two stacks: dev and prod). This repository holds no infrastructure code and no
real pool ID. Release builds of both apps connect MQTT to AWS IoT with the signed-in identity's temporary
credentials (see [device-discovery.md](device-discovery.md#the-release-connection-aws-iot-over-cognito)); Debug builds
sign in too but use the LAN broker.

### How it works
1. **Launch.** The app creates one `SessionViewModel`: on Android in `PliuskisApp` (the activity owns it), on iOS in
   `LiveSession` (the root view owns it). Its `state` starts as `Checking`. `RestoreSessionUseCase` reads the stored
   tokens. With none, the state is `SignedOut`. Otherwise Cognito refreshes the stored refresh token and the new
   tokens are stored. If Cognito rejects the refresh token (`invalid_grant`, an expired or revoked token), the stored
   session is removed and the state is `SignedOut`. Any other failure, for example no network, keeps the session, so
   an offline launch stays signed in. After the check, `ObserveSessionUseCase` follows the stored session:
   `SignedIn` while tokens are stored.
2. **Screens.** `Checking` shows progress only. `SignedOut` shows the landing screen; `SignedIn` shows the signed-in
   home. On Android, `startDestinationFor` picks the route (`LANDING_ROUTE` or `WELCOME_ROUTE`) and
   `PliuskisAppState.showScreenFor` makes it the only entry of the back stack. So Back on the landing screen closes
   the app, and signing out from any screen (the camera too) leaves only the landing screen: the destroyed back stack
   entries clear their ViewModels. On iOS, `LiveSession` swaps `LiveLanding` and the signed-in `WelcomeFlow`; the
   released screens' `IosViewModelStoreOwner`s clear their ViewModels. "My devices" in the home's account menu opens
   the device list (Android: pushed over the home; iOS: a full-screen cover with "Done").
3. **First sign-in goes on to scanning.** When the session moves from `SignedOut` to `SignedIn` while the app runs,
   the app shows the home and opens the scan start on top, with the camera rule of "Scan a plant": the camera with
   camera access, otherwise the camera explainer. Back returns to the home. Android: `showScreenFor(session,
   onSignedIn)` calls `startScan(cameraGranted)` (`PliuskisNavHost.kt`) after it reset the back stack. iOS:
   `SessionStart.startsScanning` in `LiveSession` sees the change, and `WelcomeFlow(startsScanning:)` starts with the
   scan route in its path. A launch with a stored session shows the home only.
4. **Sign-in.** `SignInViewModel.signIn(provider)` moves to `SigningIn(provider)` and calls `SignInUseCase` once. A
   second choice while `SigningIn` is ignored, and both buttons are disabled. `CognitoAuthenticator.signIn` makes a
   PKCE pair and an OAuth `state`. It opens `https://<domain>/oauth2/authorize` with `identity_provider=Google` or
   `SignInWithApple`, and the scopes `openid email aws.cognito.signin.user.admin`. The browser returns the redirect
   URI with a code. The code is exchanged at `/oauth2/token` (with `code_verifier`) for ID, access and refresh
   tokens, which are stored. The stored session then moves `SessionViewModel` to `SignedIn`.
   - A closed browser or Apple sheet is `SignInCancelledException`: back to `SignedOut`, no message.
   - A request that can't reach Cognito is `AuthNetworkException`: `Error(NETWORK)`.
   - Anything else is `Error(FAILED)`.
   - Both `Error` reasons show one banner in place of the "Free to start" line: "Couldn't sign in. Check your
     connection and try again." Both buttons stay enabled, and either starts a new sign-in.
5. **Terms and Privacy Policy.** The landing screen's last line, "By continuing you agree to the Terms and the Privacy
   Policy.", links "Terms" to https://setkus.lt/pliuskis-terms/ and "Privacy Policy" to
   https://setkus.lt/pliuskis-privacy-policy/, opened in the phone's browser. Android: `LinkAnnotation.Url` ranges,
   opened through `LocalUriHandler`. iOS: links in an `AttributedString`, routed through `LandingLinks`.
6. **Sign-out.** "Sign out" in the account menu calls `SessionViewModel.signOut()`. `SignOutUseCase` revokes the
   refresh token at `/oauth2/revoke` once, then removes the stored session, even when the revoke failed. The state
   becomes `SignedOut`. Whenever the stored session is removed, the kept care cards are deleted too (see
   [care-card.md](care-card.md)).
7. **Delete account.** "Delete account" shows a confirmation (`AccountDeletionState.Confirming`) that says
   that the saved plants are deleted too. Cancel calls
   nothing. Delete calls `DeleteAccountUseCase`: Cognito `DeleteUser` on `cognito-idp.<region>.amazonaws.com` with
   the stored access token, then the account's saved plants and the stored session are removed (see
   [My plants](my-plants.md)), every kept scan on the phone is deleted (waiting and ready, see
   [scan-queue.md](scan-queue.md)) and the app shows the landing screen. The plants are removed before the session, under
   the same lock as a plant save, so no save can leave a plant behind. If `DeleteUser` fails, nothing is removed, the
   user stays signed in, the kept scans stay and the state is `DeleteFailed` ("Try again" or "Cancel").
8. **Apple revoke (Apple users only).** App Store guideline 5.1.1(v) needs an Apple user's Apple tokens revoked too.
   `DeleteAccountUseCase` reads the provider from the stored ID token's `identities` claim (`signInProvider()`,
   `providerName` `SignInWithApple`). For an Apple user it first asks the `AppleAuthorization` port for a fresh Apple
   authorization code (the user confirms with Apple again), then sends it to the `AppleTokenRevoker` port, and calls
   `DeleteUser` only after the revoke succeeded. Google users, and an ID token whose provider can't be read, go
   straight to `DeleteUser`.
   - With Cognito federation the app never sees Apple's tokens, and Apple's revoke call needs a client secret signed
     with the Sign in with Apple private key, which never ships in an app. So `LambdaAppleTokenRevoker` posts
     `{"authorizationCode", "client"}` to `<APPLE_REVOKE_API_URL>/apple/revoke` with the Cognito access token as
     `Authorization: Bearer`. The endpoint is a Go Lambda behind an API Gateway JWT authorizer in
     `rsetkus/pliuskis-backend` (each stack accepts only its own user pool's access tokens). It exchanges the code
     at `https://appleid.apple.com/auth/token` with the client the app names and revokes the token at
     `/auth/revoke`; a 2xx answer means Apple revoked it.
   - iOS (`NativeAppleAuthorization`): the native Sign in with Apple sheet (`ASAuthorizationController`, no scopes),
     whose code belongs to the App ID (`client` `app_id`). It needs the Sign in with Apple entitlement
     (`iosApp/iosApp/iosApp.entitlements`, from `project.yml`).
   - Android (`AppleWebAuthorization`): Apple's authorize page in the Custom Tab with the stack's Services ID
     (`client` `services_id`), `response_mode=form_post` and an OAuth `state`. Apple posts the code to the API's
     `/apple/return`, which redirects the browser to `<redirect URI scheme>://apple-revoke?code=...&state=...`;
     `SignInRedirectActivity` receives it, as for sign-in.
   - Closing the Apple sheet or the tab is `SignInCancelledException`: nothing else is called, and the deletion
     state goes back to `Idle` with no error. A failed revoke (or no configured API) is `DeleteFailed`, and the
     account is kept.

```mermaid
stateDiagram-v2
    [*] --> Checking
    Checking --> SignedOut: no session / refresh rejected
    Checking --> SignedIn: refreshed / offline
    SignedOut --> SignedIn: sign-in stored tokens
    SignedIn --> SignedOut: sign-out / account deleted
```

**Configuration.** Eleven keys, real values only in gitignored files (`secrets.properties`, `Secrets.xcconfig`) and,
for the iOS and Android releases, in the GitHub environment `release`:

| Key | Read by | Android Debug | Android Release | iOS |
|---|---|---|---|---|
| `COGNITO_USER_POOL_ID`, `COGNITO_APP_CLIENT_ID`, `COGNITO_LOGIN_DOMAIN`, `COGNITO_REDIRECT_URI` | sign-in | `DEBUG_COGNITO_*` (dev stack) | `COGNITO_*` (prod stack) | `COGNITO_*[config=Debug]` (dev), `[config=Release]` (prod), into Info.plist `Cognito*` |
| `COGNITO_IDENTITY_POOL_ID`, `AWS_REGION`, `AMAZON_IOT_ENDPOINT` | the Release MQTT connection over Cognito; the identity pool and region also sign the plant scan (both builds) | `DEBUG_COGNITO_IDENTITY_POOL_ID`, `DEBUG_AWS_REGION` (dev stack, scan only: Debug MQTT stays on the LAN broker) | `COGNITO_*`, `AWS_REGION`, `AMAZON_IOT_ENDPOINT` | `[config=Debug]` (dev; Debug MQTT reads them only with `-awsIotCheck YES`), `[config=Release]`, into Info.plist `CognitoIdentityPoolId`, `AwsRegion`, `AmazonIotEndpoint` |
| `SCAN_API_URL` (the stack's `scan_api_url` output) | the plant scan API, signed with the signed-in identity's credentials from the identity pool | `DEBUG_SCAN_API_URL` (dev stack) | `SCAN_API_URL` (prod stack) | `SCAN_API_URL[config=Debug]`, `[config=Release]` (`//` written `/$()/`), into Info.plist `ScanApiUrl` |
| `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` (the Google Cloud project number linked to the app in Play Console) | the Android Play Integrity proof of each plant scan | `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` (the same project) | `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` | none: App Attest needs only the entitlement `com.apple.developer.devicecheck.appattest-environment` (`iosApp/project.yml`), no key |
| `APPLE_REVOKE_API_URL`, `APPLE_SERVICES_ID` (the stack's `apple_revoke_api_url`, `apple_services_id` outputs) | the Apple revoke of account deletion | `DEBUG_APPLE_*` (dev stack) | `APPLE_*` (prod stack) | `APPLE_REVOKE_API_URL[config=Debug]`, `[config=Release]`, into Info.plist `AppleRevokeApiUrl`; no Services ID |

`default.secrets.properties` and `Secrets.template.xcconfig` list every key with dummy values. With dummy values the
apps build and show the landing screen, but sign-in fails (the managed login domain doesn't exist), and a plant scan
ends in an error state.

### Privacy policy and account-deletion pages
Both stores need a privacy policy URL, and Google Play also needs a web page where a user can ask for account
deletion without the app. Both are on the owner's website, outside this repository, and the owner maintains them. What the pages and both stores'
privacy answers must say about photos, AI, retention and analytics is listed in [privacy.md](privacy.md):

- Privacy policy, with the section "Data Retention and Deleting Your Account":
  https://setkus.lt/pliuskis-privacy-policy/
- Terms of use: https://setkus.lt/pliuskis-terms/

The Play Console lists the privacy policy URL and the account deletion URL (Data safety > account deletion); App Store
Connect lists the privacy policy URL (App Privacy). For Google Play, the deletion page must show the steps to request
deletion, which data is deleted and which is kept, and for how long. When the app's data use, the account menu or the
deletion flow changes, update the pages for the same release.

**Deleting an account on an email request (admin).** Only for a request sent from the account's email address. In
`rsetkus/pliuskis-backend`, `envs/prod` (`envs/dev` for a test), with `AWS_PROFILE` set and
`terraform init -backend-config=backend.hcl` done:

```bash
POOL_ID=$(terraform output -raw user_pool_id)
IOT_POLICY=$(terraform output -raw iot_policy_name)
REGION=$(terraform output -raw region)
# 1. Every user with the requester's address (Google and Apple give separate users; with Apple's Hide My Email the
#    address is the relay address the user gives).
aws cognito-idp list-users --region "$REGION" --user-pool-id "$POOL_ID" \
  --filter 'email = "<address>"' --query 'Users[].Username'
# 2. For each username: delete it, then check that it is gone (UserNotFoundException).
aws cognito-idp admin-delete-user --region "$REGION" --user-pool-id "$POOL_ID" --username "<username>"
aws cognito-idp admin-get-user --region "$REGION" --user-pool-id "$POOL_ID" --username "<username>"
# 3. If the user's identity was approved: withdraw the approval, check that no policy is left, delete the identity.
aws iot detach-policy --region "$REGION" --policy-name "$IOT_POLICY" --target "<identity ID>"
aws iot list-attached-policies --region "$REGION" --target "<identity ID>"
aws cognito-identity delete-identities --region "$REGION" --identity-ids-to-delete "<identity ID>"
```

The identity pool can't find a user pool user's identity without that user's token, so step 3 needs the identity ID
that was approved for this user (approvals are by hand, at the user's request, so the admin notes the address with
the identity ID). `aws iot list-targets-for-policy --policy-name "$IOT_POLICY"` lists every approved identity. An
identity that was never approved has no access and no personal data, and stays. Then reply to the requester that the
account is deleted. For an Apple user, add that they can remove the app under their Apple ID's "Sign in with Apple"
settings: the admin can't revoke the user's Apple tokens, which needs a fresh authorization code from the user.

## Key files
- Ports and use cases: `core/domain/.../core/auth/` (`Authenticator`, `TokenStore`, `RestoreSessionUseCase`,
  `ObserveSessionUseCase`, `SignInUseCase`, `SignOutUseCase`, `DeleteAccountUseCase`; bound in `coreModule`)
- ViewModels and states: `core/presentation/.../presentation/signin/` (`SignInViewModel`, `SignInState`) and
  `.../presentation/session/` (`SessionViewModel`, `SessionState`, `AccountDeletionState`)
- Cognito client: `core/data/.../data/auth/CognitoAuthenticator.kt` (+ `Pkce.kt`, `SignInSettings.kt`,
  `StoredSessionTokenStore.kt`)
- Android: `core/data/src/androidMain/.../auth/` (`KeystoreSessionStorage`, `CustomTabsAuthorizationBrowser`,
  `SignInBrowserActivity`, `SignInRedirectActivity`; bound in `androidDataModule`),
  `app/.../signin/SignInSettingsModule.kt`, `app/src/main/AndroidManifest.xml` (the two activities), `feature/signin`
  (`LandingScreen`, `AccountMenu`, `AccountDeletionDialog`, `signInModule`, `LANDING_ROUTE`; the words in
  `res/values/strings.xml`), `app/.../ui/PliuskisApp.kt` and `PliuskisAppState.kt`,
  `app/.../navigation/PliuskisNavHost.kt` (`startScan`)
- iOS: `core/data/src/iosMain/.../auth/` (`KeychainSessionStorage`, `WebAuthenticationBrowser`; bound in
  `iosDataModule`), `shared/.../SignInConfiguration.kt` and the factories `createSignInViewModel()`,
  `createSessionViewModel()` in `SharedEntryPoint.kt`, `iosApp/iosApp/` (`LandingScreen.swift` with `LiveLanding`,
  `LandingScreen`, `LandingLinks`, `SignInButton`, `AppleSignInButton` and `GoogleSignInButton`; `LiveSession.swift` with `SessionStart`, `AccountMenu` and
  the delete alerts, shown on the home (`WelcomeScreens.swift`) and in the toolbar of `LiveDeviceList.swift`)
- Apple revoke: `core/domain/.../core/auth/` (`AppleAuthorization`, `AppleTokenRevoker`, `SignInProvider.kt`),
  `core/data/.../data/auth/` (`LambdaAppleTokenRevoker`, `AppleRevokeSettings`, `AppleRevokeClient`,
  `AppleWebAuthorization`; iosMain `NativeAppleAuthorization`), the backend's `modules/apple-revoke/` and `lambda/apple-revoke/`
- Public pages: on the owner's website (setkus.lt), not in this repository
- Tests: `Story1SessionViewModelTest`, `Story1SignInViewModelTest`, `CognitoAuthenticatorTest`,
  `Story1LandingScreenSnapshotTest`, `Story1LandingScreenTest` (`feature/signin`), `Story1LandingStartDestinationTest`,
  `Story1LandingGateTest`, `Story1LandingGateCameraGrantedTest` (`app`), `Story1LandingLinksTests` (`iosAppTests`),
  `Story1LandingUITests` (`iosAppUITests`), `Story1SignInSharedApiTest`, `Story1SignInSwiftTests`,
  `Story5AppleAccountDeletionTest`

## Gotchas & decisions
- **No token in plain storage or logs.** Android encrypts the session with an AES-GCM key in the Android Keystore and
  writes it to `noBackupFilesDir/session.bin`: not SharedPreferences, not in backups. iOS keeps it in one Keychain
  item (`lt.setkus.pliuskis.session`, after first unlock, this device only), not UserDefaults. `AuthTokens.toString`
  is redacted. Ktor has no logging plugin, and no error message carries a token, a code or a URL. A session that can't
  be decrypted or read is removed, and the user signs in again.
- **Managed login over plain HTTPS, not an SDK.** The app client is public (no secret) and uses PKCE and an OAuth
  `state` check. `DeleteUser` needs the `aws.cognito.signin.user.admin` scope, so the app client in pliuskis-backend
  must allow `openid`, `email` and that scope, and token revocation must stay on.
- **Same words on both apps.** Android keeps the landing words in `feature/signin/src/main/res/values/strings.xml`,
  iOS in `LandingScreen.swift`. Change both together. The landing illustration is still a placeholder in Figma; both
  apps draw the same plant icon on a soft card: Android's `PliuskisIcons.Plant` (Material Rounded "Eco"), on iOS the
  `PlantIcon` image set (the same path as an SVG), in the brand row (22) and the illustration (96). The signed-in home draws the brand row and illustration the
  same way, and the iOS app icon is the Android launcher icon (see `docs/design-system.md`).
- **Sign-in buttons.** Both buttons on both apps are one design (`SignInButton.kt` on Android, `SignInButton` in
  `LandingScreen.swift` on iOS): a 52 tall black pill on both app themes (Google's dark theme: fill `#131314`, 1 px stroke
  `#8E918F`, title and Apple logo `#E3E3E3`); the title
  in Google Sans Medium 22 (sp on Android, pt on iOS; Apple's 43 % of the button height), centred; the logo in a slot as
  wide as Apple's logo file at the button's height, at the start, with an empty slot as wide at the end, so both logos
  sit in one column and both titles are centred. The title is one of Apple's and Google's approved texts ("Sign in with
  Apple", "Sign in with Google"). The font is a Medium, Latin-only cut of the OFL-licensed Google Sans
  (`res/font/google_sans_medium.ttf`; `Fonts/GoogleSans-Medium.ttf`, listed in `UIAppFonts`); its licence is in the
  font's name table.
- **Apple button.** Both apps draw a custom button by the [Sign in with Apple
  guidelines](https://developer.apple.com/design/human-interface-guidelines/sign-in-with-apple), not
  `ASAuthorizationAppleIDButton` or SwiftUI's `SignInWithAppleButton` (that one would start the native Apple ID flow):
  Apple sign-in runs through the managed login (`identity_provider=SignInWithApple`), so both providers give Cognito
  users. The logo is Apple's "Left-aligned - Medium" file from Apple Design Resources (`Logo-Sign-in-with-Apple.dmg`),
  never cropped, its height equal to the button's: Android `res/drawable/apple_logo_left_aligned_medium.xml`, iOS the
  `AppleLogo` image set (the same path as an SVG, template, tinted with the title colour). The file draws the glyph 2
  units above its centre (20 of 44), so both apps move it down by that much to centre it like the "G". The artwork is
  licensed under Apple's Developer Artwork License Agreement for Sign in with Apple, which the owner accepted: use it
  only in the app's interface. Never draw an Apple logo of our own.
- **Google button.** The official multi-colour "G" of Google's [Sign in with Google branding
  guidelines](https://developers.google.com/identity/branding-guidelines) (cut from Google's `signin-assets.zip`, never
  redrawn or recoloured), 26 in the logo slot: Android `res/drawable-nodpi/google_g_logo.png`, iOS the `GoogleG` image
  set.
- **Redirect URI.** Android's `SignInRedirectActivity` gets its intent filter scheme from the build type's redirect
  URI (`signInRedirectScheme` manifest placeholder, read in `app/build.gradle.kts` from the secrets files).
  `ASWebAuthenticationSession` takes the scheme from the redirect URI at run time, so iOS registers no URL type. An
  xcconfig value can't contain `//` (comment), so `Secrets.xcconfig` writes it `lt.setkus.pliuskis:/$()/signin`. The
  release workflow does the same.
- **Android browser flow (AppAuth pattern).** `SignInBrowserActivity` (`singleTask`, translucent) opens the Custom Tab
  on its first resume. When it resumes again, it either has the redirect, brought back by `SignInRedirectActivity`
  with `CLEAR_TOP`, or the user closed the tab (cancelled). `PendingAuthorization` is the one waiting sign-in; a new
  sign-in answers an old one as cancelled.
- **Offline launch stays signed in.** Only a rejected refresh token signs the user out at launch; a failed refresh for
  any other reason keeps the stored tokens (the next refresh may succeed).
- **Sign-out closes the release MQTT connection.** The release client connects as the signed-in identity
  (`<identity ID>-<install suffix>`); signing out closes its connection and no attempt is made until someone signs in
  again, then as that account's identity. The Debug build's LAN broker connection is not tied to the identity.
- **Tests use a fake signed-in session.** Android UI tests override `Authenticator` and `TokenStore` in Koin
  (`loadKoinModules`, as in `AppSignInFakes.kt` and `LandingGateFakes.kt`). iOS UI tests use `-uiTestScenario`: the
  `landing*` scenarios show the real landing screen and signed-in home over a fake sign-in (it succeeds, is cancelled
  or fails; `uiTestScenario.signInAttempts` counts the taps, `uiTestScenario.signOut` signs out),
  `signedInStartCameraGranted` starts signed in, `signedInLive` shows the live device list without sign-in, and the
  device and control scenarios skip the session. `initShared` reads the sign-in settings from Info.plist, so a test process without them
  gets an incomplete `SignInSettings`, and sign-in fails with `Error(FAILED)`.
- **XcodeGen and the team ID.** `xcodegen generate` copies `DEVELOPMENT_TEAM` of the local `Secrets.xcconfig` into
  `project.pbxproj`. Generate with the template's empty value (or without the file) so no team ID is committed.
