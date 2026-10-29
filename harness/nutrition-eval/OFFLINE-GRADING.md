# Offline nutrition grading and comparisons

This extends Story 36's raw execution module for Story 37. Grading and comparison use Python 3.10+ standard library only. They import no production clients or HTTP libraries, construct no clients, and never call providers. The self-test blocks sockets, connections and DNS during both real command entry points.

## Trigger and commands

Run the grading self-test whenever raw artifacts, expected truth, schema/prompts, scoring rules, thresholds, cost aggregation or comparison identities change. Regrade saved controlled runs after changing a scoring config. Complete representative live corpus execution and record the owner-approved candidate rationale before claiming quality or selecting a provider. Offline implementation does not close that acceptance.

From repository root:

~~~powershell
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/grade.ps1 --self-test
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/grade.ps1 <raw-run-directory>
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/compare.ps1 <left-raw-run> <right-raw-run>
~~~

The wrappers select python from PATH and forward to the following exact entry commands:

~~~text
python -B harness/nutrition-eval/grade.py --self-test
python -B harness/nutrition-eval/grade.py <raw-run-directory> [--grading-config <file>] [--truth-root harness/eval-data]
python -B harness/nutrition-eval/compare.py <left-raw-run> <right-raw-run> [--grading-config <file>] [--truth-root harness/eval-data]
~~~

No Gradle, Android SDK, app, keys or network access is needed. Raw input may be absolute or relative to the current directory. Every path recorded inside artifacts must be a safe relative path with simple components. Output always uses a new UUID directory under nutrition-eval/runs/{grade,compare,grading-self-test}; no overwrite or in-place grade is supported. Selecting an input ancestor containing the output root is rejected before any output write.

| Exit | Meaning |
| --- | --- |
| 0 | Grade: every selected repeat passes; compare: identities permit paired accuracy comparison; self-test: all checks pass |
| 1 | Grade has a failed repeat; compare has incompatible identities; or self-test assertion failed |
| 2 | Invalid arguments/config, incomplete/malformed artifacts, hash mismatch or unsafe paths |
| 3 | Python missing or below 3.10 |
| 4 | Filesystem/report infrastructure or unexpected internal failure |

Each command emits one compact PASS/FAIL line and a JSON report. Invalid setup emits a compact line plus structured JSON to stdout before an output directory exists. A comparison PASS concerns comparability; inspect both candidates' pass counts and critical errors. No quality winner or provider selection is inferred automatically.

## Immutable input and output contract

Raw format v1 is defined in ARTIFACTS.md. The reader rejects a missing final run.json, duplicate JSON keys, nonfinite/oversize measurements, traversal/absolute paths, symlinks/junctions or redirected ancestors, excess files/bytes/cases/calls, duplicate case/repeat or path entries, missing repeats, inconsistent repeated fixture hashes, malformed actual/traces/costs/tokens and wrong identity/status/grounding. All raw files are bounded and SHA-256 inventoried. Missing expected snapshots, trace files, declared provider response files or applicable OCR text are errors. Malformed raw evidence gets an invalid-artifact failure; a valid failed provider/stage remains a scored zero in the sample.

Snapshot bytes must match expectedSha256 and the snapshot's case/image identities. Exact effective-config serializer bytes are verified against configSha256, permitting only its writer's single appended LF; this respects Story 36's pretty serializer and does not guess a different canonical representation. Synthetic hand-authored legacy format fixtures may declare null configSha256; live runs may not. Live evidence must identify prompt/source hashes. Recorded source hashes identify the producing revision; they are not compared with today's source tree while regrading.

By default image identity is the recorded hash, because raw runs do not copy images. Supply --truth-root to additionally verify the current image.jpg and expected.json bytes against the recorded hashes. If source truth changed, grade the immutable snapshot without --truth-root and report that image verification was recorded identity only. Never update truth to improve a candidate score.

Raw directories and supplied current truth/image files are SHA-256 checked again before and after writes. summary.json records the full input inventory and verification scope. These checks establish unchanged local bytes during grading; the raw format has no cryptographic signature proving that a third party never changed a run before grading.

Each grade output owns <caseId>/repeat-NNN/grade.json and summary.json. Comparison outputs own separate left/ and right/ grades/summaries plus comparison.json. They retain every valid failed route/call and unmatched case. No grade file is placed beside actual.json. Interrupted output without a final report remains incomplete and never overwrites a previous grade.

## Scoring seam

grading-config.json is the only scoring/limit tuning seam. Its SHA-256 is recorded with every summary. A null passThreshold uses the immutable run's declared threshold; an explicit 0–100 value predeclares a separate regrading policy. Freeze one grading config before comparing candidates. The default run threshold is 80; synthetic food golden inputs deliberately declare 90. Changing policy does not rewrite run configuration or expected truth.

Start at 100 and subtract field penalties, clamped at zero:

| Error | Default penalty |
| --- | --- |
| Wrong route / execution failure | 100 |
| Wrong basis or values copied from a different reference alternative | 60 |
| Missing basis | 25 |
| Missing required fact | 8 |
| Missing optional fact | 1 |
| Wrong value / incompatible unit | 12 |
| Numeric value invented for unknown/unapproved truth | 20 |
| Malformed schema / failed food semantics | 30 |

Every reason retains its field, status, expected and actual value, detail, penalty and critical flag. Pass requires score at least the threshold, successful execution, exact route, no wrong-basis critical errors, and no schema/unknown-fabrication violation. Critical basis errors remain visible even with a low threshold. Wrong value and unit status remain distinct. Optional omissions carry far less weight than basis errors; configuration rejects a basis penalty less than ten times the optional penalty.

A label selects one coherent allowed basis/column. It never independently picks the easiest alternative for every nutrient. Explicit serving mass must agree; missing or invented serving mass is visible. Mass conversions use g/mg/ug/mcg/µg/μg, energy conversions use kcal/kJ and 4.184, and printed energyAlternative values are independently valid despite label rounding. No g/mL density conversion, salt/sodium inference or portion rescaling is invented. Omitted/null truth stays unknown; numeric zero remains a real known value.

Lane B grades printed numeric/unit/reference fact recovery. Harmless whitespace, punctuation, case and row ordering normalize only for matching; source ocr.txt bytes are retained and hashed. Field aliases cover the controlled English/French headings; no spelling repair, digit replacement or nutrient inference occurs. Numeric and unit facts must occur after their heading on the same row. This intentionally conservative lexical checker can miss genuine recovery in wrapped/unit-header-only layouts; it exposes missing facts rather than granting unsupported matches. It does not validate full table layout grounding. Lane C's actual production validator owns OCR source/column grounding; the grader additionally scores structured label accuracy and reports OCR recovery separately, including when parsing failed.

Food cases assert their stated name semantics, bounded count, finite/nonnegative nullable schema, and any explicitly declared broad absolute-total nutrient bounds. There is no invented exact weight/calorie target. Null nutrients stay unavailable. For optional nutrientTolerances, each field uses {minimum,maximum} and applies to summed pictured totals only; no assumed weight or density enters that sum.

Lane A label successes grade classification only and explicitly state that extraction was unmeasured. B grades OCR recovery. C grades production OCR+parser starting at a known label, excluding classification. D grades evaluation-only vision image claims, with a separate grounding identity. A/C are never combined to claim complete production accuracy, latency or cost.

## Summaries, stability and comparisons

Summary includes mean/min/max/population variance and pass counts, route/execution/stage failures, independently visible critical errors, case and stage latency, and end-to-end run wall duration with its distinct timing boundary. Failed valid calls stay in counts, latency and cost evidence. Repeat reports retain raw text SHA-256 and identity, fact recovery and score for each repeat, unavailable text counts, score variance and latency variance. Text identity is unavailable when any repeat lacks text, rather than treating missing OCR as identical.

AI tokens report available totals plus per-field available/attempted-call coverage and completeness. Conventional OCR has no token/model metric. AI and OCR costs remain separate with currency/provenance and pricing-basis counts. A documented free amount can be zero. Unknown cost remains null; a combined total exists only when all applicable actual-call components are known and share one currency. Missing call evidence and failed routes remain explicit; C totals never include the absent classifier. Prices are estimates for attempted calls, not a billing receipt.

Comparison regrades both immutable raw runs with one supplied policy, retaining paired and unpaired case detail, raw failures and critical counts. It reports identities for case/image/truth hashes, repeat counts, fixture versions, route lane/grounding, synthetic/live mode, source hashes, schema/prompts, configured provider/endpoint/model, cost policy, threshold and timing boundary. Model/provider/endpoint are intentional candidate axes but remain explicit differences. Other config/source/prompt/sample/lane differences block a paired accuracy claim. Price/plan/currency/provenance differences block a cost claim without obscuring accuracy detail. A C-versus-D comparison remains descriptive and explicitly incompatible in production grounding; it is never silently pooled.

fixtures/grading-v1 contains a hand-authored raw archive and separately pinned golden case/summary projections. It is synthetic, with invented latency/tokens/free-price metadata, not observed model evidence. Self-test materializes these raw inputs only beneath its fresh ignored output; checks wrong basis/optional facts, coherent alternatives, conversions/printed kJ, wrong units/values, unknown zero, noisy/repeated OCR, food bounds, failures, unknown usage/cost, hostile artifact boundaries, actual entry points with sockets/DNS blocked, and unchanged raw/truth hashes. It reports whether a real OS symlink could be created; if Windows refuses, the detection adapter is exercised and the missing real-link evidence is explicit.

## Outstanding live acceptance

No actual model/OCR provider has been selected and no live credential is available in this implementation run. There is no observed accuracy advantage, quality winner, final regression baseline or selection rationale. Story 35 production acceptance and Story 36 real execution precede final Story 37 comparison acceptance. Run the controlled representative corpus with supplied prerequisites, fixed thresholds and repeated candidates, review detailed failures/critical errors and cost completeness, then record the owner decision in the Story plan. Ten convenience public images alone do not establish representative production quality.
