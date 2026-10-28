# Story 32: OCR settings and safe configuration testing

Status: Complete (2026-10-29), provisional until completion receipt reconciles.
Authority: owner request on 2026-10-29 for delegated Stories 30–37, with build, runtime check and per-Story commit.
Status owner: [Milestone 2 Story 32](../../../milestones/milestone-2.md#story-32).
Coordinator: [OCR run briefing](../../../_boss-runs/milestone-2-ocr-sequential/briefing.md).

## Outcome and scope

Provide Settings → OCR with default-off enablement, the currently available OCR.space candidate, endpoint/key fields, explicit synthetic configuration testing, disclosure of image/text recipients and provider privacy link. No owner provider choice or live credentials are inferred. No production scanning route is activated here; Story 35 owns integration. Existing AI-only scanning remains usable.

## Implementation and constraints

- OcrSettings is an on-device preference type with no BuildConfig credential fallback. Nullable endpoint/key means unset; blank saves remove persisted values. Unsupported stored providers remain invalid instead of silently selecting another service. Diagnostics redact configuration values.
- Local readiness uses the same candidate endpoint/key policy as the adapter. The ObserveOcrConfigured signal reacts to enablement/key/provider/endpoint changes. Resolving configuration makes no request.
- DataStore follows the existing AI preference pattern. This implementation makes no encryption claim. A private Android DataStore fixture verifies actual file reopen and clear while preserving unrelated preferences.
- The real screen uses OutlinedSecureTextField, explicit reveal/hide, pause/stop remasking, and remasks on save. Source names describe controls only. UI inspection exports must exclude key/endpoint contents even while revealed.
- Explicit Test sends only a bundled project-owned 192×26 JPEG with synthetic ENERGY 100 KCAL pixel lettering (2,970 bytes). It may consume provider quota, disclosed before action. A successful provider response with no useful text means request acceptance, not label accuracy. Invalid local configuration makes no provider call. Raw errors never reach UI. Opening settings never tests automatically.
- Draft changes include lifecycle-owned singleton extractor DI, preference/validator/tester wiring and app Settings navigation. The immutable test submission is compared to current drafts; edits cancel/invalidate outstanding tests so stale success cannot overwrite changed configuration.

## Delivery steps and dependencies

1. Story 30 common contracts and Story 31 candidate adapter interface are required. Candidate source helpers are reused; no copied or alternate networking implementation.
2. Coordinator applies the mirrored files from ignored app/build/ocr-story32-draft/ only after Story 31's implementation commit. Until then real app and test source remain untouched by this worker.
3. Run meaningful unit/native/naming checks, fix concrete failures, then obtain source/privacy review.
4. Coordinator builds final app APK, installs/runs it on the connected testing phone and performs authorized local artifact delivery. Only then reconcile authoritative status/version and per-Story commit with commit-log. Live reachability/accuracy remain explicitly unrun without supplied credentials.

## Checks and recovery

Planned commands (JDK 21):

- .\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.OcrSettingsTest :app:assembleDebug :app:assembleDebugAndroidTest
- .\harness\ui-name-coverage\run.ps1
- Install metadata-selected app and instrumentation APK to the explicitly targeted testing device, preserving its app data. Execute com.maksimowiczm.foodyou.ai.infrastructure.OcrSettingsPersistenceTest and com.maksimowiczm.foodyou.app.ui.settings.ocr.OcrSettingsPrivacyTest through AndroidJUnitRunner.

Eleven unit cases cover defaults/no fallback, malformed endpoint/key/provider rejection, diagnostic redaction, DataStore mapping/reopen/clear, reactive readiness, no-request local rejection, exact synthetic probe, empty-text acceptance semantics, safe provider/transport failure and cancellation. Native checks cover actual DataStore file reopen, real Settings→OCR navigation, test success/error, key editing/private clipboard, mask/reveal/background/recreation/retained and fresh re-entry, clear/save, inspector-off behavior and inspector-on actual held-source export. Synthetic key-field screenshots are written only inside the test app's external-files directory under foodus-story32-synthetic for coordinator visual review; structural source export is cache/foodus-story32-key-source.txt. These fixtures never read/write owner AI/OCR preferences or diary content.

No shell/check was executed by the worker because the coordinator owns the active build/approval session. These are required pending checks, not passing evidence. No live provider request, phone action or commit was performed by this worker.

## Questions and continuation

- Provider choice and live key: owner will resolve after implementation. OCR.space is the only available candidate; default-off prevents requests until explicit configuration. Live reachability and real-label accuracy are outstanding.
- Next action: coordinator inspects the draft manifest, applies after Story 31 commit, compiles and runs checks. Repair any compiler/runtime/naming failure before acceptance. Preserve unrelated newer source if applying a full-file draft copy to a path changed since this draft.

Independent source/privacy evaluator PASS WITH NOTES. Minor fixture issue corrected by coordinator: populate a synthetic HTTPS endpoint and update probe expectations so held-source endpoint-redaction assertion exercises nonempty private content. Manifest refreshed. All runtime/naming/visual checks remain pending.

First build: production UI compiled; common and instrumented tests failed to compile because toMutablePreferences is a Preferences member in the installed DataStore API, not an importable top-level extension. Removed only the invalid import, retaining the actual test behavior. No failed build is used for owner delivery; rerun required.

Second build compiled main/test source but JUnit rejected the test class before executing cases: cancellation expression inferred an Exception return, whereas JUnit4 requires void. Added explicit Unit return type to that test; assertions unchanged. Required11tests remain unpassed until rerun, no acceptance inferred from class initialization failure. UI-name gate passed with0unnamed/0duplicate identifiers, report20261028T224153708789Z; only test source changed since gate.

## Final acceptance and owner testing delivery — 2026-10-29

This authoritative record supersedes all pending local-check language above. Final JDK21 build `:app:testDebugUnitTest --tests com.maksimowiczm.foodyou.ai.infrastructure.OcrSettingsTest :app:assembleDebug :app:assembleDebugAndroidTest` passed in1m22s (`app/build/story32-build3.log`);11unit tests,0failures/errors/skips. Earlier invalid import and JUnitreturntype test fixtures were corrected; production source did not change after initial source review.

Physical SamsungSM-A057F/API35: both current metadata-selected app/test APKs installed in place. Six native methods PASS in29.813s (`story32-phone-runtime.log`): real Settings→OCR navigation, defaults, fake configuration success/error, actual private-file persistence/reopen, editing/private clipboard, reveal/remask/background/recreation/reentry, clear/save and actual held-element structural export with inspector modes. No owner AI/OCR preferences or diary were written. UI-name gate PASS0unnamed/0duplicate (`20261028T224153708789Z`). Coordinator visually checked four representative synthetic field captures: masked/default, explicitreveal, inspector/remasked and recreated/masked. Key bullets/eye controls are clear; no owner content captured. Source export contains structural locators and excludes synthetic key/endpoint values.

Independent final evaluator PASS for source/configuration and recorded checks;16-file manifest633a4a42c8ce5a2c7c5e72041b1245e25dc02a08d1fb3a659d307a941791746a. Generated AI fallback key confirmed blank; no OCR BuildConfig fallback exists. Final APK `foodus-dev-3_2_43_5.apk`, version3.2.43.5-dev/code146, SHA-256 `6c66c6ee1ea5879448ebc35d41d7a96ad1db3fe402dcb5b9cabf2bbcf3132f81`. Both authorized local destinations verified against source; MainActivity launch Status:ok and process remained running. No data clear or live provider call.

Story32 local functional acceptance is complete under its explicit requirement to report any unrun live reachability check. Owner provider choice/credentials and real OCR reachability/accuracy remain untested; full Story31 live gate and later evaluation remain open. Story32 closure produces33M2closed+10B=43, retaining generation3/delivery2/release5.

[Completion transaction](../../../_boss-runs/milestone-2-ocr-sequential/story-32-receipt.json) binds checked identity, reviews/checks and terminal metadata. Per-Story commit/reconciliation next; then apply33.
