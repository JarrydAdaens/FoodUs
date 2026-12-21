# Story 47 — Windows Codex and Android acceptance

[Milestone 2](../../../milestones/milestone-2.md#story-47) owns status. See the [20 workflow comparisons](parity.md) and the additions below. This is an acceptance record for a development build, with remaining checks open.

## Connect and recover

The [release review](../../../design.md) on 21 December 2026 retains the experimental
server with explicit risk disclosure. Verify that Settings warns about permissions
and encryption and that the MCP page explains the risk before Start. The isolated
`inspectionWindow` test requires `inspect=true`. The Android loopback test exercises
the listener with the probe protocol only. Neither test closes the remaining network
acceptance work.

1. Connect Windows and the Samsung to the same private LAN. Open FoodUs → Settings → MCP Server. Choose the port and whether to keep running in background. Start on the phone. Allow notifications for quick access to Stop.
2. Anyone reaching the displayed address over plain HTTP can read, modify, delete and download diary and library data. No login or pairing. Keep the listener off outside the test. Provider calls are opt-in per session and may incur charges. Configure provider secrets locally.
3. Use Copy Codex command. On Windows run `codex mcp add foodus --url http://<displayed-ip>:<port>/mcp` with the actual displayed values. Open a new Codex session and invoke foodus_probe, then foodus_get_context and slots_list. If the address changes, remove the stale registration with `codex mcp remove foodus` and use the newly copied command. Reconnect after Wi-Fi changes. Check port conflicts, VPN and Wi-Fi client isolation if unreachable.
4. Use fresh UUID operationId values for Room mutations. After a lost reply replay the identical request within the last 512 committed mutations. Read current data before retrying after eviction or a restore. See [contracts](../story-43-mcp/plan.md) and [files](../story-45-mcp/plan.md).
5. Use backup_create or database_export, task_status and export_get as described in [downloads](../story-46-mcp/plan.md). Retain exportId across rebinding. Redownload from the beginning after interruption and verify size and SHA-256. Stop discards exports, uploads and tasks.
6. To restore a native ZIP, send its bytes with HTTP PUT to /restore on the same host and port, with Content-Length. Compare the response to the original lowercase SHA-256. Call backup_restore with sha256. Check that digest again on the phone, then choose Replace diary and close FoodUs. Stop cancels before confirmation. Relaunch after replacement. Recoveries require matching current schema and Room identity. A validated journal completes interrupted preference installation on next launch. The prior database remains private as a rollback copy. A restored database does not supply device keys or credentials.

## Evidence on 19 December 2026

Physical Galaxy A05s SM-A057F, Android 15 API 35, target 36. Isolated .mcptest 3.2.52.5-dev, USB powered, active standby bucket 10, default allow for background operations, no device-idle exemption found. Windows Codex CLI 0.177.4 with two independent app-server processes, temporary homes and ephemeral threads. No persistent registration, model turn or external provider request. Direct initialize negotiated 2025-03-26, 2025-06-18 and 2025-11-25. Codex-only scope per owner. The deployed server advertises 71 tools.

| Acceptance | Result and scope |
| --- | --- |
| AC-01, 02 | Passed on Windows over Wi-Fi. Both Codex sessions discovered all 71 tools and invoked them without pairing. |
| AC-03 | Display and both buttons passed with a dynamically selected port and captured application clipboard calls. Reading the Android clipboard while locked timed out. OS paste remains unverified. |
| AC-04 | Background connection survived minimization. Screen off still answered. Both clients wrote, retried and downloaded under short forced deep idle with USB attached. Restored active idle policy. No overnight or unplugged claim. |
| AC-05–07 | Notification content opened settings. Notification and screen Stop shut the port, remote Stop acknowledged and expired download access, export directory empty. Foreground-only mode paused, resumed and tolerated repeated Stop. |
| AC-08 | Found false Running after same-address Wi-Fi reconnect. Track Network identity, probe the bound socket before Running and check it periodically. Two consecutive Wi-Fi cycles showed Waiting and recovered retained export IDs and hashes. Windows sessions reconnected. A different physical DHCP address remains unverified. Simulated changed endpoint passed. |
| AC-09 | Bind conflict and notification denial passed. Permission restored. Separate LAN permission restriction unavailable on this API 35 setup. |
| AC-10 | Windows created a product and a meal, logged to a chosen slot, edited totals, checked the range and removed synthetic records. Slot save, ounce conversion, extra servings, copy, move, delete and unpack passed. |
| AC-11, 12 | McpUiParityTest observed a 275 kcal MCP entry in the production Quick Add editor. Changed the name and saved while a peer created and repeatedly edited a second entry. MCP read the UI edit with original date, slot and energy. Room rollback and concurrent retry tests passed. This covers representative concurrent operations. |
| AC-13 | Repeated identical product creation returned the same ID after Android stop-app and cold restart. Two Codex writers also replayed their independent requests. |
| AC-14–16 | Both clients produced exports during peer edits. Windows disconnected after a prefix, retried, checked lengths and SHA-256, verified ZIP CRC, schema 43, integrity and foreign keys. See Story 46 for simulated low space, cancellation and expiry. A malformed PUT failed. A valid upload, phone confirmation, process exit and fresh read restored changed display units. Instrumentation verified rollback copy, schema mismatch refusal and interrupted preference recovery. |
| AC-17 | Force-stop and Android cmd activity stop-app killed the process. Next launch showed Off. A physical reboot and a tap in the system task manager remain open. The device has a secure keyguard and first unlock after reboot requires the owner. |
| AC-18 | Partial. See parity.md. Live provider and camera quality, all migrated schema combinations, owner-controlled credentials and OS interactions, and exhaustive per-screen comparisons remain open. |

## Inventory changes after the baseline review

The MCP tool registry now includes diary_search via the shared pager, food_history, food_suggestions, meals_from_slot, diary_add_serving, diary_promote, appearance_get, theme_update, nutrient_colors_update, slot_cards_update, polls_list, notifications_dismiss_all and backup_restore. Known notification types include display arguments. Label previews include reference quantity and unit. McpPromotionTest covered weighed and unweighed Quick Add promotion and recipe replay. McpAppearanceTest used real isolated preferences. McpCaptureTest verified multiple estimates, label reference and cancellation with a provider fixture. McpSettingsTest included notification dismissal. McpFilesTest exercised the local diary pager and blocked USDA requests without permission.

Independent review identified schema validation and crash recovery defects. Added exact sqlite_master DDL comparison with only the known optional replay table normalized, plus a recovery journal checked before launch events. Both regressions passed. Exact matching can refuse a logically equivalent database from a different migration path. No sensitive platform preferences are restored.

Final test commands used the isolated Gradle property with assembleDebug, assembleDebugAndroidTest and testDebugUnitTest. 361 host tests passed. The dedicated phone passed 11 adapter/storage tests, the editor comparison and five lifecycle cases together. Notification denial and UI-name inspection passed separately. The UI name harness reported zero missing or duplicate sites. The final build was signed and verified. No publication.

Next, use an owner-unlocked maintenance window for cold boot and system UI checks, a second controlled network for a physical IP change, and consented provider fixtures for the remaining comparisons. Keep Story 47 in progress until the unverified acceptance items have evidence.
