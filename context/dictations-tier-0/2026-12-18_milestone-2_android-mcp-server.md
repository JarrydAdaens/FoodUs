# FoodUs Android MCP Server — Design

**Date:** 18 December 2026
**Status:** Agreed product direction, with proposed implementation details
**Scope:** An MCP server embedded in FoodUs, used by Claude Code and Codex terminal sessions on the user's Windows computers.

## 1. Purpose

Make FoodUs controllable through natural-language instructions to an agent running in a local terminal. The agent calls tools exposed by the Android app over the local network; FoodUs performs the requested operations against its existing application services and database.

The central requirement is **functional parity between the FoodUs UI and its MCP interface**. This is not a read-only nutrition API or a small collection of food-logging shortcuts. Whatever application operation the user can perform manually should have an equivalent agent-accessible operation.

Typical requests include logging lunch, adding a product to the food library, creating a reusable meal from existing products, logging that meal, editing or deleting entries, and backing up the entire database to the computer.

This document records the discussion rather than an inspection of the repository. Exact class names, database technology, existing backup formats and the complete feature inventory remain to be verified. Tool names and implementation defaults below are proposals, not claims about existing code.

## 2. Agreed requirements

| Area | Agreed behaviour |
| --- | --- |
| Server location | FoodUs itself hosts the MCP server on the Android phone. |
| Clients | Claude Code and Codex run in terminal sessions on the user's Windows computers. |
| Connection | Clients connect directly to the phone's local IP address and configured port using MCP Streamable HTTP. |
| Configuration | FoodUs has an MCP Server settings page with enable/disable controls and the current endpoint address. |
| Background operation | An Android foreground service supports continued operation after FoodUs is minimised or the phone is locked. |
| Notification | An ongoing notification shows server status, opens MCP settings when tapped, and provides a **Stop MCP Server** action. |
| Explicit stop | Stopping from settings or the notification disables the server, closes connections and removes its notification. |
| Functional scope | Expose the app's user-facing operations, including creation, modification, deletion, full database backup and obtaining a database copy. |
| Business logic | MCP and the UI use the same application services, validation, calculations and persistence behaviour. |
| Authentication | No authentication, pairing, tokens or OAuth are required for this implementation. |

The intended operating model is “enable it, then leave it running until stopped”, subject to Android terminating or restricting the app. There is no app-imposed idle shutdown.

No hosted-agent integration, public domain, central registration service, external relay or network tunnel is part of this design. Registering FoodUs means adding its endpoint to the local client's configuration.

## 3. User workflow

The user opens **Settings → MCP Server**, enables the server and copies the endpoint or the relevant client registration command. On the Windows computer, the user adds that endpoint to Claude Code or Codex. The client discovers FoodUs's tools; individual tools are not registered manually.[^tools]

The user can then give instructions such as:

> Add my lunch to today's diary using products already in FoodUs.

> Create a reusable meal from those ingredients, then log one serving.

> Back up the entire FoodUs database and save a copy on this computer.

The agent searches or reads records as necessary, calls the appropriate tools, and reports the actual results. Changes become visible in FoodUs without restarting the app or manually refreshing its database.

The home computer and work computer may each have their own endpoint configuration. Neither needs to proxy requests through the other.

## 4. MCP Server settings

### Controls and information

| Setting or display | Behaviour |
| --- | --- |
| **Enable MCP server** | Starts or stops the server. Initially off. |
| **Keep running in background** | Uses the foreground service when enabled. Proposed default: on when MCP is first enabled. |
| **Port** | Editable while stopped; proposed default `8080`. Validate against the supported non-privileged port range. |
| **Status** | Shows actual runtime state, not merely the stored preference. |
| **Endpoint** | Shows the current reachable form, such as `http://192.168.1.50:8080/mcp`. |
| **Copy endpoint** | Copies the displayed URL. |
| **Copy Claude Code command** | Generates the registration command using the current address and port. |
| **Copy Codex command** | Generates the equivalent Codex command. |
| **Last error** | Gives a useful explanation when startup or operation fails. |

Port, background preference and other configuration persist between launches. A previous enabled state must never be presented as proof that a server is currently running.

If no usable local-network address exists, show **Waiting for network**, not a working-looking URL. A last-known address may be displayed only when clearly labelled as unavailable. Copy controls for a current endpoint are disabled while no valid endpoint exists.

Require a stop before editing the port in the initial implementation. This avoids silently dropping active agent operations during a settings edit.

### Network changes

Bind the listener to the selected local-network interface, rather than loopback alone. Display the phone's actual address, not `localhost` or a wildcard bind address.

Observe network and address changes. When the phone moves between home and work Wi-Fi, or receives a different address, close the obsolete listener, bind to the new address, and update settings, notification text and copied commands. Requests interrupted by the change must not be reported as successful without a committed result.

The initial design uses manual endpoint configuration. Automatic discovery and a stable hostname are not prerequisites. If the address changes, the user updates that computer's configured URL. Actual device-to-device reachability is a prerequisite; a running listener alone cannot prove that a Windows client can reach it.

## 5. Runtime lifecycle

### Ownership

An application-scoped controller owns server state. With background operation enabled, the foreground service owns the listener's running lifetime. Neither the listener nor the application services it uses may depend on a particular Activity, screen or ViewModel remaining alive.

Start the background-capable server through the user's action in the visible app. Create the foreground notification as part of service startup, and report **Running** only after the listener has bound successfully.

### State model

| State | Meaning |
| --- | --- |
| **Off** | Explicitly disabled; no listener or foreground-service notification. |
| **Starting** | Service/listener initialisation is in progress. |
| **Running** | Listener is bound on the displayed endpoint. This is not a guarantee of external reachability. |
| **Waiting for network** | Enabled, but there is no usable local-network address. |
| **Paused** | Foreground-only mode is enabled and the app is not visible. |
| **Stopping** | New work is blocked while active work and connections are shut down. |
| **Error / stopped** | The requested service could not start or is no longer operating. |

### Lifecycle rules

| Event | Required behaviour |
| --- | --- |
| User enables MCP | Start the listener; start the foreground service when background mode is enabled. |
| App is minimised or screen locked | Keep serving in background mode, subject to Android availability. |
| Foreground-only mode leaves the foreground | Stop accepting work and pause the listener; resume when the app becomes visible again. |
| User disables MCP in settings | Perform the explicit-stop sequence. |
| User selects the notification's Stop action | Perform exactly the same explicit-stop sequence. |
| Wi-Fi is lost | Enter Waiting for network; retain the enabled request while the process remains alive. |
| Wi-Fi returns | Rebind and refresh the endpoint automatically, provided MCP has not been stopped. |
| Server startup fails | Close partial resources, remove any misleading running notification, and expose the error. |
| Process is terminated or phone reboots | Treat the server as unavailable. Proposed initial policy: require an explicit start again. |

Automatic start at boot and guaranteed process recovery were not agreed requirements. The proposed initial implementation does not add a boot receiver or a mechanism that repeatedly relaunches a stopped app.

### Explicit-stop sequence

Mark the server disabled first so network callbacks cannot restart it. Stop admitting new requests, allow active database transactions to reach a committed or rolled-back outcome, cancel work that can be safely cancelled, close MCP connections and the listener, stop the foreground service, then remove the notification.

Repeated stop requests are harmless. Do not interrupt a database commit halfway through or assume that disconnecting a client undoes an already committed change. A response lost during shutdown must remain distinguishable from a failed operation through the retry behaviour in Section 9.

### Android implementation requirements

A foreground service needs a suitable declared service type and its corresponding permissions on relevant Android versions. `connectedDevice` is a candidate because its documented scope includes interaction with devices over a network, but its prerequisites must be checked against the actual implementation. If no standard type fits, evaluate `specialUse` and its declaration requirements. Do not finalise the type solely from this discussion.[^fgs-types]

Handle notification permission separately from server capability. Android permits starting a foreground service without notification permission, but denial can hide its notification from the notification drawer. The settings page must explain when the notification's Stop control is unavailable and remain usable itself.[^notifications]

Account for the app's target SDK. Android's current documentation requires `ACCESS_LOCAL_NETWORK` for direct LAN traffic, including accepting connections, when targeting Android 17/API 37 or higher. Request it where applicable and report denial accurately. This is an operating-system permission, not an MCP login or pairing flow.[^lan-permission]

A foreground service is not an uninterrupted-availability guarantee. Doze can restrict CPU and network access, so background and screen-off behaviour must be tested on the actual phone.[^doze]

## 6. Notification behaviour

Use a dedicated notification channel for the MCP server. While running, show **FoodUs MCP server running** and the current endpoint. While the service is waiting for connectivity, show **Waiting for network** instead of suggesting an endpoint is reachable.

Tapping the notification opens FoodUs directly at **Settings → MCP Server**. The **Stop MCP Server** action invokes the shared stop controller without requiring the user to open the app first.

“Ongoing” describes the intended notification behaviour, not a promise that Android makes it impossible to dismiss. Android 14 changed the dismissibility of many ongoing notifications. Swiping the notification away must not be treated as the app's explicit Stop action.[^notification-dismissal]

Android's own Active apps/Task Manager Stop control is different: it can terminate the entire app without calling its shutdown callbacks. The app must reconcile its runtime state on the next launch, rather than assume its normal stop handler ran.[^system-stop]

## 7. Architecture and MCP transport

The request path is:

**Windows terminal agent → local-network HTTP listener → MCP adapter → shared FoodUs application services → repositories/database.**

The FoodUs UI calls the same application services. MCP is another interface into the application, not a second implementation of its business rules.

The controller coordinates settings, network changes, the foreground service and notification state. The MCP adapter handles protocol requests and translates typed tool arguments into application operations. A small export component manages completed backup files and download requests.

Prefer running this inside the existing application process, with application-scoped dependencies and the normal database connection management. Do not create a separate database copy for each client or route mutations through simulated screen taps. Move any business logic currently trapped in UI code into shared services as required.

### Transport and compatibility

Expose MCP Streamable HTTP at `/mcp` using an Android-compatible, maintained SDK where practical. The protocol revision must be selected and tested with the actual Claude Code and Codex versions, not inferred from the phrase “Streamable HTTP”.

The published `2026-07-28` revision removed protocol-level sessions and the standalone GET stream; earlier revisions have different lifecycle behaviour. Use the selected SDK's supported compatibility paths rather than mixing revision-specific assumptions. The transport still uses a single MCP endpoint with POST-based requests.[^mcp-http]

The implementation must support tool discovery and invocation, schema validation, useful tool errors, and connection recovery. Keep application state explicit through record IDs, operation IDs and export IDs, rather than relying on a particular connection staying alive.[^tools]

Support more than one terminal client at a time. Clients share the same FoodUs data, while each request retains its own arguments, result and cancellation state. Do not add an exclusive “connected agent” lock.

The SDK/HTTP engine selection is an implementation task: verify Android runtime compatibility, target-SDK support, streaming behaviour, dependency size and lifecycle cancellation before adopting it.

## 8. Functional parity and tool inventory

### Required initial capabilities

The following catalogue is a starting implementation map, not a limit on scope. Names are proposed and may be adjusted to match the application's terminology.

| Domain | Proposed tools | Required outcome |
| --- | --- | --- |
| App context | `foodus_get_context` | Return app/server versions, local date and timezone, unit conventions and available capabilities. |
| Diary entries | `diary_list`, `diary_get`, `diary_add`, `diary_update`, `diary_delete` | Read and manage entries for a selected day, including quantities, serving information and supported diary categories. |
| Meal logging | `diary_add_meal` | Log an existing reusable meal to a selected day using the same serving and nutrition rules as the UI. |
| Product library | `products_search`, `products_get`, `products_create`, `products_update`, `products_delete` | Find and manage food products and their supported nutrition, serving and identifying information. |
| Meal library | `meals_search`, `meals_get`, `meals_create`, `meals_update`, `meals_delete` | Manage reusable meals built from existing products and explicit ingredient quantities. |
| Nutrition views | `nutrition_get_day`, `nutrition_get_range` | Return the same available totals and historical summaries as FoodUs. |
| User settings | `settings_get`, `settings_update` | Read or change the settings and targets that the app allows the user to manage. |
| Backups and database copies | `backup_create`, `database_export`, `export_get` | Produce a complete backup or consistent database snapshot, then return information needed to download it. |
| Server management | `server_get_status`, `server_update_settings`, `server_stop` | Expose applicable server controls while the endpoint is running. |

A stopped server cannot receive a command to start itself. Starting it remains an in-app action. A remote stop or endpoint-changing operation must acknowledge its accepted action before deliberate connection teardown, where possible.

### Core operation semantics

**Diary operations:** Support the same entry forms as the UI, whether based on library products, meals or another existing entry type. Return the saved entry ID, resolved date, quantity and calculated nutrition. Deleting an entry returns which entry was removed.

**Product operations:** Preserve the application's existing nutrition basis, serving conversions, validation and duplicate-handling rules. Search must return enough information to distinguish similarly named products; the agent must not be forced to guess a record ID.

**Meal creation:** Accept existing product IDs and quantities. Creating a meal definition must not silently log it, and logging a meal must not silently create a new reusable definition. Historical entries must follow FoodUs's existing behaviour when a product or meal changes.

**Deletion:** Expose deletion rather than making MCP read-only. Existing reference constraints, cascades or refusal rules must match the application's domain behaviour. Do not invent different deletion semantics for MCP.

### Completing the inventory

Audit every implemented user-facing workflow. For each, record its UI entry point, shared service, MCP tool, input/output contract and parity test. Include scanning, AI/OCR workflows, imports, restoration, other settings and any additional features **where they actually exist**.

File- or image-based workflows need an input-transfer path usable from the computer. Reuse the existing feature's processing service; do not implement another scanner or add a new language model merely to host MCP.

Parity means equivalent application outcomes, not reproducing every navigation tap or animation. OS-owned permission dialogs and genuinely physical interactions cannot be bypassed by a tool. Document those dependencies explicitly rather than silently dropping the surrounding feature.

The feature is not complete while existing app operations remain unaccounted for. Every inventory item needs an implemented equivalent or a recorded platform limitation and supported alternative.

## 9. Tool contracts and data behaviour

### Inputs and results

Use typed arguments with clear descriptions and stable record IDs. Provide structured outputs with schemas and a compatible text representation. Report domain failures as tool errors rather than successful responses containing an error sentence; MCP defines structured result content and `isError` for this purpose.[^tools]

For mutations, return the committed record or affected IDs, not just “OK”. For searches, return bounded pages and continuation information. Do not dump the entire database into a conversation when the user requests a product search.

Dates must be explicit in mutation calls. Use machine-readable calendar dates and timezone information in the API; the agent resolves “today” using FoodUs context, not an assumed desktop timezone. Record timestamps include offsets or use UTC consistently. Human-facing dates use day–month–year presentation.

Quantities carry explicit units. Preserve FoodUs's metric measurements and declared nutrition units, including the distinction between per-serving and per-100 g data. Nutritional calculations belong to the shared application services, not separate formulas in MCP handlers.

### Transactions, concurrency and retries

Database mutations run off the UI thread and use the existing transaction boundaries. A compound action such as logging a meal must either complete as the equivalent UI operation does or fail without leaving an unintended partial meal.

The UI and several terminal sessions may operate concurrently. Return a clear conflict when a record has changed or disappeared; do not conceal an overwrite that the normal application would reject. Existing observers must receive committed MCP changes.

**Proposed retry contract:** mutations accept a caller-generated `operation_id`. Store the ID, an argument fingerprint and the committed outcome atomically with the mutation. Repeating the same operation returns its recorded outcome without applying it again; reusing an ID with different arguments returns a conflict. Establish and document a bounded retention window during implementation.

This is particularly important when an entry is saved but Wi-Fi drops before the reply arrives. The agent must not turn an uncertain response into a duplicate food entry. Outside the retained retry window, reconcile the saved data before repeating a non-idempotent operation.

### Errors and execution boundaries

Return actionable domain codes such as `VALIDATION_ERROR`, `NOT_FOUND`, `CONFLICT`, `INSUFFICIENT_STORAGE` or `EXPORT_EXPIRED`, with relevant fields and a useful explanation. An unavailable listener instead produces a transport failure; it cannot send a fictitious tool response.

Long-running operations must not freeze the app. Prefer ordinary request/response calls for short actions. If a backup or existing processing workflow exceeds practical client timeouts, return an explicit operation handle and expose status/result retrieval, or use a mutually supported SDK mechanism. Do not depend on optional protocol extensions without testing both clients.

Cancelling a request does not automatically roll back work already committed. Report the final state whenever it is known.

## 10. Full backup and database download

This is required functionality, not a later optional enhancement.

### Two explicit outcomes

`backup_create` produces the application's native full-backup format where one exists. Its metadata states what is included: database, relevant settings, attachments or other stores as applicable.

`database_export` produces a consistent copy of the entire application database, preserving its native schema rather than exporting only selected food records to JSON or CSV. If FoodUs uses multiple database files, define the complete export set and package it accordingly.

A database copy is not automatically a complete backup of data stored elsewhere. Do not label an export “full application backup” unless all required stores are included. If no native backup facility exists, implement the missing shared backup service as part of this feature.

### Consistent snapshot

Use the database engine's supported snapshot/backup mechanism through the shared data layer. If FoodUs uses SQLite, use an appropriate backup facility supported by its actual database stack. Do not simply copy a live main database file while ignoring pending write-ahead-log content. SQLite documents snapshot-based backup and the relationship between the database and its WAL file.[^sqlite]

Write to a temporary artefact and publish it as downloadable only after successful completion. Failed or cancelled generation must not leave a partial file advertised as a valid backup.

### Transfer to the computer

Serve completed exports through a companion route on the same embedded HTTP server, for example `/exports/{export_id}`. This file-download route is separate from the `/mcp` protocol endpoint.

Return an export ID, filename, MIME type, size, creation time, expiry time, checksum and current download URL. `export_get` retrieves the status and fresh download information, including after an address change.

The Windows agent downloads the file using its local terminal capabilities and writes it to the user's requested destination. FoodUs does not attempt to write to a Windows path, and an Android-private filesystem path is not an adequate result. The agent reports completion only after the local download succeeds and its size/checksum checks pass.

Do not place the complete database into a tool's text response or require the model to handle a huge base64 payload. Stream file bytes through the download route.

### Export lifetime

Use app-managed temporary storage with a documented retention limit and bounded disk usage. Completed files are immutable during download. Do not expire or remove an artefact mid-transfer. Report an expired export clearly rather than substituting a different file.

Stopping MCP closes the download route as well. An interrupted computer download must not be presented as complete; it may be retried while the completed export still exists. Creating an export never modifies the source food data.

## 11. Windows client setup

These are example commands. FoodUs must generate them using its **current** address rather than hard-coding this example.

### Claude Code

```powershell
claude mcp add --transport http --scope user foodus "http://192.168.1.50:8080/mcp"
claude mcp list
```

User scope makes the configuration available across that Windows user's projects. Claude Code's documentation describes HTTP server registration and the available configuration scopes.[^claude]

### Codex

```powershell
codex mcp add foodus --url "http://192.168.1.50:8080/mcp"
codex mcp list
```

Codex documents registration of a Streamable HTTP server using `--url` and inspection using `mcp list`.[^codex]

After registration, verify discovery and a real read operation from each client. Then test an add, read-back, edit and delete cycle on disposable data, followed by a database download.

When the phone's address changes, update the stored endpoint or remove and re-add the entry. Do not assume rerunning an add command overwrites an existing entry in every client version. Record the exact tested client versions in the implementation's compatibility notes.

## 12. Implementation work packages

**Inventory and compatibility proof.** Inspect the repository, identify the application/service and database boundaries, and build the UI-to-tool parity map. Prove that an embedded server can bind on the actual phone and serve a simple tool to both Windows clients. Confirm SDK compatibility, Android service type and applicable permissions here.

**Server lifecycle and settings.** Implement the controller, settings page, address detection, background option, foreground service, notification navigation and shared stop action. Test network changes and startup failure before connecting mutations.

**Application tool adapters.** Implement the inventory using shared services. Add structured schemas, results, transaction handling, retry receipts and UI observation. Preserve existing domain semantics rather than duplicating them.

**Backup and transfer.** Implement or reuse snapshot generation, publish completed export artefacts, support status/download retrieval, and verify an actual copy on Windows.

**Parity and reliability validation.** Complete the feature inventory, exercise both clients, test background/device behaviour and document the tested versions and limits.

These are engineering stages, not permission to declare a read-only or diary-only subset complete.

## 13. Acceptance criteria

| ID | Test and expected result |
| --- | --- |
| AC-01 | Enabling MCP exposes the displayed endpoint to a Windows computer with a working local-network path. |
| AC-02 | Both Claude Code and Codex discover and invoke tools without an authentication or pairing flow. |
| AC-03 | Endpoint and copied commands reflect the current address and configured port. |
| AC-04 | With background mode enabled, minimising FoodUs and locking the phone do not deliberately stop the server; actual device restrictions are recorded. |
| AC-05 | Tapping the notification opens MCP settings; its Stop action works without opening the app. |
| AC-06 | Stop from either UI location disables the server, closes connections and download access, and removes the service notification. Network changes do not restart it. |
| AC-07 | Foreground-only mode pauses and resumes according to app visibility. |
| AC-08 | Wi-Fi loss and address changes produce accurate state and endpoint updates; clients can reconnect using the new endpoint. |
| AC-09 | Missing applicable OS permissions, a port conflict or startup failure produces a useful status rather than a false Running state. |
| AC-10 | The agent creates a product, creates a meal from existing products, logs it to a chosen day, edits an entry and deletes an entry. Each result matches UI behaviour. |
| AC-11 | MCP changes appear in the app, and UI changes are visible to subsequent MCP reads. |
| AC-12 | Concurrent UI and agent activity preserves domain rules and database integrity. A compound mutation does not leave an unintended partial result. |
| AC-13 | A lost mutation reply followed by a retry with the same retained operation ID does not duplicate the mutation. |
| AC-14 | Full backup and database-copy operations generate complete artefacts. A Windows client saves and validates the downloaded file. |
| AC-15 | A snapshot made during normal app activity can be opened and validated independently; native backups are restore-tested through the existing restore mechanism where available. |
| AC-16 | Interrupted/expired exports and insufficient storage are reported accurately; no partial file is advertised as successful. |
| AC-17 | Process termination, reboot and Android's system Stop control leave no false running state on the next app launch. |
| AC-18 | Every implemented user-facing workflow has a tested MCP equivalent or an explicit platform limitation with its supported alternative. |

Test foreground, background, screen-off and Doze conditions separately. Record phone model, Android version, target SDK, battery settings, client versions and protocol revisions so reliability claims are reproducible rather than assumed.

## 14. Implementation facts still to establish

The repository audit must establish the app's language/framework, dependency constraints, database engine and schema, existing backup/restore format, and full UI operation inventory. The compatibility proof must establish the selected MCP SDK, supported protocol revisions, appropriate foreground-service type and actual background behaviour on the phone.

These are implementation findings, not reopened product decisions. Embedded local-network access, in-app configuration, foreground-service operation, notification controls, full functional parity, deletion and database export remain the agreed scope.

## References

External technical details were checked on **18 December 2026**. Where a source does not state a publication date, no publication date is inferred. Requirements and proposed design choices above come from the discussion and this design, not from these references.

[^mcp-http]: Model Context Protocol, [Streamable HTTP](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http), specification revision **28 July 2026**. The revision's release date is confirmed by the official [release announcement](https://blog.modelcontextprotocol.io/posts/2026-07-28/), published **28 July 2026**.

[^tools]: Model Context Protocol, [Tools](https://modelcontextprotocol.io/specification/2026-07-28/server/tools), specification revision **28 July 2026**. Covers discovery, invocation, schemas, structured content, error results and explicit application-state handles.

[^fgs-types]: Android Developers, [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), last updated **16 December 2026**. Covers service-type declarations, permissions, `connectedDevice` prerequisites and `specialUse`.

[^notifications]: Android Developers, [Notification runtime permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission), last updated **16 December 2026**.

[^lan-permission]: Android Developers, [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission), last updated **4 December 2026**. Describes Android 17/API 37 enforcement, including incoming TCP connections.

[^doze]: Android Developers, [Optimize for Doze and App Standby](https://developer.android.com/training/monitoring-device-state/doze-standby), last updated **22 October 2026**.

[^notification-dismissal]: Android Developers, [Android 14 behaviour changes: all apps](https://developer.android.com/about/versions/14/behavior-changes-all), section on non-dismissible notifications, last updated **16 December 2026**.

[^system-stop]: Android Developers, [Handle user-initiated stopping of apps running foreground services](https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping), last updated **16 December 2026**.

[^sqlite]: SQLite, [Online Backup API](https://www.sqlite.org/backup.html) and [Write-Ahead Logging](https://www.sqlite.org/wal.html). No publication date stated in the retrieved pages; checked **18 December 2026**. Relevant only if the repository confirms SQLite usage.

[^claude]: Anthropic, [Connect Claude Code to tools via MCP](https://code.claude.com/docs/en/mcp). No publication date stated in the retrieved page; checked **18 December 2026**.

[^codex]: OpenAI, [Developer commands — `codex mcp`](https://learn.chatgpt.com/docs/developer-commands) and [Docs MCP quickstart](https://developers.openai.com/learn/docs-mcp). No publication dates stated in the retrieved pages; checked **18 December 2026**.
