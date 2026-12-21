# Food identity and planned meals

[Story 1](../../../milestones/milestone-4.md#story-1) supplies the identity prerequisite for R03.

## Trace and decisions

SaveMealUseCase turns each entry into a portion-total MealItem. RoomMealRepository gives the template and each item stable IDs. Applying it twice appends two sets of manual rows, previously losing both the template and the association between each set. An old manual row has only its own ID, even if its text and totals match a loaded row. Measurement.productId and recipeId point at detached snapshot tables. Updating replaces those snapshots. They are never live library IDs.

- Preserve exact Product and Recipe keys through capture, edit, unpack and load. Separate the two local ID spaces. For Australian provider refresh the importer deletes and reinserts Products with the public food key. Retain this key across refresh. Use specific provider record IDs only where unambiguous. Do not infer a match from display text, shared URLs or quantities.
- Use distinct row-scoped keys for unlinked measured, manual and saved-item snapshots. Preserve these through explicit save and copy. Resolve imported Meal references through the importer's verified ID map. Never reinterpret an old row as a live item.
- A load gets a fresh UUID shared by its rows and the saved Meal ID as provenance. Address a group within a date and slot, so moving a subset cannot select neighbours. A standalone entry is its own group. Copy allocates new group IDs per source group. Moves preserve lineage.
- Persist explicit consumption separately. Ordinary logging defaults to eaten, future logging to planned. A stored plan never becomes eaten merely by time passing. A copy is a plan. Pre-upgrade state is unknown. This Story establishes the repository contract, with no new controls.
- Add nullable columns through Room auto-migration only. No live foreign keys, nutrition rewrites or destructive fallback. Verify synthetic schema 43 recovery from a closed file backup, migration, reopen, identical nutrition, repeated loads, move and edit on Samsung. Exercise keys, unrelated namesakes and scheduling with unit checks. Keep owner data out of tests.

The structured importer already retained namespace, kind and external ID in metadata. During the 43 upgrade resolve these through the import ledger only when present and consistent, using the new key column. Verify an imported reference alongside a namesake without a link and compare both migrated copies. New imports can resolve the same key at capture time. For USDA and Open Food Facts use only a provider-specific URL containing the record ID. Other providers without a record key stay scoped to their row.

## Implementation and evidence

DiaryIdentity.kt exposes identityKey for definitions, Meal items and diary rows. DiaryEntry.mealAddress scopes selection. Both Room repositories read and write nullable eaten. Loading a Meal records its ID and occurrence on each separate manual entry. Current and past ordinary inserts use logging intent, while future inserts, placeholders and copied rows start planned. An explicit repository update can change consumption. Moving preserves state. Historical null remains unknown. Rating data belongs to Story 2.

Room schema 44 adds eight nullable fields. The post-migration callback fills only verified structured references in the new columns. A Python SQLite in-memory replay of the schema 43 fixture SQL and generated ALTER statements passed. Compared every original field and row of the five changed tables against the pre-change backup, including historical energy and quantity. This host check excludes the Kotlin callback and Android runtime.

On 21 December 2026, JDK 21 passed `:app:testDebugUnitTest --tests "*DiaryIdentityTest" --tests "*MealUseCasesTest" --tests "*MealEditingTest" :app:compileDebugAndroidTestKotlinAndroid`. All 19 selected tests passed after review fixes, including provider keys, same-day plans alongside completed entries and unpack preserving planned, eaten or unknown state. Instrumentation compiled, including the added legacy repeat-portion identity regression. `git diff --check app` passed.

## Continuation

Run DiaryIdentityPersistenceTest, DiaryBulkPersistenceTest and MealPersistenceTest on the dedicated Samsung with isolated synthetic databases. Check the Room callback, recovery from the separate backup, repeated loads, partial edits, bulk moves and restart. Independent review passed after correcting unpack and repeat-portion behaviour. The isolated build and all 366 debug unit tests passed with -Pfoodus.isolatedTest=true. UI naming passed. Checked app and Gradle identity fddbba416e9e41e0cbb649241a508587d2082ff26c33786eb24936e24b8c4cf1. Device model and API verified. Installation permission pending. Rebuild and rerun on the phone before accepting.

## A05s acceptance run, 21 December 2026

The owner authorized installing the isolated test build on the dedicated Samsung Galaxy A05s
(SM-A057F, Android 15) on 21 December 2026, clearing the installation block. Tests ran under the
debug `.dev` application ID against synthetic databases; no production package and no owner diary
were involved. Device selected explicitly with `ANDROID_SERIAL=R7AY205BVXL`.

Passed, 26 tests across two runs with no failures in scope:

- `DiaryIdentityPersistenceTest` (2): `upgradeAndRecoverWithoutGuessingLinks` covers the schema 43
  to 44 upgrade and link recovery without guessing;
  `separateRepeatedLoadsAndPreserveSourceAcrossEditMoveCopyAndRestart` covers repeated loads,
  edit, move, copy and process restart.
- `DiaryBulkPersistenceTest` (11), `MealPersistenceTest` (6), `RecipePersistenceTest` (3).
- `MealMigrationTest` (2), `UnlinkDiaryMigrationTest` (1), `LegacyAndroidSQLiteTest` (1).

This satisfies the continuation's named device checks. Release lint reported 0 errors and 54
warnings, 377 debug unit tests passed, and `:app:assembleRelease` produced an installable
minified APK.

Not run: `DiarySlotMealPersistenceTest`. It is a multi-phase acceptance test that requires a
canonical database seeded by `LegacyDiarySlotMealFixtureTest` from a pre-rename APK, and that
seeder calls `requireEmulator()`. Emulators are prohibited for FoodUs, so this fixture family
needs rehosting onto the A05s before it can contribute evidence. It was not part of this
Story's continuation list and its failure here was an unseeded prerequisite, not a regression.

Remaining acceptance for this Story is unverified; the Story stays In Progress.
