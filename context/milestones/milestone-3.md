# Milestone 3: Private Multiplayer

[Design](../design.md#private-multiplayer) · [21 December 2026 addendum](../dictations-tier-0/2026-12-21_private-multiplayer.md)
(two participant names redacted) · [July multiplayer](../dictations-tier-0/2026-07-27_milestone-3_multiplayer-addendum.md)
· [July relay seed](../dictations-tier-0/2026-07-27_addendum_foodus-relay-tier0-seed.md)

## Intent

Fill gaps in diaries when one participant has already logged a shared meal.
Save once, share only on request and allow each recipient to correct an independent
local copy. Even an approximate or text-only entry is useful.

## Status

**In Progress.** 3 complete, 2 external gates, 1 deferred, 1 in progress and 8
blocked. The Story Index owns app status. The private service is specified, with
no verified deployment. The three product questions in §8 are resolved.

<a id="relay-contract-conformance-2026-07-27-relay-seed-dictation"></a>

## Relay contract conformance

Use the server-owned private v2 specification. Story 3 covers the contract handoff.
Story 4 tracks the owner's release of each deployed capability. Server-dependent
app features wait for their own capability, independently of later capabilities.
The app never treats a configured endpoint, v1 smoke or stub as live delivery.

## Story Index

| # | Status | Story | Type | Depends on | Plan |
| --- | --- | --- | --- | --- | --- |
| 01 | Complete | [Tabbed UI shell](#story-1) | Feature | — | [plan](../implementation-plans/milestone-3/story-01-tabbed-ui-shell/plan.md) |
| 02 | Complete | [Profile](#story-2) | Feature | 1 | [plan](../implementation-plans/milestone-3/story-02-profile/plan.md) |
| 03 | Externalized | [Private service contract](#story-3) | External Dependency | Server v2 handoff | — |
| 04 | Externalized | [Private deployment gate](#story-4) | External Dependency | Server 6 per capability | — |
| 05 | Complete | [Notification Center tab](#story-5) | Feature | 1 | [plan](../implementation-plans/milestone-3/story-05-notification-center/plan.md) |
| 06 | Deferred | [Crypto identity](#story-6) | Feature | Public Multiplayer only | [plan](../implementation-plans/milestone-3/story-06-crypto-identity/plan.md) |
| 07 | In Progress | [Private endpoint and reachability](#story-7) | Feature | 3, 4 (probe) | [plan](../implementation-plans/milestone-3/story-07-relay-url-setting/plan.md) |
| 08 | Not Started (blocked) | [Friend codes and profile routing](#story-8) | Feature | 2, 7, server 3–4 | [plan](../implementation-plans/milestone-3/story-08-friend-codes/plan.md) |
| 09 | Not Started (blocked) | [Friends list](#story-9) | Feature | 8, server 4 | [plan](../implementation-plans/milestone-3/story-09-friends-list/plan.md) |
| 10 | Not Started (blocked) | [Private submission and mailbox](#story-10) | Feature | 2, 5, 7, server 5 | — |
| 11 | Not Started (blocked) | [Trusted circles](#story-11) | Feature | 5, 9, server 4 | [plan](../implementation-plans/milestone-3/story-11-groups/plan.md) |
| 12 | Not Started (blocked) | [Local save and share](#story-12) | Feature | 10, 11 | [plan](../implementation-plans/milestone-3/story-12-save-to-group/plan.md) |
| 13 | Not Started (blocked) | [Inner Circle insertion](#story-13) | Feature | 10, 11 | [plan](../implementation-plans/milestone-3/story-13-receive-into-diary/plan.md) |
| 14 | Not Started (blocked) | [Outer Circle suggestions](#story-14) | Feature | 13 | [plan](../implementation-plans/milestone-3/story-14-suggestion-queue/plan.md) |
| 15 | Not Started (blocked) | [Private household proof](#story-15) | Research | 12–14, full 4 | [plan](../implementation-plans/milestone-3/story-15-household-proof/plan.md) |

## Interdependency Order

Start with the v2 handoff, server Story 3 and private host preparation in server 6.
Use the first deployed probe to finish 7. Server 4 unlocks 8 → 9 → 11.
Server 5 unlocks 10. Keep membership work in 11 separate from delivery in 10.
Join both for 12 and 13, prove the first correctly dated Inner save, then expand to
overlap, multi-person routing and Outer review in 14. Finish with 15.

The longest app path depends on live profile and circle support. Storage upgrades,
the existing profile key dependency and mailbox crash recovery drive engineering
effort. Reassess after the first live private probe. No reliable elapsed estimate
until the service and owner-operated peer are available.

## Stories

<a id="story-1"></a>

### Story 1: Tabbed UI shell

**Type:** Feature

**Summary:**
The single-screen app becomes tabbed with a bottom navigation row in the style of Lose It /
MyFitnessPal. Tabs left to right: **Groups** (new), **Log** (the entire existing app — day list,
diary, foods — unchanged), **Notifications** (new, rightmost). The new tabs may land as stubs;
Story 5 finalizes Notifications.

**Why / value:**
Every other Milestone 3 surface hangs off this shell. It is local-only and parallelizable with
the external relay gates (Stories 3-4).

**Rough scope:**
Root navigation and top-level UI composition. Additive: the existing app moves into the Log tab
without internal changes.

**CER:**

- Complexity: —
- Effort: —
- Risk: —

**Plan:** `../implementation-plans/milestone-3/story-01-tabbed-ui-shell/plan.md`

**Status:** Complete (2026-07-28, commit 8ac990db)

---

<a id="story-2"></a>

### Story 2: Profile

**Type:** Feature

**Summary:**
Deliberately minimal profile, created on demand from a My Profile card at the top of the Groups
tab. Fields: **ID** (randomly generated GUID, hidden from casual view, never changes — the
primary key for everything social), **Username** (free text, purely cosmetic, collisions allowed,
renameable — explicitly *not* the unique identifier), **friend code** (Story 8), **created** and
**last-edited** dates. Stored in the Room database so it rides backup/restore.

**Why / value:**
Profiles exist *for* groups; the GUID is the core identity everything else references.

**Rough scope:**
Room schema addition, Groups-tab My Profile card, profile create/edit UI, backup inclusion.

**CER:**

- Complexity: —
- Effort: —
- Risk: —

**Plan:** `../implementation-plans/milestone-3/story-02-profile/plan.md`

**Status:** Complete (2026-07-28, commit 6117d35d)

---

<a id="story-3"></a>

### Story 3: Private service contract

**Status:** Externalized

FoodUs-Server owns `docs/wire-contract-v2.md`. The 21 December specification
is available for planning. Record the owner-released revision and compatibility
evidence before binding the client. The July signed v1 document cannot satisfy this gate.

<a id="story-4"></a>

### Story 4: Private deployment gate

**Status:** Externalized

Track the owner's deployment evidence from FoodUs-Server Story 6 by capability.
The existing ASP.NET/SQLite skeleton exposes only an empty v1 capability set.
Accept a working private v2 probe first, then routing profiles, friends, circles and
mailbox on the trusted network. Keep unverified capabilities disabled. No public
host, TLS-only, signing or key exchange gate.

<a id="story-5"></a>

### Story 5: Notification Center tab

**Type:** Feature

**Summary:**
The rightmost tab collecting every event the system generates (meal added, meal failed to add,
friend added you, you joined a group, a group changed its name, ...) — the single place the app
communicates more to the user. Notifications are stored persistently; dismissed/read ones are
hidden by default with a control exposing the historical list. Under poll-on-wake there is no
push transport: "notifications" are materialized locally from messages drained at poll time,
plus local events.

**Why / value:**
Without it, cross-device events are invisible; it is deliberately the app's only broadcast
surface — no nagging.

**Rough scope:**
Persistent event store, tab UI with dismissed-history toggle, wiring to all emitters. A stub tab
can land with Story 1; the cross-device emitters (Stories 10-14) wire in as they land.

**CER:**

- Complexity: —
- Effort: —
- Risk: —

**Plan:** `../implementation-plans/milestone-3/story-05-notification-center/plan.md`

**Status:** Complete (commit `f6229b0b`, dated 2026-07-29; execution recorded under the 2026-07-28 run) — local notification store, tab UI, dismissed-history control, and event handler delivered. Cross-device emitters wire in with Stories 10–14; their absence does not close those dependent stories.

---

<a id="story-6"></a>

### Story 6: Crypto identity

**Status:** Deferred

Keep the delivered local work and its evidence. Move remaining crypto integration,
key announcements, device-loss proof and recovery to [Public Multiplayer](../design.md#public-multiplayer).
This is an open deferral without version credit. Neither a working key nor Story 6
completion may gate private profile use.

<a id="story-7"></a>

### Story 7: Private endpoint and reachability

**Status:** In Progress

Reuse the settings screen and persistence from `18cf3a89`. Replace the current
HTTPS-only validator and `PendingContractRelayConnectionChecker` placeholder with a
real v2 capability check. Permit explicit private HTTP as well as HTTPS, scoped to the
chosen home service. Explain readable content and unverified identity. Reject malformed
or credential-bearing URLs, redirects and incompatible probes. Never expose the address.

Test valid, unreachable, stale, changed and cleared settings. Invalidate old responses,
stop calls and disable affected controls when disconnected. Keep the local diary,
profile, received entries and inbox intact. Tailscale is managed outside FoodUs.

<a id="story-8"></a>

### Story 8: Friend codes and profile routing

**Status:** Not Started (blocked)

Reuse Story 2's GUID and cosmetic rename. Inspect `CreateProfileUseCase` and
startup reconciliation, which currently access messaging keys. Prove create, restore
and registration work without a key or signing dependency. Preserve existing data.
Show the server-issued 4-4-4 code on the profile. Regeneration revokes old copies
while preserving friends. No login, public directory or automatic discovery.

<a id="story-9"></a>

### Story 9: Friends list

**Status:** Not Started (blocked)

Retain the Friends card, add-by-code and expandable rows. Store resolved identity
and name locally. Delete disconnects both ways. Delete and block persists across new
codes and returns the same result as a missing person. Test restart, stale codes,
blocked lookup, refresh and friend notifications without key exchange.

<a id="story-10"></a>

### Story 10: Private submission and mailbox

**Status:** Not Started (blocked)

Map the server contract with the existing Ktor stack. A deliberate submission has
one stable share ID and ordered self-contained items. Carry description, quantity
and available portion nutrition for food, or text alone for a note. Both preserve
original intended diary date, timestamp with offset and slot label. No shared
catalogue lookup. Handle absent optional fields and unknown additions safely.

Read all pages on wake. Validate recipient, mode and version. Skip unsupported records
without acknowledgement, notify and continue. Atomically persist a delivery receipt
and its local effect before selective acknowledgement. Use controlled handlers to
test this seam before Stories 13–14. Never acknowledge an unhandled mode.
Test crash/restart and lost acknowledgement. Keep receipt identity after resolution
or local deletion. No second effect for the same share and recipient. Never deduplicate
distinct shares by food, date or similarity. No client resend queue.

<a id="story-11"></a>

### Story 11: Trusted circles

**Status:** Not Started (blocked)

Use the Groups surface for named, identified circles. Keep optional description,
member state and creation/edit metadata. Choose Inner or Outer at creation. Support
one friend or many, overlapping memberships and multiple circles of either type.
No None, owner hierarchy, per-member trust or all-pairs friendship requirement.

Invite from friends, show pending members grey and offer Accept or Reject on the
invitation card. Reject offers reject, block or cancel. Joined members can leave or
leave and block without dissolving everyone else's membership. Refresh after changes
and on wake. Emit local events once. Prove pending or departed members confer no
trust, blocked circles cannot re-invite or notify, and refusals preserve privacy.

<a id="story-12"></a>

### Story 12: Local save and share

**Status:** Not Started (blocked)

Support an ordinary local save and optional selection of multiple circles for
one item, a batch or a note. Save once locally before submitting. If local save fails,
do not submit. If already offline disable sharing. On mid-save loss preserve the
saved entry and distinguish failure or uncertain outcome from confirmed submission.
Reconnection never resends. Local edits and Undo cannot recall recipients' copies.

Send selected circle IDs once. Verify server fan-out to their distinct joined peers,
excluding self. For each recipient any jointly joined Inner circle wins, including
unselected ones. Unselected circles add nobody. An Outer-only audience receives
suggestions. A server receipt does not mean another phone has opened.

<a id="story-13"></a>

### Story 13: Inner Circle insertion

**Status:** Not Started (blocked)

Insert new Inner items automatically, once, with an entry-added event.
Use the original intended diary date. Resolve DiarySlot by sender slot name, then
original entry wall time against the recipient's configured windows, then first slot.
Never substitute submission, wake or acknowledgement time. Keep notes as notes with
unknown nutrition. An unmatched label cannot lose an item.

Provide the same insertion logic for 14. Allow independent local corrections.
Never browse, reconcile, edit, delete or maintain another diary or its meal plans.
Independent shares accumulate even if matching entries already exist.

<a id="story-14"></a>

### Story 14: Outer Circle suggestions

**Status:** Not Started (blocked)

Show grey pending content, sender, circle name and picture, Accept and Reject.
Keep pending items outside logged totals across restarts and historical dates.
Review each suggestion independently. Accept once via 13 using the original day
and timestamp. Reject inserts nothing. Persist either resolution against redelivery.
The server's 30-day sweep cannot expire an already retrieved local suggestion.

<a id="story-15"></a>

### Story 15: Private household proof

**Status:** Not Started (blocked)

Record evidence for all 22 checks in §9 of the [addendum](../dictations-tier-0/2026-12-21_private-multiplayer.md).
Start with two phones and one Inner save. Complete the matrix below with synthetic
data. Follow [device rules](../../AGENTS.md#commands-and-constraints). Agent runtime
testing uses only the verified SM-A057F. Two-phone acceptance requires separate
owner-operated peer evidence and remains blocked without it. No emulator, implicit
installation permission or re-key drill.

## Outcome / Definition of Done

Use the addendum §9 table in source order. Story 15 collects safe verdicts for each
row. Service-only simulations supplement the live proof.

| Rows | Required evidence | App Stories |
| --- | --- | --- |
| 1–8 | One local save, single and multi-recipient circles, overlap, unselected Inner upgrade, no audience expansion or sender echo | 11–13 |
| 9–10 | Grey Outer card, no premature totals, independent Accept and Reject | 14 |
| 11–14 | Note without calories, local correction only, remote access excluded, identical independent shares preserved | 10, 12–14 |
| 15–20 | Delayed retrieval, Sunday dinner on Tuesday via both paths, retrospective dates, multi-day review and all three slot fallbacks | 10, 13–14 |
| 21–22 | Unreachable server, no replay after reconnect, repeated delivery including resolved suggestions | 7, 10, 12–14 |

## Deferred / Follow-up Work

[Backlog 10](../backlog/backlog-1.md#story-10) now contributes multi-person circles.
[Key verification](../backlog/backlog-1.md#story-11) belongs with the unnumbered
[Public Multiplayer](../design.md#public-multiplayer) follow-up. [Bios](../backlog/backlog-1.md#story-12)
and [push](../backlog/backlog-1.md#story-13) remain unscheduled. The private path
does not depend on Story 6 or any later public deployment.

## Notes

- Keep this Story Index in sync with the [Milestones Index](../design.md#milestones-index) in Design.
- **Story re-enumeration (recorded in `5e62849c` and `d0dd1643`, dated 2026-08-07).** The stories were re-sorted delivered-first and renumbered
  (fork versioning is story-based, so numbers must track delivery). Mapping old → new:
  3→6, 4→3, 5→4, 6→8, 7→9, 8→10, 9→11, 10→12, 11→13, 12→14, 13→5, 14→15, 15→7 (1 and 2
  unchanged). Historical records keep the numbers that were current when they were written —
  commit messages (e.g. `[STORY 3.3]` = crypto identity, now Story 6; `[STORY 3.13]` =
  Notification Center, now Story 5), plan Execution Logs, boss run records under
  `context/rails-boss-execute/`, and `_planning-runs/` files — and must be read through this
  mapping. Plan folders use zero-padded new numbers (`story-06-crypto-identity`).

### History reconciliation — 20 October 2026

This snapshot predates the private revision. The current index and Story sections
above supersede its draft statuses, unknowns and activation gates.

Reviewed the available local Git history through `ad4ca612`, the current source, and the
Story plans. No app implementation commits follow `f6229b0b` (2026-07-29); later commits
reorganize plans and update context. Read the older commit labels through the renumbering in
[Notes](#notes), not as current Story IDs.

| Current Story | Commit evidence | Delivered scope and remaining work |
| --- | --- | --- |
| 1 — Tabbed UI shell | `8ac990db` (2026-07-28) | Complete. Three-tab shell; its plan records seven emulator checks. |
| 2 — Profile | `6117d35d` (2026-07-28) | Complete. Local GUID, cosmetic username, Room persistence, and create/rename UI; the plan records unit tests and a data-preserving 36→37 upgrade. |
| 5 — Notification Center | `f6229b0b` (2026-07-29; labelled Story 3.13 at the time) | Complete for the local event store and tab. The plan records unit tests, persistence/history checks, and the 38→39 upgrade. Cross-device emitters belong to Stories 10–14 and remain absent. |
| 6 — Crypto identity | `a933ad33` (2026-07-28; labelled Story 3.3) | Partial. Local Keystore generation, public-key persistence, reconciliation, and re-key use cases exist. Relay registration and re-key announcements remain absent; the plan stays Draft. |
| 7 — Relay URL setting | `18cf3a89` (2026-07-28; labelled Story 3.15) | Partial. Settings, HTTPS validation, persistence, and configured signal exist. `PendingContractRelayConnectionChecker` still returns `Unknown` without a network call; the plan stays Draft. |
| 3–4 and 8–15 | No gate-release or implementation evidence found in the reviewed app history | The external contract/deployment gates remain unconfirmed here. Stories 8–15 have no implementation evidence; draft plans do not count as delivery. Story 10's plan is intentionally absent until its contract question is settled. |
