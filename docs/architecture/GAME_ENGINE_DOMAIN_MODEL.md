# Chronicles — Game Engine Domain Model

| Parameter | Value |
|---|---|
| Task | CHR-03-01 |
| Revision | 1.0 |
| Design decisions | DM-01–DM-07 — approved by both developers |
| Implementation status | Initial domain model; repository integration and acceptance pending |
| Date | 2026-12-19 |

## Scope

This task establishes the independent Java 21 domain foundation in the existing `backend/game-engine` module. It does not implement the complete D&D 2024 engine. The baseline follows AR-01–AR-12, the MVP scope, and the dynamic-world principles of API-01–API-10. No technology, existing Maven module, API contract, or gameplay requirement is changed.

### Approved decisions

| ID | Implementation |
|---|---|
| DM-01 | Pure Java 21; the production code uses standard Java only. |
| DM-02 | Functional packages under `dev.chronicles.engine.domain`. |
| DM-03 | Entities are identified by UUID; value types are immutable records. |
| DM-04 | Definition headers have a stable ID and a revision. Instances have independent UUIDs and reference a specific definition revision. |
| DM-05 | Domain snapshots validate basic structural invariants at construction. Collections are defensively copied. No arbitrary mutable setters. |
| DM-06 | Campaign settings pin a ruleset ID and version, distinguish Strict and Custom D&D, and model a custom progression reference. |
| DM-07 | Initial models and real behavior tests; individual mechanics and detailed D&D rule validators follow in their respective tasks. |

## Package and type structure

| Package | Types | Responsibility |
|---|---|---|
| common | DefinitionRef, DomainValidation | Versioned references and common structural checks |
| rules | RuleMode, RuleSetRef | Ruleset selection and version |
| campaign | Campaign, CampaignSettings, GameMode | Campaign scope, configured level cap and ten gameplay modes |
| characters | AbilityScores, HitPoints, CharacterProgression, PlayerCharacter, CreatureDefinition, CreatureInstance | Character snapshots, base attributes, independent creature/NPC instances |
| inventory | ItemDefinition, ItemInstance, Inventory | Versioned item headers, individual items/stacks and immutable lists |
| combat | CombatEncounter, TurnState | Active encounter, resolved initiative order and current turn |
| dice | DiceRoll | Validated raw die faces; no random generation yet |
| magic | SpellDefinition, SpellSlotPool | Versioned spell headers and available/capacity slot counters |
| effects | EffectDefinition, ActiveEffect | Definition headers and applied effect identity/target |
| world | Location, GridPosition, MapCell, TacticalMap | Campaign locations and logical terrain grid |

```mermaid
flowchart TD
    C[Campaign] --> CS[CampaignSettings]
    CS --> R[RuleSetRef]
    PC[PlayerCharacter] --> AS[AbilityScores]
    PC --> HP[HitPoints]
    PC --> P[CharacterProgression]
    PC --> INV[Inventory]
    INV --> I[ItemInstance]
    I --> D[DefinitionRef]
    CR[CreatureInstance] --> HP
    CR --> D
    AE[ActiveEffect] --> D
    CE[CombatEncounter] --> TS[TurnState]
    CE -. participant UUIDs .-> PC
    CE -. participant UUIDs .-> CR
    MAP[TacticalMap] --> POS[GridPosition]
    MAP --> CELL[MapCell]
```

The diagram shows object relationships and references, not SQL tables. Campaign-owned objects carry `campaignId` rather than loading the full world into a single object graph. Rules catalogs and additional entities will be resolved by future application/engine services.

## Reference and state contracts

- Each world entity/instance receives a UUID from authorized backend code. Equal definitions do not imply equal instances. Records represent immutable snapshots; compare UUID (and campaign scope) for entity identity, not record structural equality.
- `DefinitionRef` identifies a particular positive revision of a definition. Item, creature, spell and effect definition headers can be created dynamically. There is no finite list of permitted names or pre-generated enemy instances.
- The definition headers here do not validate licensing, catalog membership, revision immutability across storage or formal stat-block rules. These are future catalog/service responsibilities.
- The internal domain objects are not wire DTOs. Do not deserialize player or AI requests directly into authoritative domain state. Application services must authorize requests, resolve references, run appropriate rule operations, and persist/publish the validated result atomically.
- Failure to construct structurally invalid data is an internal programming/validation error. Future application/API adapters map validation failures to safe typed errors; neither domain exception text nor the entire private model should be exposed to players.
- No database annotations, Spring imports, JSON serialization requirements or client code in this module. The server remains responsible for campaign membership, authoritative state versions, idempotency, visibility, transactions, persistence and secure event delivery.

## Structural invariants

- Non-null object references and nonblank required labels/versions.
- A character's campaign ID and inventory campaign ID must agree. Inventory rejects foreign-campaign items and duplicate item IDs. Item stack quantity is positive.
- Base ability scores and character level are positive, XP is nonnegative. This is an initial character snapshot model, not a character-creation validator. The future character rules enforce edition-specific bounds, temporary score changes, class choices, modifiers and progression.
- HP is represented as positive current maximum, current HP from zero through maximum, and independent nonnegative temporary HP (not limited by maximum). Death, death saves, maximum-HP reduction to zero, overflow and damage/healing effects require dedicated future state/rules.
- Campaign validation checks character scope and configured level cap only. Strict D&D permits a cap from 1 through 20 and excludes a custom progression reference. Custom D&D can represent a cap above 20 only with a versioned progression reference. A reference is NOT proof of validation: application/engine rule services must resolve and validate actual Homebrew progression before any such campaign is playable; this task does not enable levels above 20 at runtime.
- Combat encounters represent an active combat with a nonempty unique order and an in-range turn cursor. Round starts at 1; participant indices start at 0. The combat rules will determine initiative, turn transitions, participant validity and resource consumption.
- Raw dice faces are within the die's range. The model stores already-resolved values, not an authorized roll service. Ruleset-based allowed dice, randomness, modifiers, advantage/disadvantage and animation data are separate.
- Spell slot pool level must be positive; available slots cannot exceed capacity. Slots from distinct sources can have distinct pool IDs. Class/resource limits, cantrips, spell preparation and casting, recharge timing, effects and concentration are not implemented.
- Tactical grid dimensions are positive; x/y start at 0 and cells must lie within the grid. Missing cells are unknown, not guaranteed traversable. No terrain pathfinding, movement distance, line of sight, cover, token occupancy, visibility or media mapping algorithms yet.

## Follow-up work (not part of verified implementation)

- Full D&D 2024 character creation: species, classes/subclasses, backgrounds, skills, proficiencies, feats, multiclassing, resources, lawful content definitions and level progression.
- Dice resolution, action registry, combat, magic, conditions, duration, concentration, rest, equipment/currency/trade, quests, world time, map cover/pathfinding and other runtime mechanics.
- Domain commands/results/events, deterministic random source, validation services and validated dynamic content creation; persistence and transport mapping.
- Full database schema, API projections, AI proposal validation, secret visibility, concurrency and authorized state commits.

## Verification and integration

No existing project source or POM needs to be replaced. The package adds 27 production Java types and two test Java files. The 13 independent checks are implemented in `DomainChecks` and each is exposed through a JUnit test in `DomainModelTest`. The standalone main runs the same checks on a bare JDK.

Preparation environment: the Java 21 compiler compiled the new domain source and `DomainChecks`; all 13 checks passed. Deliberate fault mutations of Strict cap validation, duplicate inventory IDs and the grid boundary each caused an assertion failure. Maven/JUnit were not installed in the preparation environment, and the private repository was not mounted there. A successful test in that environment is not evidence of the Maven reactor or GitHub CI status.

After applying the additive patch in the working branch, run from the repository root:

```powershell
cd backend
.\mvnw.cmd -pl game-engine -am clean test
.\mvnw.cmd clean verify
cd ..
git status --short
git diff --check
```

Expected JUnit result for DomainModelTest: 13 tests, 0 failures, 0 errors. Verify actual output. Any unrelated local Frontend changes must remain uncommitted and must not be included in the task's PR.

Closure requires successful module and reactor verification in the actual repository, review/approval by both developers, and integration according to the agreed Git workflow. No claim of full gameplay or MVP completion is made.
