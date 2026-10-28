# Plan: Shared OCR routing, nutrition-basis and trace contracts

Status: Complete (2026-10-29), provisional until the completion receipt reconciles.
Authority: owner request on 2026-10-29 for delegated Stories 30–37, each with Android build, runtime check and authorized per-Story commit.
Status owner: [Milestone 2 Story 30](../../../milestones/milestone-2.md#story-30).
Execution coordinator: [OCR run briefing](../../../_boss-runs/milestone-2-ocr-sequential/briefing.md).

## Outcome and scope

Provide public domain contracts for opt-in image routing, OCR text extraction, strict label parsing, explicit label-review resolution and content-free call traces. Preserve the existing AI-only scanner, multi-food behavior and storage. No provider network calls or production OCR activation in this Story. The owner has not selected a provider or supplied credentials.

## Mapping decision

- Existing AiFoodEstimate and AiScanResult.Success remain absolute pictured-portion totals. servingCount and weightGrams remain descriptive and do not multiply nutrition.
- Label facts use existing NutritionFacts inside ReportedNutrition; null values and explicit zero are preserved by existing arithmetic. Energy remains kcal, nutrient masses grams. No parallel nutrient type or database schema is introduced.
- A selected per-100 g, per-100 mL or other explicit metric column uses ReportedBasis.REFERENCE_SERVING with its exact PortionDescription.metricAmount/MetricUnit. LabelReferenceKind.METRIC distinguishes that column from a printed serving; selecting Serving(1) cannot silently treat 100 g as one serving.
- A printed per-serving column uses the same ReportedNutrition basis with LabelReferenceKind.SERVING. Explicit serving quantities work without fabricating weight. Metric conversion additionally requires a positive explicit matching metric reference.
- Whole-item facts use ReportedBasis.WHOLE_ITEM and WHOLE_ITEM context. Package quantity is explicit; serving yields and density are never inferred.
- Ambiguous/mixed columns remain UNRESOLVED or needsReview. Missing reference/basis or incompatible/invalid quantities cannot produce totals. All-unknown facts cannot produce a loggable portion.
- Missing printed name stays null; presentation is the neutral 'Nutrition label'. Resolution requires an explicitly supplied nonblank name and consumed quantity. ResolvedLabelPortion holds absolute NutritionFacts plus source context, ready for Story 35 to map into existing review/ingestion. No historical snapshots are modified.

## Contracts and execution parity

NutritionCaptureVersions defines schema, route-prompt and label-prompt versions for later production/evaluation reuse. AiImageRouteParser requires a strict JSON mode envelope, rejects contradictory/unknown envelopes and preserves valid multi-food siblings through the existing parser. OcrTextExtractor and LabelNutritionParser specify per-submission immutable configuration and cancellation propagation with no hidden retries. OCR adapters own image/response/text bounds. LabelTextUsability requires an adjacent nutrient numeric/unit fact rather than branding or arbitrary nonblank text.

CaptureCallTrace contains trusted provider/model identifiers, timestamps/duration/status, nullable usage/cost, provider processing time and image size. Costs retain currency/price provenance; missing data remains unavailable. OCR traces reject AI tokens/models. CaptureFailure retains fixed safe categories only. Credentials, endpoint strings, personal context and recognised text are redacted from the new configuration/text diagnostic representations. AiRuntimeConfig receives a focused redacted toString override.

## Dependencies and delivery steps

1. Read delivered scan/reference models and choose safe shared mapping (done).
2. Add route/parser, review resolver, provider-neutral and trace contracts with deterministic tests (prepared).
3. Run targeted and existing AI/reference tests, Android debug build, independent basis/privacy review; coordinator performs final-version phone launch and local testing artifact delivery.
4. Coordinator records receipt, updates authoritative Story/version when acceptance permits, then commits through commit-log.

## Checks and recovery

Targeted command: JDK 21; .\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.domain.NutritionCaptureContractsTest :app:assembleDebug.
Tests cover missing versus zero facts, explicit metric scaling and source immutability, no g/mL density, serving-only references, missing names, unresolved/missing basis, invalid quantities/nutrition, whole-item behavior, malformed routes, partial valid foods, legacy AI-only totals, OCR usability, redacted configuration and unavailable OCR metrics.
No UI call sites change, so UI-name coverage is not triggered by this Story. No DB writes or migration change. Required app runtime evidence is coordinator-owned. No live quality/provider claim is made.

## Evidence and continuation

- Baseline source was clean except the coordinator-owned run briefing. No unrelated edits reverted.
- Source and 15 deterministic regression tests prepared in domain/commonTest. No credentials, production fixtures or owner data used.
- Worker process launch is unavailable: exec_command returned CreateProcessAsUserW access denied for read-only shell checks and the Gradle command. Coordinator was notified and will execute checks; this is not a passing check.
- Next action: coordinator runs the final tests/build and reviews the source mapping, followed by physical testing-phone launch, delivery and completion transaction. Fix any concrete compiler/test failures before acceptance.

## Final acceptance and delivery — 2026-10-29

This final record supersedes pending checks in the earlier preparation history. Independent source/configuration review PASS; six reviewed source/test hashes remained unchanged through the final build. JDK21 final command `:app:testDebugUnitTest :app:assembleDebug` passed in2m4s: **245 tests, zero failures/errors/skips**. Focused initial15 contract cases also passed. Existing compiler warnings remain; no new compiler error. UI-name gate not triggered: no UI call sites changed.

Final metadata-selected APK `foodus-dev-3_2_42_5.apk`, version3.2.42.5-dev, versionCode144, SHA-256 `0bbae9ddfde484fd75abf18983c005b89fea8fd0be5b1ff69245045605252f5b`. Both authorized local destinations verified against source. Samsung SM-A057F/API35 in-place dev install succeeded; MainActivity COLD start returned Status: ok and the process remained running. Owner data was not cleared. No live AI/OCR request was made.

Authoritative M2 Story30 closure makes32 M2 closed plus10 B =42; generation3/delivery2/release5 retained. Receipt: [Story30 completion transaction](../../../_boss-runs/milestone-2-ocr-sequential/story-30-receipt.json). Coordinator commits this coherent bundle under the explicit per-Story commit authority. Next work is Story31 candidate adapter; it retains its separate live acceptance gate.
