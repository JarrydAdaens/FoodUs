---
name: nutrition-eval
description: Controlled public-fixture AI/OCR execution with shared production adapters.
metadata:
  version: "1.0"
  owner: "Jarryd Adaens"
  repo: "FoodUs"
---
# Nutrition evaluation

Local execution verifier for Milestone 2 Story 36. Machinery, configuration, launcher, self-test and synthetic contract fixtures live here. Controlled public inputs live in ../eval-data and ignored immutable results in ../eval-results, the explicit project layout exception. This module runs providers only when mode is explicitly live. Story 37 extends it with offline immutable grading and saved-run comparison; provider/model selection remains an external acceptance gate.

## Trigger

Run the offline self-test after changing nutrition capture prompts, schema, adapters, runner/configuration, fixture truth or artifact format. Before claiming live model/OCR quality, run the relevant controlled lanes with explicitly supplied credentials and record their immutable evidence; mocks cannot establish accuracy. Existing AGENTS §0.2 routes these triggers through the harness index.

## Contract

From repository root, on Windows with JDK 21 and the Android build prerequisites:

~~~powershell
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/run.ps1 -SelfTest
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/run.ps1 -Config harness/nutrition-eval/config.json
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/run.ps1 -TestLauncherParity
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/run.ps1
~~~

Config-file mode is noninteractive. No-config mode opens WinForms and projects its controls into the same strict CLI config. It defaults to offline even if the example config was edited. Cancel produces no provider requests. Choose a label-only set for B/C/D. The parity check constructs the same offline C/two-repeat selection through file and launcher projection paths, runs both through the CLI, and compares canonical config hashes. An actual no-config interactive check remains required for visible WinForms claims.

| Exit | Meaning |
| --- | --- |
| 0 | All selected calls/validators succeeded, or offline self-test passed; no accuracy/grade claim |
| 1 | A case execution or self-test assertion failed |
| 2 | Invalid config, corpus/hash/key preflight, conflicting arguments, or launcher cancelled |
| 3 | CLI build/tooling unavailable or no CLI marker from Gradle |
| 4 | Runner/launcher/filesystem infrastructure or report failure |

Output: one compact PASS/FAIL nutrition-eval line with code/reason/report. JSON reports and captured Gradle output live in ignored runs/<unique-directory>. Raw execution evidence lives in ../eval-results/{models,ocr,pipelines}/<safe-subject>/<UTC-timestamp-and-UUID>. Every output file is created new. Repeating a run creates a different directory. Interruptions may leave incomplete directories without run.json; those are not complete evidence. Results are ignored by their own root .gitignore; do not force-add them.

The optional direct task is .\gradlew.bat --no-daemon :app:nutritionEval -PnutritionEval.config=harness/nutrition-eval/config.json. The entry point maps stable runner codes; Gradle itself returns its own task-failure exit, so automation should use run.ps1 or read its report. No task is attached to check/build and there are no JUnit annotations in the CLI. Sources compile in the Android unit-test friend classpath and reuse actual internal production classes. No new dependency is added.

## Lanes and comparability

| Lane | Actual operations | Group | Included cost/timing |
| --- | --- | --- | --- |
| A | Production OpenRouterAiImageRouteScanner, shared route prompt/request/parser; classifies label or returns food estimates in one call | models | One vision request; no OCR/parser |
| B | Production OcrSpaceTextExtractor with its exact multipart/limits/error policy | ocr | One conventional OCR request; tokens/model null |
| C | Same OCR extractor then production OpenRouterLabelNutritionParser and strict source validator | pipelines | OCR + text parse; starts from known label, classifier excluded |
| D | Production NutritionAiTransport, shared LabelNutritionPrompt/schema with versioned image-input override | models | One direct vision label request; evaluation-only |

C deliberately measures the known-label subpipeline; it must not be presented as full vision+OCR+parser cost. No hidden classifier, retries or fallback is added. A + C comparisons require matching fixture/prompt/config provenance and explicit classification-cost accounting; this module does not silently splice independent runs into production pipeline success. Production app orchestration remains owned by Story 35.

D uses the same label field/reference schema and printed-fact instructions. Its only prompt delta says to read the image, quotes visible lines as model claims, and identifies evaluation-vision-label-1. It validates structural bounds/fields/units, not printed grounding. It NEVER fabricates recognised OCR text from model output and invokes the strict production validator on that fabricated text. Its grounding marker explicitly distinguishes image claims from C's production-ocr-source-validated output. D must never activate as an app fallback.

Case duration covers adapter/client lifecycle and validators; excludes preflight, fixture preparation, artifact writes, Gradle and launcher. Per-call adapter traces retain actual step/provider/model/start/duration/status, available input/output/total tokens, OCR processing time and supplied image bytes. Offline timings and usage are synthetic and marked as such. End-to-end run duration includes artifact persistence between cases and is labelled separately. Unknown values stay null. No OCR tokens are invented.

## Configuration and secrets

config.json is a safe offline example. mode: offline/live; lane: A/B/C/D; cases: exact controlled case IDs (empty selects all applicable); repeats: 1–20, at most 400 calls. No wildcards, traversal or additional providers/tuning knobs. Both endpoints are always validated as HTTPS with no userinfo/query/fragment. All selected image hashes, files, expected IDs, manual-review markers, counts, case routes, cost metadata and needed keys validate before any client is constructed. B/C/D reject explicitly selected food cases. Symlinks and path escapes are rejected. Config is a repository-relative JSON file (entry point accepts simple ASCII path components).

Only ai.keyEnvironment and ocr.keyEnvironment name credential sources. No literal-key field exists; unknown fields fail. Keys resolve only for needed live stages. Keys are never written to effective config, traces, provider artifacts, reports or logs; the artifact writer also redacts exact resolved key echoes. Raw controlled successful provider bodies are retained boundedly, while error/oversized/non-JSON bodies are not. No headers are recorded. The module must only receive controlled public corpus images. Owner images, diary data and private endpoints/keys are outside its permitted artifacts.

Optional costs.ai has inputPerMillion, outputPerMillion, currency (ISO 3-letter) and provenance (dated price/plan source). costs.ocr has perImage, currency and provenance. Null means unavailable. Explicit documented free plans may use zero. Valid OpenRouter reported account charges take precedence over configured token estimates; arbitrary compatible endpoints inherit no currency assumption. aiCost and ocrCost remain separate on every call. No complete combined cost is asserted here. Configured per-image cost is an estimate for each attempted OCR request; failed-call billing may differ and must remain labelled. Threshold is recorded for later offline grading; execution does not apply it.

## Controlled fixtures

See ../eval-data/README.md for source links, image licences, transformations and limitations. Each case contains image.jpg, expected.json and provenance.json. Expected label fields retain printed values/units, explicit reference alternatives, unknown fields and manual notes. Alternative printed kJ/kcal representations are valid; no inferred energy or portion mass is accepted. Food cases assert route, plausible name semantics and numeric/schema validity only; exact weights/calories are unknown. Expected truth and image hashes are never edited by execution.

prepare-fixture.mjs is an explicit bounded public-download helper for provenance-pinned re-preparation into a NEW target file. It checks source/derived hashes, strips APP1–APP15/COM metadata and does not overwrite corpus data. It is not called by run, self-test or grading.

## Self-test and visible checks

The explicit self-test covers strict unknown-field rejection, all URL/provider/filter/repeat validation, missing-live-key preflight before clients, safe subjects/paths, all four actual production request paths, source-grounding distinction, food parsing, trace metrics/cost unknowns, redaction, create-new enforcement, repeat/run isolation and unchanged truth/images. Offline responses intentionally contain synthetic facts rather than perfect answers for real images; execution PASS proves machinery, not quality.

After self-test and parity PASS, run no-config WinForms: verify A default/offline, editable AI endpoint/model, OCR provider/endpoint, checked cases, repeat bound, Cancel, label-only validation, then choose C + label-rice + repeats 2 + offline and Run. Inspect effective-config/run.json, two repeat outputs, OCR file and trace step order. Repeat file mode using the generated launcher-config.json and verify canonical config hashes. Confirm missing live key fails preflight without provider calls. No live endpoint/key is required for any UI check. A reviewer must document unavailable desktop checks.

## Artifact contract and Story 37 seam

ARTIFACTS.md defines raw format v1 and the synthetic contract fixtures. Story 37 owns grade/compare commands and may read these immutable inputs without constructing clients. Story 37 adds the offline grade/compare entry points documented in [OFFLINE-GRADING.md](OFFLINE-GRADING.md). Provider/model credentials, representative live comparisons and final selection rationale remain external acceptance gates.

## Offline grading and comparison

Run the grading self-test after changing scorer/threshold/cost/comparison or artifact/truth contracts. The full command/exit/output/limits/scoring contract is in [OFFLINE-GRADING.md](OFFLINE-GRADING.md). Grade and compare never call providers or mutate raw evidence. Use `grade.ps1 --self-test`, `grade.ps1 <raw-run>`, and `compare.ps1 <left-raw-run> <right-raw-run>`. They create separate new ignored grade directories; execution PASS remains distinct from accuracy. All representative live acceptance and candidate selection stay outstanding.
