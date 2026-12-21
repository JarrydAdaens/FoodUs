# Story 43 — Tool contracts and retry safety

[Milestone 2](../../../milestones/milestone-2.md#story-43) owns status. The development access decision is recorded in Design. Use stateless MCP requests and typed arguments. A tool error has isError=true with a stable code in the text and structured result. Treat a lost HTTP reply as an uncertain outcome.

Use a new UUID operationId per Room mutation. On timeout or restart retry with the same ID, same tool and same arguments. Key ordering does not matter. A changed request conflicts. The Room writer transaction commits the domain effect, fingerprint and reply together, including nested domain transactions. Store at most 512 committed results of 64 KiB each in foodus_mcp_replay. After eviction read current records and reconcile before issuing another mutation. This mechanism cannot roll back external effects or preferences. Keep those operations independent.

Dates are ISO calendar days in the zone returned by foodus_get_context. Use positive numeric IDs, 1–100 results per page, a bounded offset and declared nutrition bases. Use task_status and task_cancel with the taskId returned by long operations. A binding retains up to 16 tasks with two active. Stop or rebind cancels pending work. Synchronous calls and background tasks run on IO dispatchers. Domain errors never include raw exceptions.

Acceptance uses McpToolsTest and McpProtocolTest on the host, McpLedgerTest on the dedicated phone with synthetic in-memory Room and direct repository access representing another writer. Repeat with real food tools and observer updates in Stories 44 and 47.

On 19 December 2026 all 361 host tests passed. The isolated app and Android test APKs built and installed. All three McpLedgerTest cases passed on the SM-A057F. Verified reordered argument replay across ledger instances, changed ID use refusal, two-write rollback followed by retry and four concurrent retries alongside another repository writer. This simulates a missing reply by discarding the first caller and using a fresh ledger. It does not simulate a power failure. Recheck a live HTTP mutation against the diary in Story 44.
