# Chronicles — API Contracts

| Parameter | Value |
|---|---|
| Task | CHR-02-06 |
| Version | 1.0 |
| Status | Approved — baseline design |
| Approval date | 2026-12-17 |
| Approved by | Both developers (joint confirmation in task discussion) |
| Scope | Godot Windows client ↔ Java 21 / Spring Boot backend |

## 1. Purpose

Shared contract for independent development of Godot and Spring Boot. It follows Application Architecture v1.1 (AR-01–AR-12, FE-01–FE-03), UI Structure v1.1 and MVP Requirements & Development Plan v1.1. Game Engine is an independent Java module; it has no external HTTP API. The same client contract applies to local and online backend deployments. No code, database migrations, deployment or provider integration are implied by approval.

Companion documents: `openapi.yaml` (initial REST operations and shared DTOs) and `WEBSOCKET_EVENTS.md` (initial real-time protocol). These documents establish the extensible baseline, not an exhaustive implementation of the entire MVP.

## 2. Approved decisions

| ID | Decision |
|---|---|
| API-01 | REST for requests/commands; WebSocket for real-time server events and group chat. |
| API-02 | JSON UTF-8, camelCase English keys, UUID strings for entity, instance, request and command identifiers, ISO 8601 for system timestamps; game calendar separate. DTOs are distinct from domain/database models. |
| API-03 | Versioned REST groups for health, authentication, campaigns, lobby, characters, state, command processing, saves, rules and media. |
| API-04 | Authoritative backend: structured player intentions, extensible action registry and dynamically created world entities. Every command is validated and, when accepted, processed asynchronously as needed. |
| API-05 | Versioned WebSocket envelopes and extensible event families, not a new event for every individual item, spell or ability. Delivery is filtered per recipient. |
| API-06 | Versioned state, unique command IDs, idempotency, ordered recipient event streams, conflict handling and reconnect/resynchronization. |
| API-07 | Unified machine-readable errors, HTTP status mapping, server-side syntax/semantic/access validation and localized client messages. |
| API-08 | Authentication, campaign membership and character ownership checks; HTTPS/WSS for remote play; restricted secure local sessions without mandatory online login; no exposed provider secrets. |
| API-09 | Server-validated 2D logical tactical map and independent optional scene art. Client renders authorized map/positions/options; engine performs mechanical checks. |
| API-10 | REST OpenAPI, WebSocket specification, versioning, mock fixtures, shared review and incremental contract tests; breaking changes need both developers' approval. |

## 3. API scope and boundaries

REST base path: `/api/v1`. Relative endpoints are the same for local and remote servers. JSON request bodies use `Content-Type: application/json`. HTTP identifiers and paths are case-sensitive; API type codes are uppercase ASCII.

| REST group | Initial purpose |
|---|---|
| /health | Minimal backend readiness |
| /auth/session | Establish/end authenticated session (precise login/credential flow deferred to Security) |
| /campaigns | List/create/read/edit authorized campaigns; join, list members and leave as applicable |
| /campaigns/{campaignId}/lobby | Lobby, membership, readiness, start/resume |
| /campaigns/{campaignId}/characters | Character list, drafts, preview options and validation |
| /campaigns/{campaignId}/state | Recipient-specific state snapshot and stream checkpoint |
| /campaigns/{campaignId}/available-actions | Available action options and pending decisions |
| /campaigns/{campaignId}/commands | Submit gameplay intentions and query their status |
| /campaigns/{campaignId}/saves | Authorized control saves and restore operations |
| /rules | Versioned rules catalog/definitions and supported action registry |
| /media/{mediaId} | Authorized resource metadata and retrieval |

The OpenAPI file specifies the initial implementable subset of these routes. Additional operations within the approved groups are specified together with their module, before frontend/backend integration. No unimplemented route is claimed to exist.

## 4. Gameplay command lifecycle

A command expresses an intention, not an outcome. Client sends campaignId in URL, commandId (UUID), expectedStateVersion (nonnegative monotonic integer), characterId (UUID), type and a structured payload. Server derives the authenticated user from its security context.

1. Check authorization, scope, size and syntactic validity.
2. Check command ID against stored receipt for this authenticated user and campaign. Identical retry returns original status even when state advanced; same ID with a different semantic payload returns COMMAND_ID_REUSED.
3. Check state version and whether the character can act. Persist an accepted receipt and return HTTP 202; simple completed retry can return 200. Accepted is not successful.
4. For free text, AI may suggest a structured action. Revalidate the latest state before applying mechanics; if changed, reject or ask for a new decision rather than blindly execute.
5. The Game Engine validates and resolves actions; backend commits result, changes and command receipt atomically. Publish permitted events only after persistence.
6. Narration and media can arrive later. A generation failure must not repeat committed mechanics. Retry unfinished generation only.

GET /campaigns/{campaignId}/commands/{commandId} is the reconciliation path for uncertain delivery. A completed/rejected command is terminal for mechanics; follow-up narration/media has its own status. Any retry uses the original commandId and same semantic payload; intentionally new action uses new ID.

### 4.1 Stable command families (initial)

| Type | Payload intent |
|---|---|
| PERFORM_ACTION | actionId, optionId when returned by server, targetIds, parameters constrained by the registered definition |
| MOVE | mapId, destination cell (optional path intent) |
| END_TURN | No additional parameters |
| RESPOND_TO_DECISION | decisionId, optionId and optional registered parameters; includes reaction accept/decline |
| REQUEST_ROLL | rollRequestId; engine determines dice, modifiers and result |
| SUBMIT_INTENT | Free text, interpreted by AI and validated |
| DIALOGUE | interlocutorId and text |
| INVENTORY_ACTION | operationId, itemId and typed operation parameters |
| TRADE | operationId, counterpartyId, item references and typed parameters |
| REST | restType (SHORT/LONG); server validates eligibility |
| TRAVEL | destinationId/routeId and registered travel mode |
| LEVEL_UP | progressionOptionId and required selections |

These are proposed wire-level family names concretizing the approved baseline; the exact future subtype parameters are registered during module implementation rather than inventing a separate command type for each spell, item or class feature. All clients must tolerate unknown action definitions without attempting execution; unsupported operations fail with structured errors.

Initial 2024 action identifiers: ATTACK, DASH, DISENGAGE, DODGE, HELP, HIDE, INFLUENCE, MAGIC, READY, SEARCH, STUDY, UTILIZE. The server can offer additional class/feature/spell actions, movement, reactions, bonus actions and free-form decisions. Not every action consumes the same resource; the server determines timing and permitted action economy. No client-supplied HP, damage, roll result, resource deduction, or arbitrary executable code is accepted as authoritative.

The action registry returns actionId, optionId (when a context-bound choice is required), display label, eligibility, timing/target hints, and typed parameter requirements. Full domain schemas for each implemented action are added with the relevant module. A choice presented to a player is still revalidated when submitted.

### 4.2 Example

POST /api/v1/campaigns/11111111-1111-4111-8111-111111111111/commands

```json
{
  "commandId":"22222222-2222-4222-8222-222222222222",
  "expectedStateVersion":42,
  "characterId":"33333333-3333-4333-8333-333333333333",
  "type":"PERFORM_ACTION",
  "payload":{
    "actionId":"ATTACK",
    "targetIds":["44444444-4444-4444-8444-444444444444"],
    "parameters":{"weaponId":"55555555-5555-4555-8555-555555555555"}
  }
}
```

Response 202:

```json
{"commandId":"22222222-2222-4222-8222-222222222222","status":"ACCEPTED"}
```

The actual attack, dice, damage, result and narration are server-generated. Use result events and snapshot/receipt when needed.

## 5. Dynamic world and identifiers — mandatory design principle

Chronicles is an open-ended creative system, not a fixed story or a finite prewritten enemy list. AI DM may invent new creatures, NPCs, objects, artifacts, places, factions, cultures, quests, dialogue, stories and scenes. Existing rule catalogs are reusable foundations, not limits on creative content.

- **Rule library:** versioned D&D 2024 rule/mechanic definitions and licensed content; custom definitions only as permitted by campaign rules.
- **Dynamic definition catalog:** accepted standardized and AI-proposed definitions, scoped and versioned appropriately. Unique creatures, items and other generated content may be added during play; no requirement that all names or narratives exist beforehand.
- **World instances:** permanent UUIDs for individual entities; instances refer to applicable definition/version when relevant and maintain independent state. A sword definition can be shared by two distinct items; two identical creatures have different entity IDs; a returning NPC uses its existing ID.
- AI proposes structured creation/update operations rather than relying on parsing prose alone. It may provide a new definition and a temporary reference, or refer to an existing authorized definition/instance. Backend validates uniqueness, references, scope and rules, generates UUIDs, persists accepted entities and resolves temporary refs. Only confirmed state is published to clients and used for consequential narration.
- Gameplay commands use IDs received from the authorized server projection (e.g. targetId/targetIds, weaponId, itemId, mapId); Godot does not generate authoritative entities or IDs. Client-generated command IDs are correlation/idempotency keys, not entity IDs.
- New objects must remain coherent across future actions, saves, restores and AI memory. AI text cannot create authoritative state or bypass validation.
- Strict D&D: creativity in narrative, appearance and world details within supported D&D 2024 mechanics, without Homebrew rules. Mechanics must be compatible with the campaign's validated rules; exact allowance and validator for newly generated stat blocks in Strict mode are deliberately deferred. Custom D&D may use separately validated Homebrew mechanics and progression, as previously approved.
- The detailed internal AI↔Backend proposal schema, creation validators, database model, deduplication, licensing and rule catalog implementation are separate future tasks. This document does not authorize AI direct database writes or arbitrary code.

## 6. Synchronization and recovery

State version is monotonic for authoritative campaign changes, including restore (restore creates a new version, not a rewind of version numbering). State version is distinct from per-recipient WebSocket stream sequence. Different recipients may legitimately observe different visible subsets; never treat global version gaps as proof of event loss.

Snapshot contains authorized state, stateVersion and a matching stream checkpoint (streamId, sequence), captured consistently. On connection/reconnection, subscribe from that checkpoint. Server replays retained events after it or requests resync. Client ignores duplicate sequences and must resync on a gap or changed stream ID; state snapshots may replace locally cached state. No direct inference of hidden state from missing events. STATE_UPDATED can trigger snapshot refresh; patch optimization is a future extension.

A stale command returns 409 with STATE_VERSION_CONFLICT and current version when disclosable. Client refetches state and lets player confirm if intent changed. Exactly-once transport is not assumed; idempotency is enforced for accepted mechanics. Concurrent state transitions and command receipts must be persisted transactionally.

## 7. Error model

JSON error shape: code (stable machine code), message (safe human fallback), requestId (UUID), optional details (field issues or safe context), optional currentStateVersion. Client localizes using code; no stack traces or private information.

| HTTP | Meaning / example |
|---|---|
| 200 | Success/read or completed retry |
| 201 | Resource created |
| 202 | Command accepted; completion pending |
| 204 | Successful no-content response |
| 400 | INVALID_REQUEST |
| 401 | AUTH_REQUIRED |
| 403 | ACCESS_DENIED |
| 404 | NOT_FOUND (also usable to avoid resource existence disclosure) |
| 409 | STATE_VERSION_CONFLICT, COMMAND_ID_REUSED |
| 422 | ACTION_NOT_ALLOWED, NOT_YOUR_TURN, INVALID_TARGET, INSUFFICIENT_RESOURCE, RULE_VALIDATION_FAILED |
| 429 | RATE_LIMITED |
| 500 | INTERNAL_ERROR |
| 503 | SERVICE_UNAVAILABLE, AI_UNAVAILABLE |

Asynchronous rejection is exposed via command receipt + COMMAND_REJECTED with the same machine-readable error model; initial HTTP 202 does not later become 422.

## 8. Security and local/online modes

Backend authenticates requests, validates campaign membership and per-character control, filters each response and event to its recipient. No full private master model, inaccessible NPC stats, undiscovered objects or AI provider credentials are sent to players. Re-check permissions for media and subscription/replay. No secrets in URLs/logs/repository. Remote HTTPS/WSS required; local backend binds to loopback by default, accepts only authorized local session requests. Specific authentication mechanism, credential/token lifecycle and online account registration are a later security design; preliminary wire credential convention in OpenAPI is not a claim of implemented auth.

## 9. Tactical map and media

Authorized map projection includes mapId, dimensions, coordinate origin/bounds, cells with known passability/cover, visible participants, visible obstacles/objects, legal options, and optional backgroundMediaId. Initial coordinate convention: zero-based integer x/y, x right/y down, width/height positive. Unknown terrain is not disclosed; absent cells are not assumed traversable by client. Exact unit size, terrain/cover enums, movement and visibility algorithms refined with Combat module. Game Engine decides movement, range, line of sight, cover and effects. Visual art is independent, may arrive later, never used as mechanical collision data. Media is delivered via authorized references/URLs; binary assets are not embedded in gameplay JSON.

## 10. Collaboration, versions and verification

Version REST in paths; event version is explicit in event envelope. Nonbreaking additions: new optional fields and new registered action/event types with compatibility handling; never silently change an existing field's meaning. Breaking updates require shared approval/version policy and coordinated client/server changes. Use Mock API, fixtures and contract tests for valid/invalid examples, authentication, consent/visibility, duplicate/stale commands, reconnect and dynamic entities. Unimplemented mocks must be labeled.

## 11. Completion and remaining work

- [x] Architecture and MVP/UI documentation reviewed.
- [x] API-01–API-10 approved jointly by both developers, including extensibility and dynamic world clarification.
- [x] Initial REST, common DTO and real-time protocol documentation prepared.
- [x] Deferred module-specific schemas and internal AI interface explicitly identified.
- [ ] Runtime endpoint/WS implementation and contract tests (later tasks).
- [ ] Repository placement confirmed by developers (not performed by ChatGPT).

Status: **Done — design and agreement of the baseline.** This does not claim completion of the full API implementation or all module-specific DTOs. Exact technical conventions introduced in this baseline (route/method details, envelope keys, command family names, state snapshot fields) can be refined jointly before integration; no approved architecture changed.

Suggested repository location: docs/api/. No application source files or dependencies modified.
