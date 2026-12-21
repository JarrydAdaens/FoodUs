---
name: milestone-4
description: Use diary evidence to make satisfying choices and review progress in FoodUs Wrapped.
metadata:
  version: "1.0"
  owner: "Jarryd Adaens"
  repo: "FoodUs (fork of maksimowiczm/FoodYou)"
---
# Milestone 4: Reflection

**In Progress** · [Roadmap](../design.md#milestones-index) · [Design](../design.md#reflection) · [20 December 2026 addendum](../dictations-tier-0/2026-12-20_addendum_reflection.md)

## Intent and completion

Help me decide what to change before a meal and see afterwards whether the change helped.
Logging stays fast and quiet. The Story Index here owns execution status. Dependency numbers
refer to this milestone. Reflection does not change the [delivery milestone](../design.md#product-generation-and-delivery-milestone).

Complete when a user can rate familiar foods, choose and reverse an alternative, allocate a
weekly exception, and use both reviews to connect logged choices with observed outcomes.
Require evidence for all 38 scenarios in §13, including the integration comparison and
owner review of genuine report examples. Test the entire flow with synthetic data, including
meal replacement with a token, recalculation after edits and unchanged allowances across
Log, suggestions and both reviews. Verify upgrades and runtime behaviour on the dedicated
physical Samsung Galaxy A05s under [project rules](../../AGENTS.md#commands-and-constraints).
Keep private validation material outside the repository. A missing dependency stays open.

The owner selected Reflection and X on 21 December. The addendum's agreed behaviour and
later corrections govern. Its proposed schemas, formulas, algorithms, command internals
and study leads remain proposals. Record policy choices and tests in the owning Story's
plan before fixing expected values. Scenario IDs below refer to the preserved addendum,
whose personal calorie target was redacted. Use the configured target.

## Story Index

| # | Status | Story | Type | Depends on | External evidence or decision |
| --- | --- | --- | --- | --- | --- |
| 1 | In Progress | [Food identity and planned meals](#story-1) | Feature | — | A05s install authorized 2026-12-21; schema 43→44 checks passed |
| 2 | Not Started | [Latest personal ratings](#story-2) | Feature | 1 | — |
| 3 | Not Started | [Calculated satiety defaults](#story-3) | Feature | 2 | Sourced calibration inputs |
| 4 | Not Started | [Meal satiety and bulk assignment](#story-4) | Feature | 2 | — |
| 5 | Not Started | [Convenience estimates and overrides](#story-5) | Feature | 2 | — |
| 6 | Done | [Session Undo and Redo](#story-6) | Feature | — | — |
| 7 | Done | [Global edit coverage](#story-7) | Refactor | 6 | Supported compensation for applicable remote edits |
| 8 | Not Started | [Rating controls, display and search](#story-8) | Feature | 4, 5, 6 | Original visuals for exact comparison |
| 9 | Blocked | [Compare health data routes](#story-9) | Research | — | Authorized device and real source histories |
| 10 | Not Started | [Local weight and activity import](#story-10) | Feature | 9 | Viable supported history route |
| 11 | Done | [Authentic report evidence](#story-11) | Research | — | Genuine examples for all three products |
| 12 | Not Started | [Comparable reports and owner selection](#story-12) | Research | 11 | Verified private dataset from 9 or 10 and owner feedback |
| 13 | Not Started | [Find alternatives on request](#story-13) | Feature | 1, 5 | Permission and map data boundary |
| 14 | Not Started | [Familiar alternatives and daily projection](#story-14) | Feature | 3, 8, 13 | — |
| 15 | Not Started | [Apply and reverse a replacement](#story-15) | Feature | 7, 14 | — |
| 16 | Not Started | [Weekly cheat-meal tokens](#story-16) | Feature | 1, 7 | — |
| 17 | Not Started | [Weekly and monthly evidence](#story-17) | Feature | 1, 10 | — |
| 18 | Not Started | [Grounded Wrapped commentary](#story-18) | Feature | 17 | — |
| 19 | Not Started | [Tap-through FoodUs Wrapped](#story-19) | Feature | 12, 18 | Selected report design |

## Delivery order and limits

1. **Start with Story 1.** Trace one saved Meal through two diary loads and a historical
   manual entry before choosing identifiers. Build 2, then 3–5 against that contract.
   Story 6 can start with an independent edit inventory. Use it for 7 and 8.
   Keep Story 7 on existing writers and Story 8 on new rating controls.
2. **Start evidence collection early.** Stories 9 and 11 can begin independently of
   ratings. Research can start now, but comparison needs authorized access to the source
   apps and device. Story 12 needs both the data and genuine reports. A verified local
   extract from 9 is enough for comparison while production import proceeds.
3. **Deliver meal decisions.** Follow 13 → 14 → 15 after their listed prerequisites.
   Token rules can proceed separately after 1 and 7. Integrate shared meal actions
   sequentially and test them together before release. All new edits must join Undo.
4. **Deliver Wrapped.** After 1 and 10, analysis and narration (17 → 18) can proceed alongside
   the private comparison (12). Story 19 waits for both. No final slide design in advance.

The longest meal paths span six Stories. Both 4 and 5 feed 8, and 5 also feeds 13.
Story 14 needs calibrated defaults from 3 alongside 8 and 13. Story 15 also needs 7.
Wrapped depends on both 9 → 10 → 17 → 18 → 19 and
the owner selection through 11 and 12. Neither path requires Multiplayer completion.
Only relevant remote operations depend on the relay contract.

Effort depends most on the identity migration, number of edit paths, calibration evidence
and accessible history. Reforecast after 1, 6 and 9. There is no reliable time range yet.
Permission, source availability, live sync observation and owner review add unknown elapsed
time independently of implementation.

## Stories

<a id="story-1"></a>

### Story 1: Food identity and planned meals

[Implementation and checks](../implementation-plans/milestone-4/story-1/plan.md) are in progress. The owner authorized the isolated test build on the A05s on 2026-12-21, clearing the earlier block. Schema 43 to 44 migration, recovery, repeated loads, move, edit and process restart passed there under the `.dev` application ID with synthetic data. Remaining acceptance is unverified.

A saved [Meal](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/fooddiary/domain/entity/Meal.kt) expands into separate entries. A [MealItem](../../app/src/commonMain/kotlin/com/maksimowiczm/foodyou/fooddiary/domain/entity/MealItem.kt) captures nutrition and may lack a source identity. A DiarySlot groups entries by time. Establish which entries belong to one planned meal, which reusable definition they came from, and how to distinguish plans from food eaten. A date alone cannot settle whether a meal was eaten.

Prove that two meals in one slot can be addressed separately. Trace Products, Recipes, Quick Add, repeated loads, provider refreshes and older snapshots through save, move and edit. Preserve established links across upgrades. Record ambiguous cases without guessing from a name, brand or slot. Verify unchanged historical nutrition and data-preserving recovery before adopting persistence changes.

**Acceptance references** R03

<a id="story-2"></a>

### Story 2: Latest personal ratings

Resolve by local user, exact entity and metric. Keep the latest personal value and origin separately from imported foods and versioned defaults. Personal zero overrides a calculated two. Missing, excluded and zero remain distinct. Fall back to a current default or compute one when eligible and possible.

Revise, restart and reset on one entry. All linked past and future instances reflect the current rating, while another user, a namesake, quantities, dates and nutrition remain unchanged. Reset reveals today's default for that entity alone. No vote averaging or durable rating history.

**Acceptance references** R01, R03, R05, R06

<a id="story-3"></a>

### Story 3: Calculated satiety defaults

Develop a replaceable, versioned food-level estimator. Evaluate available inputs such as protein, fibre, energy density and form against sourced calibration examples. Document coverage, missing-input handling and 0–3 thresholds before accepting outputs. Keep uncalibrated guesses out of production.

Vary serving size and count without changing stars. Change inputs or model version and refresh affected defaults and derived meal scores while preserving personal values. No GI dependency, hours-of-fullness prediction or satiety-per-calorie score.

**Acceptance references** R02, R04

<a id="story-4"></a>

### Story 4: Meal satiety and bulk assignment

A personal Meal rating wins. In the same action, fill only eligible constituents without personal ratings, including foods with calculated defaults. Preserve direct and inherited overrides, even zero. Later changes fill remaining gaps only. Reset affects only the selected Meal or food.

Otherwise average effective food values equally, independent of calories, grams and quantity. One and three give two. Exclude all drinks from the mean, including personally rated smoothies. Drinks start excluded and allow explicit individual ratings. Decide and test duplicate rows, missing or empty inputs, fractional display, aggregate styling and ordinary-drink bulk eligibility before release. Skipping drinks in bulk is a proposal.

**Acceptance references** R07, R08, R09, R10, R11, R12

<a id="story-5"></a>

### Story 5: Convenience estimates and overrides

Model time and effort to prepare, defrost, cook, order, collect or receive food. Test a demanding roast at zero and a low-effort ready option at three. Distinguish fallback two from an estimated two. Record estimation inputs and limitations. Personal 0–3 values on foods and Meals win independently. No automatic copy to ingredients. Evaluate Reset for convenience separately.

**Acceptance references** U12

<a id="story-6"></a>

### Story 6: Session Undo and Redo

[Implementation and checks](../implementation-plans/milestone-4/story-6/plan.md) include the isolated Samsung session and restart tests.

Inventory all editing entry points and define the session boundary. Put Undo and Redo on the left of the top row containing Settings. Keep both stacks in memory only. Prove exact reversal and replay of one edit and a compound edit, failure without partial writes, and close/restart with saved state intact and empty stacks. Verify how a new edit invalidates redo. Reading and navigation create no commands.

**Acceptance references** C04

<a id="story-7"></a>

### Story 7: Global edit coverage

[Implementation and checks](../implementation-plans/milestone-4/story-7/plan.md) cover existing local edits and the boundaries for future remote operations.

Route existing edits through the session mechanism. Check additions, deletes, moves, copy, quantities, renames, settings, imports, library edits, bulk workflows and applicable MCP writes against the inventory. Exercise retry, interleaved edits, rollback and sensitive state without logging command contents.

For remote effects, establish supported compensation with the owning service and test failure. [Private Multiplayer](milestone-3.md#story-12) permits local undo only for a shared diary entry. Never recall a transmission or change a recipient’s copy. Track unresolved paths as gaps. Every later editing Story must extend this inventory and prove undo/redo before closure.

**Acceptance references** C01

<a id="story-8"></a>

### Story 8: Rating controls, display and search

Place stars after kcal and before protein, fat and carbohydrate in results, entries and meal summaries. Extend the entry action sheet and Meal editor with separate decrease/value/increase rows and satiety Reset. Personal stars are red even at outlined zero. Personal bolts are green and visible only in editors and suggestions. Use outline and solid states, compact overlapping triples with the centre star in front, and no combined badge. Preserve the debug panel.

Sort by effective satiety with or without a query. Verify historical updates and that one Undo reverses a Meal rating and exactly its bulk assignments, while Reset leaves the foods alone. Test with controlled defaults while Story 3 proceeds. The §15 images are absent from this intake. Verify emblem geometry against the originals when available before claiming a match.

**Acceptance references** U01, U02, U03, U04, U05, U12, C03

<a id="story-9"></a>

### Story 9: Compare health data routes

[Route comparison](../implementation-plans/milestone-4/story-9/plan.md) requires authorized source histories and live arrival evidence.

Compare Samsung Health SDK and Android Health Connect against the actual Samsung Health watch activity and RENPHO app records. Establish the supported scale path. Check roughly four to five years of weight history separately from new arrivals. Compare walking and cycling, timestamps, units, fields, gaps, duplicates, delays, corrections, removals, permissions, SDK terms and distribution constraints.

Record a safe coverage comparison and justify the reliable route. If neither gives the history, investigate supported app exports and report the gap. A recent weigh-in cannot pass backfill. No Strava, direct Bluetooth, device reverse engineering or assumed RENPHO API.

**Acceptance references** P02, P08

<a id="story-10"></a>

### Story 10: Local weight and activity import

Using the demonstrated route, validate and backfill weight in kg and activity in metric units. Preserve source identity, observation time and local reporting date. Test incremental arrivals separately, including corrections, deletions, revoked access and repeated or overlapping feeds. One event counts once. Retire rejected sync paths. Decide scheduling and conflict rules from evidence.

Prove accurate coverage against source records. Never claim missing years. Exercise energy cannot change the main log's intake or allowance. Extra fields such as sleep and heart rate are outside required coverage.

**Acceptance references** P01, P02, P03

<a id="story-11"></a>

### Story 11: Authentic report evidence

[Verification](../implementation-plans/milestone-4/story-11/plan.md) · [Receipt](../_boss-runs/reflection-sequential/story-11.json)

Privately catalogue genuine report output from MyFitnessPal, Lose It! and MacroFactor. Verify the feature identity from visible evidence. Record source, access date, publication date when available, and exactly which metrics, charts, wording and flow can be seen. Keep originals alongside the catalogue outside this repository. Missing evidence remains a gap. No invented examples or substitute fourth product.

**Acceptance references** P07

<a id="story-12"></a>

### Story 12: Comparable reports and owner selection

Create three standalone private HTML adaptations using the same local FoodUs food, weight and activity dataset. Preserve demonstrated flow, metrics, chart types and presentation alongside each genuine example. Mark opaque calculations and missing data explicitly. Give sections stable IDs for keep, reject or adapt comments.

Collect owner selection notes before choosing weekly versus monthly content, slide order and charts. Keep the study, screenshots, data, adaptations and annotations outside this checkout. Promote only the resulting original FoodUs requirements to Design.

**Acceptance references** P07

<a id="story-13"></a>

### Story 13: Find alternatives on request

Open suggestions only from the meal-level Find alternatives action. Support planning weeks ahead. Start at current location when permitted and allow moving a map pin. Test denied access and a different planned destination. Resolve map privacy before using a provider. Offer one Cheap checkbox (unchecked leaves cost unrestricted), four convenience levels and brief optional context for time, cravings, venue and occasion.

Normal logging, including low satiety, never triggers advice. Preserve historical records and keep the token action distinct.

**Acceptance references** U06, U07, U08

<a id="story-14"></a>

### Story 14: Familiar alternatives and daily projection

Prefer relevant library and history matches. Consider additions, ingredient changes, another order at the same venue and full replacements. Test an outing where keeping the venue matters. Respect Cheap and desired effort. Compare calories and effective satiety independently. Validate any generated references and values, reject invented items and never rewrite ratings or silently create permanent library foods.

Show the meal calorie change separately from the projected day's excess against its configured target. For a day at 2,300 including a 700 meal, replacing it with 500 leaves 2,100. With a synthetic target of 2,050, show a 200 reduction and an inline 50 over warning. Keep it selectable regardless of activity.

**Acceptance references** U09, U10, P03

<a id="story-15"></a>

### Story 15: Apply and reverse a replacement

Apply a selection immediately without preview or confirmation. Replace only the intended planned entries. Test one Undo and one Redo across removals, additions, ordering and nutrition. A stale or failed operation must leave the original intact. Verify neighbouring entries, historical logs and saved definitions are untouched.

**Acceptance references** U11, C02

<a id="story-16"></a>

### Story 16: Weekly cheat-meal tokens

Offer three tokens each week, refreshed Monday without rollover. Spend explicitly and visibly mark the chosen meal. Never discount calories, alter ratings or hide the entry. Test fourth-token refusal and Monday refresh.

Settle scheduled-week allocation, refunds, deletion, moves between full and available weeks, and reset boundaries. Test future plans, replacement of a marked meal and undo/redo without double spending. Scheduling by meal week is proposed. Coordinate replacement tests with Story 15 at integration.

**Acceptance references** C05, C06

<a id="story-17"></a>

### Story 17: Weekly and monthly evidence

Calculate period totals, target differences, previous-period changes, daily consistency, recurring foods, fruit in supported units, weekends, high days and the night-eating slot. Compare walking, cycling and observed weight trends over suitable intervals. Verify local date boundaries, comparison denominators, differing month lengths and coverage.

Exclude future plans from completed consumption. Missing days are unknown. Omit unsupported fruit counts and weight changes. Never infer measured fat loss from intake. Test partial and absent feeds, repeated measurements and identical food totals with and without exercise.

**Acceptance references** P03, P04, P05

<a id="story-18"></a>

### Story 18: Grounded Wrapped commentary

Give a candid assessment, identify a specific pattern or plausible explanation and suggest what to continue or change. Reinforce evidenced successes even when a single weigh-in disappoints. Distinguish interpretation from observed facts without boilerplate or fixed causal stories.

Check dates, figures, comparisons, ratings and claims before display. Correct or withhold faulty output. Test invented measurements, generic praise, refusal, excessive hedging and disclaimer monologues without a crude word blacklist. Trace failures to their source and add synthetic regressions. AI use and processing boundaries require separate evaluation.

**Acceptance references** P04, P05, P06

<a id="story-19"></a>

### Story 19: Tap-through FoodUs Wrapped

Implement the selected charts, figures, comparisons and short commentary. Make a weekly review suitable for Sunday evening or Monday travel and a monthly review that explains longer patterns. Record period cutoffs, generation, cache invalidation and regeneration decisions. Notifications are undecided.

Walk through both cadences on the supported device with complete and sparse data. Trace claims to the analysis, demonstrate a useful next action, and confirm activity never offsets intake. Verify reading does not create an undo entry.

**Acceptance references** P03, P04, P05, P06

## Deferred work

The [minimum satiety filter](../backlog/backlog-1.md#story-15) and
[preview investigation](../backlog/backlog-1.md#story-16) remain low priority.
[Unused token rewards](milestone-x.md#x-001) and [GI/GL enrichment](milestone-x.md#x-002)
are ideas only. No existing backlog Story is a prerequisite. Alternatives can use
the current library while supermarket coverage expands separately.
