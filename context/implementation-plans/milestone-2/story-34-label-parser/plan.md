# Plan: Strict OCR-text nutrition parsing

Status: Complete (2026-10-29), provisional until completion receipt reconciles.
Authority: owner request on 2026-10-29 for Stories30–37 through rails-boss-execute-workflow, with build, runtime and per-Story commit.
Status owner: [Milestone2 Story34](../../../milestones/milestone-2.md#story-34).
Coordinator: [OCR execution briefing](../../../_boss-runs/milestone-2-ocr-sequential/briefing.md).

## Outcome and scope

Implement a text-only, source-only label parser using the existing AI endpoint/model snapshot, Story33 NutritionAiTransport and Story30 LabelNutritionParser/review contracts. No DI, UI, ingestion, storage, alternate AI model setting or production label activation is introduced. The provider remains unchosen and no key or live service is assumed.

## Mapping and safety decisions

- Response evidence is a strict, bounded wire envelope using existing NutritionFactsField names. It is not a second nutrition domain model. Each validated fact maps to the existing NutritionFacts and NutrientValue; reference context maps to ReportedNutrition/PortionDescription/MetricUnit and LabelReferenceKind.
- Prompt and request factories share NutritionCaptureVersions schema/prompt versions for production/evaluation parity. The request has one authoritative system message and one JSON-quoted untrusted OCR data message. Personal context/hints are intentionally omitted, as accepted by the coordinator: they cannot supply printed label facts and need not cross this boundary. The immutable submission's configured AI endpoint/model still binds this step.
- Numeric facts must match exact contiguous OCR lines, the printed nutrient identity, original numeric value/unit and selected column. Split nutrient/number lines and split column-heading lines are accepted when explicit association remains recoverable. Full source blocks are evidence only and are discarded before returning review; no OCR snippets enter metadata, traces, errors or persistence.
- Reference heading order determines column count; the selected column must match its explicit metric/serving/whole-item declaration and each nutrient row's numeric cell order. Malformed, swapped, missing or contradictory references reject rather than becoming totals. Where the model explicitly reports missing/ambiguous basis, the existing UNRESOLVED/needsReview contract preserves safely grounded facts but prevents logging.
- Missing values remain unknown and printed zero remains Complete(0). Known mass values convert g/mg/ug deterministically to grams; kJ uses the existing NutrientsHelper conversion constant to kcal. Printed kcal takes precedence if the same energy row supplies both units. Sodium and Salt remain separate existing fields. Percent values, IU/equivalents, approximations and less-than claims are unsupported as exact facts.
- Serving references do not acquire a weight unless an explicit serving-size block supplies one. Net package weight cannot fill an unreadable serving size. Metric references never become invented servings or density. Whole-item facts accept explicit Package quantity without a fabricated yield.
- Printed name must appear as an exact OCR line or stays null; neutral name presentation and explicit user-name gate come from Story30. No new database schema or historical snapshot mutation.
- Shared transport supplies bounded streaming, one-shot requests, safe failures/usage/timing/cost and cancellation propagation. Label-stage failures stay distinct from OCR-stage failures; raw provider errors/content never appear in returned diagnostics.

## Dependencies and delivery steps

1. Read existing reference/nutrition models and Story33 transport/request seam.
2. Prepare isolated new prompt, strict wire-to-domain validator, text-only parser/request and regression fixtures under ignored app/build/ocr-story34-draft/ (done as draft).
3. Coordinator applies after preceding Story delivery with manifest/baseline checks; compile and run deterministic fixtures and Android debug build.
4. Independent source/basis/privacy review, testing-phone launch and authorized APK delivery follow. Coordinator owns authoritative status/version/receipt and commit-log --commit.

## Checks and recovery

Planned JDK21 command:

.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.LabelNutritionParserTest :app:assembleDebug

Eighteen project-authored deterministic fixtures cover text-only/model/snapshot requests, omission of unrelated context, zero/null/name gates, g/mL incompatibility, serving-only and explicit serving-size conversion, legitimate split OCR lines, header-unit rows, column swapping, unresolved basis, kcal/kJ/mg/ug, unsupported/malformed/ungrounded values, no-request guards, provider/transport/cancellation failures, secret echo, OCR prompt injection, all43 existing nutrient fields, whole-item quantities, dual energy units and unrelated net-weight rejection. Numeric expected values were manually derived from these authored fixture facts; none claim real-image/OCR/model accuracy.

No UI call sites change, so UI-name coverage is not triggered by this Story. Runtime app launch and any required broader regressions are coordinator-owned. Preserve drafts and plan if compilation or an adopted gate fails; repair concrete defects rather than marking missing checks passed.

## Questions, limits and continuation

- Real routing/OCR/parser quality remains unverified without chosen provider, credentials and representative controlled real-photo evidence. The strict matcher deliberately rejects unsupported OCR layouts/units or values rather than guessing; surface recoverable failure/unresolved review through Story35.
- Exact line-block grounding reduces unsupported numeric/column output but cannot prove the OCR text faithfully reflects pixels or solve all adversarial semantic layouts. The real corpus/independent grading remains required for quality claims.
- No shell command, build, device action, live request or commit was run by this worker under coordinator ownership. Eighteen fixtures and compilation are pending, not passing evidence.
- Next action: coordinator reviews manifest, applies after Story33 delivery, compiles/runs fixtures and records final acceptance or outstanding live-quality gate. Shared transport changes, if needed, must be merged by its owner instead of copying an older full-file draft.

Shared integration seam discovered during drafting: Story30 LabelTextUsability currently requires a nutrient-adjacent number+unit and rejects an input composed only of unit-header rows such as Energy (kcal) newline100. The strict parser supports that explicit row form, but full-pipeline acceptance needs a focused shared-helper extension/regression or an explicitly documented recoverable unsupported-layout result. Coordinator was notified; this worker did not overwrite shared source. Split Protein newline4g is already compatible with the helper.

Source evaluator BLOCK exposed omitted-heading/truncated-row wrong-basis acceptance and approximate-zero mutation. Coordinator restricts basis evidence to one complete heading-only reference block covering all source references, rejects fact excerpts followed by numeric continuation, rejects ambiguous multi-column mixed kcal/kJ cells, and compares original finite numbers exactly before conversion. Added2adversarial fixture methods (20total) for omitted headings/rows/dual-unit cells and zero-vs-tinypositive. Disjoint tables or unclear header context are conservatively rejected rather than inferred; real corpus must measure this recall limitation. Source re-review/tests required.

Second source review found same truncation pattern in servingMetric evidence. Coordinator applies complete-context validation to both quantified basis and servingMetric blocks and adds21stfixture for omitted25g/50g continuation, safe serving-only fallback(no inventedmetric), and orphanreferencequantity. Prompt updated to require complete serving-size context. Re-review pending; no model interfacechange.

Coordinator accepted focused unit-header usability seam ownership from35into34draft: existing NutritionCaptureContracts helper nowrecognises explicit nutrient(unit)number headers/splitrows while rejectingbranding andpercent-only/nonnumeric/negative headerinputs, with2new layoutfixtures (23tests total with21parser). Added whitespace-percent guard andfixture.35fullmanifest excludes these2files, avoidinglateroverwrite. Six34source/testfiles nowawait finalsource review/compilation; actualapphelperremainsunchanged until33commit.

## Final component acceptance and testing delivery — 2026-10-29

This final record supersedes pending component checks above. JDK21 `:app:testDebugUnitTest` filtered to LabelNutritionParserTest, LabelTextUsabilityLayoutTest, NutritionCaptureContractsTest and OcrSpaceTextExtractorTest plus `:app:assembleDebug` passed in2m41s (`app/build/story34-build.log`): **53tests,zero failures/errors/skips**, comprising21parser+2layout+30existingregressions. Independent source review PASS after all known omitted-heading/row/serving-reference and zero findings were corrected. Seven-file applied source/catalog manifest94b584041948c9d689960170f049bf835dcfdc6a5a466f68e2d0fae5a455195c.

Printed references remain separate from totals, exact original numeric matches precede deterministic conversions, raw excerpts are discarded, and ambiguous/incomplete context cannot enable ingestion. The concentrated usability extension covers explicit unit headers/split rows without accepting branding/negative/percent-only text. No UI call sites or storage/schema changed; no new UI-name gate is triggered. Real-model correctness and conservative-layout recall are not established by fixtures and remain36–37evaluation work.

Final metadata-selected APK `foodus-dev-3_2_45_5.apk`, version3.2.45.5-dev/code148, SHA-256 `4f3da782fcccb344baf282832d3c720f1e1ab6b3d899e62bc9c4087c69a9fd8e`. Both authorized local destinations verified. SamsungSM-A057F/API35 in-place dev install and MainActivity launch Status:ok passed; process remained running. No owner data clear, provider request or production scan activation.

Story34 component closure produces35M2closed+10B=45, retaining generation3/delivery2/release5. [Completion transaction](../../../_boss-runs/milestone-2-ocr-sequential/story-34-receipt.json) binds checked identity and status metadata; commit/reconciliation next. Story35 now owns production integration and end-to-end review/diary acceptance.
