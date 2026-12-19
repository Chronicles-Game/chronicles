# Chronicles — Character System (increments 1–2)

| Field | Value |
|---|---|
| Task | CHR-03-03 |
| Base source archive | 57573ba7c96f56e0ba7b32eafede82c361744f17 |
| Increment | 2 — versioned catalog and level-one selection preview |
| Task status | In Progress — not complete |
| Branch | feature/chr-03-03-character-system |
| Date | 2026-12-20 |

## Design

CS-D01–CS-D07 form the implementation direction discussed with the developers.
The revised CS-D06 permits controlled mutable **runtime entities**. This is a
narrow amendment of DM-05; previous CHR-03-01 domain records remain immutable
snapshots and their structural invariants are retained. No existing public
domain type is removed or changed. An active player is represented by one
`CharacterState`, identified by the original UUID and campaign UUID. HP,
temporary HP, XP and resource counters change in place; player actions do not
construct a new CharacterState, do not store old HP values, and do not create
snapshots automatically. The application must keep the active state under
exclusive authorized campaign-command execution and coordinate persistence.
Snapshots are explicitly created at read/save boundaries.

`PlayerCharacter` remains the original base snapshot; `CharacterRuntimeSnapshot`
also contains the resource counters. Save/restore this latter type for the
currently supported runtime state. The base-only `snapshot()` projection must
not be used to save resource counters. Old objects are not held by runtime state.
Loading a saved character naturally constructs a new runtime object.

The pure Java 21 game-engine remains independent of Godot, Spring, database and AI.
No POM or existing server endpoint is modified. Neither game DTOs nor client
values are mapped directly into authoritative restore inputs or resource grants.
The application must resolve trusted rule/catalog IDs and revisions, authorize
commands, validate timing, and handle transactions, replay and concurrency.

## Increment 1 — runtime and rule foundations

- `CharacterState`: runtime identity, ownership and XP threshold checks on
  restoration, controlled application of resolved damage, healing, explicit
  temporary HP replacement/retention, XP awards with overflow rejection,
  next-level eligibility, snapshot/restore.
- `ProgressionRules`, `ProgressionStep`, `CustomProgression`: official
  D&D 2024 XP and proficiency table for levels 1–20; exact versioned
  custom threshold/bonus tables with contiguous levels and strictly increasing
  XP requirements; reject missing/mismatched custom definitions and insufficient
  coverage of the campaign cap. Levels above 20 can be represented with such a
  custom table; this is not yet full Homebrew level advancement authorization.
- `AbilityGeneration`: Standard Array permutation, 27-point budget validation,
  six trusted 4d6 keep-highest-three rolls via existing DiceService, and
  assignment matching genuine unadjusted generation rolls. The application must
  associate the rolls with the actual authorized creation session and prevent
  arbitrary retries/replays.
- `Ability`, `CharacterStatistics`, `ProficiencyRank`, `SkillDefinition`,
  `SkillProficiencies`: base ability modifiers, one proficiency rank (including
  half and expertise where granted by rules), test modifiers, base passive
  Perception, data-driven skill definitions with usual or explicitly chosen ability.
- `CharacterResources`, `ResourcePoolSnapshot`: versioned counters, invalid
  spend rejected without mutation, recovery capped without overflow, duplicate
  logical resource identity rejected, restoration of counters by
  `CharacterRuntimeSnapshot`. Grant, charge use and recovery timing are decisions of
  authorized class/feature/rest rule services.
- `ChoiceContext`, `Prerequisite`, `ChoiceOption`, `ChoiceGroup`,
  `ChoiceResolver`: minimum total level, ability minimums and acquired-feature
  AND predicates; listing eligible options, rejecting unavailable/duplicate
  selections, wrong choice counts and unknown choice groups. Choice groups are
  independent within one validated context; dependent sequential choices and
  per-class-level prerequisites need explicit rule operations.

## CS-01–CS-20 progress

| Component | Increment 1 |
|---|---|
| CS-01 Character Creation | Ability generation and choice validation foundations; final creation pipeline pending |
| CS-02 Ability System | Baseline generation and modifier calculations |
| CS-03 Species System | Pending |
| CS-04 Background System | Pending |
| CS-05 Class System | Pending |
| CS-06 Proficiency System | Skill rank and base calculation foundation |
| CS-07 Character Statistics | HP, base check and passive Perception foundation; AC, speed, equipment and effects pending |
| CS-08 Progression System | XP, thresholds, PB, eligibility; actual level-up selections, HP and feature grants pending |
| CS-09 Character Validation | Structural, campaign scope, basic choices, roll and XP checks; full character eligibility pending |
| CS-10 Testing | Core/option checks and JUnit wrappers for this increment |
| CS-11 Subclass System | Pending |
| CS-12 Multiclass System | Pending |
| CS-13 Character Feature System | Feature-reference prerequisites only; feature definitions and grants pending |
| CS-14 Character Resource System | Runtime counters, spend/recover, snapshots; grant/recharge policies pending |
| CS-15 Character Profile | Pending |
| CS-16 Language System | Pending |
| CS-17 Choice & Prerequisite System | Independent choice groups and supported predicates |
| CS-18 Modifier System | Base ability/proficiency calculations only; contextual effects, source stacking and priorities pending |
| CS-19 Custom Rules Integration | Resolved versioned XP/PB tables, dynamic skill/resource/option references; catalog admission and complete Homebrew validation pending |
| CS-20 Character Sheet | Runtime snapshot foundation; full character view/projection pending |

## Increment 1 — original limits

This is a usable engine foundation, not a playable complete D&D character builder.
The ruleset reference itself is not a validated catalog; the application must
resolve the campaign's pinned ruleset and ensure that supplied content is approved.
No implicit formulas are invented for post-20 advancement. The custom table covers
XP/PB only: to enable actual progression above 20, class/feature growth and other
required rules must also be defined and validated.
The runtime restore operation is for an already authorized saved state, not a
method of creating a player at arbitrary level. There is no level-up mutator
until class levels and required selections can be validated. The current level,
maximum HP and base abilities remain fixed during this increment. Skill/choice
data are primitives for the future creation pipeline, not a full official catalog.
No new custom content has been approved or registered merely by constructing
a reference. Full official SRD classes, subclasses, species, backgrounds, languages
and starting equipment must be implemented and tested in subsequent increments.
Combat/death, death saving throws, max-HP effects, spell/feat execution, rest timing,
resistances and concentration remain in their respective tasks. Numeric healing
and damage in this increment must only follow authorized resolved operations.
Attribution and license must accompany release material; no protected commercial
PHB text or assets are included.

## Increment 1 — historical tests and application

The prepared source was compiled with Java 21 using the installed jdk.compiler
module (source/target 21). The independent checks share their implementation
with the JUnit wrappers. Run in the private repository from its root:

```powershell
git status
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_01.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_01.patch"
cd backend
.\mvnw.cmd -pl game-engine -am clean test
.\mvnw.cmd clean verify
cd ..
git diff --check
git status --short
```

Expected game-engine counts: DomainModelTest 13, DiceSystemTest 23,
CharacterCoreTest 9, CharacterOptionsTest 5 (50 total). Verify actual output;
the preparation environment lacks Maven and its wrapper could not download
the Maven distribution. No claim is made about the Maven reactor or CI.
Do not merge or mark CHR-03-03 Done merely on completion of this increment.

## Rules source and attribution

Core rule facts used: Character Creation / Level Advancement, Proficiency,
Damage and Healing, Temporary Hit Points.

This work includes material from the System Reference Document 5.2.1
(“SRD 5.2.1”) by Wizards of the Coast LLC, available at
https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the
Creative Commons Attribution 4.0 International License, available at
https://creativecommons.org/licenses/by/4.0/legalcode.


## Increment 2 — character definitions and selection preview

This increment adds a typed, immutable, versioned character catalog, using the
existing DefinitionRef and RuleSetRef rather than a new persistence model.
It does not change CharacterState or its in-place HP, XP and resource operations.
No playable CharacterState is created by the preview.

### Strict D&D and Custom D&D

| Concern | Strict D&D | Custom D&D |
|---|---|---|
| Available character definitions | Built-in SRD 5.2.1 selection metadata only | Baseline plus resolved, approved campaign definitions |
| Identity and revision | Stable UUID and exact revision | Custom UUID and exact revision |
| Background ability increases | Two different abilities (+2,+1) or three (+1,+1,+1), from the three allowed abilities, cap 20 | Explicit allowed abilities, patterns and starting-score cap in a custom background |
| Class and subclass | SRD class metadata, subclass eligible at class level 3 | Defined hit die, class cap, subclass unlock level, skill options and multiclass ability requirements |
| Species | SRD base size and speed | Explicit custom size options and base speed |
| Skills and languages | Built-in definitions | Additional versioned definitions |
| Total level and XP/PB | Existing approved Strict cap (at most 20) and SRD progression | Existing explicit custom XP/PB table when configured; no implicit extrapolation over 20 |

The catalog admits typed data, not executable code or arbitrary expressions.
A custom definition may represent a variant of an official class, background
or species using a new identity. It cannot replace any built-in UUID in this
increment, even with a higher revision. This is an additive catalog policy;
a separate reviewed override/migration policy is needed if replacement of
existing definitions is required. The engine distinguishes SRD and campaign
content by resolved identity, not by names. Catalog definitions (including
nested maps and sets) are immutable.

`ApprovedCharacterContent` is a trusted input boundary, not an authorization
token. The application must verify developer/DM/player permissions as applicable,
persist approved content, associate one immutable approved set with the pinned
ruleset version and campaign ID, and never deserialize a client or AI-supplied
bundle as trusted content. `CharacterCatalog.resolve` rejects any custom bundle in
Strict mode, mismatched campaign ID or complete RuleSetRef, duplicate logical IDs
(including different revisions), unknown references, wrong referenced types,
wrong feature categories and invalid subclass schedules. It does not authenticate
caller identity or persist catalogs; those responsibilities remain in the server.

Strict and Custom use the same creation code. Custom content uses only currently
supported data fields; feature names alone cannot introduce new executable
mechanics. The starting-score generation algorithms and origin language
selection count are unchanged in both modes. Future changes to those policies
need explicit supported rule types; no arbitrary user code is executed.

### Catalog coverage

- 12 classes, 12 SRD subclasses, 9 species, 4 backgrounds, 18 skills, 19 languages.
- Classes: hit die size, class cap, subclass unlock, initial saving-throw
  proficiencies, count and eligible initial class skill choices, ability-score
  predicates for multiclassing (OR alternatives with AND within each), references
  to named first-level class features only.
- Subclasses: correct parent class and unlocking by class level, not total
  character level. Typed feature schedules can be expressed and structurally
  validated, but built-in subclass feature schedules are not yet populated.
- Species: base size options, base walking speed in feet and named trait
  references. Trait references include later-level traits and are NOT acquired
  or executable effects. Creature types, lineage/ancestry choices, special
  senses and trait effects are not executed by this increment.
- Backgrounds: allowed ability increases, fixed skills, origin feat references.
  Tool and equipment selections, equipment lists and actual feat behavior
  remain pending.
- Languages: Common plus two distinct selectable standard languages at
  character creation. Rare/secret languages require a later authorized
  feature or class grant. Custom standard languages may be explicit options.
- Features: identity, name and category (class feature, subclass feature,
  species trait or origin feat), plus declared references/schedules where
  applicable. No effect is executed from a name. Full feature definitions,
  choices, prerequisites and activation mechanics remain separate work.

### CharacterCreation.preview

`Draft` contains player choices, never arbitrary definitions: class, optional
subclass, species/size, background, score-generation method and assigned scores,
explicit background increases, class skill selections and two origin languages.
The preview verifies catalog scope, exact IDs/revisions/types, subclass unlock,
size, score-generation evidence using the existing AbilityGeneration, background
ability policy, class skill count and permitted options, distinct skill choices
and languages, and the resolved campaign progression. A custom class may
require a subclass at level 1. It returns final background-adjusted abilities,
**base** starting HP, proficiency bonus, base species speed, initial class
saving-throw proficiencies, background/class skills, origin languages and
declared feature references. A class skill choice cannot repeat a fixed
background proficiency. Source-specific duplicate-grant replacement and
additional species/feature skills are still pending.

The result is deliberately a preview, not a finalized character sheet.
For example a Human's additional skill and origin feat, an Elf's lineage,
a Dwarf's Toughness HP increase, Rogue Expertise, Alert initiative, class
spells and item/armor calculations are not applied to these base numbers.
No preview is converted into CharacterState or persisted as a playable
character. This prevents a partially implemented origin or class from being
silently accepted as a fully validated Strict D&D hero.

### Remaining work

CS-03/04/05/11/13/16/19 now have catalog data and validation foundations.
CS-01 has a level-one selection preview, not complete creation. CS-06/07 have
initial skill/saving-throw and base statistics projections. CS-12 has the
class-level/ability eligibility primitives, not full multiclassing. CS-08
still requires controlled level-up, HP/hit-dice adjustments, class level
tracking and grants, including explicit validated class progression above 20.
CS-15 profile, CS-18 contextual modifier stacking and CS-20 complete sheet
remain pending. The existing CHR-03-03 task remains In Progress.

### Increment 2 verification and application

Apply only after increment 1 is committed on feature/chr-03-03-character-system.
New independent checks share their code with JUnit wrappers.
Expected game-engine total: 62 tests (50 existing + CharacterCatalogTest 6 +
CharacterCreationTest 6). The independent 62 checks can be compiled/run with
Java 21 without external dependencies; Maven/JUnit and the full backend reactor
must still be run in the private repository. No POM/dependency changes.

From repository root (PowerShell):
```powershell
git status
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_02.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_02.patch"
git diff --check
cd backend
.\mvnw.cmd -pl game-engine -am clean test
.\mvnw.cmd clean verify
cd ..
git status --short
```

Do not merge or mark CHR-03-03 Done based only on this increment.
See Rules source and attribution above. This catalog uses SRD 5.2.1
Character Classes, Character Origins, Character Creation and Multiclassing.
