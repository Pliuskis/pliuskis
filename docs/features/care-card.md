# Care card: ask for a card, keep it, show it offline
**Last verified**: 2026-12-30 (merge of master into PLIUS-192: the care rows and top bar name with the AI line and the pinned "Save to My plants" button; plius_192_read_more_about_caring_for_my_plant PLIUS-192 STORY-2, the Android rows in one grouped card per list, the open text below the row's header, and the top bar name; PLIUS-192 STORY-4, the iOS rows in one grouped card per list, the open text below the row's header, and the bold top bar name after the back button; 2026-12-28 (know_what_happens_to_my_photos_and_data STORY-3 / PLIUS-122, the Android AI line; STORY-5 / PLIUS-122, the iOS AI line; save_my_plant STORY-3 / PLIUS-106, the pinned "Save to My plants" button); 2026-12-25: plius_114_watering_dates STORY-1 / PLIUS-114, the watering dates; PLIUS-39, the Debug fixture cards file renamed to `DebugCareCardRepository.kt`; 2026-12-22: ios_care_card STORY-1 to STORY-3 / PLIUS-103, the iOS screen; 2026-12-19: android_care_card STORY-1 to STORY-3 / PLIUS-169, the Android screen; care_card_app_logic STORY-1 to STORY-4 / PLIUS-101, the shared logic)
**Scope**: the shared Kotlin logic behind a plant's care card on Android and iOS (the request, the copies on the phone,
the states and the safety summary), the Android care card screen and the iOS one. Where a card is opened from:
[plant-identification.md](plant-identification.md).

## Summary
A care card holds the advice for one plant, its sources and what is known about its safety for cats, dogs and children.
The app shows the copy kept on the phone first, asks the backend whether the card changed, and replaces it when it did.
Without a connection the copy stays, with the time of its last check.

### How it works
1. **Open.** `CareCardViewModel` (`core/presentation`) gets a `CareCardTarget` and runs `OpenCareCardUseCase`, which emits
   the kept copy, if there is one, and then the result of the check. Offline it sends nothing and ends with
   `CareCardNetworkException`.
2. **Request.** `CareCardApi` (`core/data`) sends `GET <scan API address>/care-cards/{speciesId}` with the scan API's settings,
   signed with the signed-in identity like `/scan`, without an integrity proof. With a copy it adds
   `If-None-Match: "<version>"`, which is not signed. 200 is a new card, 304 means that the copy is current. An
   `IOException`, an unreachable Cognito or 10 seconds without an answer (`CARE_CARD_TIMEOUT_MILLIS`) is no connection;
   everything else is a failure. The contract is in the README of `rsetkus/pliuskis-backend`, "Care card API".
3. **Copies.** `CopyKeepingCareCardRepository` keeps every opened card through `CareCardCopies`: one file per plant in
   `care-cards` (Android: `noBackupFilesDir`; iOS: Application Support, excluded from backup), named with the SHA-256 of the
   plant ID. A file holds the plant ID, the time of the last check and the backend's answer as it came, so a newer app can
   read fields that an older one did not know. A 304 only changes the time. There is no limit: a card is about 2 to 5 KB.
4. **End of the session.** `CopyClearingTokenStore` wraps the `TokenStore` of both apps: when the stored session is removed
   (sign-out, account deletion, a refused refresh token), it deletes all copies. Kept scans stay.

### States
| `CareCardState` | When |
|---|---|
| `Loading` | no copy, waiting for the answer |
| `Content(card, freshness, checkedAtMillis)` | a card is shown; `card.advice` is `SPECIES`, `GENUS` or `GENERAL` |
| `Error(OFFLINE)`, `Error(FAILED)` | no copy, and no connection or any other failure |

`freshness` is `CHECKING` (the app is asking), `CURRENT` (confirmed now), `OFFLINE` (a copy, no connection) or
`NOT_CHECKED` (a copy, the backend failed). `retry()` checks again from an error, `OFFLINE` and `NOT_CHECKED`; the same
happens by itself when the connection comes back. There is never more than one request at a time.

### What a card means
- An advice field that is null has no sourced advice: the screens show their general guidance there.
- `safety.summary`, first match: `TOXIC` (any of the three is toxic), `UNKNOWN` (cats or dogs unknown), `SAFE_FOR_PETS`
  (children unknown), `SAFE`. The owner's wording for `SAFE_FOR_PETS` is "Safe for cats and dogs. Not known for children,
  keep it out of their reach."
- A safety value that is missing or not understood is `UNKNOWN`. A failure never becomes a general card.

## Android screen (`feature/scan`, package `carecard`)
`ScanFlow` opens it after "Yes, that's it", a tapped option of "Is it one of these?", "Save with basic care" and a plant
chosen in the search. `CareCardRoute` gets the shared `CareCardViewModel` and passes its state to the stateless
`CareCardScreen(target, state, onBack, onRetry, modifier, correction)` with `onSave`; "Try again" calls the ViewModel's
`retry()`.

- **One ViewModel per opening.** The route asks for it with `koinViewModel(key = "care-card-<session>")` and the target as
  the Koin parameter. `ScanFlowNavigation.careCardSession` goes up on every opening, from a result and from the search, and
  is kept with `rememberSaveable`, so recreating the activity keeps the same ViewModel and sends no second request, while
  opening the same plant again after Back sends a new one. A ViewModel of a closed card lives until the scan route goes
  away. `ScanFlow` and `scanGraph` take an optional `careCardViewModel` source (the Debug entry uses it).
- **Order.** Back, names (from the target, so they never change), safety tile, notes (freshness, "Basic care only",
  advice notice), the tiles What it is, Water, Where to put it, How easy it is, the rows, then Sources, then the AI line
  ("Pliuškis uses AI to name plants from your photos and to help draft care advice.", `care_card_ai_line`, the last
  text of a `Content` card, drafted by AI or not). `Loading` and `Error` show no AI line; they show
  the back button, the names and the chip, then the state. A report message ("Thanks, report sent", "Couldn't send the
  report.") lies over the bottom of the card in every state, above the button.
- **Rows.** In `Content`, `CareRowsSection` (`CareCardRows.kt`, over the shared `careRows(card)`) shows the heading "One
  tap deeper" with Humidity, Temperature, Feeding, Repotting, Soil and pot, then "When needed" with Seasons, Symptoms and
  fixes, Propagation, Pruning and size; both headings are accessibility headings. Each heading is a small muted label;
  the rows of a list sit in one rounded card in the tile colour and shape (`surfaceContainerHigh`, `shapes.medium`) with
  an inset divider between rows. A closed row is a button with a bold
  title, the summary line (the first sentence of the sourced text; for symptoms the symptom names joined with ", ") and an
  arrow down, centred beside title and summary. A row without sourced advice says "General guidance" as its summary line.
  A tap opens it in place (arrow up, state "Expanded"): the title and arrow stay on one line, and the full text or the
  symptom/fix pairs follow below at the row's full width, in the larger body size; a row without sourced advice then
  shows the "General guidance" tag and the app's own general tip (`care_card_more_tip_*`; for symptoms three general
  pairs). Rows open and close each on their own, send no request, stay open when the card is replaced and when the
  activity is recreated (`rememberSaveable` of the open row kinds). Wording: `care_card_more_*` in `strings.xml`.
- **Top bar name.** `CareCardScreen` holds the page's `ScrollState` and passes it with `barTitle` to `ScanLayout`; in
  `Content`, once the names heading has scrolled out of view, the bar shows the plant's name next to the back button, and
  removes it when the heading is back in view. Other scan screens pass no `barTitle` and look as before.
- **Save to My plants** is pinned under the scrolling card in every state and opens the save sheet (see
  [my-plants.md](my-plants.md)).
- **Wording** is in `feature/scan/src/main/res/values/strings.xml` (`care_card_*`) and mapped in `SafetyTexts.kt`,
  `CareCardMapping.kt` and `CheckedAtFormatter.kt`: the safety tile has a headline, an action and a detail line
  ("Toxic to cats and dogs" / "Keep it out of their reach."; "Unknown, treat as toxic"; "Safe for cats and dogs";
  "Safe for cats, dogs and children"); a missing Water or Where to put it field shows a general tip with a "General
  guidance" tag; the freshness notes are "You're offline. Last checked: <time>" and "We couldn't check for changes.
  Last checked: <time>" with "Try again"; the errors are "You're offline" and "We couldn't open this care card".
  An error says nothing about safety.
- **Look.** Safety is Clay with a warning icon (toxic, unknown), Leaf with a check (safe) or neutral (safe for pets
  only); words carry the meaning. Tiles merge into one TalkBack item and keep their text nodes. The page is one column
  and scrolls; a change from `CHECKING` to `CURRENT` replaces the content without moving the scroll position.
- **Sources** show titles and publishers as rows that open the link in the browser ("Open source"); the safety source
  comes after the care sources; a link that is not http or https is not tappable.
- **Debug entry.** `ScanDebugActivity` shows fixture cards in every scenario but `live` (see
  [plant-identification.md](plant-identification.md)); the fixtures are in `app/src/debug` only.
- **Tests** (`feature/scan`): Compose UI tests `Story1CareCard*Test` (content, safety, sizes, colour,
  accessibility), `Story2CareCard*Test` (states, freshness, sources, correction message, large text),
  `Story3CareCard*Test` and `Story3OpenCareCardTest` (opening from the scan flow, Back, retry, kept copy, recreation,
  scroll position) and `Story2CareRows*Test` (rows, opening in place, open state, top bar name) in `androidTest`;
  Paparazzi `Story1CareCard*SnapshotTest` and `Story2CareCard*SnapshotTest`; in `app`
  `Story3DebugCareCardEntryTest` (Debug entry). The existing `Story7*` and `Story3*` scan tests wait for the real card.

## iOS screen (`iosApp/iosApp`)
- `CareCardRouteScreen` is what every care card route of `ScanFlow` shows. It owns one `CareCardViewModel` per opening
  through `IosViewModelStoreOwner`: a redraw sends no new request, and going back clears the ViewModel. The ViewModel
  comes from `careCardFactory` in the environment, `createCareCardViewModel` by default.
- `CareCardScreen(target:state:onRetry:)` is stateless; its texts and the source rows come from `CareCardText`. The words
  and the order are the same as on Android.
- The last text of a `Content` card, after Sources, is the AI line (`CareCardText.aiLine`, identifier `careCard.aiLine`); `Loading` and `Error` cards have none.
- A source row with an http or https address is a link that opens through `openURL`; any other row is plain text.
- VoiceOver hears a new freshness note and, through `CorrectionBanner`, the wrong-plant report message
  (`careCardAnnounce` in the environment). Each tile is one accessibility element.
- **Rows.** In `Content`, below "How easy it is" and above Sources, `CareRowSection` shows the heading "One tap deeper"
  (Humidity, Temperature, Feeding, Repotting, Soil and pot) and the heading "When needed" (Seasons, Symptoms and fixes,
  Propagation, Pruning and size), both with the header trait. Each heading is a small muted label; the rows of a list
  sit in one rounded white card (`Flora.card`, the tile radius) with a divider between rows, and a closed row shows its
  bold title, a muted summary line and the arrow, centred beside them. An open row keeps the title and the arrow (pointing
  up) on top and shows its full text, or the tag and tip, below at the row's full width in body size. The rows come from the shared `careRows(card:)`
  (`CareRowsKt.careRows`); titles, general tips (`generalTips`), the three general symptom pairs
  (`generalSymptomPairs`) and "General guidance" are in `CareCardText`. A row (`CareRowView`) is one button element
  (identifier `careCard.row.<kind>`, kind `humidity` to `size`) whose label is the title, then the summary (closed) or
  the open content, and whose value is `collapsed` or `expanded`; the visible title, lines and arrow are hidden from
  VoiceOver under one clear element with the button trait, a tap and the default action, like the tiles. A row without sourced advice shows the "General guidance" tag (the
  look of the tiles' tag) closed and, open, the tag and the general tip. Open rows are `@State` of `CareCardContent`, so they stay open when the
  card content is replaced. Each pair of an open "Symptoms and fixes" row is its own element
  (`careCard.row.symptoms.pair.<i>`, symptom first). The headings have the identifiers
  `careCard.rows.deeper.heading` and `careCard.rows.whenNeeded.heading`.
- **Top bar.** `CareCardScreen` keeps the inline navigation bar with the back button. In `Content`, once the plant's name
  heading (`careCard.name`) has scrolled up under the bar, the bar shows the plant's name (common name, else the Latin
  name) in bold, left-aligned right after the back button: a leading toolbar item (`CareCardBarName`, no glass
  background on iOS 26, header trait, identifier `careCard.barName`), not the centred title. In view again, the bar
  shows only the back button.
- UI tests: `-uiTestScenario careCard -careCardFixture <name>` shows the stateless screen (fixtures `allSourced`, every
  `detail` and `deep` field sourced, and `allGeneral`, none; the other fixtures have none), with `-careCardBar YES`
  (inside a `NavigationStack`, so the bar and back button show), `-careCardState
  loading|errorOffline|errorFailed`, `-careCardFreshness checking|current|offline|notChecked`, `-careCardArea WxH` and
  `-careCardAppearance light|dark` (`XCUIDevice.shared.appearance` has no effect during the first boot of a new
  Simulator). In every other scenario a card comes from `ScriptedCareCards` (`shared` iosMain): the real ViewModel over
  fixture cards, no network. `-careCardScript kept|failing|offline` with a scan result scenario starts with a kept copy
  and no answer, a failing API or no connection.

## Watering dates (`core/domain`, package `watering`)
`nextWatering(water, lastWatered, spot)` works out the next watering date for both apps. `water` is the card's
`WaterAdvice`, `lastWatered` a calendar date (`LocalDate`), `spot` a `PlantSpot` (light, warmth, pot size, drainage hole;
each also has `UNKNOWN`).
- **Season**: a last-watering date from 1 April to 30 September uses the summer range, otherwise the winter range.
- **Interval**: the three answers each count 0 (drier: bright, warm, small), 1 (middle or unknown) or 2 (wetter: low, cool,
  large). The interval is `min + round((max - min) * sum / 6)`, so it is always inside the season's range, brightest +
  warmest + smallest gives `min`, dimmest + coolest + largest gives `max`, and a drier answer is never later.
- **Drainage**: `NO` adds `WateringWarning.NO_DRAINAGE` and never changes the date.
- **Check depth**: the card's `checkDepthCm` when it is 1 or more, otherwise 3.
- **No sourced range**: no water advice, no `days`, or a season range with `min < 1` or `max < min` gives
  `NoSourcedRange` and no date; the other season still works.
- The result holds meanings, not display text. There is no Swift API for it yet (`shared` exports only `core:presentation`).
- Tests: `Story1Watering*Test` in `core/domain/src/commonTest`.

## Key files
- `core/domain/.../core/carecard/`: `CareCard`, `CareSafety`, `CareCardRepository`, `OpenCareCardUseCase`
- `core/data/.../data/carecard/`: `CareCardApi`, `CareCardJson`, `CareCardCopies`, `CopyKeepingCareCardRepository`,
  `CopyClearingTokenStore`, `CareCardFolder` (one per platform)
- `core/presentation/.../presentation/carecard/`: `CareCardViewModel`, `CareCardState`
- `feature/scan/.../scan/carecard/`: `CareCardRoute`, `CareCardScreen` and its parts (`CareCardRows`); `app/src/debug/.../debug/DebugCareCardRepository.kt`
- `iosApp/iosApp/`: `CareCardRouteScreen`, `CareCardScreen`, `CareCardText`, `CareCardFixtures` (Debug); `shared/.../ScriptedCareCards` (tests)
- Android binds the ViewModel in `scanModule` (Koin parameter: the target); Swift calls `createCareCardViewModel(target)`
- Tests: `Story1CareCard*Test`, `Story2*`, `Story3CareCard*Test` and `Story4CareCard*` in the packages above, in `shared` and in
  `app`; `iosAppTests` and `iosAppUITests` `Story1CareCard*`, `Story2CareCard*`, `Story3CareCardRouteUITests`,
  `Story4CareRowsUITests` and `Story4CareRowsTextTests`

## Gotchas & decisions
- **The path is encoded twice in the signature.** The scan can send IDs such as `begonia-'rex'`. The request has `%27`, the text that
  is signed has `%2527` (`sigV4Headers`). With one encoding AWS answers 403, but only for such IDs.
- **The session is removed first, then the copies**, also when the screen that signs out closes. An answer that arrives
  after that is not kept (`CareCardCopies` counts its clearings).
- **A 403 or 503 is a failure, not "general guidance"**: it says nothing about the plant.
