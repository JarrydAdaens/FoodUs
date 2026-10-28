# Plan: Single-call vision classification and food estimation

Status: Complete (2026-10-29), provisional until completion receipt reconciles.
Authority: owner request on 2026-10-29 for delegated Milestone 2 Stories 30–37, with an Android build, runtime check and commit-log --commit at each Story boundary.
Status owner: [Milestone 2 Story 33](../../../milestones/milestone-2.md#story-33).
Coordinator: [OCR execution briefing](../../../_boss-runs/milestone-2-ocr-sequential/briefing.md).

## Outcome and scope

Add an opt-in AiImageRouteScanner that performs one configured AI image request, returning a nutrition-label route or the existing complete multi-food estimate. Existing AI-only scanner, settings, image preparation, UI, storage and DI are unchanged. No incomplete production label route is activated; Story 35 owns complete orchestration and bindings. No dedicated router model or endpoint is introduced.

## Implementation

- AiImageRoutePrompt.VERSION uses the shared nutrition-route version. Its machinery differentiates real readable panels from branding/incidental text and prefers a readable label in a mixed image. It derives the food-field and absolute-total portion of the existing AiScanPrompt so it does not import the legacy root-envelope instructions. A regression requires that derivation marker to remain present.
- visionRouteCompletionRequest is the maintained request/parity seam. It retains optional personal context in its own system message, puts authoritative machinery in the final system message, and keeps the per-scan hint and exactly one unchanged JPEG image block in a user message. No personal values enter the baked prompt.
- OpenRouterAiImageRouteScanner receives a caller-resolved immutable ScanSubmissionConfig. It validates input/config bounds, calls the shared transport once, then applies the strict Story 30 AiImageRouteParser. Partial-valid multi-food behavior remains the existing parser's behavior. Empty/unusable collections and malformed routes are safe failures. It has no OCR or ingestion dependency.
- NutritionAiTransport is a shared internal seam for the later text parser. It owns a dedicated no-logging/no-redirect/no-Ktor-retry client, uses preparePost.execute streaming, and bounds declared/chunked response bytes before decoding JSON. JSON request bytes are wrapped in ReadChannelContent: Ktor's Android OkHttp engine treats that request as one-shot, preventing replay after body transmission begins. There are no application-level paid retries. Connection recovery before a body is sent does not represent another paid submission. Platform/live behavior still needs normal acceptance.
- ChatCompletionResponse adds only optional JsonElement usage. Unsupported metadata cannot manufacture metrics or require a second request. Known nonnegative integer token fields survive independently; contradictory totals become unavailable. Metrics are not derived from missing fields.
- Only a finite nonnegative response usage.cost from the standard OpenRouter chat-completions endpoint is interpreted as a USD account charge, with response/docs/plan-specific provenance. A custom compatible endpoint does not inherit that monetary interpretation. Unknown cost remains null, never zero. Schema and prompt constants stay shared for evaluation.
- Success diagnostics redact image/model response content; config and content never enter error text. Keys/endpoints are excluded from traces; configured model must be a safe slug and cannot contain the key. A malicious response echoing the Authorization key is rejected before domain parsing. Cancellation propagates with no retry or downstream result; the eventual orchestrator/evaluation caller owns any cancelled-stage trace envelope.

## Dependencies and delivery steps

1. Story 30 supplies strict route/config/trace contracts; Story 31 supplies the accepted streaming/safety precedent. Story 32 owns navigation/DI files, which this draft does not touch.
2. Apply only after prior Story completion commits. Mirrored source/test paths and existing-file baseline hashes are in ignored app/build/ocr-story33-draft/manifest.json. Preserve newer unrelated edits when applying a modified file.
3. Run targeted request/response tests and Android build; fix concrete failures. Obtain scoped independent source review at the transport/privacy boundary.
4. Coordinator performs the final versioned testing-phone launch, authorized local APK delivery and per-Story completion transaction/commit. No live request is authorized or claimed by this draft.

## Checks and recovery

Planned JDK 21 command:

.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.AiImageRouteScannerTest :app:assembleDebug

Fourteen deterministic methods exercise authoritative route prompt/derived food contract, actual one-image request and layer/config mapping, label result, malformed/contradictory/unusable routes, partial foods/null versus zero, blank optional layers, local input/config rejection with zero calls, redirect/HTTP failure, malformed response/key echo, sanitised transport/cancellation, usage/cost provenance, unavailable metrics, incremental over-limit streaming cancellation, declared limit and timeout. HTTP engines are in-process; test credentials and JPEG marker bytes are synthetic. The incremental fixture must stop before its eight-MiB body is consumed. No provider/OCR call occurs in these tests.

No UI call sites changed, so UI-name coverage is not triggered by this Story. No release/tag is created, so release-changelog is not triggered. No database migration is needed. Required phone/build evidence remains coordinator-owned. Real classification quality cannot be inferred from prompt assertions or stubbed route responses; later corpus evaluation remains outstanding.

## Evidence and questions

- Worker used the rails-planning skill and read repository laws, Story 33, maintained OCR Design, existing scanner/parsers/DTOs and shared Story 30 contracts.
- No shell command, compilation, test, live provider request, device action or commit ran in this worker, per coordinator instructions protecting its active verification session. All listed checks are pending, not passing evidence.
- No real application source was changed. The only non-ignored new artifact is this primary Story plan. No new dependency, preference, UI control or model-selection setting is introduced.
- Provider/key/corpus availability remains an external gate for live classification quality. Owner will discuss it after implementation; no credentials are assumed.
- Next action: coordinator validates manifest baselines, applies after Story 32's delivery, runs the targeted tests/build and obtains independent review before acceptance/commit.

## Documentation verification — 2026-10-29

Primary [OpenRouter usage accounting](https://openrouter.ai/docs/cookbook/administration/usage-accounting) documents token counts and usage.cost in ordinary responses without an extra request. [OpenRouter support](https://openrouter.ai/support) describes USD-denominated credits. No model prices, quotas or owner plan were assumed. Cost provenance describes the supplied account charge rather than guessing a price table.

Ktor 3.4 [OkHttpEngine source](https://raw.githubusercontent.com/ktorio/ktor/3.4.0/ktor-client/ktor-client-okhttp/jvm/src/io/ktor/client/engine/okhttp/OkHttpEngine.kt) maps ReadChannelContent/WriteChannelContent to [StreamRequestBody](https://raw.githubusercontent.com/ktorio/ktor/3.4.0/ktor-client/ktor-client-okhttp/jvm/src/io/ktor/client/engine/okhttp/StreamRequestBody.kt), which marks that body one-shot. This is the reason for using a streaming request body as well as a streaming bounded response. No third-party source was copied into the implementation.

Source-review metric corrections: coordinator added an overflow-safe lower bound requiring a supplied total to cover both valid input/output components, otherwise total remains unavailable; added contradictory-sum/overflow fixtures. OpenRouter cost provenance now requires standard HTTPS port443, with custom-port/HTTP fixtures preserving unknown cost. No new paid calls or interface change.

## Final component acceptance and testing delivery — 2026-10-29

This authoritative record supersedes pending component-check wording above. JDK21 `:app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.AiImageRouteScannerTest :app:assembleDebug` passed in2m48s (`app/build/story33-build.log`):14fixtures,zero failures/errors/skips. Independent source review PASS; follow-up confirms six source/test hashes unchanged and correct catalog delta, seven-file manifest7234e4abf891fe082394d7e3aa93cab7b30571817e5ee2297ed1b6bff32baa8e.

Fixtures execute the production scanner/transport against an in-process HTTP engine: exactlyone food/label request, partial-valid foods, strict malformedroute rejection, prompt/context/hint separation, bounded one-shot transport/cancellation and unknown/contradictory metrics. These results establish component behavior, not real model classification accuracy. The existing production scanner remains unchanged and no label route activates before35. Real routing quality stays the explicit36–37controlled-corpus gate; no live success is claimed.

Metadata-selected app APK `foodus-dev-3_2_44_5.apk`, version3.2.44.5-dev/code147, SHA-256 `92378392e2f95bae6615c748d6223618456b375a130267e42d4b54570b99f8af`; both authorized local destination hashes match. SamsungSM-A057F/API35 in-place dev update succeeded, MainActivity launch Status:ok and process remained running. No owner data clear or network request. No UI call sites changed, so this Story does not trigger a new UI-name gate.

Story33 component closure produces34M2closed+10B=44, retaining generation3/delivery2/release5; code147 advances146. [Completion transaction](../../../_boss-runs/milestone-2-ocr-sequential/story-33-receipt.json) binds final checked identity and terminal metadata. Seal/commit/reconcile next, then apply34parser and focused usability seam.
