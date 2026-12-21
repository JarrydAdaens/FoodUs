# Plan: Controlled nutrition corpus and production evaluation runner

Status: Transferred (2026-12-21). The offline runner is delivered. The interactive and live checks are unscheduled in [X-003](../../../milestones/milestone-x.md#x-003).

## Original implementation record — October 2026

Authority: Owner's 2026-10-29 rails-boss-execute-workflow request, sequential Stories 30–37.
Status owner: [Milestone 2 Story 36](../../../milestones/milestone-2.md#story-36).

## Outcome and scope

Create the nutrition-eval module, controlled public-image corpus and immutable raw artifact contract for Story 37. Four explicit lanes reuse production vision/OCR/text execution. Lane D is evaluation-only and cannot establish OCR-grounded production validity. Default execution is offline. Credentials come only from named environment variables. No provider selection, paid calls, grading, app activation or publication is authorized in this worker slice.

This worker owns only this plan and mirrored proposed files under ignored app/build/ocr-story36-draft. Coordinator applies files after Story 35 acceptance, runs checks, reconciles status/version, builds and performs delivery/commit transactions. Preserve concurrent edits; baseline/SHA manifest guards application.

## Current understanding

Actual Story 30–34 contracts/adapters/request factories are available. The runner will compile in the Android unit-test friend classpath through a narrow Gradle seam; module machinery stays under harness/nutrition-eval. No JUnit annotation or default-suite live execution is introduced. Existing AGENTS §0.2 routes module triggers through the harness index; no AGENTS edit is needed. Input/output roots retain their documented exception.

## Dependencies and delivery steps

| Step | Change and evidence | Prerequisites | Estimate / uncertainty |
| --- | --- | --- | --- |
| 1 | Inspect production seams and module contract; record primary plan | Existing contracts | Complete inspection; no runtime claim |
| 2 | Collect 5 label + 5 food JPEGs, strip metadata, inspect manually, preserve provenance and licences | Public images/network | Network rate limits possible; report any gaps |
| 3 | Draft strict config/preflight, immutable writer, production-reusing four lanes and costs/traces | 30–34 production APIs | JVM integration needs coordinator compile check |
| 4 | Draft PS noninteractive/WinForms front ends and shared launcher seam | Common CLI/config | Windows UI execution pending |
| 5 | Draft meaningful offline selftests, index/README/artifact contract and manifest | All draft machinery | Coordinator runs tests and review |
| 6 | Apply/build/runtime/deliver/commit accepted scope | Coordinator, Story 35 boundary | Worker cannot claim these checks |

## Checks and recovery

Coordinator commands after application: powershell -NoProfile -ExecutionPolicy Bypass -File harness/nutrition-eval/run.ps1 -SelfTest; repeat with -Config harness/nutrition-eval/config.json; use -TestLauncherParity and no-config WinForms mode with offline cases. Compile via :app:nutritionEval and explicit config argument; Android debug build/device checks follow run briefing. Live controlled comparisons remain external gates until explicit provider/model/key prerequisites exist. Compare input hashes before/after all executions; output paths are unique and create-new only. Mirror application is guarded by manifest baseline hashes, preserving unchanged originals. No actual application source or harness files changed by this worker.

## Questions and assumptions

Candidate provider remains OCR.space without selection or keys. Unknown usage, pricing and processing time remain null. Lane C begins with a known-label corpus image and excludes classifier cost; lane A measures classifier/direct food estimate separately. Full production label pipeline comparisons must sum compatible saved A/C evidence or run the production orchestration explicitly in future; no hidden classifier call. Lane D keeps shared schema and label instructions with a documented image-input override; schema validity is separate from source grounding.

## Evidence and execution record

2026-10-29: Read AGENTS, laws, relevant Design/OCR/evaluation, Story 36/37, workflow, harness index/template, boss briefing, rails-planning skill/template and production APIs using Node file APIs. No process commands, builds, tests or live provider calls run. Four genuine fixtures downloaded and visually inspected so far; subsequent Commons download received HTTP 429. Corpus is not yet accepted. Next: finish corpus, implement isolated drafts and hand off explicit pending checks.


2026-10-29 isolated draft handoff: 72 mirrored files, manifest SHA256 3e8fc109a00534ff0d73f0fce1f2cc2152f37f345bb39b5f83948e39801dd1f0; all baselines match. Ten genuine public JPEGs (5 labels/5 foods), 2,822,374 bytes total; 10/10 expected image hashes match and all images directly visually inspected. 41 JSON files parsed. Metadata stripping/signature checks passed; unnecessary source GPS/camera/date metadata omitted from provenance; original creator/licence attribution and full legal terms retained. Small synthetic artifact examples are explicitly hand-authored, not observed run evidence. Candidate corpus download HTTP429 recovered with a later bounded retry; no missing case gaps remain. Candy invisible energy/weight and percent-only nutrients stay unknown; British dual product references accepted; food semantic truth only.

Implementation drafted: actual production-reusing lanes, strict complete preflight, named env keys, bounded/redacted immutable artifacts, metrics/cost/source identity, explicit offline selftest, PowerShell config/WinForms shared projection and parity seam, harness index trigger, fixture preparation helper and Story37 raw contract. Draft validation and commands are in app/build/ocr-story36-draft/handoff.md. No actual application/harness files changed, no commands/processes/compiler/runtime tests or live AI/OCR calls run. All checks listed above and independent review are pending coordinator application after35. Plan remains In Progress; milestone status unchanged and uncommitted. Next: coordinator review/apply/compile/selftest/WinForms/build/runtime, then reconcile acceptance honestly; live quality remains external.

Coordinator source review found nestedJSONcredential-echo redaction gap and config-hash documentation mismatch. Corrected isolateddraft redactor repeatedlyinspectsstandardJSONescapes up to32layers, suppressesrecoverablesecret/excessivedepth, addsnestedAIenvelope+nonJSONescapedsecretfixtures. ARTIFACTS now describes exactprettyserializerUTF8bytes excludingwriterLF. IndependentnarrowrereviewPASSWITHNOTES; revisedmanifestb81980b1ef66eacd65a7faa282c36fdec9ccf4567158fb7fc73e7bb48edac691. Allcompilation/executionchecks remainpending. Story37notified ofhashcontract.

Coordinator applied all 72 reviewed files after Story 35 reconciled at 3d2d27cfeac8fe787ec2911a156ae80c53663308. Draft and actual baselines matched manifest 7ae984b6597f407f97cce8eccf88c8f2a773a690f4465eb823148119e483d3e4. Canonical version remains 3.2.46.5 because live Story 36 acceptance is open; installation code advances to 150. Execute actual self-test first, then config/parity/launcher and app gates. No live requests or provider selection.

First actual compilation exposed Files.readString/writeString unavailable in the Android compilation API stubs despite JDK 21 runtime. Replaced these Java 11 convenience methods with Java 7-compatible UTF-8 buffered readers/writers. Resource closure, strict decoding and CREATE_NEW output semantics remain intact. Initial failed logs are retained; rerun module compilation/self-test and app checks before acceptance.

Observed initial wrapper build failure wrote its JSON report but lost the compact failure line: exit occurred inside collected Invoke-Evaluation output. Controlled failures now throw fixed code/reason data to the outer reporting boundary, which emits the line and report before exiting. Arbitrary exception messages remain suppressed. Validate traversal rejection/exit 2 and actual successful wrapper modes after this correction.

Coordinator actual checks: 32 CLI self-test assertions passed, including all four production/evaluation lanes, request parity, no-client missing-key preflight, nested-secret redaction, harmless-byte preservation, escape-depth suppression, repeated immutable runs and unchanged corpus. Default offline A config passed over all 10 public cases. Config/launcher projection parity passed with identical C/rice/repeats-2 config hashes. Full unit/build command passed (330 tests, no failures/errors/skips; final build16s). Wrapper traversal check returned compact FAIL/JSON code2; safely induced missing-JDK check returned compact FAIL/JSON code3 and restored the parent JDK environment.

Native WinForms interaction remains unverified: both hidden-host and visible-host launches returned owned processes, but native app/window inventories exposed no matching form (18 other windows available, no locked-desktop marker). No control interaction, Cancel or food-selection validation is claimed. The unobservable owned helper is being stopped after process identity verification; source and projection parity checks passed. Full Story 36 remains In Progress for this GUI check and live-provider execution.

Code150 metadata-selected APK installed/launched on the Samsung, process alive, both authorized local copies verified. SHA256 0b41164f7327b0831e51129354e537a9bfd1fedd9cd1a60a2208c779042ba304; canonical version3.2.46.5 retained. Prepare an implementation-only receipt for the verified offline core/corpus/config projection, retaining the unrun interactive/live acceptance explicitly.

Implementation-only delivery accepted under story-36-implementation-receipt.json, checked identity 7bcafce67063030e6048d26e00c73f0c253dcd97f9bdf6704b52492a51389f15. Independent actual-source review passed with notes. Story 37 draft successfully reads actual offline A/C artifacts and reports expected accuracy failures against real truth (exit1, not malformed-artifact exit2). No live evidence, GUI waiver or full Story closure. Next: execute interactive selection/Cancel and representative live lanes once prerequisites are supplied.
