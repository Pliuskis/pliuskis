# Privacy: what the apps collect, send, keep and delete
**Last verified**: 2027-01-01 (PLIUS-106: the answers about where a saved plant lives); 2026-12-31 (the privacy line and "Your photos" name the photos of saved plants); 2026-12-30 (PLIUS-106: the saved plants); 2026-12-29 (know_what_happens_to_my_photos_and_data STORY-7 / PLIUS-122)
**Scope**: every kind of personal data the Android and iOS apps handle (photos, sessions, analytics, reports, choices),
where it goes, how long it is kept and what deletes it; the facts the privacy policy and the Play and App Store privacy
answers must state; where the user sees them in the apps.

## Summary
A scan sends 1 to 3 photos to the scan API to name the plant, with AI plant identification services. Photos are
shared to improve identification when the user chooses it: the training switch, or a wrong-plant report that keeps its
photo. A care card is AI-drafted advice with its sources. Photos that cannot be sent at once stay on
the phone for at most 30 days. Photos are not used to train anything unless the user turns "Use my photos to improve
plant identification" on (off on every install) or ticks "Also keep my photo to improve plant matching" on one wrong-plant
report. Analytics is opt-in and carries no photo or personal value. Everything on the phone goes with the account, or
earlier, as the table says.

Everything on the phone is in the app's private storage. Photos, the session, care card copies and the training choice
are excluded from Android backups; the analytics answer and the install client ID are plain SharedPreferences values
that a backup may restore. The user sees the promise in four places, with the same words on both apps:
the privacy line under "Scan a plant" and on the camera explainer, the AI line at the end of each care card, and Settings
> Privacy ("Your photos", "AI in Pliuškis", the training switch, the "Privacy Policy" link; see
[first-launch.md](first-launch.md) and [sign-in.md](sign-in.md)).

### How it works
1. **Scan.** `POST /scan` of the scan API (`rsetkus/pliuskis-backend`) sends the photos (Base64 JPEG or PNG, at most 1 MiB
   each), signed with the signed-in identity's temporary credentials, plus an integrity proof (Play Integrity on Android,
   App Attest on iOS; see [plant-identification.md](plant-identification.md)). When the training choice is on, the request
   also carries `X-Photo-Training: allowed`; when it is off the request has no such header. The apps send no location, name
   or email with a scan.
2. **Offline or unavailable.** A scan that cannot be identified now is kept on the phone with the time it was kept, sent
   later from the same photos, and deleted when its result is opened, when it is older than 30 days, or with the account
   (see [scan-queue.md](scan-queue.md)).
3. **Care card.** `GET /care-cards/{speciesId}` sends only the plant ID, signed like a scan. The answer is kept on the phone
   as a copy and deleted when the stored session is removed (see [care-card.md](care-card.md)).
4. **Wrong-plant report.** `POST /wrong-plant-reports` sends the scan ID, the provider, the suggested plants and the
   correction. The photos go with it only when "Also keep my photo to improve plant matching" is ticked (unticked for every
   new result).
5. **Session.** Google or Apple sign-in through the Cognito user pool; the tokens stay in secure storage (see
   [sign-in.md](sign-in.md)).
6. **Analytics.** Three funnel events go to Firebase Analytics only while the user's answer is "Allow" (see
   [analytics.md](analytics.md)).

## What the apps hold
| Data | Where it goes | How long it is kept | What deletes it |
|---|---|---|---|
| Scan photos sent (1 to 3 per scan, the photos the user took or picked) | Over HTTPS to the scan API in `rsetkus/pliuskis-backend`, which sends them to the plant identification services (Pl@ntNet and Plant.id, the answer's `provider`). Not written to the phone by a scan that gets an answer at once. | On the phone: not kept. In the backend: 30 days (backend-owned). | Backend deletion after 30 days and with the account (backend-owned). The app deletes nothing there. |
| Kept scans on the phone (photos, the time they were kept, and once sent, the result) | Only the phone: a file per scan, `kept-scans` under `noBackupFilesDir` (Android) or Application Support, excluded from backup (iOS). Sent to the scan API like a live scan when the connection is back. | At most 30 days from the time it was kept (`KEPT_SCAN_LIFETIME_MILLIS`), or until its ready result is opened. | Opening the ready result; the 30-day expiry before every send, before a ready result opens and before the app opens the scan screen for it; "Delete account" once the account is deleted. Sign-out keeps them. |
| Care card copies (advice, sources, safety, the time of the last check) | Only the phone: a file per plant, `care-cards` in the same private folders. The card comes from `GET /care-cards/{speciesId}` of the scan API. | Until the stored session is removed. | Sign-out, "Delete account" or a refused refresh token. |
| Saved plants (species, nickname, room, one photo, the answers about where it lives — window, warmth, drainage, pets and children at home —, the created and updated times) | Only the phone: per account, under `noBackupFilesDir` (Android) or Application Support, excluded from backup (iOS). Never sent. See [my-plants.md](my-plants.md). | Until the account is deleted. | "Delete account". Sign-out and a refused refresh token keep them. |
| Session tokens (ID, access and refresh tokens of Cognito) | Cognito's managed login and token endpoints; the apps store them in the Android Keystore-encrypted file `session.bin` in `noBackupFilesDir`, or one Keychain item (this device only). The access token signs scan, care card, report and account-deletion calls. | Until sign-out, "Delete account" or a refresh token Cognito rejects. An offline launch keeps them. | `SignOutUseCase` (revokes the refresh token, then removes them); `DeleteAccountUseCase`. The Cognito user itself is deleted by "Delete account" (`DeleteUser`) or by an admin on an email request. |
| App Attest key (iOS only) | The key ID and its attested flag in one Keychain item; Apple's App Attest service, and the scan API's `/scan/attest` with the attestation. Android keeps no key; Play Integrity tokens are used once and not stored. | Until the stored session is removed or the backend answers that the app is not genuine; a new key is prepared at the next sign-in (`AppAttestWarmUp`). | Sign-out, "Delete account" or a refused refresh token (`KeyDroppingTokenStore`); a not-genuine answer of the scan API. |
| Analytics events (`scan_started`, `scan_result_shown`, `scan_result_confirmed`, with `photo_count` or a confidence band) | Firebase Analytics (Google), only while the answer is "Allow". Never a photo, name, email, user ID, scan ID, species or location. | On the phone: not kept (events sent while the answer is not "Allow" are dropped). In Firebase: the retention the owner sets in Google Analytics. | Sign-out and "Delete account" call Firebase's `resetAnalyticsData`; the user can turn collection off at any time with "Share usage data" in the account menu. |
| The analytics answer (`UNKNOWN`, `GRANTED`, `DENIED`) | Only the phone: SharedPreferences (Android) or UserDefaults (iOS). | Until the app's data is cleared; it survives sign-out. | Removing the app or clearing its data; changed in the account menu. |
| Wrong-plant report without photos (`keepPhotos` false) | The scan API: scan ID, provider, the plants shown, the correction. No photo. | In the backend, one report per identity and scan (backend-owned retention). | Backend deletion with the account (backend-owned). Nothing is kept on the phone. |
| Wrong-plant report with photos (`keepPhotos` true) | The same, plus the scan's 1 to 3 photos, kept by the backend to improve plant matching. This is a user's choice for that report only. | In the backend (backend-owned retention); a later report for the same scan replaces the earlier. | Backend deletion with the account (backend-owned). Nothing is kept on the phone. |
| The photo training choice (`X-Photo-Training`) | Only the phone: SharedPreferences (Android; excluded from backup) or UserDefaults (iOS). Its value goes to the scan API as the header `X-Photo-Training: allowed` on each scan, only when on. | Until the stored session is removed. | Sign-out, "Delete account" or a refused refresh token set it back to off; the user can turn it off in Settings > Privacy. |

The app also keeps a per-install client ID for the device connection (UserDefaults or SharedPreferences, a random
value, no personal data) and, after sign-in, connects to AWS IoT as the signed-in identity (see
[device-discovery.md](device-discovery.md)); the device messages hold no photo.

## Privacy policy and store labels
The policy at https://setkus.lt/pliuskis-privacy-policy/, the Play Console Data safety form and the App Store Connect App
Privacy answers are the owner's, outside this repository (see [sign-in.md](sign-in.md#privacy-policy-and-account-deletion-pages)).
They must match this page for the same release, and must say:

- **Photos are collected for plant identification.** The user's photos (1 to 3 per scan) are sent to name the plant. They
  are linked to the user's account (the request is signed with the account's identity). They are not used for advertising
  or tracking.
- **AI is used.** AI plant identification services name the plant from the photos, and AI helps draft the care advice;
  each care card lists its sources. No text of the app is a vet, medical or poison control service.
- **Uploaded scan photos are deleted after 30 days.** This deletion is done by the backend. Scan photos waiting on the
  phone are deleted after 30 days or with the account by the app.
- **No training unless the user turns it on.** Photos are never used to train anything, unless the user turns on "Use my
  photos to improve plant identification" (off by default, off again after sign-out) or ticks "Also keep my photo to
  improve plant matching" on one wrong-plant report.
- **Analytics is opt-in.** Firebase Analytics collects three funnel events only after the user allows it, without photos,
  personal values or advertising identifiers (`ad_storage`, `ad_user_data` and `ad_personalization` are denied; the
  Android `AD_ID` permission is removed; the iOS app links no AdSupport).
- **Other data.** The account's email and sign-in provider (Cognito, Google or Apple), the temporary identity credentials,
  the device connection to AWS IoT, and deleting the account (in the app, or by email request; the Apple revoke for Apple
  users).

Backend-owned items, in `rsetkus/pliuskis-backend` and not in this repository: the 30-day deletion of uploaded scan
photos, the deletion of the account's photos and reports with the account, reading `X-Photo-Training` and never training
without it, the retention of wrong-plant reports and their photos, and the AI services' handling of the photos. The owner
confirms each there before the policy and the labels say it.

## Key files
- `core/domain/.../core/scan/`: `KeptScanExpiry.kt` (`KEPT_SCAN_LIFETIME_MILLIS`, `isExpired`), `KeptScanSender.kt`,
  `PhotoTrainingChoice.kt`; `core/domain/.../core/auth/DeleteAccountUseCase.kt`
- `core/data/.../data/scan/ScanApiRepository.kt` (the header), `core/data/.../data/privacy/`
  (`PhotoTrainingResettingTokenStore` and the platform choices), `core/data/.../data/carecard/CopyClearingTokenStore.kt`,
  `core/data/.../data/analytics/`
- `core/designsystem/.../component/PrivacyPolicyLink.kt` (`PRIVACY_POLICY_URL`), `feature/signin` `SettingsScreen.kt`,
  `feature/welcome` and `feature/scan` strings (`privacy_line`, `care_card_ai_line`)
- iOS: `iosApp/iosApp/SettingsScreen.swift`, `SettingsPrivacyModel.swift`, `WelcomeScreens.swift` (`PrivacyLine`),
  `shared/.../PhotoTrainingEntryPoint.kt`
- Android backup rules: `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml`
- Related docs: [sign-in.md](sign-in.md), [scan-queue.md](scan-queue.md), [care-card.md](care-card.md),
  [analytics.md](analytics.md), [plant-identification.md](plant-identification.md), [first-launch.md](first-launch.md)

## Gotchas & decisions
- **Say that saved plants keep their photo.** The 30 days are for scan photos; the photo of a saved plant stays on the
  phone until "Delete account", so the privacy line and "Your photos" say so.
- **Say "share", not "only".** The privacy line and "Your photos" never say photos are used "only" to name the plant: with
  the training switch on, or a wrong-plant report that keeps its photo, they are also used to improve identification.
- **The choice is a header, not a signed value.** `X-Photo-Training` is outside the SigV4 `SignedHeaders`, like
  `If-None-Match`. It has no effect until the backend reads it; until then the backend trains nothing, so the promise
  holds either way.
- **A change to what the apps send is a change here.** A new request field, event, stored file or SDK needs a row in the
  table, and the policy and both stores' answers updated for the same release.
- **Kept scans survive sign-out, care card copies do not.** Kept scans are the user's own queued photos and expire after
  30 days; copies and the training choice follow the stored session.
- **The wording is reviewed for claims.** No user-facing text may claim to diagnose, treat or cure, or replace a vet, a
  doctor or poison control. Check new texts against that before a release.
