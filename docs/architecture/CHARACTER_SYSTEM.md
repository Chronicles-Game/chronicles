# Chronicles — Character System (increment 1)

| Field | Value |
|---|---|
| Task | CHR-03-03 |
| Base source archive | 57573ba7c96f56e0ba7b32eafede82c361744f17 |
| Increment | 1 — runtime and rule foundations |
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

## Implemented and verified in this increment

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

## Deliberate limits and next increment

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

## Tests and application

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
