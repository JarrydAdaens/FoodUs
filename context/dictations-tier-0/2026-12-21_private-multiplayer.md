# Milestone 3 Addendum: Private Multiplayer and Trusted Circles

**Applies to:** FoodUs and FoodUs-Server, project-wide Milestone 3.  
**Status:** Design direction agreed; all three previously outstanding design questions are resolved.  
**Revised:** 21 December 2026.  
**Sources:** App Milestone 3 version 3.3 and server Milestone 3 version 3.0, as described in the supplied addendum, and the subsequent design discussion resolving its outstanding questions. Implementation status and story references are inherited from the supplied addendum, not a fresh repository inspection.

## 1. Outcome

The problem Private Multiplayer solves is **missing food diary entries**. People are busy, forget to pick up their phones, or lack the time or motivation to record what they ate. When someone else has already logged a shared meal, they should be able to fill those gaps on behalf of the other people who ate it.

One person logs what a group ate, selects the relevant circle or circles, and saves. Their own diary receives the entry, and the other people receive either an automatic diary entry or a suggestion, according to their established trust relationships.

A useful approximation is enough. Everyone does not need to have eaten identical portions. Recipients can correct their own entries afterwards. Even a text-only entry such as “pizza night”, without calorie information, is useful and must be shareable.

A user may choose to receive suggestions from everyone and periodically review an inbox covering several days. Alternatively, they can establish higher trust with selected people so that entries are inserted automatically, further reducing the work of maintaining their own diary.

This feature is about transmitting new food entries, not about remotely browsing, administering or maintaining another person's diary.

This addendum replaces the public, encrypted-relay-first approach with Private Multiplayer. Security hardening moves to a later milestone provisionally called Public Multiplayer. That milestone's number is not assigned here.

The existing design remains the baseline where this addendum does not change it. In particular, deferring security does not, by itself, remove friends, friend codes, local diaries, or the distinction between automatic logging and suggestions.

## 2. Private multiplayer boundary

### 2.1 Availability

The service runs on the owner's private home network. The owner already uses Tailscale on their phone and can enable it to reach the home endpoint remotely. Tailscale connection management is outside FoodUs.

When the server cannot be reached, server-backed multiplayer actions are unavailable. Ordinary local food logging remains available.

There is no offline outgoing queue. An attempt made while the server is unavailable must not become a pending send that is automatically replayed later. FoodUs does not promise to share something after the user gets home, reconnects, or enables Tailscale.

Existing local diary content remains on the device. Loss of server access does not disable the diary or require the app to discard already received data.

### 2.2 Work removed from this milestone

Do not require any of the following to deliver Private Multiplayer:

- Application authentication, login, request signing, replay protection, or proof of ownership of a profile ID.
- Cryptographic identities, private-key management, end-to-end encryption, key verification, re-key announcements, or device-loss security drills.
- Public hosting, a DigitalOcean deployment, a public domain, or the old internet-facing TLS/Caddy deployment programme.

Encryption and the old HTTPS-only requirement are not acceptance gates for this private build. Existing encrypted-network infrastructure may be used, but implementing or configuring it is not FoodUs's task in this milestone. Endpoint configuration must not retain an HTTPS-only restriction that prevents the chosen private service from being used.

Previously implemented crypto code does not have to be deleted just to proceed. It must stop being a dependency of the working multiplayer path.

### 2.3 What remains

Local profiles still need stable identifiers so entries reach the right person. Those identifiers are routing identity, not authenticated accounts. Usernames remain cosmetic.

Diaries remain local to their owners. Nothing in the discussion replaces them with a central shared diary, adds cloud backup, or creates a shared product catalogue. The server carries shared entries between those diaries. Without end-to-end encryption, it can read the payloads it handles; the old ciphertext-only constraint therefore no longer applies to this milestone.

Circle types still control application behaviour. Removing infrastructure security does not mean treating every recipient as Inner Circle or automatically accepting Outer Circle suggestions.

## 3. Trusted circles

### 3.1 A circle has a name and a type

Users can create as many named circles as they need. A circle's name describes the people or occasion; its type contributes to the trust relationship used when sharing food entries.

There are exactly two circle types:

| Type | Behaviour when this is the highest applicable trust |
| --- | --- |
| Inner Circle | The entry is added directly to the recipient's diary. No approval is required. Successor to Full trust. |
| Outer Circle | The entry arrives as a suggestion. It enters the recipient's diary only when accepted. Successor to Suggest trust. |

The person at the centre of the conceptual diagram is the user, not a third selectable circle type. The old None trust type is not part of this new model. A user does not have to establish Inner Circle trust with anyone.

Circle selection and trust resolution are separate operations. Selected circles determine who receives a share. The highest trust across all circles shared with each recipient determines whether their delivery is automatic or a suggestion, including circles that were not selected for this share. See §4.4.

Inner Circle trust authorises automatic insertion of newly shared food entries. It does not authorise remote access to existing diary content. Any earlier reference to “full read/write” must be interpreted according to this explicitly limited scope, not as general diary permissions.

### 3.2 Membership

A person can belong to multiple circles, including circles of different types. There is no separately configured global Inner/Outer classification attached to that person; effective trust is derived from the circle relationships.

The original two-member cap is removed. Multi-person circles are required by the Taco Night and Beer Night examples, not deferred stretch work.

A circle can also target just one other person: the discussed “circle of one”. Users do not have to create a larger group to share with an individual. Whether the UI counts the current user in its displayed member total is presentation, not a separate feature decision.

Circles continue the original named-group model: an identity, members and a circle-wide type. This discussion does not introduce per-member trust settings, additional owner/admin roles, or an all-pairs friendship requirement. Increasing the member count must not automatically pull those deferred mechanisms into scope.

### 3.3 Examples established in the discussion

| Circle name | Type | People described | Result of sharing |
| --- | --- | --- | --- |
| Marriage | Inner Circle | The user and his wife | Direct diary logging for the other person. |
| Taco Night | Inner Circle | The user, his wife, [participant A] and [participant B] | Direct diary logging for the other members. |
| Beer Night | Outer Circle | The user and a larger set of friends; ten people was an example, not a limit | Suggestions for members whose highest trust is Outer; direct entries for members who also share an Inner Circle with the sender. |

The children attending dinner are not app participants. Circle membership describes the people using FoodUs, not everyone physically present at the meal.

Taco Night is an Inner Circle, not a third type.

## 4. Saving and delivering entries

### 4.1 Save locally and share

The functional sequence is:

1. Enter food in the usual way. This may be one item, several items being logged together, or a supported text-only entry.
2. Select the circle or circles that should receive it.
3. Save the entry to the sender's own diary and submit the share to the reachable private server.
4. Determine the distinct recipients from the selected circles, excluding the sender.
5. Resolve each recipient's effective trust across all shared circles, including unselected circles.
6. Deliver one copy of the shared content to each recipient, using their effective trust behaviour.

The exact controls and screen layout are not prescribed. The old separate Save to Group button is not an immutable requirement; the requirement is choosing recipients through circles while saving, without losing the local entry.

Sharing must not create a second copy in the sender's diary simply because the sender is also a member of the selected circles.

### 4.2 Self-contained content

The existing requirement for self-contained entry data remains useful: a recipient must not need the sender's food database or a matching product record to receive the entry.

For structured food entries, carry the food description, quantity, available nutrition, intended diary date, original entry timestamp and meal-placement information. For text-only entries, carry the text and the same relevant temporal and placement information without requiring nutrition.

“No calorie information” is not the same as a claim that the food contained zero calories. A note-only entry must remain recognisably a note rather than acquiring invented nutritional values.

The intended diary date and original entry timestamp describe the meal being logged. They must not be replaced by the message submission time, receipt time, polling time or suggestion acceptance time.

### 4.3 Independent diary copies and scope of remote access

The shared entry is a starting point for each person's record, not a guarantee that everyone ate the same food or portion.

Recipients can edit their own resulting diary entries. Treat these as independent local copies, consistent with the original local-diary design. Automatic propagation of later corrections between everyone's diaries is not part of the agreed feature.

Inner Circle sharing is a new-entry creation mechanism only. It is not a general-purpose remote diary API. Specifically:

- A sender cannot browse or read another person's existing diary, including their existing meals, entries and nutritional totals.
- A sender cannot remotely edit, replace or delete existing diary entries, including entries that originated from their own earlier shares.
- A sender cannot remotely maintain or edit another person's meal plans.
- Sharing does not inspect the recipient's existing diary to reconcile, replace or remove entries.

These are explicit exclusions from the multiplayer feature, not additional remote-access features postponed to Public Multiplayer. The diary remains under its owner's local control.

### 4.4 Recipient selection, trust precedence and delivery identity

For a single share operation, build the recipient audience from the selected circles and collapse overlapping membership. Each distinct other person receives the shared content once, not once per circle.

After determining the audience, resolve trust independently for each recipient. Consider all circles shared between the sender and that recipient, regardless of whether those circles were selected for the share.

If an Inner Circle relationship exists, the recipient receives an automatic diary entry. Otherwise, a recipient whose highest applicable trust is Outer Circle receives a suggestion. An unselected circle may upgrade the delivery type but must never expand the recipient audience.

Examples:

- Selecting Marriage and Taco Night must not give the user's wife two copies.
- Selecting two Outer Circles containing the same friend must not create two suggestions for that friend.
- If the user's wife belongs to both Marriage (Inner Circle) and Beer Night (Outer Circle), selecting only Beer Night still gives her one automatic entry. Her inclusion comes from Beer Night; her delivery type comes from her higher trust through Marriage.
- A person who belongs to Marriage but is absent from every selected circle must receive nothing, regardless of their trust level.

The implementation needs a stable identity for a submitted share and a way to recognise delivery to a particular recipient. Re-reading the same submitted message must not insert another copy or create another pending suggestion. This follows from the one-delivery requirement; it does not introduce an offline resend feature.

**Deduplication is scoped to a single logical share and its recipient deliveries.** Separate, independently submitted shares are separate logging operations, even when they describe the same meal, originate from overlapping circles, or contain identical food and timestamps. Do not add content-based, meal-based or time-based duplicate suppression across independent shares.

A user may already have logged ten dinner entries and then receive many additional entries from multiple highly trusted people. Those independent shares are still inserted. Managing excessive or unwanted automatic entries is a consequence of the user's trust configuration, not a problem this feature must solve by inspecting or rewriting existing diary content. Users can correct their own diaries and reduce the trust they extend to others.

### 4.5 A successful submission may await the recipient

“No offline outgoing queue” concerns the sender being unable to reach the server. It does not remove delivery to a recipient who opens their app later.

The Outer Circle experience requires the system to retain successfully submitted suggestions until the recipient can retrieve them. The existing server-mailbox and poll-on-app-wake design can provide that behaviour without client-side offline sending or push notifications.

The same transport can carry Inner Circle entries. “Automatic” means no recipient approval; it does not require the recipient's closed app to update immediately.

The existing 30-day expiry for undelivered server messages remains the inherited retention rule. The discussion did not replace it. It is distinct from a phone queuing a share that it could not submit. It is not a new expiry rule for suggestions already retrieved into the local inbox.

### 4.6 Failure behaviour

If the server is already known to be unavailable, sharing is disabled rather than presented as a successful or queued operation.

If availability changes during a save, preserve any successfully saved local entry and report the sharing failure. Do not claim remote delivery succeeded, roll back the user's food log merely because sharing failed, or silently schedule a later send.

This is the functional consequence of keeping local logging independent and explicitly rejecting offline outgoing queues. Detailed network error presentation is an implementation choice.

## 5. Receiving entries and suggestions

### 5.1 Inner Circle

Once received, an Inner Circle entry is inserted into the recipient's diary without an approval step, using the original intended diary date and entry timestamp. The recipient can then correct their own portion, items or note.

Retain the existing Notification Center event for an entry being added. This addendum does not add push notifications or background polling.

### 5.2 Outer Circle

Outer Circle content appears as pending suggestions when the recipient opens the app and retrieves messages.

The requested presentation includes greyed-out entries, action buttons and a circle/group picture. Retain the original Accept and Reject actions. Show enough sender and circle context to identify where the suggestion came from. Exact placement within the app and the visual layout remain implementation details.

Pending suggestions are not yet diary entries and must not contribute to logged nutritional totals. Acceptance adds the entry once, using the original intended diary date and timestamp, and resolves the pending suggestion. Rejection resolves the suggestion without adding it to the diary.

Multiple suggestions must be reviewable, including suggestions covering several historical diary dates. The user should be able to work through them independently without having to recreate food entries manually or accept them on the day they were eaten. Accepting one does not implicitly accept all suggestions from that circle.

### 5.3 Diary date and meal placement

The intended diary date and original entry timestamp supplied by the sender govern placement for both Inner Circle insertion and Outer Circle acceptance. This rule applies equally to immediate and delayed delivery and to structured or text-only entries.

Retain the original meal-slot matching order:

1. Match the sender's meal name against the recipient's meals.
2. Otherwise, use the original entry timestamp against the recipient's configured meal windows.
3. Otherwise, use the first meal in the recipient's list.

The meal matcher runs against the intended diary date and the original meal information, not the date or time the recipient opens the app or presses Accept. A received entry must not disappear merely because meal names or configured time windows differ. Note-only entries must not be rejected merely for lacking nutritional data.

For example, a group eats pizza on Sunday evening. A recipient opens FoodUs on Tuesday:

- An Inner Circle delivery inserts the pizza into Sunday's diary automatically.
- An Outer Circle delivery remains a suggestion until accepted. If accepted on Tuesday, it inserts into Sunday's diary, using Sunday's original meal timestamp for matching.
- Tuesday's diary and nutritional totals must not receive Sunday's food solely because the user acted on Tuesday.

The intended diary date is preserved even if it differs from the calendar date on which the sender submits the share. Any transport or acknowledgement timestamps are separate metadata; they cannot determine when the meal is recorded.

Recipients remain free to deliberately correct their own entries after insertion. Deliberate editing by the diary owner is different from automatically altering dates because of delayed delivery or acknowledgement.

### 5.4 Explicit anti-design goal: acknowledgement must not change when food was logged

**Never shift a shared food entry to a different date or meal time merely because the recipient received it, opened the app or accepted it later.**

FoodUs is trying to fill gaps in historical food diaries. A delayed acknowledgement means the record was acknowledged late, not that the food was consumed late. Basing diary placement on acknowledgement time would corrupt the meaning of the record and defeat the central purpose of Private Multiplayer.

A person who has been busy for several days should be able to open their inbox and accept multiple historical suggestions, with every accepted entry populating its corresponding original day and meal. Users who establish Inner Circle trust can reduce this manual review further without changing the temporal semantics of their food diary.

## 6. Changes to the written design

### 6.1 What actually changes

| Existing design | Addendum |
| --- | --- |
| Public encrypted relay and deployment gates before social functionality | Private home service, reachable locally or through the user's existing Tailscale setup; hardening deferred. |
| Full / Suggest / None trust levels | Inner Circle / Outer Circle. No None type in the new model. |
| Exactly two members per group | Single-recipient and multi-person circles are supported. |
| Overlap possible, but duplicate handling not specified | One delivery per person per share; selected circles determine audience, highest trust across all shared circles determines delivery type. |
| Structured, self-contained food payloads | Preserve structured sharing and support text-only entries without calories. Preserve original intended diary date and timestamp. |
| Save to Group sends an entry | Explicitly save the sender's own entry and share with selected circles. |
| Suggestion queue with accept/reject | Retain it; add the described greyed-out pending presentation, circle-picture context and support for reviewing entries across historical dates. |
| Potentially broad trust/read-write interpretation and references to meal-plan editing | Inner Circle permits automatic insertion of newly shared entries only. Remote browsing, maintenance, editing and deletion of another person's diary or meal plans are excluded. |
| Unresolved date-placement and delayed-acceptance semantics | Preserve original intended diary date and timestamp; acknowledgement-time placement is an explicit anti-design goal. |
| Household proof includes encrypted transport and a re-key drill | Functional proof of sharing, suggestions, overlapping circles, trust precedence, historical placement and unavailable-server behaviour. |

Named groups, group-wide trust, multiple group selection, Full-trust automatic insertion and Suggest-trust approval already existed on paper. They should not be misrepresented as entirely new inventions. The important additions are the relaxed membership limit, explicit delivery deduplication and cross-circle trust precedence, rough/note-only sharing, the private-first delivery boundary, and the now-explicit limits on remote access and temporal placement.

### 6.2 Existing decisions not automatically erased

The original profile, friend-code/friends, invitation, leave and block designs were not replaced by a new user-discovery or circle-lifecycle design in this discussion. They remain the baseline where compatible with the changes above. Do not assume a server-wide public roster, automatic friend discovery, or a new approval system was agreed.

Those functional controls are separate from the deferred cryptographic/authentication machinery. In particular, retaining a friend code as a way to identify someone does not require restoring public-key exchange as the meaning of becoming friends.

The original local backup/restore model and the Notification Center remain. There is no new shared-database synchronisation feature. Any earlier remote diary or meal-plan editing references that conflict with §4.3 are superseded by this addendum.

### 6.3 App story reconciliation

Use the current app story numbering from the supplied version 3.3 document; the server document still contains older app-story references.

| App stories | Treatment |
| --- | --- |
| 1 — Shell; 2 — Profile; 5 — Notification Center | Reuse the recorded local implementation. Add the multiplayer events as the working paths arrive. |
| 3–4 — Relay contract/deployment gates | Replace the old hardened-public-relay gates with the minimum private service contract and a reachable working service. |
| 6 — Crypto identity | Remove from the Private Multiplayer critical path. Move remaining crypto/re-key work to Public Multiplayer. |
| 7 — Relay URL | Finish private endpoint configuration and real reachability checking; stop relying on the current non-network Unknown result. |
| 8–9 — Friend codes and friends | Retain their people-selection purpose, without key exchange or signed requests. Do not silently replace the discovery model. |
| 10 — Envelope and E2E pipeline | Replace the E2E scope with plain self-contained message submission, retrieval, routing and per-share recipient duplicate prevention. Preserve intended diary date and original timestamp. No offline outgoing queue. |
| 11 — Groups | Rename/model as circles; two types, overlapping membership and no two-member cap. Support effective trust across all shared circles. |
| 12 — Save to Group | Local save plus selected-circle audience, distinct-recipient fan-out and trust resolution across selected and unselected shared circles. |
| 13 — Receive into diary | Inner Circle new-entry insertion only, including note-only content, original diary date and timestamp, and retained meal matching. No remote access to existing entries. |
| 14 — Suggestion queue | Outer Circle pending entries with accept/reject and the described visual context. Review historical suggestions and preserve original date and time on acceptance. |
| 15 — Household proof | Replace the security drill with the functional acceptance checks in §9. |

### 6.4 Server story reconciliation

Reuse the existing ASP.NET/SQLite skeleton rather than introducing a different stack merely because hosting changes.

The next server work is not to implement the old Profiles & Endpoint Auth story as written. Keep the profile identification/routing portion and remove authentication and key-management requirements from the private path.

The server needs the minimum supporting capabilities: identify participating profiles, support the existing friend/member selection flow, accept submitted shares, and make them retrievable by their intended recipients. The app/server design must support audience determination from selected circles and effective trust resolution across all shared circles. The allocation of that calculation between client and server is not prescribed here; its observable result is binding.

Food content does not need encryption in this milestone. Retain useful mailbox handling rather than adding an outgoing offline queue to the phones. Preserve the self-contained food content and original meal date/time through transport. Maintain stable share and recipient-delivery identities for logical duplicate prevention, without suppressing independent shares.

The server is a transport for new entries, not a host for remotely readable or editable diaries. No general-purpose remote diary CRUD or meal-plan maintenance capabilities are required.

Replace the DigitalOcean/Caddy first-deployment work with running the service on the home network. Existing deployment work can be reused where useful, but completing the old public-hosting checklist is not a gate.

The server-owned wire specification must be amended alongside these changes. Its current mandatory signatures, key rules and encrypted-envelope requirements cannot remain binding while the implementation deliberately omits them. The amended contract must preserve the original intended diary date and timestamp and the distinction between automatic delivery and suggestions, with stable delivery identity. This is a smaller private-service contract, not a claim that the unchanged contract v1 has been implemented.

## 7. Public Multiplayer follow-up

Move authentication, endpoint ownership checks, request-signing/replay protection, encryption, cryptographic identity, key verification, key-loss/recovery policy, public deployment and their associated security acceptance work into Public Multiplayer.

That later milestone must resolve the existing conflict between requiring the old private key to authorise a re-key and recovering after the device holding that key has been lost. The conflict is not a blocker for Private Multiplayer once cryptographic identity is no longer required.

This deferral does not promise that hardening will require no later changes. It means those changes are not prerequisites for proving the logging workflow now.

Public Multiplayer is a hardening follow-up, not an implicit expansion into remote diary browsing or maintenance. Those capabilities are expressly outside the multiplayer design established here.

## 8. Resolution of outstanding design questions

All three questions from the previous addendum are closed. The resolutions below are binding design decisions, already incorporated into the preceding sections.

### 8.1 Trust resolution — resolved

**Original question:** Does an unselected Inner Circle upgrade a selected Outer Circle delivery?

**Decision:** Yes. Selected circles determine who receives the share. The highest trust across all circles shared with each recipient determines their delivery type, even when the highest-trust circle was not selected. Unselected circles cannot add recipients to the audience. See §3.1 and §4.4.

### 8.2 Remote read/write scope — resolved

**Original question:** What does Inner Circle “full read/write” include beyond sharing new entries?

**Decision:** Nothing beyond automatic insertion of newly shared food entries. Remote reading, browsing, editing, deletion and meal-plan maintenance are unwanted overreach, not deferred multiplayer work. Separately submitted shares are inserted independently, even when excessive or redundant. The user manages their own diary and trust relationships. See §4.3 and §4.4.

### 8.3 Date and time placement — resolved

**Original question:** Which date and time govern delayed insertion or acceptance?

**Decision:** Always use the sender's original intended diary date and entry timestamp. Delivery or acceptance time must not alter diary placement. Shifting historical food entries to the day or time of acknowledgement is an explicit anti-design goal. See §5.3 and §5.4.

### 8.4 Remaining open questions

None from the original design-question list. Do not reopen settled decisions or manufacture additional product-design questions merely to extend the discussion. Implementation details not prescribed here can be handled during engineering without treating them as unresolved product behaviour.

## 9. Functional acceptance and delivery order

The smallest useful proof is two phones reaching the private service, with one person saving an entry to an Inner Circle and the other receiving it automatically into the correct diary. Build that path before returning to the old security work.

Then exercise the actual expanded model:

| Check | Expected result |
| --- | --- |
| Marriage: share a food entry | One local sender entry and one automatic recipient entry; no approval. |
| Taco Night: share to more than two members | Each other member receives one copy. The two-member restriction is gone. |
| Marriage and Taco Night selected together | An overlapping recipient receives one copy, not two. |
| Inner and Outer selected with an overlapping recipient | One direct entry, not a direct entry plus a suggestion. |
| Two Outer Circles overlap; recipient has no Inner Circle relationship with sender | One suggestion per distinct recipient. |
| Beer Night alone selected; recipient also belongs to unselected Marriage | One automatic entry for that recipient because their effective trust is Inner Circle. |
| Inner Circle member absent from all selected circles | No delivery. Higher trust does not expand the audience. |
| Single-recipient circle | Sharing works without requiring additional people. |
| Beer Night: share to an Outer-only recipient | Pending, greyed-out content with circle context; not counted as logged food before acceptance. |
| Accept or reject | Accept inserts once; reject adds nothing; either action resolves the suggestion. |
| Share “pizza night” without nutrition | It is delivered and remains a valid text-only diary entry or suggestion, with no invented nutrition. |
| Recipient changes their portion | Their own diary copy changes; other copies are not automatically rewritten. |
| Sender attempts to access or modify an existing recipient diary | No remote diary browsing, editing, deletion or meal-plan maintenance is supported, regardless of trust level. |
| Separate shares contain identical meals, including food already logged by the recipient | Each independent share produces its own entry or suggestion. No cross-share content-based deduplication or automatic reconciliation. |
| Recipient opens later | A successfully submitted share can be retrieved without the sender keeping an offline queue. |
| Sunday dinner received automatically on Tuesday | Entry appears in Sunday's diary with the original timestamp used for meal matching. |
| Sunday dinner suggestion accepted on Tuesday | Entry appears in Sunday's diary, not Tuesday's. Tuesday's totals are unchanged by that historical entry. |
| Sender shares an entry retrospectively | The intended diary date is retained, not replaced by the date of transmission. |
| Recipient reviews suggestions spanning several days | Each accepted suggestion populates its original date and meal independently. |
| Recipient meal names differ | Fall back to original timestamp against recipient meal windows, then to the first meal if necessary. |
| Server unreachable | Sharing is unavailable, local logging still works, and reconnecting does not send an earlier unsubmitted entry. |
| Same submitted delivery is encountered again | No duplicate diary entry or duplicate suggestion, including after a suggestion has been resolved. |

A practical build sequence is: private reachability and profile identification; the existing friend/member selection path; an Inner Circle end-to-end save and correctly dated insertion; multi-person fan-out, overlap handling and trust resolution across all shared circles; then Outer Circle suggestions, delayed acceptance and note-only sharing. Existing UI and local persistence work should be reused throughout.

The milestone succeeds when the shared-logging behaviour works and fills missing diary entries without unnecessary user effort. It does not wait for public deployment, cryptographic identity or a re-key drill, and does not expand into remote diary administration.
