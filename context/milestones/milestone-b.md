---
name: milestone-b
description: Milestone B - Bugs. October fixes, December diary improvements and navigation transitions.
metadata:
  version: "1.0"
  owner: "Jarryd Adaens"
  repo: "FoodUs (fork of maksimowiczm/FoodYou)"
---
# Milestone B: Bugs

Related: [Design's Milestones Index](../design.md#milestones-index),
[milestone guidance](README-MILESTONES.md), [versioning policy](../versioning-policy.md).

## Intent

Make the reported onboarding, AI scan-to-diary, Quick Add, release-history, and credential
editing workflows reliable and understandable for the household's daily use. Keep
daily goals and navigation accessible while users review and log meals.

## Scope authority and status ownership

The owner supplied the FoodUs bug backlog and requested Milestone B on 2026-10-24. No
Milestone B existed. All ten supplied IDs, `FOODUS-001` through `FOODUS-010`, are selected
here without renumbering. Although called Bugs, this batch includes the requested UX
improvements and the multi-food scanner enhancement. It is a finite review batch;
new unrelated reports go through normal backlog selection rather than silently expanding it.

The [original intake](../dictations-tier-0/2026-10-24_foodus-bug-backlog.md) is an exact-byte
copy of the supplied `FoodUs_Bug_Backlog.md`, preserving reports, reproduction steps,
examples, and uncertainty. Its original status text is intake evidence. **This milestone
owns execution status** for these IDs; do not maintain another live tracker in the raw
intake or backlog. A Story's index row and detailed status must agree. Existing
Milestones 1-3 and their completed Story evidence remain unchanged.

On 2026-12-21 the owner explicitly added five diary improvements to Milestone B.
FOODUS-011 through FOODUS-015 form a separate follow-up batch within this file.
On 2026-12-21 the owner also selected FOODUS-016 after reviewing the A05s navigation diagnosis.

## Status

**Open (2026-12-21).** FOODUS-016 is ready for implementation. The original ten
Stories and five December diary improvements remain complete. The supplementary
closed count stays at 15.

**October batch — Complete (2026-10-25).** All ten Stories met their recorded acceptance gates.
Each Story was tested on the attached Samsung and receives its own completion
commit before the next Story starts. Dependency order was 001, 002, 003, 005, 004,
006, 007, 008, 009, 010. The final delivery remains provisional until its sealed
[receipt](../_boss-runs/milestone-b-sequential/foodus-010-receipt.json) reconciles.
[Run briefing](../_boss-runs/milestone-b-sequential/briefing.md) records ownership
and checks; each Story links its plan and receipt below. This milestone owns status.

Milestone B is supplementary, not a new numbered milestone or a product generation.
Its closed Stories are added to the selected delivery milestone's closed Stories for
the StoriesClosed version component. B's cumulative contribution carries forward
when the delivery milestone advances; the [versioning policy](../versioning-policy.md#reopened-and-supplementary-stories)
owns counting, deduplication, reopening, and release rules. Planning this milestone
closes no Stories and changes no app version.

## Outcome / Definition of Done

- Each selected Story meets its acceptance criteria with recorded regression evidence;
  runtime UI claims have matching emulator/device evidence. A blocked or abandoned item
  does not silently satisfy its requested behavior; reconcile the accepted scope explicitly.
- The accepted scan values survive review, editing, saving, and reading the diary entry.
  Single-food and selected multi-food flows finish without lost fields or duplicate entries.
- Existing manual Quick Add, historical diary snapshots, product/recipe promotion,
  provider configuration, and upstream attribution remain functional and intact.
- API-key visibility is deliberately controlled and defaults to masked. Tests, plans,
  screenshots, and logs use dummy secrets and synthetic food data.
- FoodUs release history uses verified facts and the fork's version identity, with no
  draft placeholders represented as shipped releases.

## Story Index

The IDs below are stable. Priority does not create a prerequisite; the dependency
column distinguishes required sequencing from independent work.

| ID | Status | Story | Type | Depends on / readiness |
| --- | --- | --- | --- | --- |
| FOODUS-001 | Complete | [AFCD in onboarding](#foodus-001) | Missing functionality | Samsung acceptance passed; completion receipt linked below |
| FOODUS-002 | Complete | [External databases in main Settings](#foodus-002) | UX | Samsung acceptance passed; completion receipt linked below |
| FOODUS-003 | Complete | [Visible scanner hint with keyboard](#foodus-003) | Bug | Normal/compact Samsung keyboard acceptance passed |
| FOODUS-004 | Complete | [Review and select multiple scanned foods](#foodus-004) | Enhancement | Samsung selection/queue acceptance and FOODUS-005 regressions passed |
| FOODUS-005 | Complete | [Preserve scan data through Quick Add](#foodus-005) | Data integrity bug | Samsung data-preservation acceptance passed; receipt linked below |
| FOODUS-006 | Complete | [Visible Quick Add conversion actions](#foodus-006) | UX | Physical/compact Samsung layout and promotion acceptance passed |
| FOODUS-007 | Complete | [Finish scan workflow after successful save](#foodus-007) | Navigation bug | Samsung single/multi completion, Back, failure/retry and direct-route acceptance passed |
| FOODUS-008 | Complete | [Retake without discarding the prior photo](#foodus-008) | Workflow bug | Physical/compact Samsung controlled acquisition acceptance passed |
| FOODUS-009 | Complete | [FoodUs-specific What's New](#foodus-009) | Content bug | Release facts, history/version lookup and Samsung acceptance passed |
| FOODUS-010 | Complete | [Mask AI API key by default](#foodus-010) | Privacy UX bug | Physical/compact Samsung masking, lifecycle, paste and save acceptance passed |
| FOODUS-011 | Complete | [Match the Meals button shape](#foodus-011) | UI bug | Independent |
| FOODUS-012 | Complete | [Colour calendar dots by daily calorie goal](#foodus-012) | Enhancement | Independent |
| FOODUS-013 | Complete | [Choose which calorie figure comes first](#foodus-013) | UX | Use FOODUS-012 for goal colours |
| FOODUS-014 | Complete | [Collapse the macro breakdown from the Goals card](#foodus-014) | UX | Reuse the existing expansion preference |
| FOODUS-015 | Complete | [Scroll only the meals on the Log screen](#foodus-015) | UX | Check both FOODUS-014 states |
| FOODUS-016 | In Progress | [Stop the page shrinking and popping on Back](#foodus-016) | Bug | Independent. Fixed and covered on the A05s; owner visual check outstanding |

## Stories

<a id="foodus-001"></a>

### FOODUS-001: Include Australian Food Composition Database in onboarding

**Status:** Complete (2026-10-24; completion provisional until receipt reconciles)

**Delivery:** [Plan and acceptance evidence](../implementation-plans/milestone-b/foodus-001/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-001-receipt.json).
Debug assemble, all 120 unit tests, and both isolated onboarding tests on Samsung
SM-A057F / Android 15 passed. Existing AFCD management/import implementation is reused;
device fixtures simulate import success and failure without changing saved app data.

**Reported problem / value:** A first-time user cannot choose the Australian Food
Composition Database (AFCD) alongside other food sources during setup.

**Acceptance:**

- First-run food-source selection offers AFCD and allows users to complete its setup.
- Availability, configuration, import, and failure behavior agree with the existing
  post-onboarding AFCD management flow; reuse its implementation rather than fork it.
- Existing source choices and skipping onboarding continue to work. Selecting AFCD
  produces the same usable source after onboarding as configuring it later.

**Investigation / ownership:** Onboarding selection state, onboarding completion, and
integration with the existing AFCD setup. [FoodDatabaseScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/onboarding/FoodDatabaseScreen.kt)
lists OFF, USDA, and Swiss FCD; AFCD already has a separate management/import flow.
[Milestone 2 Story 15](milestone-2.md#story-15) remains completed provider delivery,
not a new prerequisite or a duplicate implementation Story.

**Checks:** Selection/state and setup integration coverage; fresh first-run emulator
flow, AFCD setup success/failure, and regression of existing choices and skip.

<a id="foodus-002"></a>

### FOODUS-002: Move external database navigation to main Settings

**Status:** Complete (2026-10-24; completion provisional until receipt reconciles)

**Delivery:** [Plan and evidence](../implementation-plans/milestone-b/foodus-002/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-002-receipt.json).
Debug/test APK builds and Samsung Android 15 navigation regression passed. The
production route callback was inspected; device fixtures preserve saved app data.

**Reported problem / value:** External database management is buried under Settings
then Database; the owner wants the existing action directly on main Settings.

**Acceptance:**

- Main Settings exposes the entry and opens the existing external database screens.
- Remove the obsolete nested entry from Database; do not create duplicate navigation.
- Underlying configuration and external database behavior remain unchanged. Database
  import/export/backup actions remain available and Back navigation is coherent.

**Investigation / ownership:** Main Settings, Database settings, and their route wiring.
[DatabaseSettingsScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/database/master/DatabaseSettingsScreen.kt)
currently owns `ExternalDatabasesSettingsListItem`. This is a relocation, not a
database-management redesign. It is distinct from the older Settings back-stack
report in [backlog Story 8](../backlog/backlog-1.md#story-8).

**Checks:** Navigation regression coverage and emulator proof of the new route,
removed duplicate, Back behavior, and retained database actions.

<a id="foodus-003"></a>

### FOODUS-003: Keep the AI Scanner hint visible above the keyboard

**Status:** Complete (2026-10-24; completion provisional until receipt reconciles)

**Delivery:** [Plan and evidence](../implementation-plans/milestone-b/foodus-003/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-003-receipt.json).
Debug/test APK builds, independent static review, and both keyboard tests at each
Samsung viewport (1080x2400 and 900x1600) passed. Six synthetic screenshots confirm
active last-line and earlier-line visibility. Original display settings restored.

**Reported problem / value:** The keyboard covers the optional hint and entered text.

**Acceptance:**

- Focusing the hint brings it into view above the keyboard and keeps typed text visible.
- Users can scroll to and interact with it while the keyboard is open.
- Dismissing the keyboard restores a usable layout without hidden content or excess space.
- Verify different screen sizes and short/long text; keep other scanner controls reachable.

**Investigation / ownership:** Scanner focus, scrolling, window resizing, and keyboard
insets. [AiScanScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/aiscan/AiScanScreen.kt)
has a scrolling Column; runtime inspection must determine which inset/focus change is
needed. The presence of scrolling alone does not resolve the report.

**Checks:** Focus/layout regression where supported and emulator/device proof with
keyboard shown/dismissed on compact and larger viewports.

<a id="foodus-004"></a>

### FOODUS-004: Review and select multiple foods from an AI photo scan

**Status:** Complete (2026-10-24; completion provisional until receipt reconciles)

**Delivery:** [Plan and evidence](../implementation-plans/milestone-b/foodus-004/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-004-receipt.json).
All 140 unit tests, debug/test APK builds, independent integrity review and eight
Samsung Android15 tests passed: four new collection/selection/cancel/retry/count
cases and all four FOODUS-005 preservation regressions. Runtime uses synthetic
images and real in-memory Room; the owner's diary/settings are preserved.

**Reported problem / value:** A mixed plate is collapsed into one structured result,
preventing inspection and choice for separable foods.

**Acceptance:**

- The result contract supports a collection, including one coherent food such as a pie
  and several distinct foods such as breads, pasta, and chicken.
- Users can inspect individual results and select/deselect what to keep. Do not require
  ingredient-level decomposition of a coherent dish.
- Per-item nutrition and portion meaning remain clear; accepted items reach the entry
  flow without silent merging, loss, or duplicate saves. Empty/unusable results are handled.
- Preserve the existing single-food case and the FOODUS-005 field-preservation contract.

**Depends on:** FOODUS-005 establishes a corrected item payload and portion/energy
semantics before expanding it to collections. Before implementation, record the
smallest coherent selection and handoff design, including per-item edit/save, cancel,
and partial failure. The request does not authorize a general split/merge recipe editor.

**Investigation / ownership:** AI prompt/response parser, estimate/result model,
scanner review/selection, and handoff into the existing food-entry flow.
[AiFoodEstimate.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/ai/domain/AiFoodEstimate.kt),
the parser, and scanner Result currently represent one estimate. Do not attribute the
single-item restriction solely to the external model without checking this local contract.

**Checks:** Deterministic parser/model and selection/handoff coverage with synthetic
single, multiple, empty, malformed, and partially invalid responses; runtime inspection,
deselection, cancellation, and exact saved-entry count. Avoid live paid AI calls as the
only regression evidence.

<a id="foodus-005"></a>

### FOODUS-005: Preserve accepted scan data through Quick Add and saving

**Status:** Complete (2026-10-24; completion provisional until receipt reconciles)

**Delivery:** [Plan and acceptance evidence](../implementation-plans/milestone-b/foodus-005/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-005-receipt.json).
All 128 unit tests, debug/test APK builds, independent integrity review, and four
isolated Samsung Android 15 tests passed. The exact 780 kcal sample, optional
nutrients and units, unknown energy, direct manual behavior, and historical Room
readback are covered without changing the owner's stored diary or settings.

**Reported problem / value:** Data is dropped or changed between scan review and Quick
Add. The recorded case changed **780 kcal to 482 kcal**, retained **35 g protein / 38 g
fat**, and lost **6 g fibre**; **12 g sugar** was shown at review but its next-screen
value was not confirmed. Earlier description, weight, and carbohydrate values were
not fully observed, so do not fabricate them for that sample.

**Acceptance:**

- Preserve the accepted name and every available supported field through response,
  review, route payload, form, persistence, and diary readback.
- Populate description, serving/weight, energy, macros, fibre, sugar, and other supported
  nutrients when supplied; distinguish unknown fields from real zeros or invented defaults.
- For the same portion and units, values agree across screens and the saved entry,
  allowing only correct explicit conversion/rounding and deliberate user edits.
- The sample's explicit 780 kcal must not become 482 because a missing carbohydrate
  value triggers automatic recalculation. Preserve normal manual Quick Add behavior
  and its deliberate energy calculation controls.
- Automated regression covers that exact observed sample, optional fields present/absent,
  units and portion handling, and save/readback. Do not scale historical diary totals.

**Investigation / ownership:** End-to-end scan-to-entry mapping, energy form initialization,
and any necessary representation/persistence support. [AiScanScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/aiscan/AiScanScreen.kt)
passes only name/calories/protein/fat. [CreateQuickAddScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/quickadd/CreateQuickAddScreen.kt)
does not prefill the expanded optional fields. [QuickAddFormState.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/quickadd/QuickAddFormState.kt)
enables automatic energy calculation if an input macro is absent; 35×4 + 38×9 equals
482 kcal. This is a source-supported lead, not a runtime-confirmed root cause.

Preserve [Milestone 2 Story 18](milestone-2.md#story-18)'s servings/weight-as-metadata and
historical-snapshot contracts. Any needed schema change requires its own migration
evidence and recovery in the implementation plan.

**Checks:** Mapping/form/persistence regressions plus emulator/device comparison of
review → Quick Add → saved diary using synthetic data, including unit changes and
direct manual entry. Establish this correction before the multi-item expansion.

<a id="foodus-006"></a>

### FOODUS-006: Show Quick Add conversion actions as visible buttons

**Status:** Complete (2026-10-24; completion provisional until receipt reconciles)

**Delivery:** [Plan and acceptance evidence](../implementation-plans/milestone-b/foodus-006/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-006-receipt.json).
All140 unit tests, debug/test APK builds and independent review passed. Samsung
physical/compact layouts passed across all five source variants; actual conversion,
cancel/repeat/save and history data gates passed at both sizes. Ten final synthetic
layout screenshots inspected; temporary display overrides restored. Promotion-only
energy initialization preserves supplied values when required macros are completed.


**Reported problem / value:** Convert to Product and Convert to Recipe are hidden in
the ellipsis menu despite Save being directly visible.

**Acceptance:**

- Clearly labelled, visible buttons expose both conversion actions without opening an
  overflow menu. Save remains available; remove redundant menu entries.
- Use a layout that stays accessible on smaller displays without clipping or overlap;
  all three actions need not be forced into the toolbar.
- Apply consistently to direct and scan-origin Quick Add and its shared edit/historical
  variants. Preserve promotion behavior, cancellation, and original diary snapshots.

**Investigation / ownership:** Shared [QuickAddScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/quickadd/QuickAddScreen.kt)
currently places both promotions in DropdownMenu. Preserve [Milestone 2 Story 19](milestone-2.md#story-19)'s
existing product/recipe mapping and cancellation contracts. No hard dependency on
FOODUS-004/005, but final scan-origin regression runs against their completed flow.

**Checks:** Action visibility/accessibility and existing promotion regressions; runtime
direct/scan/create/edit/historical paths, small-screen layout, Save, and cancellation.

<a id="foodus-007"></a>

### FOODUS-007: Finish the AI scan flow after a successful Quick Add save

**Status:** Complete (2026-10-25; completion provisional until receipt reconciles)

**Delivery:** [Plan and evidence](../implementation-plans/milestone-b/foodus-007/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-007-receipt.json).
All 141 unit tests, debug/test APK builds, independent navigation review and ten
Samsung Android15 tests passed. Final accepted saves return to canonical Home/Log
with scanner/form removed from Back; pending items, failed-save edits/retry, exact
counts, cancellation, direct Quick Add and complete scan data remain covered.

**Reported problem / value:** Saving a scan-derived entry returns to the scanner rather
than the main dashboard, despite completing the operation.

**Acceptance:**

- Persist the intended entry before completing navigation. Failed saves retain an
  editable state and feedback instead of pretending success.
- After successful completion of a scan-origin add, return to the main dashboard
  (the current Log/home destination); Back must not reopen the completed scan flow.
- Respect FOODUS-004's accepted-item flow: do not discard remaining selected items or
  return home prematurely, and do not duplicate already saved entries.
- Test direct Quick Add separately and retain its existing navigation behavior unless
  a further change is explicitly agreed.

**Depends on:** FOODUS-005 and the FOODUS-004 handoff/selection contract for final closure.
Single-item route investigation can start earlier; that alone does not close this Story.

**Investigation / ownership:** Scan-origin route context, successful-save event, and
back-stack completion. [FoodYouAppNavHost.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/navigation/FoodYouAppNavHost.kt)
currently pops only CreateQuickAdd on save, leaving its scanner predecessor available.

**Checks:** Success/failure/back-stack regressions for single and multiple selected
items, direct Quick Add isolation, and runtime proof of dashboard return and Back behavior.

<a id="foodus-008"></a>

### FOODUS-008: Launch retake directly and retain the old photo on cancel

**Status:** Complete (2026-10-25; completion provisional until receipt reconciles)

**Delivery:** [Plan and evidence](../implementation-plans/milestone-b/foodus-008/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-008-receipt.json).
141 unit tests, debug/test APK builds, independent review and four Samsung cases at
each physical/compact viewport passed. Direct preview retake, permission refresh,
cancel/denial/errors, success downscale and gallery-origin retention use production
composable/state with controlled generated acquisition results; system camera UI
and hardware are simulated, not claimed as physical capture acceptance.

**Reported problem / value:** The preview's retake action discards the image and makes
the user manually launch the camera again.

**Acceptance:**

- Tapping the preview launches the existing camera/capture flow without an extra
  manual camera-launch step. A successful capture replaces the preview.
- Cancel, permission denial, or camera error retain the previous usable image.
- Reuse existing acquisition; verify gallery-origin preview behavior where it shares
  the interaction rather than inventing a separate capture mechanism.

**Investigation / ownership:** Android camera launcher and scanner photo state.
[AiScanCameraSection.android.kt](../../app/src/androidMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/aiscan/AiScanCameraSection.android.kt)
currently routes preview confirmation to discard; AiScanViewModel resets to NoPhoto.
Preserve the prior image until a replacement is actually obtained.

**Checks:** State/callback coverage for success/cancel/error and emulator/device camera
permission, retake, cancellation, and gallery-origin preview paths.

<a id="foodus-009"></a>

### FOODUS-009: Show verified FoodUs history in What's New

**Status:** Complete (2026-10-25; completion provisional until receipt reconciles)

**Delivery:** [Plan and verified facts](../implementation-plans/milestone-b/foodus-009/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-009-receipt.json).
145 unit tests, debug/test APK builds, independent fact/version review and all three
Samsung About/history/automatic-sheet tests passed. Entries are published2.23.0,
published2.19.1 and explicitly historical1.0 announcement, newest first. Live ledger
and shipped diffs verified; unknown3.5.0/future fork names receive no invented entry
or Installed badge. Upstream credit and exact fork seen/dismiss identity retained.


**Reported problem / value:** About → What's New presents upstream Food You notes.
The owner requested three initial FoodUs entries: the fork/1.0 announcement, the
previous release, and the current release, newest first.

**Acceptance:**

- Present those three FoodUs-specific entries in reverse chronological order using
  confirmed version labels, dates, and shipped change summaries.
- Verify the historical fork/1.0 label against project records; do not invent a FoodUs
  release tag from an announcement or an interim app identity.
- Resolve previous/current release facts from release records and commits before
  content acceptance. The source's TBD versions and generic draft prose must not ship.
- Use the existing release-notes mechanism so future entries remain maintainable.
  Current-release lookup follows the fork's shared version, including its transition.
- Preserve required upstream licensing, credits, and attribution elsewhere.

**Prerequisite / owner:** The implementer verifies release history; the project owner
resolves any remaining factual ambiguity. This blocks final content acceptance, not
investigation of the existing changelog implementation. The local catalog alone
does not prove that a build was published.

**Investigation / ownership:** [StaticChangelog.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/changelog/infrastructure/StaticChangelog.kt)
contains upstream entries and matches currentVersion against `appConfig.versionName`
(upstream attribution). Check both About's full history and automatic What's New
selection. [Milestone 2 Story 4](milestone-2.md#story-4) explicitly left What's New
untouched, so this is follow-up work rather than retroactively reopening that Story.

**Checks:** Version/current-entry lookup, newest-first ordering, exactly three verified
initial entries, no placeholders, and runtime About/What's New with upstream credit intact.

<a id="foodus-010"></a>

### FOODUS-010: Mask the AI provider API key by default

**Status:** Complete (2026-10-25; completion provisional until receipt reconciles)

**Delivery:** [Plan and privacy evidence](../implementation-plans/milestone-b/foodus-010/plan.md),
[completion receipt](../_boss-runs/milestone-b-sequential/foodus-010-receipt.json).
145 unit tests, debug/test APK builds, independent privacy review and three Samsung
tests at each physical/compact viewport passed. All 22 synthetic field images were
inspected: 14 hidden fields show bullets; eight deliberate reveals show dummy text.
Retained/fresh navigation, real recreation with restored-state sentinel, background,
private clipboard paste, editing, validation and save are covered. Native password
semantics retain underlying editable text for privileged accessibility; masking is
verified from rendered pixels. No owner credentials or clipboard data were used.


**Reported problem / value:** Opening AI Settings exposes the key. The owner requests
masked display with a deliberate reveal/hide control that does not retain visibility.

**Acceptance:**

- Opening or re-entering AI Settings starts masked, including after app/screen recreation.
- The eye control explicitly reveals and hides the key; prior reveal state must not
  restore a visible secret after leaving or recreating the screen.
- Editing, pasting, validation, and saving continue to work. Do not alter storage or
  provider precedence as part of this display correction.
- Use dummy keys for all tests and evidence; never print or capture real credentials.

**Investigation / ownership:** [AiSettingsScreen.kt](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/settings/ai/AiSettingsScreen.kt)
currently renders the key through generic AiField/OutlinedTextField with no masking
or eye control in this checkout. This differs from the reported eye icon; confirm the
tested build and add/reuse the control as needed to deliver the requested behavior.

**Checks:** Mask/reveal/hide, re-entry, recreation, editing/paste/save regressions and
runtime evidence with a dummy key. Storage-system redesign remains outside scope.

<a id="foodus-011"></a>

### FOODUS-011: Match the Meals button shape

**Status:** Complete (2026-12-21)

**Evidence:** On the A05s, the empty collection disabled Meals. Saving a meal enabled the same
control without moving it, and tapping it opened the collection. The five actions use the same
resting and pressed shapes.

The Meals shortcut on each diary slot is circular while the other four actions
are rounded squares. In `DiarySlotCard`, give Meals the same medium resting shape
and extra-small pressed shape as its neighbours.

**Acceptance criteria**

- All five buttons align and share the same corner treatment across meal slots.
- Preserve the Meals icon, size, colours, position and tap action. Check both the
  enabled state with saved meals and the disabled state without them.

<a id="foodus-012"></a>

### FOODUS-012: Colour calendar dots by daily calorie goal

**Status:** Complete (2026-12-21)

**Evidence:** Boundary tests cover both sides of each cutoff, invalid goals, weekday changes,
light and dark backgrounds and legacy liquid portions. The A05s rendered four distinct dot
colours on a selected day in both strips and cleared the dot on deletion. The monthly picker
added and removed its full-week highlight. Mixed recipe, product and manual totals matched the
diary.

Use one reusable rule to classify daily calories against the goal for that date.
Keep the colour mapping separate from the calculation so other screens can use
the same categories and light and dark theme colours.

| Logged energy as a share of the daily goal | Dot |
| --- | --- |
| Below 75% | Blue |
| 75% through 100% inclusive | Green |
| Above 100% through 110% inclusive | Yellow |
| Above 110% | Red |

**Acceptance criteria**

- Apply the same colours to both home calendar strip layouts and the monthly
  picker. Preserve the theme-coloured highlight for a fully logged week.
- Leave unlogged dates blank. For logged dates without a valid positive goal,
  keep the existing theme-coloured dot.
- Update dots when entries change, including during the current day. Use the
  unrounded ratio and check just below, at and just above each threshold.
- Check selected dates, light and dark themes, and days with different goals.

<a id="foodus-013"></a>

### FOODUS-013: Choose which calorie figure comes first

**Status:** Complete (2026-12-21)

**Evidence:** The A05s showed consumed and remaining energy, goal reached and positive overage
in kcal and kJ. The settings switch updated Home across date changes. Reopening a temporary
DataStore preserved both preferences.

Add a **Show remaining calories first** switch to Goals Card settings. Keep
consumed calories first by default. Change the emphasis without changing totals.

**Acceptance criteria**

- With 750 kcal logged against 2,000 kcal, the default highlights 750 / 2,000 kcal
  with 1,250 kcal left below. Switching highlights 1,250 kcal left with
  750 / 2,000 kcal consumed below. Both figures remain visible.
- Apply the choice immediately and retain it across dates and app launches.
  Respect the selected energy unit and both macro expansion states.
- Handle reaching the goal and exceeding it in either order. Show the amount
  over the goal instead of negative calories left. Base FOODUS-012 colours on
  consumption in either layout.

<a id="foodus-014"></a>

### FOODUS-014: Collapse the macro breakdown from the Goals card

**Status:** Complete (2026-12-21)

**Evidence:** The A05s exercised the chevron and settings switch in both directions with bar and
pie graphs. The graph and both figures stay outside the animated details. Short viewports use
three compact macro columns.

Place a chevron beside the graph so users can reclaim space directly on the Log
screen. Connect it to the existing `expandGoalCard` preference and animation.

**Acceptance criteria**

- Tapping the up chevron hides the protein, fat and carbohydrate rows and their
  spacing. The down chevron restores them. Keep both calorie figures and the
  selected graph visible without adding a control row.
- Keep the settings switch and chevron in sync in both directions. Restore the
  last choice after restarting the app and respect existing saved preferences.
- Give the chevron an accessible expand or collapse label. Tapping it must not
  trigger the card's normal tap or long-press actions. Check both graph styles.

<a id="foodus-015"></a>

### FOODUS-015: Scroll only the meals on the Log screen

**Status:** Complete (2026-12-21)

**Evidence:** On the A05s, the date and Goals control stayed fixed while the list reached the
last of 12 entries and returned to the top. The test also exercised date selection, an empty day
and a dark 320 by 488 dp content area with 130% text, reserving space for navigation.

The entire home screen currently scrolls with the diary. Keep the top action
row (Settings, Back and Undo), calendar day selector and Goals card outside the
vertical meal list. Let meals fill the space above the bottom navigation.

**Acceptance criteria**

- Swipe a long diary from the first meal to the last and back. Only meal cards
  and their entries move. The header and bottom navigation stay in place.
- Preserve horizontal calendar swipes, day selection and the existing actions.
  Changing dates updates the summary and meals together.
- Collapsing the macro breakdown immediately gives the space to meals.
  Expanding it keeps the last entry and its actions reachable. Check both
  states on a compact screen, with large text and with empty and long diaries.

<a id="foodus-016"></a>

### FOODUS-016: Stop the page shrinking and popping on Back

**Status:** In Progress (reported and reproduced 2026-12-21; cause fixed 2026-12-21)

**Cause and fix (2026-12-21).** `FoodUsAppShell` derived `settingsOpen` from the current back stack
entry, which flips at the very start of the transition while the outgoing Settings page is still
drawn. The bottom bar was added back in that same frame, so the Scaffold's bottom padding, and with
it the Box wrapping the whole NavHost, resized in one step underneath a page that was still
animating. That single-frame height loss is the shrink and the pop; nothing was scaling, which
matches the observation that the title and icons kept their size while the available height changed.
The bar's visibility now animates through `ShellBottomBarMotion`, over the same
`AnimationConstants.DefaultDurationMillis` the shared-axis page motion uses, so the reserved height
is released across the transition instead of at its first frame.

The owner sees a page or menu shrink and then pop away instead of fading smoothly.
The clearest reproduction is Settings → Log. Check other exits for the same symptom
before changing shared motion. A separate popup or bottom sheet may use a different path.

**Reproduce on the physical Samsung Galaxy A05s (SM-A057F)**

1. Use a returning user with onboarding complete. Start on Log, open Settings
   with the gear and let the page settle. The app's bottom bar should be hidden.
2. Tap the top-left Back arrow. Watch the last visible Settings row and the bottom
   edge as Log returns. Repeat with Android Back. Try both first and repeated visits.
3. Compare Settings → Daily goals → Back, then Back again to Log. The first exit
   stays inside Settings and isolates the transition from the bottom bar change.
   Compare a non-Settings exit and a menu dismissal as controls.

**Observed evidence**

- Earlier 3.2.57.5-dev showed the pop with both Back controls. The corrected
  3.2.57.5-minitest build reproduced it with the toolbar arrow using
  `SettingsFlowTest.returningUserCanLaunchDiaryOpenSettingsAndReturn`.
  That test passes because it checks destinations, not intermediate frames.
- In the local A05s recording `mininav.mp4`, frame 162 (~3.41 s) shows full-height
  Settings. Frame 164 (~3.53 s) shows the Log bar cutting into the still-visible
  Settings list. Frame 166 (~3.76 s) already shows most of Log. Frame 176 (~3.96 s)
  shows Log settled. The title and icons keep their size. The available height changes.
  Find the recording and `Settings-exit.png` in the local `%TEMP%\FoodUs-motion-1759`
  folder if still available. Keep captures outside Git.
- Dev frame statistics included frames up to ~494 ms across the session. Those
  samples were not correlated to individual exits. Profile the exact transition
  before attributing the missing fade to slow frames or diary recomposition.

**Where to investigate** (paths relative to `app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/`)

- `ui/shell/FoodUsAppShell.kt` around lines 52, 71 and 100–105 derives
  `settingsOpen` from the current entry, immediately changes the Scaffold bottom bar,
  then applies its bottom padding to the Box wrapping the entire NavHost. The back
  stack changes while the outgoing screen is still drawn. This explains the early
  loss of height. Keep the outgoing viewport stable and coordinate bar visibility
  and insets with the transition. Avoid fixed delays and double bottom padding.
- `navigation/FoodYouAppNavHost.kt` registers Home and Settings and defines
  `isInSettingsFlow()`. Preserve its empty-stack guard before graph installation
  and keep the bar hidden through nested Settings editors. Check toolbar
  `popBackStackInclusive<Settings>()` and system Back independently.
- `navigation/ForwardBackwardComposable.kt` and `ui/common/motion/MaterialSharedAxis.kt`
  specify a 10% horizontal slide, outgoing fade over the first 35% and incoming
  fade over the remaining 65%. There is no explicit scale in this path.
  Check actual rendered frames and main-thread work on return to
  `ui/home/master/HomeScreen.kt` before changing easing or replacing the transition.

**Acceptance criteria**

- [ ] On entry and exit, no transient clipping, height jump, blank flash, bottom
  bar over the outgoing Settings page or abrupt cut. The return motion is visible
  at normal speed. Log settles with one bar and the correct usable height.
- [ ] Both Back controls return exactly one level. Nested editors retain the Settings
  layout. Repeated navigation and a cancelled Back gesture where available leave
  the correct screen and bar. Preserve selected day, meal scroll position and Goals
  expansion. Verify empty and populated synthetic diaries.
- [ ] Keep both `SettingsFlowTest` cases passing, including cold start. Add regression
  coverage for the intermediate layout or bar timing so a correct final destination
  alone cannot pass. Run UI name coverage if UI call sites change.
- [ ] Compare before/after A05s recordings frame by frame on isolated debug and
  minified builds. Record the routes, build identity, transition timing and any
  remaining stalls here. Check frame timing without screen recording as a control.

**Verification status, 21 December 2026**

Met: `ShellBottomBarMotionTest.hidingTheBarReleasesItsHeightAcrossFramesInsteadOfOneJump`
measures the content height the shell gives its NavHost and requires intermediate values while
the bar hides. Against the previous single toggle it fails with one recorded height, so a correct
final destination alone cannot pass it. Both `SettingsFlowTest` cases still pass on the A05s,
and UI name coverage passes with the new call site named.

Outstanding: the owner's frame-by-frame before and after comparison on the A05s, the Android Back
control and cancelled gesture as distinct paths from the toolbar arrow, and preservation of the
selected day, meal scroll position and Goals expansion across empty and populated synthetic
diaries. This Story stays In Progress until those are recorded here.

## Interdependency Order and execution selection

For December, FOODUS-011 is independent. Share the FOODUS-012 colour rules with
FOODUS-013. Coordinate FOODUS-013 and FOODUS-014 in `GoalsCard`, then verify
FOODUS-015 with both calorie priorities and both expansion states.

### October batch

Required integration chain: **FOODUS-005 → FOODUS-004 → FOODUS-007**, with FOODUS-007
also directly retaining FOODUS-005's data-preservation acceptance. FOODUS-009 has a
release-fact verification gate. No cyclic dependency or foodus-relay delivery wait
was identified for this batch.

Suggested sequential order within those constraints:

1. FOODUS-010: bounded credential-display correction.
2. FOODUS-005: investigate and fix the data-loss/energy mismatch before expanding scans.
3. FOODUS-003 and FOODUS-008: scanner interaction corrections, one at a time.
4. FOODUS-001 and FOODUS-002: onboarding/source access corrections.
5. FOODUS-006: shared Quick Add action visibility.
6. FOODUS-004: collection/selection behavior on the corrected payload contract.
7. FOODUS-007: final scan-flow completion and combined single/multi-item regression.
8. FOODUS-009: verified release content when its factual prerequisite is satisfied;
   release-history investigation can proceed earlier.

This is a selection order, not authorization to begin implementation. Blocked prerequisites
are not ready execution work. Default to sequential changes in scanner/Quick Add/navigation
because several Stories touch the same files. If work is later delegated in parallel,
assign disjoint files explicitly; one owner must coordinate shared route/model changes.
The isolated AI Settings correction is independent of the scanner chain, but independence
does not grant overlapping ownership of shared infrastructure.

## Verification and delivery assumptions

Keep cross-story regression with the implementing Stories and their plans:

- Scan → review → Quick Add → persistence → dashboard: FOODUS-004/005/007, including
  single/multiple selection, missing data, conversion, cancel, failed save, and no duplicates.
- Shared Quick Add: FOODUS-006 from direct/scan/create/edit/historical entry paths,
  preserving existing diary snapshots and promotion outcomes.
- Scanner interaction: FOODUS-003/008 across compact/larger screens, keyboard, camera
  permission, successful retake, and cancellation without losing the original image.
- Provider setup/navigation: FOODUS-001/002, fresh onboarding and existing configuration.

The project harness has no installed modules. Select meaningful automated checks and
device/emulator evidence per Story; use the documented JDK 21 Gradle checks when scope
warrants. No app build, live AI call, camera run, or device test was performed in this
planning task, and none of the reports is claimed runtime-reproduced here.

The effort range spans bounded single-screen corrections through a coordinated
response-model/route/form/persistence change. The critical integration path is
FOODUS-005 → FOODUS-004 → FOODUS-007; the unresolved multi-item handoff and any schema
requirements dominate its uncertainty. Release-ledger verification can block FOODUS-009
independently; obtaining representative devices or provider setup fixtures may add waiting.
There is no measured throughput or reproduced runtime baseline from which to give a
defensible duration range. Separate implementation effort from those waits and forecast
elapsed delivery after the first mapping investigation and multi-item design decision.

## Deferred work and next planning step

- No supplied ID is dropped or moved back to backlog. FOODUS-009's final content remains
  gated within this milestone until its release facts are verified.
- Unrelated [backlog work](../backlog/backlog-1.md), relay implementation, credential
  storage redesign, and a general food split/merge editor are not selected here.
- On B closure or reopening, maintain the combined current-numbered-milestone plus B
  count under the versioning policy; do not interpret B as a numeric version component.
- Next open item is [FOODUS-016](#foodus-016). Start with the Settings → Log
  transition and compare the nested exit before changing shared animation defaults.

## Refinement evidence

Planning source baseline: commit `9f24fe3aea2f417886e090c60e19d607f7554c06`, inspected
2026-10-24. Intake SHA-256:
`8978fbff2dcae05526b42d90ba15d0d8622ac2bb33c7c72a3741bc56ff45d16f`.
Static observations above are distinguished from reported behavior and final root causes.
Preserve the raw intake and historical numbered milestone paths when refining this batch.

Planning validation on 2026-10-24: all ten stable IDs and Not Started index/detail
statuses agree; the prerequisite order is acyclic; 68 local links/anchors resolve;
the intake copy matches the attachment byte for byte; all 1,131 protected tracked
files match their starting hashes; `git diff --check` passes. Independent evaluator
`/root/context_policy_review` returned PASS with no findings, including the generic
supplementary-version mapping rule. These are planning/structure checks, not evidence
of runtime bug reproduction or fixes. No implementation or commit was performed.

Owner clarification on 2026-10-24 supersedes the initial unmapped treatment: StoriesClosed
includes closed Stories in the current numbered milestone plus Milestone B's cumulative
closed Stories. The mapping is now adopted in the versioning policy. No Story status,
acceptance criterion, dependency, or app-version value changes with this clarification.

Commit preparation found three intentional Markdown hard breaks (two trailing spaces)
in lines 3-5 of the exact-byte intake header. Preserve these original bytes. All other
staged files pass the whitespace check; the intake has no other trailing-whitespace
findings. This is a documented source-format exception, not an application change.
