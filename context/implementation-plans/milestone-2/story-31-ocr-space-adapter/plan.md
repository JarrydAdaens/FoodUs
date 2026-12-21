# Plan: Bounded OCR.space candidate adapter

Status: Complete (2026-12-21). The owner reported poor results and closed the adapter as delivered. Further provider selection and controlled live acceptance were waived. The October record below preserves the original test limits.

## Original implementation record — October 2026

Authority: owner request on 2026-10-29 for Stories 30–37 through rails-boss-execute-workflow, with build, runtime and per-Story commit. Provider choice and credentials remain unsupplied.
Status owner: [Milestone 2 Story 31](../../../milestones/milestone-2.md#story-31).
Coordination: [OCR run](../../../_boss-runs/milestone-2-ocr-sequential/briefing.md).

## Outcome and scope

Implement the Story 30 OcrTextExtractor boundary as an OCR.space candidate. The adapter receives the existing prepared JPEG, validates its format/size and explicit HTTPS endpoint, posts one multipart request and returns bounded usable text or fixed safe error categories. Do not activate an incomplete production label route, select a provider for the owner, embed a key, or make live requests.

Worker ownership is restricted to the ignored `app/build/ocr-story31-draft/` tree and this plan while the coordinator verifies Story 30. Two draft files mirror their eventual repository paths:

- `app/src/commonMain/kotlin/com/maksimowiczm/foodyou/ai/infrastructure/OcrSpaceTextExtractor.kt`
- `app/src/commonTest/kotlin/com/maksimowiczm/foodyou/ai/infrastructure/OcrSpaceTextExtractorTest.kt`

The coordinator applies these files only after the Story 30 delivery boundary. No existing source, Gradle dependency, Story status, shared version or receipt is worker-owned.

## Current understanding and decisions

- Story 30 provides OcrRuntimeConfig, OcrTextExtractor, OcrResult, LabelTextUsability and content-free trace contracts. This adapter does not add nutrient vocabulary, database writes or image preparation changes.
- Official [API documentation](https://ocr.space/ocrapi), rechecked by the coordinator on 2026-10-29, specifies multipart `file`, `apikey` header, provider/per-file success codes, engine 2/default auto-language behavior and the free-tier 1 MB upload limit. The adapter uses a conservative 1,000,000-byte image cap. These are adapter defaults, not a claim about every paid tier.
- Engine 2 and language auto are explicit internal request defaults. Overlay and searchable PDF creation are explicitly false. No remote image URL, retry plugin or generic AI model settings are introduced.
- A dedicated owned Ktor client has redirects disabled, fixed bounded timeouts and no logging/retry plugins. Optional engine injection supports offline HTTP fixtures. Close the adapter with its DI singleton; no unrelated shared client is closed.
- Reject non-HTTPS endpoints, credentials, whitespace/control characters, query and fragment components before any request. Reject nonprintable/oversized keys locally. Never retain raw exception/provider error text.
- Read no more than 1 MiB plus one sentinel byte, reject oversized declared/chunked responses, require successful provider and every file outcome, then bound recognised text at 65,536 characters. Brand-only or nonnutrition text is not usable. If an otherwise successful text echoes the credential, reject it rather than forwarding it to AI.
- Timing uses monotonic elapsed duration plus wall-clock start; traces retain image bytes and supplied nonnegative processing time. Usage/model/cost stay unavailable for this conventional OCR adapter.
- The [provider privacy policy](https://ocr.space/privacypolicy), checked by the coordinator on 2026-10-29, describes document deletion after processing and one-month IP logging. Settings must disclose this external image recipient and link current terms; this is not an encryption/retention guarantee made by FoodUs.

## Dependencies and delivery steps

1. Finish Story 30 interface/build delivery; apply this prepared draft into the real source tree.
2. Run the focused HTTP-engine fixture suite, repair any compiler/test issues and inspect the actual request/response boundary.
3. Independently review credential/redirect/size/error handling, build the Android app and run its unchanged shell on the connected testing device. No UI call sites change here, so the UI-name coverage trigger does not apply.
4. Coordinator records implementation evidence/receipt and invokes commit-log for its authorized commit. Story remains nonterminal until required controlled live acceptance is obtained.
5. After provider selection, on-device/external key supply and a lawful non-sensitive fixture, run controlled live acceptance and preserve the evidence without credentials or production content.

## Checks and recovery

Future focused command (JDK 21): `.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.OcrSpaceTextExtractorTest :app:assembleDebug`.

Fourteen offline cases cover multipart/header/defaults, usable text and trace metadata, unsafe endpoints/keys and zero-call preflight, invalid/oversized image input, explicit test while disabled, redirect prevention, provider/partial/per-file failure, malformed JSON/types, empty/brand/nonfact output, response/text bounds, sanitised HTTP/transport errors, malicious credential echo, cancellation, request timeout and numeric/quoted exit-code parsing. A minimal in-process Ktor engine avoids a new dependency. No test calls the internet.

Cancellation must propagate. Timeout/HTTP/provider/parse/unusable-text outcomes must remain distinct safe categories. No retries or later parser calls occur in this adapter. Existing capture image preparation remains unchanged until controlled readability evidence justifies a change.

Recovery preserves the ignored draft and current Story 30 source. Do not overwrite an existing final receipt or reset unrelated source. Re-run affected checks after any applied-source fix.

## Questions and assumptions

- Provider selection and OCR key: open; OCR.space is a candidate implementation only. No live acceptance can be claimed yet.
- Controlled image and real label readability: open; synthetic HTTP fixtures prove the request/error contract, not extraction accuracy. Preserve this external acceptance gap.
- DI wiring: deferred to the next settings/integration Story; bind OcrTextExtractor to a singleton OcrSpaceTextExtractor and register its close lifecycle. No production label flow is activated by this Story.

## Evidence and next step

The worker prepared the draft and inspected the interfaces/source against the maintained requirements. An initial read-only shell command failed with Windows process access denied; the coordinator owns the recovered command session and requested no further worker shell commands during Story 30 verification. No worker Gradle test/build/runtime result is claimed. Required source application, deterministic checks, review and live acceptance are pending.

Next: coordinator applies the two draft files after Story 30 delivery, executes the focused suite/build, and returns any concrete compiler/test feedback. Do not mark this Story Complete from fixture results alone.

## Source review correction

Independent evaluator found the initial high-level post call buffered before the response bound. Coordinator changed the draft to preparePost.execute streaming and added an incremental eight-MiB producer test that must be cancelled well before full consumption. Fifteen offline tests now await compilation/execution; the prebuilt oversized-string check alone is not accepted as memory-bound proof. Source delta needs evaluator confirmation.

First offline run compiled both sources and executed15tests:14passed,1failed. The streaming incremental-response regression passed. Unsafe-endpoint regression exposed Ktor normalising empty authority (`https:///`) into a default host, reaching transport instead of rejecting input. Coordinator added pre-normalisation authority/backslash validation; rerun required. Windows PowerShell Stop preference also treated the existing SDK stderr warning as a terminating shell error, leaving its captured log incomplete even while Gradle finished; daemon/XML evidence established the actual failed result. Future native builds use Continue while explicitly checking exit codes.

## Accepted offline implementation delivery — 2026-10-29

Authoritative latest record: candidate adapter implementation is accepted; full Story31 remains **In Progress** awaiting owner provider choice, credential and controlled live-provider acceptance. This is not a claim of provider reachability/quality or a waiver of that gate.

JDK21 command `:app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.OcrSpaceTextExtractorTest :app:assembleDebug` passed in1m59s:15tests,zero failures/errors/skips. Log `app/build/story31-offline-build2.log` supersedes the failed first run. The incremental producer test verifies streaming response cancellation; endpoint malformed-authority regression also passes. Independent source/config review PASS WITH NOTES, final manifest75aea5556f2d339ed098c9788f111f7e3f0efb1eb9145dd8e2e638041ef4991b. No UI call sites changed, so UI-name coverage is not triggered.

Final metadata-selected APK `foodus-dev-3_2_42_5.apk`, versionCode145, SHA-256 `6e4cdf52e635d969dab4a11c9503c9c142c38c87e235abee3f7ad7a08e93baac`; both authorized local destination hashes match. Samsung SM-A057F/API35 dev update succeeded, MainActivity returned Status:ok and process remained running. No data clear or live network request. Version name/closed count unchanged because Story remains open; code145 advances the local install sequence.

[Offline implementation completion transaction](../../../_boss-runs/milestone-2-ocr-sequential/story-31-implementation-receipt.json) is provisional until per-Story commit reconciliation. Next implementation is Story32 settings against this verified boundary; retain this Story live gate until external prerequisites are supplied.
