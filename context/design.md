---
name: design
description: Design specification for FoodUs - a personal, privacy-first fork of the Food You KMP/Compose food diary - covering architecture, principles, constraints, the context tier system, and the embedded milestones index.
metadata:
  version: "3.8"
  agentic_rails_source_version: "3.0"
  owner: "Jarryd Adaens"
  repo: "FoodYou (fork of maksimowiczm/FoodYou)"
---
# FoodUs - Design Specification

## Purpose of This File

This repository is **FoodUs**: Jarryd Adaens's personal fork of **Food You**, a free,
open-source, privacy-focused food diary and nutrition tracker (Kotlin Multiplatform + Compose
Multiplatform, Android-first). The repository and app were renamed from the upstream `FoodYou`
(interim brand "ACME Food App") to FoodUs on 2026-07-26, with applicationId
`io.github.jarrydadaens.foodus`; only the source namespace keeps upstream's
`com.maksimowiczm.foodyou` for clean merges. This file is the maintained design specification
for the fork.

This file is the Design tier: the maintained design specification covering the whole deliverable and
how it breaks into its largest pieces. It should synthesize relevant Dictation into stable project
direction. The **Milestones Index** lives as a subsection of this file (see below); the actual
Milestone documents are separate files under `milestones/`.

## Why This Fork Exists

**Motivation (owner's words, 2026-07-24).** Paid food trackers frustrate and disrespect the
customer. Apps like MyFitnessPal and LoseIt constantly nag for more money: after you have already
paid for a year of access or a feature, they hard-sell lifetime licenses, coaching upsells, and other
add-ons — and both take too many taps to log food. That treatment leaves the customer feeling
exhausted and disrespected rather than valued and served.

FoodUs exists to be the opposite: a food tracker that respects the user. Food You is already
free, open-source, privacy-first (no account required, all data stored locally), and ad-free, which
makes it the right base to build on. The upstream maintainer does not accept external changes, so
this fork produces a custom version of the application tailored to the owner's needs:

- **Replace MyFitnessPal and Lose It** as the household's nutrition trackers.
- **Own the data.** Years of paid diary data lives in those providers; this project recovers it into
  a master JSON format the owner controls, from which app-specific imports are generated.
- **Reduce logging friction over time** — AI-assisted logging (photo scanning, placeholder entries,
  smarter search) and quality-of-life changes layered on the solid local-first base.
- **Serve two users:** the owner's phone and his wife's phone. Every deployment and update decision
  must hold for both devices without data loss.

**Fork philosophy (constitutional — applies to all work):**

- All work happens on the fork's own branch; never assume upstream will take patches.
- Changes are complementary and additive, only very rarely structural.
- Changes must be easy to reapply when upstream pushes updates — minimize merge conflicts by
  design. LLM-driven implementation means perfection isn't required, but mergeability must always
  be kept in mind; unavoidable structural touches stay small and well-isolated.

**Guiding stance for this fork:**

- Respect the user. No nagging, no dark patterns, no upsell pressure.
- Preserve the privacy-first, local-first, no-account model.
- Keep it free and open-source (GPL-3.0 compliant).

**First working session (2026-07-24, complete).** Local Android toolchain stood up; app built and
deployed to an Android 16 emulator and to a physical Galaxy S22 Ultra. The live baseline exists;
the roadmap below (Milestones Index) captures the concrete scope synthesized from the initial
project seed dictation.

## Context Hierarchy

This is one of only two files in the framework allowed to state the numbered tier table (the other is [agenticworkflow.md](agenticworkflow.md)). Elsewhere, refer to tiers by name only.

| Tier | Document | Purpose |
| --- | --- | --- |
| 0 - Dictation | [dictations-tier-0/](dictations-tier-0/) | Raw dictation and supplemental design changes, before structure is imposed |
| 1 - Design | `design.md` | The whole deliverable, its largest pieces, and the Milestones Index subsection |
| 2 - Milestone | [milestones/](milestones/) | One coherent macro-feature or delivery outcome; contains the story list needed to deliver it |
| 3 - Story | Inside milestone docs, optionally staged first in [backlog/](backlog/) | Discrete work units (features, bugs, refactors) |
| 4 - Implementation Plan | `implementation-plans/<milestone-slug>/<story-slug>/plan.md` | The approach, acceptance, evidence, and continuation for substantial Story work |
| 5 - Phase *(optional)* | `implementation-plans/<milestone-slug>/<story-slug>/` | A safe slice of an over-large story |
| Support | [laws.md](laws.md) | Binding constitutional code quality and security laws; load relevant sections for implementation, security, architecture, or conflicts |
| Support | [agenticworkflow.md](agenticworkflow.md) | Context ownership and conditional workflow; load for planning, routing, status, or continuation |
| Support | [agent-thinking.md](agent-thinking.md) | Optional temporary scratchpad for long tasks |
| Support | [wiki/home.md](wiki/home.md) | Operational reference notes and cheat sheets |

The backlog (`backlog/`) is not a numbered tier. It is a staging pool — informally "Milestone -1" — of unscheduled stories before they are pulled into a milestone document. See the Milestones Index below and [agenticworkflow.md](agenticworkflow.md) for how milestone planning draws from it.

---

## Milestones Index

> Each delivery milestone owns its Story Index. X holds ideas until explicitly selected.

| Milestone | Document | Status | Why it matters | What it unlocks |
| --- | --- | --- | --- | --- |
| Milestone 1: Initialization | [milestones/milestone-1.md](milestones/milestone-1.md) | Complete | Gets the fork built, deployed, populated with the owner's recovered historical data, and in daily use, with a repeatable two-device update mechanism | A live, data-complete daily driver that Milestone 2 can safely customize |
| Milestone 2: Customisation | [milestones/milestone-2.md](milestones/milestone-2.md) | In Progress (reopened 2026-07-26) | FoodUs identity, AI-assisted logging, OCR-assisted nutrition labels and evaluation, a unified personal library in Settings, diary-slot bulk actions, phone-review refinements, ergonomics, adopted fixes, a developer UI name bar and an embedded Android MCP server | Faster logging, faithful label capture, reusable food management, measurable AI/OCR quality, source-oriented UI identification and Windows agent access to FoodUs workflows |
| Milestone 3: Multiplayer | [milestones/milestone-3.md](milestones/milestone-3.md) | In Progress (started 2026-07-28) | Cross-diary logging for the household pair — log a shared meal once and it lands in both diaries — via profiles, friends, two-person trusted groups, and a dumb encrypted relay | A multi-user FoodUs that stays local-first: the island broken in exactly one controlled place |
| Milestone 4: Reflection | [milestones/milestone-4.md](milestones/milestone-4.md) | Not Started | Use the diary to choose satisfying alternatives and understand changes over time | Personal ratings, reversible meal planning, weekly and monthly FoodUs Wrapped with weight and activity context |
| Milestone B: Bugs (supplementary) | [milestones/milestone-b.md](milestones/milestone-b.md) | Complete (2026-10-25) | Ten reported bugs and UX improvements covering onboarding, AI scanning, Quick Add, release history, and API-key masking | A dependable scan-to-diary workflow and clearer daily-use controls; closed B Stories add to the current numbered milestone's version count |
| Milestone X: Future Ideas | [milestones/milestone-x.md](milestones/milestone-x.md) | Open-ended | Remember possibilities without scheduling them | Explicit promotion to backlog or delivery when selected |

Keep this index in sync as milestones are added, completed, reordered, or reclassified. When a backlog Story is too large for one coherent work unit, promote it into this index as a new milestone.

### Product generation and delivery milestone

The owner's 2026-10-25 versioning decision identifies original Food You as Generation 1,
this FoodUs fork as Generation 2, and the multiplayer FoodUs direction with foodus-relay
as Generation 3. Current development advances to Generation 3 now; this does not assert
that multiplayer is complete or the relay is deployed. Those Milestone 3 gates remain open.

For product version derivation, the owner selects **Milestone 2** as the current delivery
milestone while its remaining Stories are open. Its closed Stories and Milestone B's closed
Stories contribute under the [versioning policy](versioning-policy.md). Milestone 3 work
can remain In Progress without changing that selection. Advancing the delivery milestone
requires an explicit owner decision recorded here; generation and milestone are independent.

---

## Executive Summary

**What it is.** Food You is a free, open-source, privacy-focused food diary and calorie/nutrition
tracker built with Kotlin Multiplatform and Compose Multiplatform. Android is the shipping platform
(Google Play alternative-free: distributed via F-Droid and GitHub releases); iOS targets exist in the
build but Android is primary. Current upstream version: 3.4.9 (GPL-3.0).

**Creator.** The upstream project is created and maintained by Mateusz Maksimowicz
([maksimowiczm](https://github.com/maksimowiczm) on GitHub). This repository is Jarryd Adaens's fork
of it — FoodUs — with its own shipped identity and upstream attribution. The
[versioning policy](versioning-policy.md) defines its adopted four-part product version
and the transition from historical three-part releases; upstream versioning remains attribution.

**Who it is for.** People who want to log what they eat and track calories, macros, and
micronutrients without accounts, ads, subscriptions, or upsells.

**What it does (owner's field assessment, 2026-07-24).** Fast, minimal calorie tracking with no
bullshit. No social features, no login, no sharing beyond CSV import/export. (Milestone 3
deliberately revises the first of these: FoodUs adds its own household multiplayer — cross-diary
logging over an encrypted relay — while keeping no-login and local-first intact; see "The
Multiplayer Exception" under Security and Privacy.) Easy to use; it
deliberately does not do exercise tracking, water tracking, or other adjacent concerns. It has
camera barcode scanning, optional open-data remote food databases (Open Food Facts, USDA FoodData
Central, Swiss Food Composition Database), recipe creation, personalized nutrition goals, and a
modular Material You home screen. All data stays on-device.

**Why this architecture is appropriate.** A single Kotlin Multiplatform codebase with Compose
Multiplatform UI keeps nearly all logic and UI in `commonMain`, with thin platform layers for
Android/iOS. Vertical feature slices with domain/infrastructure separation keep the app modular and
approachable despite living mostly in one Gradle module.

### Core Principles

- **Respect the user.** No nagging, no dark patterns, no upsells, no ads. (Fork's founding
  principle — see "Why This Fork Exists".)
- **Privacy-first, local-first.** No account, no telemetry; all diary data lives in a local Room
  (SQLite) database. Remote food databases are opt-in and read-only.
- **Focused scope.** Fast food logging, household cross-diary logging and personal
  [Reflection](#reflection). Read existing activity and weight for reviews only.
  Standalone exercise, water and shopping trackers remain outside the product.
- **Mergeable by design.** Fork changes are additive overlays that reapply cleanly over upstream
  updates (see "Fork philosophy").
- **Two-device reality.** Everything must work on both household phones, and updates must never
  lose local data.
- **Common code first.** Logic and UI live in `commonMain`; platform-specific code is a thin
  `expect`/`actual` and infrastructure layer.

### Reflection

The [20 December addendum](dictations-tier-0/2026-12-20_addendum_reflection.md)
extends the diary in two directions. Before eating, ask for a more satisfying or
lower-calorie option that still fits the occasion. Afterwards, use weekly and monthly
FoodUs Wrapped reviews to see what changed, what helped and what to try next.
[Milestone 4](milestones/milestone-4.md) owns acceptance and outstanding decisions.

- Keep each person's latest ratings in a local overlay keyed by identity. Show current
  ratings even on past entries while preserving their original quantities and nutrition.
  Personal values including zero always win. Satiety uses 0–3 stars independent of
  serving size, with red personal values directly after kcal. Convenience uses 0–3
  bolts with green personal values in editors and suggestions only. Preserve origins
  internally without repetitive warnings. Neither metric grades health.
- Ordinary logging stays quiet. **Find alternatives** favours familiar choices and
  respects the occasion. Compare calories and satiety separately. Over-target options
  remain selectable. Apply directly. Separately, three weekly cheat-meal tokens refresh
  on Monday without rollover and mark deliberate exceptions without changing intake.
- Global Undo and Redo cover every user edit for the current session. Undo restores
  a complete action, including bulk assignments. Reset clears one selected override.
  Closing the app drops both stacks and retains saved edits.
- Wrapped explains changes against prior periods and configured goals. Use observed
  scale changes and imported activity as context. Exercise never increases the food
  allowance or reduces reported intake anywhere. Missing observations stay missing.
  Ground commentary in verified figures and distinguish plausible explanations from facts.
- FoodUs owns rating resolution, token balances, calorie calculations and edits. If AI
  helps select alternatives or explain findings, validate its references and numbers.
  It cannot substitute its own ratings or change personal values.

### Domain Model (shared vocabulary)

The owner accepted this vocabulary on 2026-10-25. This section owns the target domain
language; source identifiers that still use earlier names are implementation debt.

| Domain/code concept | User-facing wording | Definition |
| --- | --- | --- |
| **Product** | Food | An individual nutritional item, including ordinary ingredients and packaged products. Nutrition is defined directly; brand, barcode, package weight, serving weight, and notes are optional metadata. Legacy metric facts use per 100 g/mL; Story 28 also supports explicit reference-serving facts without inventing metric quantities. |
| **Recipe** | Recipe | Ingredients and their amounts combined into a new composite item with a serving yield. Its nutrition is derived from its ingredients. Ordinary logging creates one portioned diary entry for the Recipe. |
| **Meal** | Meal / Meals | A named, saved, reusable bundle. Loading it appends each constituent as a separate diary entry; it does not merge the bundle into a new Recipe. A constituent may represent a Product, a portion of a Recipe, or a captured Quick Add entry. |
| **DiarySlot** | The configured name, such as Breakfast or Lunch | A named diary category with its time window and display order. It is a destination for entries, independent of a reusable Meal definition. |
| **DiaryEntry** | Entry, usually displayed by its item name | A dated record assigned to a DiarySlot, carrying a nutritional snapshot of the amount logged. It is distinct from the reusable definition and must preserve historical nutrition when definitions change. |

**Food** is friendly user-facing vocabulary, not a fourth domain entity. **Template**
is not a separate product concept. The accepted reusable-bundle type is now **Meal**,
superseding the earlier `MealTemplate` target name. Product, Recipe, and Meal remain
distinct concepts when presented together in the selected shared library. The owner
selected **Products** as that library's atomic-item tab label in Story 38; friendly
Food wording elsewhere remains valid.

For example, a Meal named "Usual breakfast" may contain an omelette Recipe and toast
from a Product. Loading it into tomorrow's Breakfast DiarySlot creates two DiaryEntries;
the omelette's ingredients remain combined inside its Recipe entry. Viewing or editing
a saved definition is separate from logging it.

#### Serving, portion, and quantity

A **serving** is a reference quantity: one serving of a Recipe or a defined unit of a
Product. A **portion** is the amount actually used or eaten, such as two servings or
150 g. Quantity and unit must be explicit where known. Recipe yield is how many
servings the complete Recipe makes; a diary portion is how much was logged.

These are semantic decisions, not authorization to introduce a new Portion class or
change numeric storage automatically. Existing `Measurement` types already represent
amounts in weight, volume, servings, or packages. Preserve unknown weights and units;
never invent a gram basis for a saved entry. Quick Add stores absolute nutrition totals;
its optional serving count and weight are descriptive metadata and must not silently
rescale those totals. A placeholder is an unresolved DiaryEntry, not another reusable
catalogue type.

#### Accepted Recipe calculation and editing contract

Story 27's [plan](implementation-plans/milestone-2/story-27-recipe-composition-portions/plan.md)
selects ingredient totals as the starting point. A Recipe portion of q reference
servings scales those totals by q / yield; a whole-Recipe/package fraction scales
its complete totals directly. Do not require a fabricated gram/mL basis as an
intermediate for serving nutrition. Nested Recipe serving portions use the same
rule, once at each composition boundary. Existing positive integer yield storage
remains; portions and ingredient measurements can be fractional.

A Recipe's aggregate metric basis is known only when all constituent amounts have
a complete compatible mass/volume basis. Never sum grams and millilitres or infer
density. Metric portions and per-100 Recipe facts require that known basis; mixed
ingredient Recipes can still use serving fractions when their ingredient totals
resolve. Unknown nutrient fields remain incomplete, not a partial sum or invented
zero. Legacy unavailable compositions stay readable as unavailable data. New
save/log/unpack operations reject invalid or unresolvable required amounts before
writes, with recoverable feedback.

The complete editor draft drives previews. Save validates candidate graph edges
and metadata/ingredients atomically, rejecting self/indirect cycles while retaining
valid shared branches; Cancel and failed saves preserve the prior definition.
Ordinary logging remains one captured Recipe entry. Explicit unpack validates and
atomically appends/replaces direct constituents using the Recipe portion fraction;
nested Recipes remain single constituents until explicitly unpacked themselves.
Historical Recipe snapshots require an internal calculation-contract discriminator.
Concrete baseline inspection showed that a mixed 100 g / 100 mL Recipe logged as
100 g displayed 150 energy units under the old calculation, while strict new basis
rules would make it unavailable. Unknown-nutrient aggregation also changes results.
The persisted composition and measurement alone cannot identify the intended rule.

Story 27 therefore owns an additive schema 39 → 40 migration adding a DiaryRecipe
snapshot calculation contract: existing rows default to legacy 0, fresh captures
from live definitions use current 1, and copying existing snapshots retains their
contract. Preserve recorded legacy nutrition through its frozen legacy calculation;
apply strict total-first/compatible-basis rules to new captures. Do not silently
reinterpret old contracts during reads, copy or unpack. New density/unit models,
live diary references and external relay/CSV/wire changes remain outside scope.
Keep schema 39 intact, verify all existing columns/IDs and new default 0 through
real migration/reopen tests. Story 24's separate nullable amount-metadata migration
will follow the accepted predecessor schema, expected 40 → 41.
The same migration also corrects the proven Recipe dependency-view defect: traversal
follows typed Recipe IDs, terminates on cycles, and cannot confuse a same-number
Product with a Recipe. Preserve the view identity/output contract and stored rows;
verify actual DAO queries and all consumers against the corrected ancestry meaning.
Implementation/acceptance remains owned by Story 27.

#### Current source names and implementation transition

| Existing identifier/role | Accepted target or planning requirement |
| --- | --- |
| `Product` and `Recipe` | Keep their distinct roles and existing creation/editing foundations. |
| `MealTemplate` and its related item, ID, repository, use-case, and UI names | Adopt the `Meal` family for reusable bundles, including `MealItem` and related names. Remove template terminology from this feature's UI. |
| Former diary-category `Meal` and category `mealId` references | Adopt `DiarySlot` and corresponding slot identifiers. Free the `Meal` name for the reusable bundle without confusing the two identities. |
| `DiaryMeal`, the category-and-entries aggregate | Story 25's plan selects `DiarySlotEntries` for this diary grouping/projection. It is not the saved reusable Meal. |
| Shared `Food` interface and related polymorphic APIs | Story 26 implements `NutritionalItem` / `NutritionalItemId` for the sealed Product-or-Recipe definition and typed identity. Product and Recipe remain distinct variants; synthetic Product/identity/snapshot acceptance is recorded in Story 26. |

Story 26's [plan](implementation-plans/milestone-2/story-26-product-terminology-portions/plan.md)
selects **NutritionalItem** as a shared reusable-definition role, not a fourth user
concept. It owns typed identity, display headline, canonical nutrition, liquid status,
optional known reference/total basis and supported portion resolution. Captured
definitions use **NutritionalItemSnapshot**, **ProductSnapshot**, **RecipeSnapshot**,
and **RecipeIngredientSnapshot** without live catalogue IDs. A dated, portioned
snapshot uses **NutritionalItemDiaryEntry**, distinct from generic DiaryEntry and
ManualDiaryEntry. Product-only provenance and remote errors use Product names.
Shared search/history/suggestion APIs use the selected role; UI Food wording,
upstream namespaces, legacy storage/serialized identities and external names remain.

[Story 25](milestones/milestone-2.md#story-25) delivers the DiarySlot/Meal separation and
DiarySlotEntries projection, with legacy persistence/serialization preserved and
synthetic upgrade/backup/navigation acceptance.
[Story 26](milestones/milestone-2.md#story-26) delivers the shared typed/snapshot
terminology and Product serving/basis/portion reconciliation with unit, real-Room,
actual-screen and historical-data acceptance.
[Story 27](milestones/milestone-2.md#story-27) delivers Recipe composition/yield, ordinary
snapshot logging and explicit unpack, with historical calculation preservation and
synthetic unit, Room, actual-screen and upgrade acceptance. [Story 24](milestones/milestone-2.md#story-24) delivers the selected Meals library/editor
and captured-portion model, with atomic save/update/load, preserved legacy data,
actual-screen workflows and production process-restart acceptance recorded in the
[batch completion record](_boss-runs/milestone-2-domain-meals-sequential/domain-meals-batch-receipt.json).
Implementation must handle the existing name collision coherently, update relevant
APIs/state/navigation/resources/tests, and preserve stable identities and serialized
meaning. Kotlin type renames must not implicitly rename Room tables or columns, break
backups, reassign entries to different slots, or lose saved bundles. Keep explicit
legacy storage mappings or use a tested data-preserving migration where needed.
Historical Story evidence, paths, and upstream source namespaces retain their identities.

A central Meals library/editor is selected in
[Milestone 2 Story 24](milestones/milestone-2.md#story-24), extending Story 13's delivered
save/apply/delete flow. It must share one saved collection with diary actions, support
rename and constituent editing with explicit Save/Cancel, and preserve existing diary
snapshots when saved Meals change. The [accepted implementation plan](implementation-plans/milestone-2/story-24-meals-library-editor/plan.md)
delivered an always-visible Meals action beside Settings in Home, a private Save/Cancel
draft, and one shared saved collection. MealItem stores absolute captured totals.
Retained item IDs/order and aggregate creation time survive atomic updates. Loading
validates one committed Meal and its destination, then appends each constituent as a
separate manual snapshot in one transaction, guarded against duplicate submissions.

Story 24 adds six nullable quantity-context columns in schema 40 → 41: MealTemplateItem
gets capturedPortionType/value plus descriptive servingCount/weightGrams;
ManualDiaryEntry gets capturedPortionType/value. Existing rows remain null. Known
portions use the existing Measurement types; legacy original amounts stay unknown.
A same-unit amount edit or explicit whole-portion scale changes captured totals once;
direct descriptive count/weight edits leave nutrition unchanged and clear a conflicting
known captured portion with explanation. Name/nutrient edits and no-op context edits
preserve quantity metadata. No density, missing basis, live source link or amount is
invented. New captures normalize incomplete nutrient fields to unknown before preview
and flat persistence, across all 43 fields; existing saved numeric values and Recipe
historical contracts remain unchanged. Schema 39 and accepted 40 exports are immutable.

The combined **Recipes, Meals & Products** library selected by the owner on 2026-10-26
is delivered in [Milestone 2 Story 38](milestones/milestone-2.md#story-38), Complete on 2026-10-27.
It replaces the Home Meals shortcut with a Settings row immediately below Daily goals.
The destination has search, Recipes / Meals / Products tabs, compact rows with nutrition
summaries and explicit reference quantities, and a bottom creation action for the active
tab. Products lists personal/custom items, including personal imports; existing provider
search remains separate. Definition creation/editing from Settings requires no diary
destination, while loading a Meal explicitly selects a day and DiarySlot. Existing
repositories, captured nutrition, Save/Cancel behavior and diary snapshot isolation remain
binding. This extends Story 24 without reopening it. The shared abstraction and diary-group
projection are selected above; the editor's unknown-portion contract is selected in its plan.
No third-party studies or extracted reference material belong in this context.

The second phone-review batch is delivered in [Milestone 2 Story 40](milestones/milestone-2.md#story-40), Complete on 2026-10-28.
Its food-entry date/time picker retains the session and changes the real logging day and
configured slot when time changes; date-only edits preserve a manual slot selection. Diary storage remains day/slot based. Selected AI review queues retain
their destination and expose their position beneath the Quick Add title. Existing snapshot,
selection, cancellation and save-success contracts continue to apply.

The owner also selected diary-slot bulk actions in
[Milestone 2 Story 39](milestones/milestone-2.md#story-39), Complete on 2026-10-26.
The DiarySlot ellipsis menu provides Delete All, Move to..., Copy to... and Copy From...
for all entries in the selected slot on the displayed diary day. Source/destination
selection allows a different day, slot or both. Copies append independent snapshots;
moves transfer the entries atomically; Delete All confirms and removes only that day's
entries in that slot. Existing destination entries, saved definitions, recorded nutrition
and unrelated history are preserved. Copy From also works into an empty slot. Same
source/destination selection is rejected, and existing Save Meal/Load Meal remain available.

The owner selected implementation in Milestone 2, ordered
[25: DiarySlot/Meal separation](milestones/milestone-2.md#story-25) →
[26: Product terminology and portions](milestones/milestone-2.md#story-26) →
[27: Recipe composition and portions](milestones/milestone-2.md#story-27) →
[24: Meals library/editor](milestones/milestone-2.md#story-24). Story 25 owns the existing
diary-group projection's naming decision, Story 26 the shared interface's naming and
Product portion contract, Story 27 Recipe yield/composition, and Story 24 legacy saved-
Meal editing semantics. The milestone owns each Story's acceptance and current status.
This selection records implementation work without changing the app version or closing
Stories. A combined catalogue hub and additional import/sharing features remain outside
this batch.


After the original batch and private APK delivery, the owner authorized
[Story 28](milestones/milestone-2.md#story-28) for faithful structured personal-library
import because the existing CSV path flattens Products/Recipes/Meals. The planned
extension must preserve declared nonmetric serving references, reported Recipe
nutrition independently of ingredient-derived facts, unknown yields and ordered inline
components, and Meal absolute snapshots/portion text. It remains local and additive;
existing diary/settings and legacy definitions/snapshots retain their meaning. A
FoodUs-owned format and synthetic fixtures belong in source; account-specific adapters,
raw records and derived personal packages remain private outside the checkout.
The [adopted plan](implementation-plans/milestone-2/story-28-structured-personal-import/plan.md)
selects explicit legacy-metric/reference-serving Product bases captured in snapshots;
separate reported Recipe panels and ordered inline components with nullable yields;
preserved calculation 0/1 plus an explicit reported snapshot mode; independent Meal
reported panels and immutable descriptive provenance; and a typed source-identity ledger
with atomic conflict rejection. Reported composition/reference edits require nutrition
review; ordinary derived behavior remains unchanged. Reported unpack is unavailable
in v1, snapshots never depend on live catalogue foreign keys, and CSV export cannot
mislabel unsupported serving-only facts as metric facts. The source uses a versioned
FoodUs-owned format, separate from private account adapters. Story28 passed Android
acceptance on 2026-10-26 with schema42 and private APK delivery. Original schema39–41
exports and historical calculation contracts remain unchanged. The package imports
the library, not diary history. Reported Unpack/structured export remain unavailable;
metric CSV rejects unsupported reference facts, and full native backup retains them.
See the adopted plan and final receipt for evidence and remaining platform/identity limits.

---

## System Architecture

### How the Pieces Fit Together

Three Gradle modules:

- `:app` — the application. Almost everything lives here, organized as vertical feature slices
  under `com.maksimowiczm.foodyou`: `food` (food catalog, search, remote database integrations),
  `fooddiary` (meal logging), `goals` (nutrition targets), `importexport` (CSV), `settings`,
  `changelog`, `poll` (in-app feedback polls), `sponsorship`, `theme`, `common` (shared
  utilities), and `app` (DI wiring, navigation, root UI, platform infrastructure).
- `:shared:barcodescanner` — camera barcode scanning (ZXing-based on Android).
- `:shared:resources` — shared localized string/image resources (Compose Multiplatform resources).

Each feature slice separates `domain` (entities, events, repository interfaces, use cases) from
`infrastructure` (Room persistence, Ktor network clients, remote-source adapters), with Koin
modules (`<Feature>Module.kt`) composing them. UI is Compose Multiplatform Material 3 with
Navigation Compose; state flows through ViewModels provided by Koin.

Kotlin targets: `androidTarget` (JVM 21), `iosArm64`, `iosSimulatorArm64`.

**External services and dependencies:**

- Open Food Facts — opt-in remote food product database (community open data; the owner intends to
  hold an account and contribute data back)
- USDA FoodData Central — opt-in remote food composition database (user-supplied API key)
- Swiss Food Composition Database — opt-in imported food composition data
- AI model endpoint (Milestone 2) — any OpenAI-compatible endpoint (OpenRouter default), called
  with a **user-entered** API key, endpoint, and model configured in the AI settings screen
  (2026-07-26 addendum; supersedes the original baked-into-private-builds key design), for
  photo-based food identification and search-query generation. See "Security and Privacy" for
  the boundary this creates.
- OCR provider (Milestone 2, candidate adapter implemented; opt-in runtime accepted, live acceptance pending) — a separate optional nutrition-label
  extraction capability, initially OCR.space, with its own on-device endpoint/key settings.
  It receives label images only after the configured vision model routes them to OCR.
  The same existing AI endpoint/model subsequently parses recognised text; no classifier-model
  setting or second generic AI configuration is introduced. See the OCR pipeline below.
- FoodUs relay (Milestone 3, planned) — a self-hosted, deliberately dumb store-and-forward
  message relay ("post office") that ferries sealed, end-to-end-encrypted envelopes between
  household devices for cross-diary logging. It holds only GUIDs, public keys, friend codes,
  block relationships, and per-GUID queues of ciphertext (swept after 30 days) — no accounts,
  no login, no diary data in the clear. The relay lives in its own repository,
  **foodus-relay** (ASP.NET minimal API + SQLite behind Caddy TLS on a self-hosted droplet),
  which owns the wire contract this app conforms to. The relay endpoint URL is user-entered in
  settings and never ships in code or repo. See "The Multiplayer Exception" under Security and
  Privacy.
- No other backends. No analytics, crash reporting, or account services.

### Repository Structure

```text
FoodYou/
|-- app/                        # main KMP application module
|   `-- src/{commonMain,commonTest,androidMain,androidInstrumentedTest}/
|-- shared/
|   |-- barcodescanner/         # camera barcode scanning module
|   `-- resources/              # shared localized resources module
|-- gradle/libs.versions.toml   # version catalog (single source of dependency truth)
|-- context/                    # agentic rails context tiers (this framework)
|-- harness/                    # verifiers, gates, sensors for agent workflows
|-- dev/                        # upstream dev scripts/assets
|-- docs/                       # upstream docs
|-- metadata/                   # F-Droid/fastlane store metadata and screenshots
|-- flake.nix / justfile        # upstream nix + just developer tooling
`-- README.md
```

---

## Processing Pipelines

### Food Logging (core journey)

1. User picks a meal/day in the diary and searches for a food (local catalog first; opt-in remote
   sources via Ktor if enabled) or scans a barcode with the camera.
2. Selected food + portion is written to the local Room database as a diary entry.
3. Home screen cards and goal screens recompute calories/macros/micros reactively (Flow → Compose).

### Data Portability

1. Export: diary/food data serialized to CSV and shared via the platform share/storage APIs.
2. Import: CSV parsed and merged into the local Room database.
3. No cloud sync exists; a device's database is the single copy.

### OCR-assisted nutrition capture

The owner selected the [25 October OCR addendum](dictations-tier-0/2026-10-25_milestone-2_ocr-assisted-nutrition-capture.md)
for Milestone 2 on 2026-10-26. [Stories 30–37](milestones/milestone-2.md#ocr-delivery-order)
own implementation and acceptance; this section owns the maintained design. The original
attachment remains exact intake evidence. Story 30 shared contracts passed acceptance on
2026-10-29. Story32 settings, default-off configuration and explicit synthetic testing are
also accepted. Story33 standalone single-call route/transport component is accepted against
fixtures; Story34 strict source-grounded label parsing is also accepted against controlled
fixtures. Story 35 opt-in production integration, explicit quantity review and data-preserving ingestion are also accepted against unit and physical-phone checks, including minified runtime in an isolated test package. Live routing/label quality and provider acceptance remain outstanding under Stories 31, 36 and 37.

| Configuration / image | External work for one successful submission | Result |
| --- | --- | --- |
| OCR enabled and configured; ordinary food | One vision request: classify and estimate together | Existing multi-food review results; no OCR request |
| OCR enabled and configured; nutrition panel | Vision classification → OCR image extraction → text-only AI parsing | Validated label facts enter the existing review/ingestion flow |
| OCR off or unconfigured | Existing AI-only image request from the start | Existing AI behavior stays available; disclose OCR availability before submission |

The unavailable-OCR row resolves the addendum's compatibility requirement: do not classify a
label into a null result and then silently issue another AI call. OCR is off by default and
never a prerequisite for the existing AI feature. Once an enabled label pipeline begins, an
OCR/parser failure is a recoverable stage-specific error, not an automatic vision fallback.
An explicit future fallback action is outside this selection.

**Routing and shared contracts.** The first enabled vision request distinguishes
`nutrition_label` (no nutrition payload; proceed to OCR) from `food_estimate` (the existing
food collection in the same response). Incidental text/branding is not a label. Mixed images
with a real readable nutrition panel prefer the label route. Reject unknown modes, contradictory
payloads, malformed JSON and unusable results before proceeding. Keep the accepted multi-food
selection/partial-rejection behavior; do not replace it with a single-item-only schema.
Text search and barcode lookup remain separate.

`NutritionResult` in the intake is conceptual: the actual scan boundary is `AiFoodScanner`,
`AiScanResult.Success(estimates)` and `AiFoodEstimate` under `ai/domain`. Those estimates are
absolute totals for the pictured portion; serving count/weight are descriptive, not multipliers.
`NutritionFacts` and the Story 28 `ReportedNutrition`, `PortionDescription`, `MetricUnit` and
reference-serving Product contracts already represent other useful nutrition/reference concepts.
Story 30 must settle and test their mapping before adapter/orchestration implementation.
Use the existing nutrient vocabulary and a common review contract, with additive source/basis
metadata if necessary; do not introduce a parallel OCR nutrient schema or blindly put per-100
numbers into absolute scan totals.

Preserve per-serving, per-100 g, per-100 mL and other explicit references, units and column
association. Convert only through explicit compatible quantities using deterministic existing
code; never infer density, serving size, grams, food identity or missing nutrients. Unknown
stays null/unknown; a printed zero stays zero. Required display fields without printed values
need a clearly neutral presentation or review requirement, not an invented label fact.
Unresolved basis/quantity must be visible in review and cannot silently become loggable totals.
Historical diary snapshots and Product/Recipe/Meal calculation contracts remain unchanged.

**OCR boundary.** Define a provider-neutral image/config → recognised-text/result boundary in
the existing domain/infrastructure pattern. Provider DTOs stay inside the adapter. OCR.space
is the initial implementation: HTTPS POST multipart file, `apikey` header, suitable language
default, no word-coordinate overlay/searchable PDF. Read `ParsedResults[].ParsedText` only
after checking both provider and file parse status. Partial/empty results must not masquerade
as a complete label. Distinguish transport, provider/API, parse, unusable-text and usable-text
outcomes; preserve bounded processing metadata. No provider price/upload quota becomes a
core domain constant. Provider-specific compression, image validation and current limits
belong to the adapter; reuse existing image preparation unless controlled evaluation shows
it loses readable label detail. Bound image, response and recognised-text sizes.

The [official API documentation](https://ocr.space/ocrapi), checked 2026-10-26, confirms this
POST/header/text/error contract. Engine/language options and operational limits must be
rechecked when the adapter is implemented; this design does not fix a subscription tier,
quota, price or OCR engine in perpetuity.

**Text parsing and prompts.** The label parser calls the existing configured AI endpoint/model
with recognised text and the authoritative output contract, without an image. Map supported
facts; do not estimate, repair by guessing, transpose columns or invent serving sizes. Keep
source text delimited as untrusted data, not instructions. Retain the existing personal-data-free
machine prompt, user-system-context and per-scan-hint separation; user context cannot turn
label parsing into estimation or override schema/basis constraints. Validate output and
explicit unit conversions before any review item or history write. Wrong-basis errors are
critical regression cases. Do not claim prompts alone prove factual accuracy.

**Orchestration and recovery.** Resolve a coherent configuration for each submission so both
AI steps use the same selected endpoint/model. Initial AI failure/invalid routing triggers no
OCR. OCR failure or insufficient text triggers no parser request; parser/schema failure stays
distinct from extraction success. Cancellation stops later stages, and stale/duplicate results
must not create review items or diary entries. Retain the captured image for retry/retake and
preserve existing multi-food review, selection, Quick Add editing, Save/Cancel, and successful
single-save navigation. Explain label-derived versus estimated results and OCR availability
without exposing implementation detail that does not help the user.

**Settings.** Add a dedicated OCR sub-page beside AI, with enablement, provider (initially only
OCR.space), editable default endpoint `https://api.ocr.space/parse/image`, masked API key with
the existing reveal-eye behavior, and an explicit configuration test. Distinguish disabled,
incomplete, valid and failed configuration. Validate endpoint/provider inputs; blank/clear and
restart/reactive behavior follow existing preferences patterns. Configuration testing uses
local validation and, where practical, an explicitly disclosed tiny synthetic request; never
upload the current user photo merely to test settings. Report what was actually checked, not
an unwarranted guarantee of OCR accuracy. Internal provider knobs stay out of the settings UI.

The evaluation harness is specified under [Testing Policy](#aiocr-evaluation-harness).
Receipt/menu/general-document OCR, barcode redesign, automatic OCR for all images, another
AI endpoint/model setting, enterprise deployment, queues and throughput tuning are out of scope.

### Historical Data Recovery (Milestone 1)

The owner's years of MyFitnessPal and Lose It data are recovered into a **master JSON format** —
an app-independent canonical store the owner controls, covering custom foods, recipes, meals, and
diary entries per the domain model. The format is deliberately mutable while both datasets are
ingested (LLM-assisted, fast-and-messy copy-paste extraction; no third-party exporters). An export
script then generates Food You-format CSV from the master JSON for import into the app. The master
JSON remains the canonical source; app-specific formats are generated exports.

---

## Configuration

### Primary Configuration

- `gradle/libs.versions.toml` — version catalog: fork version (`fork-version-name`,
  the shipped versionName under the adopted policy and its legacy transition), upstream version-name kept as
  derived-from metadata, versionCode, SDK levels
  (min 28, compile/target 36), and every dependency version. Change dependencies here, not in
  build files. [FoodUs Versioning Policy](versioning-policy.md) owns the release version rules.
- `app/build.gradle.kts` — KMP targets, build types (`release` minified, `devRelease`,
  `miniDevRelease`, `preview` with `.preview` app-id suffix), Room schema dir, BuildConfig.
- `gradle.properties` — JVM memory, configuration cache, build cache.

### Machine-Level Configuration

- `local.properties` — `sdk.dir` pointing at the local Android SDK (untracked).
- JDK 21 required. Local toolchain paths for this machine are recorded in agent memory, not in the
  repo.

### Secrets and Credentials

None in the repository. Credentials in the system:

- The optional USDA FoodData Central API key, which the user enters in-app and which is stored
  on-device.
- The AI endpoint key: **user-entered in the AI settings screen and stored on-device**, like the
  USDA key (2026-07-26 addendum). This supersedes the original baked-into-private-builds design
  and dissolves its open secret-injection question — no AI credential ever exists in the
  repository, CI, or any build. The build-time `foodus.ai.*` BuildConfig fallbacks remain for
  developer convenience only and must stay blank in anything public.
- The OCR provider key: user-entered only in the OCR settings page, off by default and stored
  with the existing AI-key preferences/protection pattern. That pattern is DataStore-backed;
  do not describe it as encrypted storage without implementation evidence. No OCR key ships
  in source, builds or CI. Evaluation keys come from environment variables; config contains
  variable names only. There is no OCR BuildConfig credential fallback selected.
- The relay endpoint URL (Milestone 3): **user-entered in settings and stored on-device**, in
  the same spirit as the AI endpoint configuration. Not a credential, but deliberately private:
  the owner's relay address is never published in code, repo, docs, or builds (2026-07-27 relay
  seed dictation). Anyone else running the published app points it at their own relay.

Release signing is the app distributor's concern (upstream signs F-Droid/GitHub releases; this
fork uses debug signing locally until the Milestone 1 update-mechanism story decides distribution).

---

## Application Layers

Within each feature slice (and the app as a whole):

### UI (Compose Multiplatform)

Material 3 (Expressive) screens, ViewModels, and navigation in `commonMain`. Theming via
MaterialKolor dynamic color; reorderable home cards; shimmer loading states.

### Domain

Pure Kotlin entities, events, repository interfaces, and use cases per feature slice. No Android or
framework types.

### Infrastructure

Room database (+ Paging), DataStore preferences, Ktor HTTP clients (OkHttp engine on Android,
Darwin on iOS), and adapters for Open Food Facts / USDA. Koin modules bind infrastructure to domain
interfaces.

### Platform (`androidMain` / `iosMain`)

Activity/entry points, permissions, camera/barcode integration, platform SQLite driver
(requery sqlite-android), share/file APIs.

---

## Security and Privacy

**Planned Android MCP server ([Milestone 2 Stories 41–47](milestones/milestone-2.md#story-41)).**
The user starts an off-by-default listener on the phone's selected LAN interface. Windows
Codex sessions connect directly over Streamable HTTP at `/mcp`. The adapter uses
the same application services and local stores as the UI. No relay, tunnel or hosted
agent is involved. Scope includes deletion, restore and streaming entire database copies.

**Owner-approved development exception, 19 December 2026.** The owner explicitly deferred
caller authentication, authorization and transport encryption for this iteration under
the acknowledged-exception rule in Laws §8. Use direct HTTP without a token or pairing.
Any reachable client can read, change, delete or download all exposed data. Traffic is
visible on the network. Make the risk visible before local Start. Use a trusted private
network with isolated test data. Preserve explicit Stop, validation, transaction safety
and existing consent for external processing. Never expose credentials, private keys,
private relay settings or raw preference stores. Use explicit backup allowlists.
Revisit authentication and transport protection before wider distribution. Codex is
the sole Windows client. Test concurrency with independent Codex sessions.

### Existing data boundaries

- **Reflection (planned).** Prefer local, permissioned app reads. Keep ratings, location,
  diary and health records private. The scan, OCR and relay permissions below do not
  authorize disclosure to a map service or remote model. Resolve any proposed outgoing
  fields, recipient, user action and protection before enabling such a path. No new
  cloud diary or health relay. Keep competitor evidence, local-data HTML and private
  annotations outside this checkout, including ignored directories. Only FoodUs-owned
  decisions and safe, synthetic regression cases belong here.

- All user data is stored locally in Room (SQLite) and DataStore on the device. No account, no
  cloud sync, no telemetry, no ads. (Once Milestone 3 lands, the relay additionally holds
  profile metadata — GUIDs, usernames, public keys, friend codes, block relationships — and
  transient sealed ciphertext; never diary data in the clear. See "The Multiplayer Exception"
  below.)
- Remote food databases are opt-in, disclosed at onboarding with their own terms, and used
  read-only over HTTPS.
- Secrets include the optional USDA API key, user-entered AI endpoint key, and selected optional
  OCR provider key, all stored on-device (see Configuration; the baked-key design was superseded
  2026-07-26). FoodUs introduces no account/login system for OCR.
- **AI boundary (Milestone 2).** The AI logging features send data off-device by design:
  downscaled food photos and short meal descriptions go to the user-configured model endpoint
  under the user's own API key. Prompting is three-layered (2026-07-26 addendum): a baked
  developer prompt containing **no personal data** (task framing and output shape only), an
  optional user-authored system prompt holding all personal context (stored on-device), and an
  optional per-scan hint. This is a deliberate, owner-chosen exception to the local-only stance,
  acceptable because the key is the user's own and both users are informed household members. No
  other data leaves the device through that feature, and nothing is sent without an explicit user action (Ask AI /
  AI search / Submit). (Milestone 3 adds a second explicit-action send path: Save to Group
  transmits sealed food entries via the relay — see "The Multiplayer Exception" below.)
- **OCR boundary (Milestone 2, selected).** Enabling/configuring OCR discloses that a submitted
  label image goes to the chosen OCR provider after AI classification; recognised text then
  goes to the configured AI endpoint. This is a second recipient within the explicit Submit
  action, not diary sync or background transmission. Use HTTPS, scope credentials to the
  selected endpoint and prevent redirect/header leakage. Keys, auth-bearing URLs, photos,
  raw OCR text and provider bodies must not leak into production logs, exceptions, UI-name
  dumps, context, evaluation configs or reports. Settings masks/reveal resets follow AI-key
  privacy behavior; errors expose safe stages/categories, not raw provider messages.
  The [provider privacy policy](https://ocr.space/privacypolicy), checked 2026-10-26, states
  uploaded API documents are removed after processing and access IPs are retained for a
  month. Treat these as provider statements, not FoodUs guarantees; disclose the external
  boundary and link current terms. No searchable-PDF output or FoodUs-hosted backend is selected.
- **The Multiplayer Exception (Milestone 3).** The app's "island" stance — fully local, no
  external services of its own — is broken in exactly one controlled place: a self-hosted,
  deliberately dumb **store-and-forward relay** that ferries messages between household devices
  so a trusted pair can log into each other's diaries. The durable decisions
  (2026-07-27 dictation):
  - **Relay, not cloud.** Each person's Room database stays the sole source of truth on their
    device. The server is a transmission vector between databases — a post office parking sealed
    envelopes addressed to a GUID until the recipient collects them. No accounts, no login, no
    server-side backup, no web/companion clients. Undelivered messages sweep after 30 days.
  - **End-to-end encryption.** Every profile generates an asymmetric key pair; senders encrypt
    each packet with the recipient's public key before it leaves the device. The server stores
    only ciphertext it cannot read (a breach yields ciphertext, usernames, and GUIDs). Key
    distribution rides the friend-code lookup: becoming friends *is* the key exchange. Known,
    accepted weakness: a malicious server could substitute public keys (MITM) — theoretical for
    a self-hosted household relay; Signal-style safety numbers are a backlog stretch item.
  - **Private keys in the Android Keystore** — hardware-backed, never in the Room database,
    DataStore, any file, or any backup. Database backups stay fully portable; the private key
    deliberately is not.
  - **Keys live and die with the device.** On device loss, restore the database backup (keeping
    GUID and social graph), generate a fresh key pair, and re-announce it; friends' devices pick
    up the new key on next poll. In-flight messages to the old key are unopenable and lost —
    acceptable by design for throwaway diet packets under the 30-day sweep. The security model
    is never weakened to protect data already judged disposable.
  - **Poll on app wake, no push.** No background polling service, no Firebase Cloud Messaging —
    Google stays out of the privacy story. Latency (you see the shared meal next time you open
    the app) is acceptable for non-time-critical diet data.
  - **Separate repo owns the contract (2026-07-27 relay seed dictation).** The relay is built
    in its own repository, **foodus-relay** — ASP.NET (C#) minimal API + SQLite behind a Caddy
    TLS front door on a self-hosted DigitalOcean droplet (Sydney). That repo owns the wire
    contract as a written specification (envelope shape, endpoints, auth scheme); this app is a
    client that conforms. App-side envelope data classes are hand-written to match the spec —
    no submodules, no shared schema machinery. When the contract changes, both sides change in
    the same sitting.
  - **User-entered relay URL.** The relay endpoint is configured by the user in a settings
    surface (same spirit as the AI endpoint settings) and the owner's instance address stays
    private — never in code, repo, or docs. Strangers running the published app stand up their
    own relay.
  - **Versioned, tolerant wire protocol.** Every packet carries an envelope version stamp; the
    app refuses an unknown version loudly (a Notification Center event, never a silent drop).
    Deserialisation ignores unknown fields and treats absent fields as "not provided", so the
    contract can evolve additively without breaking un-updated phones. The relay exposes a
    version/capability endpoint; the app hides or greys relay-backed features the connected
    relay doesn't report — a phone that updates before the server deploys waits gracefully.
  - **HTTPS only, server leads.** The app talks to the relay exclusively over HTTPS via its
    existing Ktor client stack. Deployment ordering is constitutional: the relay deploys first,
    the app follows — new server capability sits dormant until the app consumes it.
  - **Two rooted agents, owner as human relay.** Each repo has its own agent rooted in its own
    laws and context. Agents read across the repo boundary freely but edit only at home;
    contract changes are proposed via reports, adjudicated and carried across by the owner, who
    also enforces deployment sequencing. Cross-repo features are paired stories sharing a
    common slug, with a one-way versioned dependency note pointing app → server.
  - **Open question (owned by foodus-relay):** relay endpoint authentication — "no accounts"
    still requires proof of GUID ownership (likely request signing with the device key pair,
    plus replay protection) so a known GUID cannot be drained, re-keyed, or impersonated. Once
    open in app Story 3.3 (relay architecture decisions; Story 3.4 before the 2026-07-29
    re-enumeration), this now resolves in the foodus-relay repo's first milestone, along
    with friend-code minting authority, the friend-code charset, and the exact wire contract.
    Stack and hosting, formerly part of the same open set, were resolved 2026-07-27.
- These properties are constitutional for this fork: changes that add tracking, accounts, or
  nagging violate its founding purpose.

---

## Observability

No analytics or crash reporting by design. Debugging is standard Android tooling: logcat, Compose
UI tooling in debug builds, and adb against the dedicated physical test phone. The only FoodUs-owned server-side component is
the planned Milestone 3 relay; its operational needs (health checks, sweep verification,
monitoring) are owned by the foodus-relay repository.

The selected OCR pipeline adds local, content-free per-step measurements: step/provider/model,
start timestamp, duration, success/failure stage, available prompt/completion/total tokens,
estimated AI and OCR cost components with explicit currency and price/plan provenance, provider
processing time and image bytes supplied to each image step. A documented free component may
be zero; missing usage/pricing/timing stays unavailable/null. Combined cost is incomplete or
unavailable when a component is unknown, never an AI subtotal presented as the full pipeline
cost. Do not fabricate zero cost or OCR token counts. No analytics transport or persistent capture history
is introduced. Raw images/OCR text are transient in production. Controlled evaluation may
retain its fixture outputs locally; that exception does not cover private diary images.

[Milestone 2 Story 29](milestones/milestone-2.md#story-29) adds an off-by-default developer
UI name bar available in released builds. A roughly three-second deep press identifies a
visible element; Copy exports its identifier, optionally with detailed hierarchy, fully
qualified component/composable and owning symbols, and repository source locators. The output
prioritizes agent comprehension and finding the implementation; verbose structured text such
as XML is acceptable. While enabled, holds are reserved for inspection; disabling the bar
restores normal long presses, per the owner's 2026-10-26 interaction decision. The naming pass
and runtime proof of suppression/restoration belong to that Story.
Export describes UI structure without credentials, private relay addresses, or diary/field
contents, and introduces no automatic transmission. Supplemental agent tooling is conditional
on demonstrated need.

---

## Testing Policy

Follows the repository's unit-testing limits rule: tests serve the change, not coverage numbers.

- `commonTest` — kotlin-test with Room testing + bundled SQLite for platform-neutral logic
  (nutrition math, parsing, mapping, use cases).
- `androidInstrumentedTest` — AndroidX test runner/JUnit for behavior needing a real Android
  runtime.
- Bug fixes should carry a reproducing test when practical. Validate UI and visual behavior
  manually on the dedicated physical test phone.

As of 2026-12-15, local Android runtime testing and deployment use the dedicated physical
Samsung Galaxy A05s (SM-A057F, last verified on Android 15/API 35) exclusively. See the
[device rule](../AGENTS.md#commands-and-constraints) for targeting and blocked checks.
Prior use of this phone is recorded in the [Milestone B acceptance evidence](implementation-plans/milestone-b/foodus-001/plan.md#final-acceptance-and-delivery).

### AI/OCR evaluation harness

Stories 36–37 deliver one project-specific `harness/nutrition-eval/` module with README,
config, PowerShell entry points, offline self-test and documented stable exit codes. Register
the module and its trigger only when implemented. Keep the owner's explicit data paths:
`harness/eval-data/<case>/{image.jpg,expected.json}` and
`harness/eval-results/{models,ocr,pipelines}/<safe-subject>/<unique-timestamp>/`.
This selected shared data/output layout is the documented exception to module-local truth/runs;
machinery remains in the module, and result-root ignore rules keep all runtime output out of git.
Do not create loose root scripts merely because the intake lists illustrative script names.

Start with approximately five real label photos and five ordinary food photos. Use controlled,
lawfully reusable, non-sensitive fixtures with provenance, immutable image hashes, and manually
checked expected facts. This request supplies no images or credentials. Corpus collection and
live provider evaluation are explicit delivery prerequisites, not results that can be invented.
Expected truth includes route, nutrient units, explicit basis/reference and scoring metadata;
meal cases test semantics/schema or declared broad tolerances, never pretend exact nutrition.
Private household material and third-party app studies stay outside the public checkout,
including ignored directories. No expected file changes during execution or grading.

| Lane | Work | Evidence |
| --- | --- | --- |
| A: vision | Configured vision classification + direct food estimate | Route accuracy, schema validity, latency, available tokens/cost |
| B: OCR | Label images → provider text only | Printed-fact recovery, numeric/unit/basis corruption, missing facts, repeated-run stability |
| C: OCR + parser | Label image → OCR → text-only AI parse | Structured accuracy, separate OCR/parser and total latency, tokens/cost, critical errors |
| D: vision-only label baseline | Known label image → direct vision nutrition result | Comparable accuracy, basis safety, latency/cost; evaluation-only, not a silent production fallback |

All lanes reuse the production schema/prompts/adapter behavior through a maintained shared
execution seam or prove parity; do not benchmark an unrelated reimplementation. A and C use
one configured AI model per candidate; no hidden classifier model. Lane C measures extraction
and parsing separately; its trace must state whether routing is included so comparisons do not
hide classifier overhead. Wrong routes remain failures and cannot simply disappear from averages.

With a config argument, run noninteractively. Without one, a small Windows WinForms launcher
selects lane, AI endpoint/model slug, OCR provider/endpoint, cases and repeat count, then calls
the same execution code. Config includes threshold and explicit cost metadata; secret values
come only from referenced environment variables. Validate paths, filters, counts, URLs and
required secrets before network work; fail clearly on invalid/missing setup. Operator-started
live runs are bounded and explicit; deterministic mock/self-test operation needs no paid service.

Separate run from grade. A raw run saves a redacted `run-config.json`, per-case `actual.json`,
`trace.json`, and label-lane `ocr.txt`. Record each actual external call, including purpose,
provider/model, start/duration/status, available usage, separate AI/OCR estimated cost components,
OCR processing time and image bytes. Cost includes explicit currency and price/plan provenance.
Track end-to-end duration, schema/prompt/fixture versions and any operational settings affecting
comparability. Preserve raw outputs immutably so grading changes require no new API calls.
Results may contain controlled fixture text, never keys, headers or unredacted secret-bearing URLs.

Offline grading produces per-case `grade.json` and `summary.json` with 0–100 scores, configured
threshold, mean/minimum, pass rate and visible field-level reasons. Score route exactly. For
label nutrition distinguish correct, missing, wrong value, wrong unit and wrong basis; assign
wrong-basis errors a substantially larger penalty than optional omissions and surface critical
counts independently of the mean. Prefer existing deterministic conversions. OCR-only grading
recovers facts rather than comparing exact whitespace, punctuation or line order. Score meals
against their stated semantic/tolerance contract, not imaginary exact calorie truth.

Repeat N calls to the same OCR fixture and report text identity, fact recovery on every repeat,
score variance and latency variance. Summaries include case/pass counts, failures by stage,
total/mean latency, AI usage, separate AI/OCR costs and combined cost completeness, OCR call
count/mean latency, critical errors and repeat stability. OCR-only token/AI-cost fields are
absent/null; OCR monetary cost may be known, documented free or unavailable. Treat
unavailable/incomparable measurements explicitly. Compare saved summaries/grades offline,
including per-case and critical errors; never call providers from grade/compare or hide sample,
prompt, price or fixture differences behind a global leaderboard. Candidate choice is evidence
from FoodUs's representative corpus; OCR superiority is to be measured, not assumed.

---

Story 36 offline tooling delivery (2026-10-29): the licensed controlled corpus and production-backed nutrition-eval runner are installed with offline defaults and immutable raw evidence. Full Story acceptance remains with Milestone 2; interactive launcher and live-provider checks remain open.

Story 37 offline grading delivery is installed in the same module. Saved runs can be regraded and compared without provider calls; raw/truth integrity, critical basis errors, unavailable costs and incompatible experiments remain explicit. Synthetic fixtures establish tooling behavior only. Representative live comparison and candidate selection remain open in Milestone 2.

---

## Performance

The app is fast in daily use on real hardware (owner-validated on a Galaxy S22 Ultra); performance
is not currently a concern. Release builds are R8-minified. Revisit only if profiling shows a
regression.

---

## Context Maintenance

Use Dictation to revise this design when the project vision changes. Do not leave important decisions stranded in raw notes, chats, or addenda. Promote durable decisions into this file, the Milestones Index, milestone docs, stories, or implementation plans as appropriate.

When an older design statement is superseded, update it directly and preserve only the rationale needed for future agents to understand the decision.

---

## Navigation

### Specification Hierarchy

- [dictations-tier-0/README-DICTATIONS-TIER-0.md](dictations-tier-0/README-DICTATIONS-TIER-0.md) - Dictation, raw and unstructured
- [design.md](design.md) - Design overview and Milestones Index
- [milestones/](milestones/) - Milestone documents, each directly containing its story list
- [backlog/](backlog/) - Story inventory / Milestone -1, the unscheduled staging pool
- `implementation-plans/*/` - Implementation Plans, optional Phases, and execution records

### Reference Documents

- [agenticworkflow.md](agenticworkflow.md) - AI collaboration workflow
- [agent-thinking.md](agent-thinking.md) - optional temporary agent scratchpad

### Wiki

- [wiki/home.md](wiki/home.md) - wiki navigation hub
