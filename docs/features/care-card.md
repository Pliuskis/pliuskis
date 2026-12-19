# Care card: ask for a card, keep it, show it offline
**Last verified**: 2026-12-19 (care_card_app_logic STORY-1 to STORY-4 / PLIUS-101, the shared logic)
**Scope**: the shared Kotlin logic behind a plant's care card on Android and iOS: the request, the copies on the phone,
the states and the safety summary. No screen uses it yet: both apps open the care card placeholder (see
[plant-identification.md](plant-identification.md)).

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

## Key files
- `core/domain/.../core/carecard/`: `CareCard`, `CareSafety`, `CareCardRepository`, `OpenCareCardUseCase`
- `core/data/.../data/carecard/`: `CareCardApi`, `CareCardJson`, `CareCardCopies`, `CopyKeepingCareCardRepository`,
  `CopyClearingTokenStore`, `CareCardFolder` (one per platform)
- `core/presentation/.../presentation/carecard/`: `CareCardViewModel`, `CareCardState`
- Android binds the ViewModel in `scanModule` (Koin parameter: the target); Swift calls `createCareCardViewModel(target)`
- Tests: `Story1CareCard*Test`, `Story2*`, `Story3CareCard*Test` and `Story4CareCard*` in the packages above, in `shared` and in
  `app`

## Gotchas & decisions
- **The path is encoded twice in the signature.** The scan can send IDs such as `begonia-'rex'`. The request has `%27`, the text that
  is signed has `%2527` (`sigV4Headers`). With one encoding AWS answers 403, but only for such IDs.
- **The session is removed first, then the copies**, also when the screen that signs out closes. An answer that arrives
  after that is not kept (`CareCardCopies` counts its clearings).
- **A 403 or 503 is a failure, not "general guidance"**: it says nothing about the plant.
