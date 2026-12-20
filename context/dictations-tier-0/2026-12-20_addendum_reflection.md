# FoodUs — Design Addendum
## Personal food ratings, meal alternatives, Wrapped reviews and health integrations

**Date:** 20 December 2026  
**Basis:** The FoodUs design discussion and supplied application screenshots.  
**Purpose:** Extend the existing FoodUs design without replacing its food library, logging workflows or multiplayer features.

This addendum records the user's decisions, including later corrections that supersede earlier suggestions. It does not turn every question asked by the assistant into a requirement. Technical proposals are labelled separately from agreed behaviour. Existing milestone numbers are not reassigned.

---

## 1. Product direction and scope

FoodUs is a personal food-logging application that the user can adapt to remove friction. The immediate objective is to make satisfying food choices and lower-calorie substitutions easier, without making logging harder. It is not a restaurant-discovery product, a general food-health grading system or a programme for encouraging dietary variety.

The work consists of three main feature groups:

1. **Food decisions:** satiety ratings, convenience ratings, personal overrides, explicit meal alternatives and weekly cheat-meal tokens.
2. **FoodUs Wrapped:** weekly and monthly reviews combining eating patterns, progress, activity and weight, informed by genuine examples of competing products' reports.
3. **Health integrations:** importing the user's Samsung Health activity and RENPHO scale history through evaluated app-level integration routes.

**Global, session-only undo and redo** is a cross-cutting feature, not merely a convenience attached to meal swaps.

### 1.1 Governing decisions

- Personal ratings are authoritative. They replace calculated ratings for that user; they are not averaged with them.
- Food ratings describe the food, not the size of an individual serving. Two Whoppers do not earn more satiety stars than one Whopper.
- Satiety and calories are independent product dimensions. Do not reintroduce a satiety-per-calorie ranking.
- Suggestions appear only after the user requests them. Normal logging must not trigger recommendation panels or unsolicited interventions.
- Prefer familiar foods and meals from the user's library and history. Variety is not a goal.
- Exercise data may explain progress in reports. It never increases the food-calorie allowance or offsets food calories.
- Retain provenance internally. Do not surround ordinary values and recommendations with repetitive estimation warnings.
- Keep the interface compact. Do not add a general health score, a combined “perfect meal” badge or unnecessary confirmation screens.

The [personal kcal value redacted] daily target discussed is the user's current goal, not a hard-coded target for everybody. Use the app's configured target.

### 1.2 How to read this document

**Agreed behaviour** is binding product scope from the conversation. **Implementation proposals** describe a way to deliver that behaviour, not additional decisions attributed to the user. **Deferred work** identifies research or engineering details that were not settled; it is not another interview questionnaire.

Scientific formulas, vendor capabilities and competitor feature descriptions mentioned earlier in the conversation are research leads, not verified implementation evidence. This document specifies what must be built and what must be checked before those dependencies are adopted.

---

## 2. Shared rating architecture

### 2.1 Preserve the source food datasets

Imported nutritional datasets remain unchanged when a user enters a rating. Store personal information in a separate, local overlay linked to the individual food or reusable meal identity.

A rating belongs to the food or meal, not exclusively to the diary entry through which the editor was opened. Setting a Whopper rating from one dinner therefore changes the displayed rating on other instances of that same Whopper, including past entries.

Do not propagate a rating to merely similar foods, other products from the same brand or another user's data. The propagation rule is identity-based, not fuzzy matching.

### 2.2 Resolve the displayed rating

For satiety:

1. Use the personal rating when one exists, including a rating previously copied from a manually rated meal.
2. Otherwise use the current calculated default.
3. Where an eligible food lacks a calculated default, calculate it from the available inputs when possible.

A score of zero is a valid rating, not an absent value. Missing, excluded and zero-rated states must be distinguishable in storage. A personal zero must override a calculated three.

Calculated defaults may change when the algorithm or its inputs improve. Personal ratings do not change as a side effect of recalculation.

### 2.3 Latest value only

Store the latest personal rating. Do not build a persistent rating-change history, repeated-vote average or confidence-tracking feature.

The user can revise a rating whenever their experience changes. The new value replaces the previous value and is reflected across instances of that food or meal.

The temporary before-state needed for session undo is not a persistent rating history. Restarting clears undo history, not the latest saved ratings.

### 2.4 Historical display versus historical nutrition

Rating changes deliberately flow backwards into earlier diary entries. They do not rewrite what was eaten, serving quantities, dates or logged nutritional values.

For example, changing the Whopper's personal satiety from two to three stars changes the stars on earlier Whopper entries. It does not change the calories recorded for those entries.

### 2.5 Proposed storage responsibilities

The following is a logical model, not a prescribed database schema:

| Record | Responsibility |
|---|---|
| Food/meal identity | Stable reference to an existing food or reusable meal. |
| Calculated rating | Metric, current result, algorithm identifier/version and input provenance. |
| Personal rating overlay | Local user, entity identity, metric, latest value and origin such as direct edit or meal bulk assignment. |
| Nutrition enrichment | Additional acquired values such as GI, with source and acquisition metadata. |
| Diary entry | Existing food/meal reference, date, quantity and nutritional logging data. |
| Session command | In-memory forward and inverse state changes for undo/redo. |

Current-value provenance is not an audit trail. Keep enough information to explain where the current value came from without retaining every past rating.

A reusable meal identity must not be confused with a meal-slot name. Rating one particular dinner must not rate every unrelated entry labelled “Dinner”.

---

## 3. Satiety ratings

### 3.1 Meaning and scale

Satiety is the food's perceived ability to satisfy the user. It is a first-class displayed dimension, referred to in the discussion as the “fourth macro”; it is not an additional nutrient measured in grams.

Use four displayed states: **0, 1, 2 or 3 stars**. Do not add five-star scoring, portion-dependent stars or a separate overall health rating.

The calculated score is a starting point. When the user's lived experience differs, their rating takes precedence immediately. The application must not argue with, dilute or automatically correct that input.

No hours-of-fullness prediction was approved. Do not manufacture durations such as “keeps you full for four hours” from an uncalibrated star score.

### 3.2 Placement and appearance

Place satiety immediately to the right of the kcal reading, before the existing protein, fat and carbohydrate readings. Apply this consistently to relevant food results, food entries and meal summaries.

Use the supplied star treatment:

- Empty stars use an outline.
- Filled stars are solid, not merely coloured outlines.
- Three stars use the compact, overlapping emblem supplied by the user, with the centre star in front.
- Personal satiety ratings are **red**, everywhere that rating appears.
- Calculated ratings retain the normal non-personal styling. The exact normal colour was not finalised.

A zero personal rating must still be recognisable as personal through the red empty-state treatment. Do not make personal zero indistinguishable from missing data.

The three-star emblem is the maximum-rating treatment. There is no additional badge for combining maximum satiety with maximum convenience.

### 3.3 Individual-food editor

Extend the existing entry action bottom sheet, which currently contains the item summary, “1 more serving”, “Edit entry” and “Delete entry”.

Add a compact satiety row with three primary controls:

**Decrease — current satiety score — increase.**

The left and right controls step through the four states. The centre uses the same rating graphics as the rest of the app. A user adjustment saves a personal rating and changes its colour to red.

Add **Reset** to discard that entity's personal satiety rating and reveal the current calculated default. Reset was requested after the supplied mock-up and must be included in implementation.

The row edits the food-level rating even though it is opened from a singular diary entry. Its placement must not imply that the rating applies only to that day's serving.

### 3.4 Meal ratings and bulk assignment

A meal can have its own personal satiety rating. That rating is authoritative for the meal, independently of its ingredients' ratings.

Manually rating a meal also acts as a bulk assignment operation for its eligible constituent foods:

- Foods without a personal rating receive the meal's personal rating.
- A calculated default does not protect a food from this assignment; personal data takes precedence.
- Foods with an existing personal rating retain it, whether it was entered directly or inherited from another meal.
- The assigned values belong to those food identities and appear wherever those foods recur.
- After assignment, the food values are independent. They are not live links that track subsequent meal changes.

**Example:** A large burger meal receives one star. Its Whopper already has a personal two-star rating. The meal remains one star, the Whopper remains two stars, and eligible foods without personal ratings receive one star.

Changing that meal to three stars later does not overwrite food ratings already present. Only remaining eligible gaps are filled.

### 3.5 Reset is local to the selected entity

Resetting a meal removes only that meal's personal rating. It does not clear ratings on its foods, including ratings originally assigned by that meal.

Resetting a food removes only that food's personal rating. The user must reset individual foods individually when that is their intent.

Reset is not a cascading reversal of all earlier effects. Global undo, by contrast, reverses the selected user action as a transaction; see section 7.

### 3.6 Automatic meal score

When a meal has no personal rating, calculate its satiety from the **unweighted average of its food ratings, excluding drinks**. Resolve each food's personal-versus-calculated value before averaging.

Do not weight the average by calories, grams or serving count. Increasing the quantity of an item must not raise its own rating.

Fractional averages can occur. The conversation did not settle rounding thresholds or the treatment of duplicated rows referring to the same food. Implement these as an explicit, tested display/aggregation policy rather than silently introducing calorie weighting.

**Implementation proposal:** Treat a meal average as calculated styling unless the meal itself has a personal rating. Personal ingredient ratings remain red on their own food rows. This prevents an automatic aggregate from appearing to be an explicit meal rating.

### 3.7 Drinks

Drinks are excluded from satiety ratings by default. Explicitly satiating drinks, such as the smoothie or fibre-drink examples discussed, can receive a personal rating.

The agreed automatic meal-average rule excludes drinks. Do not infer that a drink becomes an averaging input merely because someone rated it individually.

The interaction between default-unrated drinks and meal bulk assignment was not fully resolved. **Implementation proposal:** Do not automatically rate ordinary drinks through meal bulk assignment; allow an explicit individual rating. Keep this rule isolated from the general bulk-assignment logic so it can be changed without altering stored food ratings.

### 3.8 Calculated defaults and nutrition enrichment

The exact scoring formula was not selected. Implement a replaceable, versioned scoring component rather than hard-coding coefficients presented as settled science.

Candidate inputs discussed were protein, fibre, energy density, food form/texture and potentially GI-related data. Existing measured satiety examples were proposed as calibration anchors. Their suitability and coverage need to be checked during algorithm work.

The model's output is a food-level relative rating. It must not depend on the quantity currently logged. Normalising ingredient data internally is compatible with this; turning the product into a “minutes of satiety per 100 calories” system is not.

GI acquisition is later enrichment work. Preserve the distinction between acquired GI and serving-dependent GL. Neither should silently replace the personal satiety rating or create another health-score column.

Earlier conversational Whopper nutrition and GI estimates are not production fixtures. Source any adopted values and retain their provenance before using them to calibrate the algorithm.

When an improved algorithm is adopted, refresh calculated defaults and affected meal averages. Do not preserve obsolete defaults merely to maintain a history of former values. Never overwrite personal ratings.

### 3.9 Search

Add sorting by effective satiety, including browsing with an empty search query. The user should be able to ask for the most filling choices without already knowing a food name.

Sorting uses the resolved personal-or-calculated score. Red personal styling remains visible in results.

A minimum-satiety filter, such as “three stars only”, is explicitly **low-priority backlog**, not current scope.

---

## 4. Convenience ratings

### 4.1 Meaning

Convenience represents the effort and time needed to get a meal ready to eat. It is not simply proximity to a restaurant.

Consider preparation, defrosting, chopping, cooking, assembly, ordering, collection and delivery, in the circumstances in which the meal is obtained. A long roast preparation and a nearby takeaway collection can have very different convenience despite both being geographically close.

### 4.2 Scale and defaults

Reuse the four-state rating interaction, but with **lightning bolts**, not stars:

| Score | Meaning |
|---|---|
| 0 | Highly inconvenient. The planned roast example belongs here. |
| 1 | Low convenience. |
| 2 | Default/fallback for items whose convenience is not usefully estimated. Carrots were the example. |
| 3 | Maximum convenience, such as a low-effort ready-to-eat or delivered option in the relevant context. |

A fallback of two is a product default, not a claim that an algorithm measured that food's convenience. Retain that distinction internally.

Initial estimates can be generated from available preparation and acquisition information. The user can set a personal convenience value on foods and meals.

### 4.3 Appearance and visibility

Use outline and solid lightning-bolt states. At three, use a special compact overlapping cluster matching the design principle of the three-star emblem.

Personal convenience ratings are **green**, not red. Personal satiety remains red.

Show convenience in:

- The suggestions interface, where it helps choose an alternative.
- The food/meal rating editor, where the user can set it for future use.

Do not add convenience to ordinary food-search results or routine logging lists. A person searching for a hot dog does not need another rating column explaining the convenience of that hot dog.

There is no combined graphic, extra label or achievement for a food with three stars and three bolts. The two existing indicators communicate that combination.

### 4.4 Editor and override behaviour

Add a separate convenience decrement/value/increment row alongside the satiety editor. Reuse the control structure, not the star icon or red colour.

**Implementation proposal:** Use the shared local overlay, latest-value and reset mechanisms for convenience. Its calculated/fallback value is replaced by the personal value, which persists for future use.

Meal-to-food bulk propagation was specified for satiety, not explicitly confirmed for convenience. Do not silently copy convenience into all ingredients: the ease of a prepared meal does not necessarily describe acquiring or preparing each ingredient independently.

The convenience algorithm and contextual estimate inputs remain implementation work. The four states, default of two, personal green styling and restricted visibility are agreed.

---

## 5. Explicit meal alternatives

### 5.1 Entry point

Provide a meal-level **Find alternatives** action. It is the user's explicit request to open suggestions.

Do not automatically generate or display suggestions because a low-satiety food was logged. Do not interrupt the log with warnings about ordinary food choices. The calorie alert described below belongs in the requested suggestions experience.

The main use case is planning before eating, including meals several days or weeks ahead. Historical entries remain logs of what happened; the feature must not pretend that an already-eaten meal can be changed retrospectively in real life.

### 5.2 What counts as an alternative

An alternative can be an addition to the existing meal, an ingredient change, another item at the same venue or a different meal altogether.

Respect the reason for the original choice. A planned ramen-and-movie outing should not automatically become a recommendation to go somewhere unrelated. The useful intervention might be a change to the order or an accompanying food.

The user's example of adding beef or a high-fibre accompaniment defines the type of intervention, not a universal nutritional prescription. Candidate choices must use the actual food records and ratings available.

### 5.3 Context controls

**Location:** Use current location by default. Tapping the location opens a map on which the user can move a pin to the expected eating location. This supports planning away from the current position.

**Cost:** One **Cheap** checkbox. Checked means favour cheap options; unchecked means cost is unrestricted. No dollar-budget field or multi-tier price selector is required.

**Convenience:** Use the four-level convenience model, not a walking-distance/short-drive substitute. Suggestions should account for the user's desired effort level and available context.

**Other circumstances:** Support context such as time of day, available time, cravings, venue and why the meal was chosen. These inform the request; they must not become a compulsory, lengthy questionnaire before every swap. The exact input layout was not settled.

### 5.4 Candidate sources and ranking

Prefer the existing food and meal library and the user's eating history. Repeated familiar meals are useful evidence, not a problem to solve through novelty.

The user's usual lunch and nearby known options should be credible candidates. Do not turn the system into a replacement for a restaurant-discovery service.

Use satiety and calories as separate attributes. Seek useful replacements that improve the original choice, including lower calories and/or better satiety, while respecting the request's context. Do not rank by satiety divided by calories.

Use convenience and the Cheap preference where relevant. The exact multi-factor ranking formula is not fixed by this addendum.

### 5.5 Calorie allowance is advisory

Do not hide an otherwise useful alternative solely because it exceeds the remaining daily allowance. Show an inline alert within the suggestions screen when the choice remains over budget, and leave selection to the user.

An improvement over the original meal can still exceed the daily target. Communicate those as separate facts: the replacement changes the meal by a stated calorie amount, and the projected day remains a stated amount over target.

**Implementation proposal:** Calculate the projected daily total by removing the original planned meal and adding the selected replacement. Do not count both meals when assessing the warning.

The exact alert colour was not agreed. Do not treat an assistant's suggestion of red as a separate product requirement.

### 5.6 Apply immediately

Selecting an alternative updates the planned meal directly. Do not insert a preview or confirmation screen.

A preview is explicitly retained as a **low-priority backlog investigation**, not a rejected idea to forget and not current scope.

Undoing a replacement is handled by the global undo system. Replacement, ingredient removal and additions should be one coherent user operation, not a sequence of partially undone edits.

The automatic creation of a permanent library item for every unfamiliar AI suggestion was not approved. Prefer existing identities. Treat storage of genuinely new foods as an integration detail with the existing food-creation workflow, not a new mandatory behaviour.

---

## 6. Weekly cheat-meal tokens

### 6.1 Agreed concept

Provide three cheat-meal tokens each week, refreshed on Monday, with no rollover.

Alongside finding alternatives, the user can explicitly choose to spend a token on a meal. Give the meal a visible allocated-exception treatment, such as the border or selection styling discussed. Keep the token action distinct from the alternatives action.

Tokens support deliberate choices, not automatic classification of “bad” foods. The user chooses to allocate one.

Spending a token does not remove the meal from the diary, discount its calories or change its food ratings. It marks the choice as an allocated exception.

### 6.2 Implementation proposals

Associate the allocation with a meal and its scheduled week, rather than merely the moment the button was pressed. This supports planning future meals without spending the wrong week's allocation.

Token spending, removal and moving a token-marked meal must participate in global undo/redo. Validate available tokens when a meal moves between weeks.

These transaction details support the agreed concept; exact refund, cross-week and reset-boundary behaviour still needs implementation rules and tests.

### 6.3 Not yet defined

The user proposed a reward or points for unused tokens. No reward type, points formula or redemption system was selected. Retain that idea without inventing a gamification subsystem.

---

## 7. Global undo and redo

### 7.1 Scope and placement

Place Undo and Redo controls on the left side of the top row that contains the settings cog, as described by the user.

This is global editing support, not a list limited to the examples mentioned during discussion. All user edits must enter the undoable command path: additions, deletions, moves, quantity changes, renames, rating changes, resets, swaps and other editable app state.

New features must not bypass undo merely because their operation was not named in the original conversation.

Navigation and reading a report are not data edits and do not require artificial undo entries.

### 7.2 Session-only lifetime

Keep both stacks in memory. Closing/restarting the app clears Undo and Redo. Do not persist or restore command stacks across app launches.

The saved application state remains. Clearing undo does not revert saved edits or clear personal ratings.

### 7.3 Proposed command behaviour

Each command records enough before-state and after-state to restore the exact local edit. A new edit after Undo clears the Redo branch.

Group a compound operation into one command. Examples include a complete meal replacement and rating a meal while assigning personal ratings to previously unrated foods.

Undoing the meal-rating command restores both the meal and the foods changed by that command. Using **Reset** on the meal later is different: Reset clears only the selected meal's override.

Any existing non-UI editing entry point, including MCP-backed edits where applicable, should use the same mutation layer rather than creating an accidental bypass.

Inventory app mutation paths during implementation. Local state can be restored directly; actions with remote side effects require a compensating operation rather than a claim that changing the local database reverses the external action. This is an engineering responsibility, not a reason to shrink global undo to the initial examples.


---

## 8. FoodUs Wrapped

### 8.1 Experience and cadence

Create an engaging, tap-through review with charts, figures, comparisons and short commentary. Provide both weekly and monthly versions.

The weekly review should suit reading on Sunday evening or on Monday's commute. The monthly review should show the broader pattern rather than simply repeat a week's cards with larger totals.

This is not just a dashboard of numbers. Its purpose is to explain progress, identify useful changes and reinforce successes.

### 8.2 Requested content

The discussion identified the following review content:

| Area | Requested examples |
|---|---|
| Overall assessment | A direct judgement of how the period went: good, bad, excellent or poor, expressed in useful terms. |
| Intake | Total calories, comparison with targets, comparison with the previous period and consistency across days. |
| Food patterns | Fruit consumption and changes in recurring foods or choices. |
| Timing | Weekend patterns, highest-intake days and changes in the night-eating meal slot. |
| Activity | Walking, cycling and other activity recorded in Samsung Health. |
| Outcomes | Actual weight changes from the scales and progress across a longer period. |
| Explanations | What changed in food and activity, and what best explains the observed result. |
| Encouragement | Specific successes and behaviours worth continuing, including when an isolated scale reading is discouraging. |

The numerical examples spoken during brainstorming were illustrative. They are not expected values, conversion factors or fixtures to reproduce.

Use actual scale observations for measured weight change. Intake relative to a configured calorie target is a separate statistic, not a direct measurement of fat lost.

### 8.3 Direct, useful narration

The report should be candid, strongly encouraging and specific. It may offer an interpretation or hypothesis about why progress changed; it must not respond to the task with “I cannot speculate” or a paragraph of disclaimers.

Lead with the relevant observation and practical meaning. Avoid boilerplate about being an AI, repeated uncertainty prefaces and professional-advice detours. The user does not want a report about the model's limitations.

At the same time, do not invent measurements, meals, activity or causes. A hypothesis is an interpretation of the available evidence, not an extra recorded fact. Prefer a brief, natural explanation over unsupported certainty or a disclaimer monologue.

**Proposed narrative pattern:** identify the outcome, name the relevant logged changes, and reinforce the most useful behaviour. For example, smaller evening meals and fewer night snacks can be called out directly without claiming that an algorithm measured the exact contribution of each to a scale change.

Do not encode the conversational example of “previous overeating turning into fat after a delay” as a fixed explanation template. Explanations must come from the current evidence and appropriate analytical logic, not a convenient story inserted whenever a week looks disappointing.

### 8.4 Proposed analysis pipeline

Separate numerical work from prose generation:

1. Assemble the period's food logs, targets, imported measurements and activity, with a relevant comparison period.
2. Calculate totals, differences, day/meal-slot patterns and weight summaries deterministically.
3. Build evidence-backed candidate findings, including successes, recurring problems and relationships between changes.
4. Generate concise slide narratives from those findings.
5. Validate values, dates, comparisons and wording before displaying the report.

This structure is an implementation proposal. It keeps arithmetic testable while allowing AI to select and explain useful observations.

Do not count a planned future meal as food already eaten in a completed-period report. Likewise, a missing log is not automatically a zero-intake day.

Fruit counts and similar observations require an actual count or a defined serving interpretation. Do not invent “pieces” from arbitrary gram entries. Use the supported unit or omit that specific comparison.

### 8.5 Weight and exercise remain separate from the allowance

Activity may be displayed and used to interpret results, but it never modifies food targets, creates additional edible calories or subtracts from reported food intake.

Where no scale data is available for a relevant interval, omit the measured-weight claim rather than fabricating an outcome from the food log. The report can still provide useful intake and behaviour observations.

### 8.6 Output-quality checks

Unwanted report wording is a product defect. Add tests for repetitive disclaimers, unnecessary hedging, refusal-to-analyse language and generic content that ignores the user's records.

A failed output should be corrected before display. When a failure reaches the user, trace the cause in the prompt, model configuration or generation pipeline and add a regression case.

Do not implement this as a crude blacklist that removes every expression of uncertainty regardless of meaning. The acceptance target is direct, grounded, useful language without misleading factual claims.

### 8.7 Structure still to be informed by competitor evidence

Exact slide order, chart designs and the division between weekly and monthly content will be informed by the real-report study in section 9.

Do not invent a full competitor-inspired slideshow now and present it as a decision already made. Report caching, regeneration and delivery notifications were not decided in the interview.

---

## 9. Competitor reports as design material

### 9.1 Required outcome

Acquire concrete examples of reports actually produced by competing applications, then use those examples as the material the user can review and annotate.

The agreed primary comparison set is:

- MyFitnessPal.
- Lose It!.
- MacroFactor.

Cronometer was mentioned earlier as another comparison, but it was not part of the subsequently agreed three-report set.

The earlier conversation referred to MyFitnessPal's Weekly Digest, Lose It!'s Lab and MacroFactor's weekly check-in. Treat those names and feature descriptions as leads to verify against actual products and evidence, not as proof of what each currently produces.

### 9.2 Evidence first

Collect genuine reports, screenshots, walkthroughs or clearly documented report output. Official materials, a user's real report, blog examples and video reviews are acceptable discovery sources when they actually show the experience.

For each example, retain its source, access date, publication date where available, product/feature identity and the parts of the reporting experience directly visible.

Do not substitute a plausible-looking mock-up for an unavailable real report. Do not invent charts, calculations, wording or sections and attribute them to a competitor.

### 9.3 Faithful local-data HTML versions

Produce standalone HTML versions based on the observed reports, populated with the same local FoodUs dataset so that the user can compare the approaches against their own eating, weight and activity history.

The actual competitor report is the reference. Reproduce the demonstrated metrics, flow, chart types and presentation rather than a generic interpretation of what that product might do.

Keep the genuine source example available alongside the local-data adaptation. This separates what was observed from the data substitution.

Where a proprietary calculation cannot be reproduced from available evidence, preserve the real example and identify that implementation dependency in the research notes. Do not quietly invent its output and call it an authentic reproduction.

### 9.4 Review workflow

Give report sections stable identifiers so the user can comment on what to keep, reject or adapt. The mechanism for commenting was not chosen; stable references allow this without prescribing a new collaboration platform.

The study's deliverables are an evidence catalogue, genuine examples, source-grounded HTML adaptations and the user's resulting selection notes. Those notes become design input for FoodUs Wrapped.

This study is required work described by the addendum. It has not been completed by writing this document.

---

## 10. Health and fitness integrations

### 10.1 Sources and exclusions

The user's exercise source is **Samsung Health**, including activity collected by their Samsung watch. **RENPHO** is the scale source, with approximately four to five years of weight history the user wants available.

Do not add Strava. The user explicitly rejected it.

Do not communicate directly with the scales over Bluetooth or reverse-engineer the device protocol. Integrate with existing app data.

### 10.2 Evaluate two app-level routes

Evaluate the Samsung Health SDK route and the Android Health Connect route against the user's real data. The user chose a practical comparison: try the routes, assess data quality and drop the deficient one rather than maintaining complexity for its own sake.

RENPHO data may need to reach one of those routes through its existing app integration. Establish the actual available path during the integration spike. Do not assume there is a public RENPHO SDK, that every measurement is exported, or that enabling a connection transfers all historical records.

Prefer local app-to-app data access where available. Do not introduce a new FoodUs cloud relay merely to move data between apps on the phone. Any existing source application's own storage or synchronisation is a separate matter to verify, not something FoodUs can redefine.

### 10.3 Data priorities

The required outcomes are usable **weight history** and **fitness/activity history** for reports.

Candidate fields to investigate include:

| Area | Fields to investigate |
|---|---|
| Scale measurements | Weight, observation time, source identity and other body measurements actually exposed by the chosen route. |
| Activity sessions | Activity type, start/end time, duration and source session identity. |
| Activity summaries | Steps, walking/cycling distance and reported activity energy when available. |
| Additional context | Other exported metrics only where they support an agreed report need. |

These are import candidates, not claims that either API supplies every field. Weight and walking/cycling activity are the core requirements. Sleep, heart rate and body composition must not become compulsory integrations merely because they were mentioned in earlier assistant replies.

Store weight in kilograms and distance in metric units. Preserve event timestamps and source metadata so records can be assigned to the correct local reporting date.

### 10.4 Comparison and selection criteria

Test each route against original records visible in Samsung Health and RENPHO:

- How much historical data can actually be retrieved, especially the multi-year scale history?
- Do dates, values, units and activity types match?
- Are there gaps, duplicates, delayed arrivals or missing fields?
- Do new observations arrive reliably after the initial import?
- Do changed or removed source records have usable identifiers and update behaviour?
- What permissions, SDK conditions and distribution requirements apply to this personal app?

Choose based on demonstrated completeness and reliability. Do not declare one route successful merely because a single current weigh-in appears.

If neither route exposes the older history, record that as an integration gap and investigate supported app-level history/export options. Do not claim the history has been imported, and do not fall back to direct Bluetooth.

### 10.5 Proposed import architecture

Put each candidate adapter behind a common local import interface. Normalise records without erasing their source identities.

Use idempotent import behaviour so repeating a sync does not duplicate observations. A measurement travelling through more than one app is still one measurement, not two separate achievements.

During evaluation, keep route provenance so omissions and duplicates can be compared. Once a route is rejected, remove its active production sync rather than silently running competing feeds forever.

Initial backfill and incremental sync should be separate operations. Historical availability must be tested independently of current-record synchronisation.

Exact sync frequency, scheduling, permission UX and record-conflict policies were not selected. They are engineering tasks dependent on the capabilities verified in the spike.

### 10.6 Non-negotiable calorie separation

Imported exercise energy may be stored for analysis. It must not be added to the daily food allowance, subtracted from food intake or used to make an over-budget meal look under budget.

This invariant applies to the main log, suggestions, weekly review and monthly review.

---

## 11. Provenance and AI implementation rules

### 11.1 Keep provenance in the data layer

Retain sources and methods for imported, calculated and estimated values. Retain the origin of the latest personal value without keeping a full rating history.

Default screens should show the usable value or rating, not a disclaimer attached to every estimate. Detailed provenance can be available on deliberate inspection; it is not another mandatory column in the food list.

Personal values must remain distinguishable through the agreed red-star and green-bolt treatments.

### 11.2 Do not let AI override product decisions

Generated suggestions and reports must respect the effective personal ratings supplied to them. An AI must not replace a user's low apple rating with a high rating because it regards apples as healthy.

Likewise, a burger can have a high personal satiety score. Do not conflate satiety with food-health approval, and do not restore the rejected health-rating feature through different wording.

The model may propose alternatives, not rewrite the user's ratings as part of generating them. A change to personal ratings is a deliberate user edit.

### 11.3 Proposed structured boundaries

Use deterministic code for rating resolution, meal averages, token balances, calorie arithmetic and undo/redo.

Use AI where it is useful for interpreting context, generating appropriate alternatives and explaining report findings. Validate generated references against actual food identities and supplied numerical data before applying an edit or rendering a factual claim.

Keep algorithm versions, prompt versions and relevant failure cases as engineering configuration/test artefacts. This is distinct from retaining a history of personal ratings.

---

## 12. Implementation sequence

This is a proposed dependency order, not a new set of existing milestone numbers.

### Stage A — Rating foundation

Build local overlays, precedence resolution, calculated-value invalidation and reusable rating controls. Implement food-level satiety, historical display updates, reset and manual meal bulk assignment.

Add automatic meal averaging and satiety sorting. Include convenience fields and editor controls without adding convenience to ordinary search results.

The numerical satiety model can be developed behind its versioned interface while the personal-rating path is implemented. Do not invent a calibrated model simply to make the UI appear complete.

### Stage B — Global command layer

Implement session-only Undo/Redo and route existing edit operations through it. Audit the app for mutation paths rather than limiting coverage to a demonstration list.

New rating controls and bulk operations must already be covered before direct meal replacement ships.

### Stage C — Integrations and authentic report study

Run the Samsung/Health Connect comparison and RENPHO backfill investigation. In parallel, collect genuine competitor reporting examples and prepare the source-grounded HTML comparisons.

These workstreams provide the data and design evidence needed for Wrapped.

### Stage D — Meal alternatives and tokens

Add the explicit alternatives entry point, context controls, familiar-food candidate selection, advisory calorie warning and direct application through the command layer.

Add the weekly three-token allocation and meal marker. Keep rewards and previews out of the initial build unless separately specified.

### Stage E — Wrapped

Implement deterministic period analysis, the selected report presentation and validated narration. Integrate scale/activity data without modifying calorie allowances.

Use the competitor review outcomes to choose final slides rather than guessing them in advance.

---

## 13. Acceptance and regression scenarios

The following scenarios translate agreed behaviour into testable outcomes. Where a policy is explicitly marked as a proposal elsewhere, its final implementation must be recorded before adding a fixed expected value.

### 13.1 Rating resolution and persistence

| ID | Scenario | Expected result |
|---|---|---|
| R01 | A food has a calculated two-star rating; the user sets zero. | Zero is authoritative and shown as personal, not treated as missing. |
| R02 | A Whopper is logged once, twice or at a different serving quantity. | Its food-level star rating does not change with quantity. |
| R03 | A personal rating is entered through one historical food entry. | Past and future instances of the same food resolve to that rating. Nutritional logs are unchanged. |
| R04 | A new scoring algorithm changes calculated defaults. | Unoverridden ratings refresh; personal values remain unchanged. |
| R05 | The user revises their rating. | Only the latest personal value persists. No rating-history feature is created. |
| R06 | The user resets a food rating. | Only that food's personal override is removed; its current default becomes effective. |
| R07 | An unrated meal contains non-drink foods rated one and three. | Its calculated mean is two before display policy is applied. Drinks are excluded. |
| R08 | A meal is personally rated one; its Whopper already has a personal two. | The meal is one and the Whopper remains two. Eligible unrated foods receive one. |
| R09 | A food already has a personal value inherited from a different meal. | A later meal rating does not overwrite it. |
| R10 | A food has only a calculated score when its meal is manually rated. | It is eligible to receive the personal bulk-assigned value. |
| R11 | A meal rating is reset. | Its foods retain their independent personal ratings, including inherited values. |
| R12 | A normal drink is present; an explicitly rated smoothie also exists. | Default drink exclusions and the explicit drink-rating path remain distinct. |

### 13.2 UI and suggestions

| ID | Scenario | Expected result |
|---|---|---|
| U01 | Satiety appears in an ordinary food result or diary item. | It sits immediately after kcal; personal values are red. No overall health rating is present. |
| U02 | A rating reaches three stars or three bolts. | The appropriate compact overlapping maximum-state emblem is used. |
| U03 | A meal has maximum satiety and convenience. | Two indicators are shown where applicable; no extra combined badge appears. |
| U04 | The user opens the rating editor. | Decrease/value/increase controls are available, with satiety Reset and the separate convenience control. |
| U05 | The user performs ordinary food search. | Convenience is absent. Satiety sorting is available, including with no search term. |
| U06 | A low-satiety meal is logged without pressing Find alternatives. | No recommendation screen or unsolicited suggestion appears. |
| U07 | The user requests alternatives for a planned meal elsewhere. | Current location is the initial value; the map pin can be moved. |
| U08 | Cheap is checked or unchecked. | The request changes between cheap and unrestricted; no dollar amount is required. |
| U09 | The library contains familiar relevant meals. | They are preferred candidates; novelty is not an objective. |
| U10 | An otherwise useful alternative exceeds the remaining allowance. | It remains selectable with an advisory inline alert. |
| U11 | The user chooses an alternative. | The meal updates directly, with no preview/confirmation step. |
| U12 | A personal convenience rating is set. | It is green in its supported surfaces, not red and not added to routine food-search rows. |

### 13.3 Undo and tokens

| ID | Scenario | Expected result |
|---|---|---|
| C01 | A user edit is made through an existing or new editing workflow. | It participates in global undo/redo, rather than only named demo operations doing so. |
| C02 | A meal replacement changes several constituent entries. | One Undo restores the complete previous meal. |
| C03 | A meal rating also assigns several food ratings, then Undo is pressed. | The entire action is reversed. This differs from resetting just the meal. |
| C04 | The app is restarted after edits. | Both command stacks are empty; the latest saved data remains. |
| C05 | A token is spent. | The meal is visibly marked and its food/calorie accounting remains intact. |
| C06 | A new weekly token period begins. | Three tokens are available; unused tokens from the earlier week do not accumulate. |

### 13.4 Reporting and integrations

| ID | Scenario | Expected result |
|---|---|---|
| P01 | The same imported measurement arrives twice or through two evaluated routes. | It does not become two measurements in reports. |
| P02 | Only recent RENPHO data is accessible. | The integration does not claim that all multi-year history was imported. |
| P03 | Exercise energy is imported. | No food-calorie allowance or food-intake total changes because of it. |
| P04 | A report contains a comparison or percentage. | It agrees with the deterministic analysis and the stated period. |
| P05 | A week has missing food logs or no relevant scale measurements. | The report does not fabricate zero intake or measured weight loss. |
| P06 | A generated report produces a disclaimer monologue instead of useful analysis. | Validation rejects/corrects the output; the case becomes a regression test. |
| P07 | A competitor HTML section has no supporting real example. | It is not presented as authentic competitor behaviour. |
| P08 | An integration choice is made. | There is recorded evidence of history coverage, current-data reliability and field quality, not merely an API-name preference. |

---

## 14. Backlog, deferred work and exclusions

### 14.1 Explicit low-priority backlog

| Item | Decision |
|---|---|
| Minimum-satiety search filtering | Keep as an optional future enhancement. Current scope is sorting only. |
| Preview before applying a meal alternative | Investigate later if direct application proves insufficient. Current scope is immediate update plus global undo. |

### 14.2 Retained ideas without invented specifications

Rewards or points for unused cheat tokens remain an idea. No points economy was selected.

GI/GL enrichment remains later data-acquisition work. It is not a prerequisite for entering personal ratings or for establishing the rating UI and overlay architecture.

### 14.3 Bounded implementation work still to settle

The remaining work is to make the agreed features operational, not to restart broad product discovery:

- Calibrate the default satiety model, select inputs and define 0–3 thresholds and rounding.
- Define duplicate-food aggregation and missing-input behaviour without quantity-weighting the rating.
- Finalise ordinary-drink handling during meal bulk assignment and the styling of automatic meal aggregates.
- Implement convenience estimation and confirm any convenience-specific propagation behaviour separately from satiety.
- Set the exact token allocation/refund rules for planned meals and cross-week moves.
- Verify integration capabilities, historical access, permissions, sync policy and deduplication.
- Collect real competitor reports, then finalise Wrapped's structure and generation/cache behaviour from that evidence.

These items do not reopen personal precedence, portion independence, session-only undo, opt-in suggestions, colour conventions or the exclusions below.

### 14.4 Explicitly excluded

Do not add:

- A general food-health star rating.
- Satiety-per-calorie scoring as the product's selection metric.
- Stars that increase merely because more servings are logged.
- Automatic suggestions on normal food entry.
- A restaurant novelty/variety objective.
- Exact-dollar budgeting in the alternatives UI.
- Convenience columns in ordinary food search.
- A combined maximum-satiety/maximum-convenience badge.
- Persistent personal-rating history or persistent undo stacks.
- Exercise calories added back into the food allowance.
- Strava integration or direct Bluetooth scale access.
- Speculative competitor mock-ups presented as real reports.

---

## 15. Visual references and implementation hand-off

The supplied screenshots establish the existing dark FoodUs interface, macro rows, search lists, meal cards and entry action bottom sheet. The developer/debug panel at the top is a vibe-coding tool and is explicitly outside the product UI work.

Reference assets supplied in the conversation:

| Reference | Role |
|---|---|
| Food search and meal-log screenshots (`4780.jpg`, `4784.jpg`, `4786.jpg`) | Existing UI structure and density. |
| Overlapping three-star image (`4789.jpg`) | Maximum-state emblem geometry. |
| Existing entry action sheet (`4796.jpg`) | Location for the new personal-rating controls. |
| Accepted satiety-row mock-up (`foodus_satiety_entry_sheet.png`) | Decrease/centre-rating/increase arrangement and red personal-star treatment. |

These filenames identify conversation assets; the standalone Markdown file does not embed them. The mock-up is a layout reference, not the complete final specification: subsequent decisions add Reset, a green lightning-bolt convenience control and the special overlapping maximum-state treatment.

Implementers should use this addendum's later, explicit rules when a screenshot or an earlier assistant suggestion differs. In particular, do not expand the agreed scope by treating unanswered interview questions as approvals.
