# Story 41 — Android MCP compatibility

[Milestone 2](../../../milestones/milestone-2.md#story-41) owns status. The [workflow inventory](inventory.md) maps entry points to services, candidate contracts, parity checks and sensitive stores. The owner narrowed Windows support to Codex on 19 December 2026. For AC-02 test two independent Codex sessions. Only the no-data probe may be anonymous. [Design](../../../design.md#security-and-privacy) still gates privileged access before Story 43.

## Proof design and checks

Use the app Kotlin toolchain and kotlinx.serialization JSON for a small stateless MCP adapter on Ktor CIO 3.4.0, matching the existing Ktor line. No separate MCP SDK. Android target 36, minimum 28. The synthetic diagnostic compiled the same protocol and listener files with Kotlin 2.3.10, JDK 21 and D8 for API 35. The DEX archive with runtime libraries and Kotlin resources was 3,607,759 bytes. This is a diagnostic size, not an APK size delta. Packaging only DEX without Kotlin built-ins caused HTTP 500. Include runtime resources. CIO has no native TLS listener. Reassess engine choice for protected LAN service.

POST JSON to /mcp, single response or HTTP 202 for notifications. GET returns 405. The adapter negotiates 2025-03-26, 2025-06-18 and 2025-11-25. It has no event stream or session replay. Bound body reads to 15 seconds and 2 MiB with four concurrent handlers and depth 48. Add an aggregate token budget before accepting larger workloads. Coroutine cancellation propagates. Explicit request cancellation, resumable work and streaming downloads remain later acceptance. A failed bind can surface as a cancelled coroutine rooted in a bind error. Isolate the engine job and propagate startup failure to its caller.

Android needs INTERNET and ACCESS_NETWORK_STATE for network selection. The planned connectedDevice service requires FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE and a qualifying permission such as CHANGE_NETWORK_STATE. Request POST_NOTIFICATIONS on API 33+ for visible notification controls. Check local-network restrictions on target devices. The diagnostic runs as a temporary shell process, so it cannot validate app permissions, notification delivery or process lifetime.

## Device evidence, 19 December 2026

Verified SM-A057F, Android 15 / API 35. Started the temporary diagnostic with a 95-second lifetime on the private Wi-Fi address and port 38479. No app install, app stores, model turn or persistent Codex registration. Windows Codex CLI 0.177.4 used app-server with isolated temporary homes, ephemeral threads and a URL override. Two simultaneous clients each called mcpServerStatus/list then mcpServer/tool/call for foodus_probe. Both discovered only the synthetic probe and received structured ok=true. A fresh third client passed, then repeating the entire sequence passed. Direct LAN HTTP checks returned 200 for tools/list, 403 for a browser origin, 405 for GET and 415 for the wrong media type.

The JVM fixture passed six protocol and transport regression cases and a separate Codex integration check. Independent review passed with notes on recording the diagnostic limits and future token budgeting. AC-01 and AC-02 have synthetic compatibility evidence. AC-18 has an initial inventory only. Story 42 must verify the installed controls and lifecycle. Story 47 must repeat the checks with the approved access boundary and complete workflow set.

Android isolated debug assembly and instrumentation APK compilation passed with all six MCP unit tests. The working tree also included the in-progress Story 42 UI and unrelated owner changes. The diagnostic listener closed after the test and the temporary device files were removed. See the [completion receipt](../../../_boss-runs/mcp-codex/story-41.json).
