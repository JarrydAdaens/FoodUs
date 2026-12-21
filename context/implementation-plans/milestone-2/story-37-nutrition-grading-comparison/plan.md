# Plan: Offline nutrition grading, stability and comparisons

Status: Transferred (2026-12-21). Offline grading is delivered. Live comparison, selection and baseline work are unscheduled in [X-004](../../../milestones/milestone-x.md#x-004).

## Original implementation record — October 2026

Authority: Owner's 2026-10-29 rails-boss-execute-workflow request for Stories 30–37, serial delivery with coordinator-owned build/runtime/commit boundaries; no provider chosen or key supplied.
Status owner: [Milestone 2 Story 37](../../../milestones/milestone-2.md#story-37).

## Outcome and scope

Extend the existing nutrition-eval module with separate offline grade and compare commands. Read saved Story 36 raw-format-v1 evidence and immutable expected snapshots without constructing clients, making provider calls or modifying raw/truth. Produce separately owned per-case grades, summaries, repeat stability and paired comparison detail with explicit incompatibilities. Unknown usage/cost/nutrition stays unavailable. Keep C's production OCR source validation distinct from D's evaluation-only image claims; C excludes the classifier and A/C are never silently pooled.

This implementation does not assert a quality winner or complete representative live comparisons, provider/model selection or the final regression baseline. Those acceptance items stay OPEN until supplied external prerequisites and accepted Story 35/36 execution evidence exist.

Worker ownership is confined to ignored app/build/ocr-story37-draft mirrored module files and this primary plan. Actual source/harness/catalog/trackers/AGENTS and the stable Story 36 draft remain coordinator-owned. No shell/process/build/device/commit/provider operations are authorized for this worker.

## Current understanding

- [Design evaluation contract](../../../design.md#aiocr-evaluation-harness) and Story 37 own scoring, stability, provenance and comparison requirements.
- [Harness contract](../../../../harness/README-HARNESS.md) applies; extend one existing module rather than add machinery elsewhere.
- Story 36 draft baseline manifest SHA-256: 3e8fc109a00534ff0d73f0fce1f2cc2152f37f345bb39b5f83948e39801dd1f0 (72 files). Its ARTIFACTS.md and synthetic-contract-v1 define immutable inputs. Coordinator subsequently identified that config hashes use pretty serializer bytes; this draft verifies exact bytes with the optional writer LF, not a guessed compact encoding.
- Sole modified existing module file is README.md, based on the Story 36 draft. New implementation is Python 3.10+ standard library, PowerShell wrappers, scoring config, OFFLINE-GRADING.md and clearly synthetic raw/golden fixtures. ARTIFACTS.md is deliberately not mirrored because coordinator owns its current review correction.
- No production app/UI/Gradle call sites change in Story 37. App tests/build/runtime remain coordinator delivery requirements; no UI-name trigger is introduced by these module additions.

## Dependencies and delivery steps

| Step | Change and evidence | Prerequisites | Estimate / uncertainty |
| --- | --- | --- | --- |
| 1 | Bounded immutable raw/config/truth reader; validated cases/repeats/paths/hashes/traces/costs/units | Stable Story 36 artifact contract | Implemented draft; executable validation pending |
| 2 | Exact routes; coherent reference alternatives; critical basis errors; unit/printed-energy conversion; unknown preservation; semantic food tolerances | Reader and truth schemas | Implemented draft; golden results unrun |
| 3 | Separate new grade outputs and summaries; repeat identity/recovery/variance; AI-token coverage, separate cost completeness/provenance and explicit paired incompatibilities | Scorer and raw traces | Implemented draft; entry point checks pending |
| 4 | Synthetic raw archive, pinned golden projections, socket/DNS-blocked self-test, malformed-boundary and byte-integrity checks | Prior three steps | Implemented draft; no PASS claimed before coordinator executes |
| 5 | Coordinator baseline/SHA apply, independent review, actual self-test, app build/runtime and per-Story implementation delivery | Story 36 applied and its required checks accepted | Pending; shared README must merge if its baseline changed |
| 6 | Controlled representative live candidate repeats and comparisons; record measured rationale and regression baseline | Provider/model choice, credentials and accepted production/execution evidence | External wait; no fabricated estimate, quality result or closure |

## Checks and recovery

Required offline commands after applying the reviewed draft:

~~~powershell
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/grade.ps1 --self-test
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/grade.ps1 <saved-controlled-raw-run> --truth-root harness/eval-data
powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/compare.ps1 <left-controlled-raw-run> <right-controlled-raw-run> --truth-root harness/eval-data
~~~

The self-test materializes 27 synthetic case/repeat inputs across six runs, never observed provider results. It includes pinned wrong-basis versus optional, missing/wrong facts, mass/energy conversion, printed kJ, coherent/mixed columns, unknown zero, noisy/repeated and failed OCR, food semantics/schema/broad tolerances, partial AI usage and documented free/missing cost. It exercises both real grade/compare entry points with socket/connection/DNS functions blocked, checks stable exits and raw/truth SHA-256 preservation, and rejects malformed/traversal/hash/duplicate/missing/interrupted/oversize inputs. Real symlink creation may be unavailable on Windows; the report distinguishes real OS evidence from an adapter detection check.

Read-only review should inspect exact pretty config hashing, output isolation, schema/measurement limits, all failed cases retained, no network imports/client construction, critical and unknown safety guards, and comparison source/prompt/price identities. Runtime output stays ignored under the existing module runs directory. Results use create-new files and UUID directories; old raw/truth/results remain intact. The coordinator must verify the Story 36 baseline and each draft SHA before copying; stop and merge any changed baseline rather than replacing it.

Coordinator owns meaningful Android checks, build/run, local testing-APK delivery, status/version/receipt and explicitly authorized commit. No commands above, Python self-tests, Android builds or runtime checks have been run by this worker.

## Questions and assumptions

- No live key/provider/model is selected. The example config's model/provider are candidates only; no request is made.
- The ten public convenience images supplied by Story 36 are useful inputs but do not establish representative measured quality.
- Default scoring threshold comes from saved immutable config; an explicit separate grading config predeclares any changed policy and is hashed in the result.
- Raw runs do not copy images. Snapshot and config integrity always validate; optional --truth-root validates actual current image/truth bytes too. Summaries state the scope.
- Same-lane candidate model/provider/endpoint differences are explicit candidate axes. Fixture/repeat/source/prompt/schema/other-config/grounding differences block a paired accuracy claim; price/plan/currency/provenance differences block cost comparison. Cross-lane C/D detail remains descriptive with explicit grounding incompatibility.
- Grade PASS means accuracy/safety policy passed; run PASS means calls/validators executed; compare PASS means comparable identities. These are distinct.

## Evidence and execution record

2026-10-29: /root/story37 read project AGENTS, relevant laws, Design evaluation, owning Story, harness contract/template, boss-run briefing, Story 36 handoff/raw schema/config/examples and rails-planning skill/template. Requested model/effort inherited; observed values unknown. No child agents dispatched.

Implemented only isolated mirrored module drafts and this plan. Static Node checks parsed all three proposed JSON files and every archived raw JSON value; verified all 27 expected snapshot SHA-256 values, six exact serializer config hashes and pinned archive SHA-256 f2731802a1c5bf315b344dcd57d9f190ac6111fbe9d47a3fa513babe108b62d5. Import inventory contains standard-library modules only (socket appears solely in the blocking self-test). These checks cannot establish Python syntax, scoring accuracy, shell-wrapper behavior or Android/runtime acceptance. No real source/harness/tracker files changed by this worker.

One auto-review rejection misidentified a helper-relative draft argument as an actual harness write. Read-only path proof showed the helper resolved under the authorized ignored Story 37 root. A subsequent explicitly absolute isolated write was accepted. No rejected action ran, no actual harness write occurred, and no approval requirement remains.

Next action: finalize draft SHA/baseline manifest and hand off for coordinator independent review and command execution after Story 36's serial delivery boundary. Preserve this plan's open live gate even after offline implementation checks pass.

Coordinator applied 15 module files after Story36 committed/reconciled at d9bb3aab5e5af2e2d452d003bba1c596a52e1e2f. All baseline and content SHA256 guards passed manifest1de94b71d8cf3e3711f79cdadfc45f5c657abbdadb7bfdaa04a4eed39a5a555a. Independent review PASS WITH NOTES after six boundary/regression fixes; isolated 14-group self-test passed. Actual module checks and code151 build/run/delivery follow. Canonical3.2.46.5 remains unchanged because full live acceptance is open.

## Coordinator actual acceptance, 2026-10-29

Both PowerShell-wrapper and direct Python self-tests passed all 14 regression groups. Network attempts were zero with socket/connection/DNS blocked; real symlink evidence passed; raw/truth/fixture bytes remained unchanged. Pinned raw archive SHA256 remains f2731802a1c5bf315b344dcd57d9f190ac6111fbe9d47a3fa513babe108b62d5. Reviewer /root/review37 passed applied manifest1de94b71d8cf3e3711f79cdadfc45f5c657abbdadb7bfdaa04a4eed39a5a555a with notes after six boundary fixes.

Actual Story36 offline A/C artifacts were graded through public wrappers with current-image/truth verification. Canned responses correctly fail accuracy with exit1; artifact validation succeeds. C-to-C comparison passes exit0; C-to-A explicitly fails comparability exit1. All report inputsUnchanged=true. These mock results establish compatibility/tool behavior, never observed candidate accuracy. Outputs remain ignored.

JDK21 testDebugUnitTest/assembleDebug passed29s; the unchanged 330-test suite was up-to-date (50 XML suites, zero failures/errors/skips). Code151 metadata-selected APK foodus-dev-3_2_46_5.apk SHA256 e1017c609821b9e6ff8b95c115d6c2c597ca5f4eccfbb8fe068268bb63ad79d1 copied and verified at both authorized destinations; installed in place and cold-launched on Samsung (Status ok, process alive). Initial runtime command used an incorrect activity component and failed safely; the corrected manifest-qualified component passed, with both logs retained. No owner data was cleared.

Implementation-only receipt checked identity ec122c7aa39510926882b03a9362e1b7acffaab6b7f92f0facd43acd8a577c21. Full Story37 stays In Progress: choose candidates/credentials, freeze thresholds before representative live runs/repeats, then record measured comparisons, selection rationale and regression baseline. Story36 interactive launcher selection/Cancel and live lanes remain prerequisites. No provider chosen, keys recorded, live request, publication or push.
