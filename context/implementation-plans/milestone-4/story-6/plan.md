# Session Undo and Redo

[Story 6](../../../milestones/milestone-4.md#story-6) covers C04. Story 7 owns the remaining writers and remote compensation.

## Decisions and checks

- One in-memory session per main Android task. Backgrounding, navigation and configuration changes keep history. Finishing the main activity discards it even in a live process. Process death always loses it. Never persist, log or display command payloads.
- Serialize edits and history transitions. Only a successful change advances history and drops the redo branch. Empty operations, reads, navigation and no-op writes leave both stacks untouched. A failed write retains the original position for retry. Never let completion of an old operation reattach history after close.
- Prove one slot details change and multi-slot reorder through the Settings editor. Capture and replace exact values in a Room transaction, including sparse ranks. Reject mismatched source state. Test both directions, a second-row failure, fresh edits, stale state and restart with saved data. Check Home controls beside Settings, UI names and Samsung persistence with synthetic rows.

## Writer inventory and handoff

Surveyed common UI view models, repository mutation interfaces and Android MCP handlers. Only slot details and reorder enter this Story. Story 7 must exercise each remaining route and record exclusions or missing compensation.

| Area | Entry points and effects |
| --- | --- |
| Diary | AddEntry, DiaryFoodSearch, UpdateNutritionalItemDiaryEntry, Create/UpdateQuickAdd, DiarySlotsCards and Meal actions insert, repeat, change portions, edit, move, delete, unpack, load, copy or clear including bulk and date changes. DiarySlotSettings creates and deletes slots with dependent entries. |
| Capture | FastText, AiScan, CapturedDefinition, PlaceholderMeta and PromoteToRecipePlaceholder commit confirmed rows, edits and reusable definitions. Review drafts alone do not commit. |
| Library | Create/UpdateProduct, Create/UpdateRecipe, MeasureIngredient, DownloadProduct, Meals and Library save, replace, delete, rename, promote, reuse and change ingredients. FoodSearch history, favourites and measurement suggestions need separation of explicit edits from automatic bookkeeping. |
| Data transfer | ImportLibrary, database restore, provider downloads and refreshes (Australian and Swiss), CSV/data management and share intake. Distinguish read-only export from file and database mutations. |
| Personalization | Onboarding, Profile, Goals, DailyGoals, PersonalizeNutritionFacts, HomePersonalization, DiarySlotsCardsSettings, Theme, Language, notifications, UI inspection and developer settings mutate Room or preferences. Poll, changelog and sponsorship state require explicit user-action classification. |
| Integrations | AI, OCR, external database credentials, login/session, relay and MCP settings. Do not retain raw secrets or recall transmissions. Check service ownership, permissions and supported compensation. |
| MCP | Audit McpTools registration and McpDiary, McpMeals, McpFood, McpPromotion, McpLibrary, McpAdditional, McpAppearance, McpSettings, McpRestore, McpArchive and McpFiles writers. Include retries and ledger deduplication, restore boundaries and file effects. |

## Evidence and continuation

On 21 December 2026, JDK 21 passed `:app:testDebugUnitTest --tests '*EditSessionTest' :app:compileDebugAndroidTestKotlinAndroid`. All four unit tests passed, including the interrupted session and failed retries. UI name coverage reported zero unnamed surveyed sites and zero duplicate identifiers. Git whitespace checks passed.

Independent review and the isolated build with Story 1 passed, including 370 unit tests. Story 6 source and build configuration identity e400c6a805ee9689f33aec52cbed8a9d408adc1d044a479d650f2a57302b662e.

### A05s diagnosis, 21 December 2026

On FoodUs Dev 3.2.52.5, saved slot name, start time, end time, all-day and reorder changes each enabled Undo. Undo enabled Redo, Redo reapplied the change and a final Undo restored the original. A new tracked edit cleared Redo. Saving unchanged order and backgrounding preserved history. A saved test rename survived process restart with both buttons disabled. Test slots were removed.

Only RoomDiarySlotEdits calls EditSession.perform. Slot creation and deletion bypass it. Both left an existing Redo enabled, even though changing the slot list can invalidate the snapshot required by replaceIfCurrent. With an empty session neither enabled Undo.

All four EditSessionTest cases passed again. Isolated EditSessionPersistenceTest and MealsWorkflowTest.homeHistoryButtonsUndoAndRedoSlotEdit passed. Temporary diagnostic instrumentation checked the fixture's own session after the slot control and six other workflows. Only the control had history. Portion increments, repeat, Fast Text, Quick Add edits, saved Meal operations and search sources left both stacks empty. Diagnostic probes were removed.

Separate synthetic tests exercised product, recipe, bulk database, capture, import and MCP writes. They test workflow effects, not stack availability. Both bulk UI layouts expected a warning absent from Copy To, then a diagnostic retry failed to locate Today. Product and recipe tests could not select Save and Close. Do not infer complete UI coverage.

On 21 December 2026 the isolated A05s passed GlobalEditHistoryTest.finishDropsHistoryButKeepsSavedRows. Closing the real MainActivity in a live process cleared both stacks. Relaunch retained the saved slot, with neither action available. The test removed its synthetic data. This closes the remaining session check. See [Story 7](../story-7/plan.md) for writer coverage.
