# My plants
**Last verified**: 2027-01-01
**Scope**: the plants a signed-in owner saves, stored on the phone by the shared modules of both apps, and the
screens of both apps that save and list them and ask where a plant lives.

## Summary
A saved plant keeps its species, nickname, room, photo, the answers about where it lives, and the created and updated
times. It is stored on the phone,
needs no connection and belongs to the account that was signed in when it was saved. Only that account sees it.

### How it works
1. `SavePlantUseCase(NewPlant)` reads the account ID (the ID token's `sub` claim) from the `TokenStore`, trims the
   nickname and room (blank means none), takes the time from `ScanClock` and calls `PlantRepository.add`. With no
   readable `sub` it returns a failure and writes nothing. Just before writing it reads the account again, and fails if
   that account is no longer signed in.
2. `ObservePlantsUseCase` follows the session: it lists the current account's plants, newest first (by created time,
   then ID), and lists them again after each save. With no readable account the list is empty.
   The list carries no photo bytes and reads no photo file.
3. `ReadPlantPhotoUseCase(plant ID)` reads one plant's photo for the signed-in account. It returns no photo when the
   plant has none, when the file is missing or can't be read, when the plant is another account's and with no session.
4. `FilePlantRepository` keeps one folder per account (the SHA-256 of the account ID) under `plants/`, with
   `<plant ID>.json` (format version 1) and `<plant ID>.jpg` for a plant with a photo. Android: under
   `noBackupFilesDir`; iOS: under Application Support, excluded from backup.
5. `SetPlantPlaceUseCase(PlantPlaceChange)` replaces the answers (`PlantPlace`) of one plant of the signed-in account
   and sets its updated time. An answer that is null was not given.
6. When the session ends, `ObservePlantsUseCase` lists nothing at once. When one account replaces another, it lists
   nothing until the new account's plants are read.
7. `DeleteAccountUseCase` deletes the account's folder after the backend confirmed the deletion, also if the screen
   that started it closes. If that fails, the user is still signed out. Sign-out and a refused session delete no plant.

## Save sheet (Android)
- The care card's "Save to My plants" is pinned under the card and works in every card state. It opens a
  `ModalBottomSheet` (`SavePlantRoute` in `feature/scan`, package `save`).
- `SavePlantViewModel` (shared) holds the nickname (at most 40 characters), the room (at most 30), the "Room name" field
  and the saving and failed flags. Rooms are Living room, Bedroom, Kitchen, Bathroom, Office, then the account's other
  rooms by name. Typed text that matches a room, ignoring case, selects it; text left in "Room name" is saved.
- "Add room" opens the "Room name" field and puts the cursor in it. Adding the room moves the focus back to "Add room";
  without that, Android focuses the nickname again when a physical keyboard is used.
- The photo is the first photo of the current scan. It is never in the UI state or in saved instance state: after process
  recreation the nickname and room come back without it.
- `ScanFlow` keeps the sheet open across recreation; each opening is a new ViewModel (`save-plant-<session>`). While a
  save runs the sheet can't be closed. `save()` does nothing while saving or after success.
- After a save `ScanFlow` closes the sheet and shows "Where it lives" in place of the care card. When the questions
  finish it calls `onPlantSaved(name)`. The app makes the back stack home, My plants and shows
  "<name> saved to My plants".
- `ScanDebugActivity` saves into its own in-memory `DebugPlants` and `DebugSession`.

## Save sheet (iOS)
- `CareCardScreen` pins "Save to My plants" with `safeAreaInset`, in every card state; the report message of a corrected
  plant lies above it. `CareCardRouteScreen` opens `SavePlantSheet`, a sheet as high as its content over
  the shared `SavePlantViewModel`; each opening is a new ViewModel, so closing the sheet forgets what was typed.
- The photo is the `userPhoto` of the current scan's result (`ScanState.firstPhoto`).
- `interactiveDismissDisabled` keeps the sheet open while a save runs. VoiceOver announces a failed save.
- After a save the sheet closes, then `PlantPlaceScreen` ("Where it lives") opens as a full-screen cover.
  `onPlantSaved(name)` is called from the cover's `onDismiss`: the navigation path must not change while it closes.
  `WelcomeFlow` then replaces its path with My plants. For a ready scan `LiveSession` closes the cover and passes a
  `SavedPlant` to the home's `WelcomeFlow`, which opens My plants.
- UI test scenarios and the Debug `-scanLive` entry save into `ScriptedPlants` (`shared` iosMain, in memory), never into
  the account's plants. The launch arguments `-savePlantScript` and `-plantPlaceScript` (`slow`, `failing`) and
  `-myPlantsScript` (`some`, `slow`, `failing`) pick what it does.

## Where it lives (both apps)
- Four questions follow every save: the nearest window and the distance to it, the warmth of the room and a heater
  nearby, the pot's drainage hole, and the pets and children at home. Each question has pictures.
- `PlantPlaceViewModel` (shared) holds the question, the answers and the saving, failed and finished flags. "Skip" and
  "Next" go to the next question; "Skip" clears the answers of the question it leaves. "Next" without an answer is the
  same as "Skip". Back shows the question before with its answers.
- The answers are stored once, after the last question, and only if there is one. If that fails, the screen says so:
  "Make my plan" tries again, "Skip" leaves without the answers. Closing the first question keeps the
  answers already given with "Next" and always leaves.
- The heater switch counts as "no" only when the warmth is answered.
- The pets and children are filled in from the account's most recently updated plant that has them.
- Android keeps the question and the answers in saved instance state (`PlantPlaceDraft`), also across process recreation.
- The same path data draws the pictures on both apps: `PlacePictures` (Android) and the template SVGs in
  `Assets.xcassets/Place` (iOS).

## My plants screen (Android)
- The signed-in home shows "My plants" below "Scan a plant" when the account has a plant, or when the plants can't be
  read.
- `MyPlantsViewModel` (shared) gives `Loading`, `Content` (name and second line, newest first) or `Error`;
  `retry()` reads again. The name is the nickname, else the common name, else the Latin name. The second line is the
  common or Latin name under a nickname, else the Latin name when there is a common name.
- The screen shows the heading, the count and a grid: two columns on a phone, one with large text. A card is one
  TalkBack item and does nothing on tap. Back returns to the home. "Scan a plant" floats at the bottom right in every
  state and starts a scan with the camera rule of the home; the "saved" message shows above it.
- A card's photo is read and decoded only while the card is composed (`ViewModel.photo`, `decodePlantPhoto`), off the
  main thread, to about the frame's size. No photo, or one that can't be decoded, shows the plant icon.

## My plants screen (iOS)
- The home button is below the privacy line, as on Android.
- `MyPlantsScreen` is the route `WelcomeRoute.myPlants` of `WelcomeFlow`, over the same `MyPlantsViewModel` as the home
  button (`MyPlantsHome.showsButton`), and follows the same rules as on Android. Signing out removes the whole flow.
- Cards sit in an adaptive `LazyVGrid`. `PlantPhoto` decodes a photo off the main thread to a thumbnail when its card
  appears.
- "<name> saved to My plants" shows for about 5 seconds above "Scan a plant" and is announced to VoiceOver.

## Key files
- `core/domain` `core/plants/`: `Plant`, `NewPlant`, `PlantRepository`, `SavePlantUseCase`, `ObservePlantsUseCase`,
  `ReadPlantPhotoUseCase`, `PlantPlace`, `SetPlantPlaceUseCase` (bound in `coreModule`)
- `core/data` `data/plants/`: `FilePlantRepository`, `PlantJson` (commonMain), `JavaPlantFolder` (androidMain),
  `FoundationPlantFolder` (iosMain); bound in `androidDataModule` and `iosDataModule`
- `core/presentation` `presentation/plants/`: `MyPlantsViewModel`, `MyPlantsState`, `SavePlantViewModel`,
  `SavePlantState`, `SavePlantDraft`, `PlantPlaceViewModel`, `PlantPlaceState`, `PlantPlaceDraft`
- `feature/scan` `scan/save/`: `SavePlantRoute`, `SavePlantSheetContent`, `RoomChips`; `scan/place/`:
  `PlantPlaceRoute`, `PlantPlaceScreen`, `PlacePictures`
- `feature/plants`: `MyPlantsScreen`, `PlantCard`, `decodePlantPhoto`, `hasPlantsToShow`, `navigation/`
  (`MY_PLANTS_ROUTE`), `plantsModule`; the home button is `openMyPlants` of `welcomeScreens`
- `iosApp/iosApp/`: `SavePlantSheet`, `PlantPlaceScreen`, `PlaceOptions`, `MyPlantsScreen`, `PlantPhoto`; `shared`
  iosMain: `createSavePlantViewModel`, `createPlantPlaceViewModel`, `createMyPlantsViewModel`, `ScriptedPlants`;
  tests `Plius106*` in `iosAppTests` and `iosAppUITests`
- `core/data` `commonTest/.../data/plants/`: the storage tests and `PlantVersion1Fixture`

## Gotchas & decisions
- **A save and an account deletion exclude each other.** `SavePlantUseCase` checks the account and writes, and
  `DeleteAccountUseCase` deletes the plants and clears the session, each while holding the same lock (`plantWrites`).
  A save therefore either finishes before the deletion, which removes its plant, or starts its check after the session is
  gone and fails.
- **Files, not SQLite.** SQLDelight's iOS driver links the system SQLite, which a static framework can't bring along:
  the app would need `-lsqlite3` in its own linker settings.
- **The JSON file is the commit point.** The photo is written first and both writes are atomic, so a listed plant is
  complete. An app that dies in between leaves a photo no plant points to; account deletion removes it with the folder.
- **Format changes** need a new version number and a migration that still reads `PlantVersion1Fixture`. A plant with
  an unknown version or a broken file is left out of the list; the others are still listed. A new optional field needs no
  new version: `place` is such a field, a file without it reads as a plant with no answers, and an answer this version
  doesn't know reads as not given.
- **A photo that is missing or can't be read** leaves the plant in the list without a photo.
- **Photos are read one at a time.** A photo is up to 1 MiB, so `Plant` doesn't carry it: a list of 100 plants would
  hold about 100 MiB. Screens ask for the photos they show.
- **Plants are never deleted at the end of a session.** The token store's `clear()` can't tell sign-out, a refused
  token and account deletion apart, so the deletion lives in `DeleteAccountUseCase`.
