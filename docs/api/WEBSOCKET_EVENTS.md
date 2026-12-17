# Chronicles — WebSocket events

Version: 1.0 | CHR-02-06 | Approved baseline, 2026-12-17

## 1. Transport

Initial endpoint convention: /api/v1/ws (WSS remotely; authorized local session for loopback). JSON UTF-8 messages; server pushes recipient-filtered events; client subscribes/resumes and sends group chat. Gameplay commands use REST, not duplicate execution paths. Specific authentication handshake and session token transport are refined with Security; do not put credentials in URLs. No direct external AI or database connection.

## 2. Subscription and consistency

1. Client obtains GET /api/v1/campaigns/{campaignId}/state (authorized view) with stateVersion and streamCheckpoint {streamId, sequence}.
2. After authorized WS connection, send:
```json
{"protocolVersion":1,"type":"SUBSCRIBE","campaignId":"11111111-1111-4111-8111-111111111111","streamId":"66666666-6666-4666-8666-666666666666","afterSequence":10}
```
3. Server verifies access and replays retained permitted events with sequence > 10, then delivers subsequent events in that same recipient stream. Snapshot and checkpoint must represent the same cut in the stream. If unavailable, expired, or permissions changed, send RESYNC_REQUIRED and obtain a fresh snapshot/checkpoint. On reconnect, resume last processed sequence or refetch snapshot. No requirement for infinite retention.
4. Stream sequence increments per recipient/campaign stream (not global hidden domain event count). Ignore duplicates. Gap, mismatched streamId, invalid version, or incompatible state requires resync. State version tracks authoritative campaign state independently; may skip for an individual recipient.
5. Check access for every event, replay and media reference. Avoid disclosing hidden domain details; if membership revoked, terminate authorized subscription.

Client message types: SUBSCRIBE, UNSUBSCRIBE (campaignId), SEND_CHAT (campaignId, clientMessageId UUID, text). Chat confirmation via CHAT_MESSAGE referencing clientMessageId; backend deduplicates same client message ID. Transport heartbeat and timeout values are implementation details. RESYNC_REQUIRED and SUBSCRIPTION_REJECTED are control messages, not sequenced game events.

Control response example:
```json
{"protocolVersion":1,"type":"RESYNC_REQUIRED","campaignId":"11111111-1111-4111-8111-111111111111","reason":"STREAM_EXPIRED"}
```

## 3. Common envelope

Every sequenced event:
```json
{
  "protocolVersion": 1,
  "eventId":"77777777-7777-4777-8777-777777777777",
  "type":"STATE_UPDATED",
  "campaignId":"11111111-1111-4111-8111-111111111111",
  "streamId":"66666666-6666-4666-8666-666666666666",
  "sequence":11,
  "stateVersion":43,
  "occurredAt":"2026-12-17T17:00:00Z",
  "commandId":"22222222-2222-4222-8222-222222222222",
  "payload":{"reason":"COMMAND_APPLIED"}
}
```

| Field | Type | Meaning |
|---|---|---|
| protocolVersion | positive integer | Envelope protocol, v1 |
| eventId | UUID | Unique event ID |
| type | uppercase string | Registered event type |
| campaignId | UUID | Campaign |
| streamId | UUID | Recipient stream |
| sequence | integer >= 1 | Monotonic within stream |
| stateVersion | integer >= 0 | Version associated with event |
| occurredAt | ISO 8601 timestamp | System time, not game calendar |
| commandId | UUID, optional | Correlation to originating command |
| payload | object | Type-specific authorized data |

All fields except commandId required. A previously undocumented optional field may be ignored. Unknown event types must not be executed as client code. Client may advance an otherwise valid stream cursor, invalidate cached state and fetch fresh snapshot when interpretation is necessary. Unsupported protocol versions require coordinated upgrade/resync.

## 4. Initial event registry

Names and payload keys below define the minimum common baseline; detailed game projections and domain extension schemas are refined with the corresponding module. Event IDs are not entity IDs. UUID references are strings. Unknown action/ability/content IDs are handled through supported catalogs, not hard-coded per spell/item.

| Type | Minimal payload | Client behavior |
|---|---|---|
| PLAYER_JOINED | playerId, displayName | Update lobby/presence |
| PLAYER_LEFT | playerId | Update presence |
| LOBBY_UPDATED | lobbyVersion | Reload authorized lobby |
| SESSION_STARTED | sessionId | Open restored/new adventure |
| SESSION_ENDED | sessionId, reason | Return to campaign flow |
| COMMAND_COMPLETED | commandId, resultStateVersion | Update receipt; no repeated local damage |
| COMMAND_REJECTED | commandId, error (REST Error model) | Show appropriate feedback |
| STATE_UPDATED | reason | Refresh authoritative snapshot if newer |
| COMBAT_STARTED | encounterId | Switch combat view |
| TURN_CHANGED | encounterId, round, activeParticipantId (if visible) | Update turn display |
| COMBAT_ENDED | encounterId | Return to adventure |
| DICE_ROLLED | rollId, dice, total, purpose (only if permitted) | Animate server-confirmed roll |
| SPELL_CAST | spellId, casterId, visibleTargetIds | Display confirmed consequence/effects |
| DAMAGE_APPLIED | targetId, visibleDamage (optional) | Animate only visible result; state remains authoritative |
| DECISION_REQUIRED | decisionId, characterId, options (registered option IDs and labels) | Prompt authorized player; respond via REST command |
| NARRATION_RECEIVED | narrationId, text | Append permitted story text; may arrive after mechanics |
| MEDIA_READY | mediaId, mediaType, relatedId (optional) | Retrieve media with authorization |
| MEDIA_FAILED | mediaId (if assigned), errorCode | Fallback; no duplicate mechanic |
| SAVE_COMPLETED | saveId, stateVersion | Show completion |
| CHAT_MESSAGE | messageId, senderId, text, clientMessageId (optional) | Group chat distinct from character actions |

Private recipients receive only applicable event projections. Do not emit hidden damage, hidden dice, undiscovered actor IDs, secret messages or GM-only state to unauthorized clients. All optional details stay omitted when unauthorized. For a newly created or changed world entity, STATE_UPDATED and fresh snapshot are sufficient for baseline; additional entity deltas can be versioned later. Notification is not a privileged live database dump.

Example relationship: two dynamic creatures are accepted and persisted -> STATE_UPDATED -> authorized snapshot includes their separate UUIDs -> UI selects one -> sends REST command. COMMAND_COMPLETED confirms the resolved command. Narration and visuals arrive independently. The primary source of truth is the server snapshot and confirmed receipt, not the animation.

## 5. Minimum verification scenarios

- Repeated delivery: duplicate sequence ignored; duplicate command ID never applies damage twice.
- Drop connection after HTTP 202; retrieve receipt and resume/fetch state.
- Replay unavailable: RESYNC_REQUIRED, replace cache with fresh authorized snapshot.
- Simultaneous actions: stale state version handled without conflicting commits.
- Separate clients see different valid projections; no secret information over events/replay/media.
- Dynamic creature defined at runtime appears through snapshot with valid instance IDs without client release.
- AI narration failure after successful mechanics: retry narration only.
- Unknown optional fields or new event types do not crash the client; incompatible envelope version triggers controlled resync/update.

Runtime implementation and tests are future work. See API_CONTRACTS.md and openapi.yaml.
