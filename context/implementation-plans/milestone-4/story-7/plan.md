# Global edit coverage

Use the [Story 6 inventory](../story-6/plan.md) and [Story 7 acceptance](../../../milestones/milestone-4.md#story-7). The A05s diagnosis established working session controls, slot updates and reorder. Preserve the explicit activity finish check alongside this work.

1. Capture changed application rows inside the outer user transaction. Keep only committed differences in session memory. Verify both directions, dependent deletes, ordering, no-ops, conflicting changes, retries and cancellation.
2. Route the diary, library, import and MCP writers through the transaction. Cover explicit preference edits using a small allowlist. Keep automatic maintenance and sensitive credentials out of history. Separate local changes from transmitted effects and restore boundaries.
3. Test synthetic data and real Home controls on the A05s. Check that a fresh edit drops redo and closing keeps saved state. Record gaps and remote ownership before closure.

No live network mutations or publication are required for the local tests. Use synthetic inputs for external integrations.

## Decisions and inventory

The outer Room write owns the command. Temporary, memory-backed SQLite triggers collect the first image of affected rows on the writer connection. Compare committed row values by rowid and omit no-ops. Replay inside a transaction and require the full change set to match, including cascades. This rejects stale rows, newly added dependents and partial writes. History is session-only. The database version remains 44.

| Surface | Treatment |
| --- | --- |
| Diary | Record manual, placeholder and measured entries, portion repeats, slot or date changes, deletions, unpacking and bulk operations. The suggestion saved on logging belongs to the same transaction. Slot creation and deletion include dependent data. Existing slot detail and order commands still use exact snapshots. |
| Capture and library | Record confirmed local products, recipes, ingredients, captured definitions, meals and loads. Draft ingredient creation for a promoted recipe joins the save. Cancel discards it. If the process dies, a restored ingredient is already persisted and a new session cannot undo its original creation. |
| Imports | Keep the structured identity ledger, definition graph and history together. CSV and bundled language imports use one outer transaction per request. Australian refresh includes installed dataset metadata. Checking for updates and later error diagnostics are independent. Replacement preserves those diagnostics. Undo of a first installation removes the metadata row and Redo does not fabricate a later check or error. |
| Preferences and local profile | Track changed keys only, including goals, display, layout, search sources and colours. Locale and warning are one edit. Track profile renames and notification dismissals. Navigation, search cache fills, launch defaults, onboarding setup, identity creation, automatic notification retention and system-owned settings do not create commands. |
| MCP | The outer local mutation includes nested writes. Keep replay receipts so a retry cannot accidentally reapply a change after Undo. Direct preference tools use the same allowlist. Preview, export and file transfer are outside the diary. Native restore replaces the session and closes the app. |
| Security and remote effects | Exclude passwords, keys, provider connection details, security controls, login, permission and server lifecycle changes. Never store or replay requests. The existing network clients perform lookup, login, validation and inference. No editable remote diary or shared-record writer is deployed in these paths. A failed request with no committed local edit cannot enqueue one. Future integrations must prove compensation with their service before adding remote edits. A sent share can only be undone locally. |

## Verification

Independent review found issues with background cache and launch writes, serving suggestions, provider transactions and diagnostic checks. The changes separate cache writes, keep suggestions and metadata with their parent edits, group the Swiss import and ignore volatile check fields during replay. The device tests use synthetic data in the isolated package. No external AI, account, sharing or remote compensation calls were made.

### 21 December 2026 acceptance

JDK 21 built both debug variants and the isolated instrumentation runner. All 374 debug unit tests passed, including language and warning reversal, excluded preference changes, stale writes, launch bookkeeping and session concurrency. UI naming passed with zero unnamed surveyed sites and zero duplicate source identifiers. The final independent review passed with a first-install diagnostics note, now covered by a device test.

The physical SM-A057F passed 25 targeted Android tests with the isolated app. Run these classes with AndroidJUnitRunner, using the listed method filters where applicable.

- GlobalEditHistoryTest and EditSessionPersistenceTest cover compound writes, cascade deletion, ordering, failure rollback, stale retries, background cache fills, draft cancellation, provider diagnostics and explicit activity finish/relaunch.
- MealsWorkflowTest covers homeHistoryButtonsUndoAndRedoSlotEdit, oneMoreServingUpdatesProductAndRecipeInPlace and visibleSaveLibraryEditCancelFailureLoadAndDeleteUseOneCollection. The Home test reverses and replays three successive product, recipe and Quick Add portion edits.
- McpFoodTest traverses twelve distinct mutations in both directions. McpLedgerTest, McpAppearanceTest, McpSettingsTest, McpFilesTest, McpPromotionTest and McpArchiveTest exercise replay, display, goals, notification and profile operations, local data transfer and consent boundaries.
- StructuredLibraryImportTest.productionBindingImportsTypedKindsAndReimportSkipsWithoutOverwritingLocalEdits verifies complete import reversal and readback. QuickAddConversionTest.weightedScanRecipeCancelCleansPlaceholderAndRepeatSavePreservesTotals exercises the promotion editor.

The earlier Copy To and Save and Close selector failures are separate UI-test gaps. Bulk reversal here is verified at the repository boundary on device. The suite does not exercise a live provider download or measure peak memory for a large real-world import. Future editing stories must add a round trip to this inventory, including service-side failure tests if they introduce a remote mutation.
