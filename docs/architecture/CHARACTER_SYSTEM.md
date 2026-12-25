# Chronicles — Character System (increments 1–14)

| Field | Value |
|---|---|
| Task | CHR-03-03 |
| Base source archive | 57573ba7c96f56e0ba7b32eafede82c361744f17 |
| Increment | 14 — foundation acceptance and integration verification |
| Increment 14 base | e0b8e09 (increment 13) |
| Increment 13 base | 8e86f64 (increment 12) |
| Increment 12 base | 800dcee (increment 11) |
| Increment 11 base | 884826b (increment 10) |
| Increment 10 base | 12117a9 (increment 9) |
| Increment 7 base | c1a2c80 (increment 6 and HP adjustment) |
| Increment 6 base | 6d94dc0 (increment 5) |
| Increment 5 base | 8eb9015 (increment 4) |
| Increment 4 base | Increment 3 applied in feature branch |
| Increment 3 base | fdc70dd (increment 2) |
| Task status | Foundation acceptance pending final Maven/CI verification, developer review and merge |
| Branch | feature/chr-03-03-character-system |
| Date | 2026-12-22 |

## Design

CS-D01–CS-D07 form the implementation direction discussed with the developers.
The revised CS-D06 permits controlled mutable **runtime entities**. This is a
narrow amendment of DM-05; previous CHR-03-01 domain records remain immutable
snapshots and their structural invariants are retained. Increment 6 extends
campaign settings and the runtime snapshot while retaining the legacy Java
constructors. An active player is represented by one
`CharacterState`, identified by the original UUID and campaign UUID. HP,
temporary HP, XP and resource counters change in place; player actions do not
construct a new CharacterState, do not store old HP values, and do not create
snapshots automatically. The application must keep the active state under
exclusive authorized campaign-command execution and coordinate persistence.
Snapshots are explicitly created at read/save boundaries.

`PlayerCharacter` remains the original base snapshot; `CharacterRuntimeSnapshot`
also contains resource counters, optional class allocation (increment 6), and
resolved feature acquisitions (increment 7). Save/restore this latter type for the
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

## CS-01–CS-20 acceptance matrix (increment 14)

This is the current matrix; the increment sections below retain historical
scope and verification records. "Foundation" means a verified, reusable engine
contract with the unresolved behavior explicitly identified. It does not mean
that the entire D&D mechanic, Godot screen or server workflow is complete.

| Component | Current engine foundation and evidence | Deferred or explicitly limited |
|---|---|---|
| CS-01 Character Creation | Validated preview and fail-closed assembly; end-to-end approved custom creation (`CharacterCreationPipelineTest`, `CharacterSystemAcceptanceTest`) | Official finalization awaits origin feats/traits, inventory/currency, spell and unresolved class choices; no playable official build claimed |
| CS-02 Ability System | Standard Array, 27-point buy, trusted rolled assignment, origin boosts, modifiers, supported ASI (`CharacterCoreTest`, `CharacterCreationTest`, `CharacterGrantTest`) | Session authorization/replay protection and feature-specific effects; other selection rules only when validated |
| CS-03 Species System | Versioned species/size, lineage selection, speed, declared trait references, origin persistence (`CharacterCatalogTest`, `CharacterExpansionTest`, `CharacterCreationPipelineTest`) | Complete species/lineage effects and actions |
| CS-04 Background System | Versioned backgrounds, permitted ability increases, skills, training, language and declared origin feat references (`CharacterCreationTest`, `CharacterProficiencyTest`) | Origin feat acquisition and starting equipment/currency |
| CS-05 Class System | Catalog of twelve base classes, numeric progression/casting capacity, feature milestones and supported grants (`CharacterCapacityTest`, `CharacterGrantTest`) | Full class actions, feature-specific selections, recharge and recovery rules |
| CS-06 Proficiency System | Source-aware grants, skill/save/weapon/armor/tool/language training, Expertise and multiclass training profiles (`CharacterProficiencyTest`) | Context-sensitive feature effects and the execution of check/combat services |
| CS-07 Character Statistics | HP, base ability/check/save modifiers, passive Perception, walking speed, contextual modifier projection (`CharacterCoreTest`, `CharacterSheetTest`, `ModifierSystemTest`) | Combat AC/Initiative, equipment, full passive checks and effect-aware derived statistics |
| CS-08 Progression System | XP, level caps, PB, level-up plans, supported numeric/grant commits, proportional HP and pool resizing (`CharacterProgressionTest`, `CharacterRuntimeAdvancementTest`, `CharacterGrantTest`) | Unsupported feature/spell choices and pool reductions remain blocked; no general automatic advancement |
| CS-09 Character Validation | Mode, catalog scope/revision, origin, prerequisites, supported choices and snapshot structural checks (`CharacterCatalogTest`, `CharacterGrantTest`, `CharacterSystemAcceptanceTest`) | Trusted restore is not a public validation boundary or replay of all historic choices; full official eligibility awaits owning systems |
| CS-10 Testing | Unit checks and JUnit wrappers, cross-component lifecycle, 48 official class/profile/mode readiness scenarios (`CharacterSystemAcceptanceTest`) | Final Windows Maven/CI, server/frontend integration, multiplayer and persistence tests |
| CS-11 Subclass System | Parent/unlock validation, class-specific feature milestones, numeric capacity and supported acquisition (`CharacterExpansionTest`, `CharacterCapacityTest`, `CharacterGrantTest`) | Remaining subclass features/actions and spell/feat choices |
| CS-12 Multiclass System | Class allocation, entry prerequisites, distinct starting/entry training, shared and pact slot capacity, supported multiclass commits (`ClassAdvancementTest`, `CharacterProficiencyTest`, `CharacterCapacityTest`) | Entry/advancement blocked if any mandatory grant or spell choice is unsupported |
| CS-13 Character Feature System | Versioned feature declarations, supported acquisition and explicit selections, acquisition provenance (`CharacterGrantTest`) | Feats beyond supported ASI, origin features, execution of acquired abilities/reactions/spells |
| CS-14 Character Resource System | Versioned balances, spend/recover, managed capacities, distinct slots/Hit Dice, explicit custom initial balances (`CharacterRuntimeAdvancementTest`, `CharacterCreationPipelineTest`) | Authorized use, rest/recharge timing, special adjustments and resource retirement |
| CS-15 Character Profile | Immutable profile, name components, biography/appearance/portrait reference, updates without mechanics (`CharacterProfileTest`); independent cosmetic species-name generation (`NameGeneratorTest`) | Media ownership, storage and audience authorization; no gameplay effect from profile text |
| CS-16 Language System | Standard and approved custom definitions, origin selections/Common and source-aware language ledger (`CharacterCreationTest`, `CharacterProficiencyTest`) | Narrative understanding and language-dependent actions |
| CS-17 Choice & Prerequisite System | Versioned choices, supported level/ability/feature predicates, grant/training selection validation (`CharacterOptionsTest`, `CharacterGrantTest`, `CharacterProficiencyTest`) | Arbitrary dependent/sequential choices and unsupported predicates, not silently accepted |
| CS-18 Modifier System | Immutable trusted bundles, scope, conditions, source precedence/stacking, numeric operations and D20 roll descriptors (`ModifierSystemTest`, `CharacterSheetTest`) | Actual effect lifecycle/application, equipment and ability-specific rules |
| CS-19 Custom Rules Integration | Scoped approved catalog, exact revisions, dynamic definitions, custom XP/PB and independent rank caps including above built-in limits (`CharacterCatalogTest`, `CharacterProgressionTest`, `CharacterCapacityTest`) | Authoring, review/approval workflow, complete custom mechanics and persistence |
| CS-20 Character Sheet | Immutable on-demand internal projection plus reduced summary with current HP/XP/resources/skills/profile (`CharacterSheetTest`, `CharacterSystemAcceptanceTest`) | Client DTOs, visibility enforcement, Godot UI, full AC/initiative/spells/equipment presentation |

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

## Increment 3 — original character reference catalog and advancement planning

The previous increment descriptions and verification counts are historical.
The implementation now supports two explicitly resolved official content
profiles, independently of Strict/Custom rules:

- `SRD_5_2_1`: preserves the original catalog and IDs.
- `PHB_2024`: includes the SRD catalog plus additional 2024 reference metadata:
  12 classes, 48 subclasses (four per class), 10 species, 16 backgrounds,
  18 skills and 19 languages (including rare languages). No rulebook prose or
  artwork is bundled. Named feature references are not implementations.
- Strict mode accepts only the selected official catalog. Custom mode may
  extend either profile with a trusted, campaign-scoped approved bundle.
  Neither profile permits replacement of reserved official definition IDs.
  Custom class levels and progression still require explicitly validated rules.
  Official source and exact definition revision are kept distinct from custom
  content.

```java
CharacterCatalog catalog = CharacterCatalog.resolve(
    campaign, CharacterCatalog.OfficialProfile.PHB_2024, Optional.empty());
```

The original two-argument resolver defaults to SRD for compatibility.
New full-content campaigns must explicitly resolve the PHB profile. The
authoritative application/save layer must persist or otherwise pin that trusted
profile for the campaign and rules revision; profile selection is not a
player command or independently persisted field in this increment.

### Lineages and creation preview

The catalog contains 24 ancestry/lineage choices: 10 Dragonborn, 3 Elf,
2 Gnome, 6 Goliath and 3 Tiefling. The draft validates selection against the
chosen species (including custom species/lineages), rejects missing or
irrelevant options and validates spellcasting ability choices where applicable.
Wood Elf base speed is 35 feet; custom lineages may specify their own base
speed. The preview retains the selection and declared lineage feature IDs.
Actual spells, physical ancestry effects, resistances, senses and other
feature mechanics are not applied. Aasimar and other species metadata
likewise does not replace full species feature execution.

### Class allocation and advancement

`ClassLevels` represents the class allocation, not a history of character
states: each class occurs once, with its current level and selected subclass.
Initial class is preserved by entry order. Validation checks that the sum
matches the trusted character level, class caps and subclass requirements.

`ClassAdvancement.plan` checks trusted campaign ownership, current allocation,
XP for the next total level, maximum level, current/new class multiclass
ability prerequisites on entering a new class, exact definition references,
and subclass selection at the target class level. It returns the proposed
allocation, total-level proficiency bonus, target class hit-die size,
fixed base HP increase (minimum 1, including Constitution modifier), and
declared feature refs at the new target class level. For a new class in a
multiclass character the HP increases using the later-level value, not the
first-character-level maximum. The existing entity or snapshot is not changed.
For example, Warlock 2 / Wizard 1 unlocks the Warlock subclass only at
Warlock 3 / Wizard 1, total level 4. Custom advancement above 20 requires
both a matching custom progression table and a class definition supporting
the requested class level.

The existing catalog only contains partial declared feature schedules
(primarily level-one class metadata; additional custom schedules are supported).
These refs are **not** a complete list of earned abilities, nor authorized
grants. They must not be interpreted as executable features.

### Remaining integration and rules work

The 12/48/10/16/18/19 reference catalog is not a completed PHB rules engine.
Full feature schedules, talents/feats and their prerequisites, spell and
equipment grants, proficiency/expertise choices, HP modifiers, hit dice,
multiclass spell slots and actual class/subclass/species feature execution
remain to be implemented. Creation remains an explicitly partial preview.
Advancement remains an explicitly partial plan; the final validated commit
must update the same mutable CharacterState atomically (including HP and
maximum HP, allocation and granted abilities) rather than construct a new
CharacterState per action. Do not apply a partial plan to a live character.
Authorization, profile pinning and save/restore integration remain application
responsibilities. No new dependencies or server/API changes in this increment.

### Sources for 2024 reference metadata

- SRD 5.2.1: see rules source and attribution above.
- https://www.dndbeyond.com/posts/1810-updates-in-the-players-handbook-2024
- https://www.dndbeyond.com/posts/1783-the-10-species-in-the-2024-players-handbook
- https://www.dndbeyond.com/posts/1785-the-backgrounds-and-origin-feats-in-the-2024
- Background metadata cross-checks:
  https://arcaneeye.com/mechanic-overview/backgrounds-in-the-2024-players-handbook-a-comprehensive-guide/
  and https://dungeonmister.com/guides/backgrounds-in-dnd-2024/

### Increment 3 verification and application

Expected game-engine total: 72 JUnit tests (62 previous + 6 catalog/lineage
checks + 4 advancement checks). Independent checks share their implementation
with the JUnit test wrappers.

From repository root (PowerShell):
```powershell
git status
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_03.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_03.patch"
git diff --check
cd backend
.\mvnw.cmd -pl game-engine -am clean test
.\mvnw.cmd clean verify
cd ..
git status --short
```

Do not merge or mark CHR-03-03 Done based only on this increment.

## Increment 4 — class and subclass feature milestones

The descriptions of earlier increments are historical. All 12 official classes
now have named base-class feature milestones through level 20, including
levels that introduce or upgrade features. All 48 official subclass schedules
(12 SRD and 36 additional PHB reference entries) contain named milestones
at their corresponding class levels. These are independently represented
identity/level metadata, not copied descriptions or implementations of effects.
An empty milestone set means no new named feature heading, **not** no
progression (spell slots, resource capacity and existing effects may change).

`OfficialFeatureSchedules` registers names and class/subclass levels once in
the built-in catalogs. A feature repeated at later levels retains its owning
class-specific identity. For instance, a Fighter's Action Surge reappears at
17, and Indomitable at 9, 13 and 17; these references denote an upgrade, not a
second stackable feature. Existing first-level feature IDs and all class and
subclass IDs are preserved. These additions complete previously partial
metadata in the development branch; no save format migration is provided.

`ClassAdvancement.plan` now returns named class/subclass feature references
for the exact target class level. It also returns `featureChoices()` keyed by
the feature ID, with explicit `FeatureSelection` values for feat milestones:
- `ELIGIBLE_FEAT`: e.g. the usual Ability Score Improvement milestones and
  the extra Fighter and Rogue milestones. The allowed options still need to
  be resolved against a feat catalog and prerequisites.
- `EPIC_BOON_OR_ELIGIBLE_FEAT`: the official level-19 feat milestone.
- `UNSPECIFIED`: no feat-selection marker declared; other choices or
  prerequisites may still exist. This is not a claim that a feature needs
  no choices.

The ordinary official ASI levels are 4, 8, 12 and 16, with extra ASI
milestones for Fighter 6 and 14, Rogue 10. The feat selection mapping is
declarative; the plan neither picks a feat for the player nor modifies their
ability scores. In Custom D&D, approved definitions can declare the same
markers at their own levels. Matching an official label does not grant
its behavior. Custom content still obeys its validated class/subclass
schedules, campaign rules revision, cap, and custom progression table.

Example: Warlock 2 / Wizard 1 advancing Warlock to 3 selects Archfey Patron
and resolves the two named subclass milestones at that class level; the
Wizard's level does not change. At Warlock 6 another named milestone becomes
available. It is not an automatic spell grant or use of a spell.

**Not implemented yet:** per-level spell-slot/prepared-spell/ability-use
tables, numeric resource upgrades, executable class and subclass effects,
specified alternatives inside features (e.g. invocation or maneuver choices),
feat prerequisites and effects, actual grant resolution, and atomic runtime
level-up. The separate later Magic, Combat, Inventory and other systems
will implement the relevant executable mechanics. Stage 4 must not be used
as a finished character-creation or advancement service. `CharacterState`
continues to mutate HP and resource counters in place; no new runtime
character or historical HP list is introduced. No changes to dependencies,
Maven modules, or application endpoints.

### Sources and verification

Base-class and SRD subclass milestone data: SRD 5.2.1, class tables and
subclass feature headings, pp. 28–82 (see attribution above).
Additional PHB reference milestones were cross-checked against the 2024
subclass reference headings in the Roll20 compendium:
https://roll20.net/compendium/dnd5e (Player's Handbook 2024 profile).
Only names and associated levels are represented, not descriptive rule text.
Review licensing before any public distribution of non-SRD metadata.

Expected game-engine test count: 78 (72 previous + 6 progression checks).
The checks cover official subclass milestone coverage, capstones, selected
actual named feature sets, multi-class progression, repeated feature
identities, and explicit rather than name-based custom feat selection.

From repository root (PowerShell), after increment 3:
```powershell
git status
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_04.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_04.patch"
git diff --check
cd backend
.\mvnw.cmd -pl game-engine -am clean test
.\mvnw.cmd clean verify
cd ..
git status --short
```

CHR-03-03 stays In Progress.

## Increment 5 — numeric character capacity

Previous increment descriptions are historical. All 12 base classes have a
consecutive immutable numeric table for levels 1–20. This is a projection of
**base capacities**, not the amount currently available or a complete list of
executable effects. The two PHB subclass Spellcasting tables (Eldritch Knight
and Arcane Trickster) cover class levels 3–20. Other subclass feature-specific
numeric effects remain separate work.

### ClassNumericProgression

A class definition can carry a numeric table, covering every level from 1
through its own maximum. A subclass may declare an additional table covering
every level from subclass unlock through parent cap. Missing custom class
tables are accepted by previous metadata-only contracts but rejected by the
numeric projection (absence is not equivalent to no resources or spellcasting).
A subclass without a declared numeric table contributes no numeric override.
Oversized or incomplete tables, negative capacities, duplicate metric keys,
and overlapping class and subclass casting tables are rejected. Each metric
key is scoped to the owning class/subclass definition; matching an official
display label does not imply a rule. Modifier-dependent use counts support the
explicit rule max(1, ability modifier); no arbitrary scripts.

| Class | Projected numeric values |
|---|---|
| Barbarian | rage uses and damage bonus, weapon mastery choices, base Attack-action count |
| Bard | inspiration die, uses from Charisma, cantrips, prepared spells, spell slots |
| Cleric | Channel Divinity, cantrips, prepared spells, spell slots |
| Druid | Wild Shape uses, cantrips, prepared spells, spell slots |
| Fighter | Second Wind, Action Surge, Indomitable, weapon mastery, base Attack-action count |
| Monk | Focus Points, Martial Arts die, unarmored movement bonus, base Attack-action count |
| Paladin | Lay on Hands, Channel Divinity, Weapon Mastery, base Attack-action count, prepared spells, slots |
| Ranger | Favored Enemy, Weapon Mastery, base Attack-action count, prepared spells, slots |
| Rogue | Sneak Attack dice count and sides, Weapon Mastery |
| Sorcerer | Sorcery Points, Metamagic choices, Innate Sorcery uses, cantrips, prepared spells, slots |
| Warlock | invocation count, cantrips, prepared spells, Mystic Arcanum choice count, Pact Magic quantity and rank |
| Wizard | cantrips, prepared spells, slots, baseline spellbook spells from class advancement |

Metrics are declared base numbers; weapon mastery and feature choice lists,
actual spells and spellbook content, conditions for attack count/speed,
subclass resources, additional spell grants, feat effects, resource recovery
and live character mutations are not implemented here. A number such as
Attack-action count does not authorize an extra attack from multiple
classes. The future Combat System must implement the non-stacking and
activation rules. The Wizard's spellbook count is a baseline from class
level, not a maximum or evidence that the current book contains those spells.

### CharacterCapacity.project

Pure Java projection from an already validated or planned class allocation:

```java
CharacterCapacity.Result capacity = CharacterCapacity.project(
        campaign, catalog, plan.nextLevels(), character.abilities());
```

The caller supplies authoritative campaign/catalog/character ability data;
the projection verifies catalog scope, the campaign cap and class/subclass
level allocations. Use the existing ClassAdvancement plan for XP and level
authorization; projection alone is not authorization to change the state.
The result retains per-class metrics and subclass metrics separately, not
an indiscriminately accumulated resource map.

Each spellcasting source has an independent spellcasting ability, base
cantrip/prepared spell counts and highest class slot rank. This must not
be replaced by the highest slot rank of the multiclass character. For
ordinary Spellcasting from one source, its own slot table is used. From
two or more sources, contributions are added: official full-caster levels,
half-caster levels rounded up, and third-caster levels rounded down.
The shared slot table is resolved for that effective level. Pact Magic is
separate and contributes zero ordinary levels. Pact slots are retained
by class ID. The projection cannot authorize a spell merely because a
higher rank of slot is present. Actual prepared-spell choices, sources,
upcasting, use of pact slots for eligible spells and recovery come later.

For example, Ranger 3 / Sorcerer 3 has effective caster level 5 and shared
slots 4/3/2 of ranks 1/2/3 respectively. The Ranger's own class table
still permits only level-1 spells, and the Sorcerer's class table permits
up to level 2. Warlock 3 / Wizard 2 has three ordinary rank-1 slots and two
separate rank-2 pact slots. These are capacities, not currently unspent slots.

### Custom D&D

An approved custom class/subclass is able to define explicit fixed and
modifier-based metrics, its own spellcasting rows and effective caster
contributions, with any supported class cap. No inference by custom class
name is performed. One optional versioned `MulticlassSlotsDefinition`
in the approved campaign bundle defines a custom shared slot table.
Without such a table the official shared table covers effective levels 1–20;
above its coverage the projection fails rather than extrapolating. With a
valid custom table it supports effective caster levels beyond 20. The custom
table applies for the entire campaign; multiple definitions are rejected.
Strict D&D rejects such bundles under the existing policy.
At increment 5 all slot tables supported ranks 1–9. Increment 6 removes the
fixed cap from slot values and validates the campaign-specific cap instead.
Multiple casting modes inside one class and other special casting mechanics
still need explicit extensions.

### Verification and sources

- SRD 5.2.1 class tables and Multiclass Spellcaster table: see attribution
  above, pp. 26–82. D&D Beyond 2024 character-creation multiclass rules:
  https://www.dndbeyond.com/sources/dnd/br-2024/creating-a-character
- Third-caster tables: PHB 2024 reference entries for Eldritch Knight
  and Arcane Trickster on the Roll20 Compendium, cross-checked against
  independent table summaries. Only factual numeric representations.

Expected game-engine tests: 88 (78 previous + 10 new capacity checks).
New checks cover complete official level coverage, martial and spellcasting
capacity milestones, multiclass calculations, explicit Custom D&D tables
beyond level 20, invalid/missing data, subclass table validation, and pure
advance projection without modifying the existing character.
No POM, external dependency or API changes.

From the repository root, with increment 4 applied:
```powershell
git status
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_05.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_05.patch"
git diff --check
cd backend
.\mvnw.cmd -pl game-engine -am clean test
.\mvnw.cmd clean verify
cd ..
```

At increment 5, the runtime still needed atomic level-up with class allocation,
feature choice and grant resolution, ability changes, HP/Hit Dice and resource
resizing policies. Increment 6 implements the restricted numerical path below.
CHR-03-03 remains In Progress.

## Increment 6 — explicit spell rank cap and guarded runtime advancement

### Independent campaign capacities

`CampaignSettings.maxSpellLevel()` defaults to 9 in the existing three-argument
constructor. The explicit four-argument constructor adds the rank cap after
the existing fields. Strict D&D uses 9; Custom D&D accepts any positive
Java int, independently of the character level cap. Cantrips remain separate
(rank zero is not a slot). A large cap does not grant spells or slots by itself.

`ClassNumericProgression.SpellSlots` uses an immutable sparse map of rank to
positive count; absent ranks have count zero and zero entries are removed.
The public `counts()` accessor is now a map, not a padded list. The convenience
factory `of(int... counts)` remains indexed starting at rank 1; use the map
constructor for sparse or high ranks. Pact Magic remains a separate pool with
one rank, now also campaign-capped. All approved custom class, subclass and
shared multiclass tables are validated at catalog resolution, including levels
not currently used. The catalog pins the complete campaign settings. Lower
custom caps do not rewrite the official tables: a selected official row or
shared row that exceeds the cap is rejected rather than silently truncated.
No arbitrary post-9 spells, slot progression or magical effects are generated.

For example, a Custom campaign may have max character level 20 and max spell
rank 15. An approved row with `new SpellSlots(Map.of(1, 3, 12, 2))` gives
three rank-1 and two rank-12 slots. This is not evidence that any rank-12
spell is learned. In Strict D&D, a cap other than 9 is rejected. The setting
will require explicit representation in the future persistence/API layer;
no existing server endpoints or storage schema are modified here.

### Managed runtime resources

`CharacterCapacity.managedResources` produces capacities for explicitly
declared spendable class/subclass metrics, Hit Dice by class, ordinary slots
by rank and Pact Magic by class. Synthetic versioned pool IDs are stable;
Pact Magic's ID deliberately does not contain its current rank. A pact
rank upgrade changes the profile, not the pool's identity. Other balances
and metrics such as attack count or choice count are not automatically treated
as spendable resources. Custom rows must name their spendable metric keys
explicitly. Official rows declare supported base counters explicitly; this
does not implement activation, recovery, special feats or conditional effects.

Allocated runtime snapshots require a trusted catalog for restore, with
matching class allocation, XP and all managed pool capacities. An unallocated
legacy snapshot can still be restored for legacy runtime operations, but
cannot advance. The existing `CharacterState` is retained on advancement.

### Atomic numerical advance (restricted)

`CharacterState.advanceNumeric(expectedLevel, targetClass)` is a controlled
mutation for an existing **approved custom class without subclasses** and
an explicit `numericOnlyAdvancement` row. The engine plans the next level
from its current trusted state, validates XP/caps/allocation, checks that
no feature milestones or choice changes are unresolved, computes maximum
HP, proficiency (derived from the new level), Hit Dice and all relevant
resource capacities, and prepares replacement balances before committing.
A mismatch, overflow, collision, expired expected level, missing data,
reduced/removable managed pool or unimplemented grant rejects the entire step.
The application must still serialize authorized commands and coordinate
persistence; this is an atomic in-memory operation, not a multiplayer
transaction or database commit.

The restricted policy uses fixed HP growth from the existing plan. As approved
by the developer, level-up preserves the fraction of current to maximum HP:
new current HP = round(old current HP × new maximum HP / old maximum HP),
rounded to the nearest integer with halves rounded up. For example, 8/10 HP
becomes 13/16 HP (12.8 rounded); full HP stays full and zero remains zero.
Temporary HP is independent and unchanged. This is the Chronicles level-up
policy used by the currently supported custom advancement path, not a new
rest or revival rule. XP is cumulative, not consumed by leveling. A supported capacity
increase keeps the number of units already spent; new pools start full.
E.g. a pact pool of 2 with 1 remaining upgrades to 3 with 2 remaining, even
if its slot rank also increases. There is no historical HP or character
version list. Runtime snapshots are deliberate persistence/read projections.

**Fail-closed scope:** official class level-ups, new class grants,
subclass selection, feats, abilities, changing spell-choice counts or
non-resource metrics and retiring pools are not silently committed by this
method. They need an actual feature/choice/grant resolver. Final character
creation, spell selections, full executable feature grants and recovery
policies still need implementation; a catalog preview is not a playable
character. No dependency, POM or game endpoint changes.

### Verification

Expected game-engine total after the HP adjustment: 99 tests (88 previous +
11 runtime/rank checks). New coverage includes sparse high ranks, strict/custom caps,
ordinary/pact/shared tables, lower custom caps, the same runtime instance,
spent balances, distinct ranks, proportional HP growth and rounding, no implicit
revival, large HP values, persistence and restore,
stale commands, XP and overflow failures, missing choices, feature
milestones, conflicts and resource reductions. The independent checks
share the implementation of the JUnit wrappers.

Apply after increment 5:
```powershell
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_06.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_06.patch"
git diff --check
cd backend
.\mvnw.cmd -pl game-engine -am clean test
cd ..
```

### Increment 6 HP adjustment

Apply the supplemental HP patch after increment 6 (do not reapply increment 6
if it has already been applied). Then repeat the game-engine test command above.

```powershell
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_06_HP.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_06_HP.patch"
git diff --check
```

## Increment 7 — explicit grants and supported class advancement

### Acquisition versus execution

A catalog label alone never grants an ability. An optional versioned
`FeatureDefinition.grantRule()` explicitly declares an acquisition rule.
An absent rule means unsupported acquisition, not "no choice". An explicit
empty rule means a choice-free unlock. `FeatureGrantRule.choices(...)`
reuses the existing `ChoiceGroup`, `ChoiceOption`, `Prerequisite`,
`ChoiceContext` and `ChoiceResolver`. A selected option is an identity from
that approved group, not arbitrary client-provided effects. An explicit
ability-increase rule specifies level minimum, score cap and accepted
increase patterns. Group selections and ability increases are mutually
exclusive rule types for now; multiple independent group choices are
supported, but dependent/ordered selections require an extension.

`OfficialAdvancementGrants` records a conservative reviewed set of
choice-free class/subclass acquisitions using the existing stable SRD feature
identities. It includes e.g. Fighter Action Surge, Tactical Mind, Extra
Attack, Champion Improved Critical and Remarkable Athlete, Monk Slow Fall,
and selected other martial milestones. A custom feature with an identical
display name is not an official feature; it must define its own approved
acquisition policy. The official Ability Score Improvement milestone
supports only the ASI feat resolution here, with the standard +2 or +1/+1
patterns, total level 4 or greater, and cap 20 for improved abilities.
The actual Feat System, other general feats, Epic Boon selection and
Fighting Style selections are not implemented by this increment. Custom
definitions may explicitly specify independent level minima, score caps
and accepted patterns (including values above 20); Strict D&D cannot admit
those definitions.

The acquired right does not implement its combat, magic, travel or
conditional effect. E.g. unlock Action Surge plus its projected pool;
Combat System still checks timing, action eligibility and spending.
Choice-free existing numeric combat projections (attack count, dice,
movement bonus) may change, but new weapon mastery, spellbook, invocation
and other numeric choice counts cannot be silently skipped. New
spellcasting sources or changes to required known/prepared spell or cantrip
counts require a later Magic System resolution. Optional replacements
are not supported here.

### Preview and commit

`CharacterState.previewAdvancement(targetClass, subclass)` uses the existing
`ClassAdvancement.plan` to derive the exact next class allocation from the
current trusted state. It returns the plan, supported acquisition rules
indexed by milestone and blockers. It does not change the character.
For a subclass unlock, pass the chosen subclass reference; missing or
unexpected subclass selections are rejected by ClassAdvancement.

`CharacterState.advance(expectedLevel, targetClass, subclass, selections)`
recomputes everything from the state and pinned catalog, validates the exact
required selections, applies supported ability increases and commits the
entire step only after preparing all values and balances. A caller cannot
submit a pre-approved plan, arbitrary feature list, new ability scores,
resource capacities or a new HP value. An unexpected selection, duplicate
milestone, stale level, unsupported mandatory choice, missing data, resource
conflict or overflow rejects the operation without changing the character.
Choices use the new total level and abilities/features acquired before this
step. Dependent same-step choices and multiple ability-increase milestones
need explicitly ordered resolution. The existing restricted
`advanceNumeric` path remains available and may not bypass feature milestones.

Maximum HP uses the already agreed fixed base growth; for an increase in
Constitution modifier it also increases by that modifier difference times
the new total level. Current HP is then rescaled according to the approved
Chronicles proportion policy with integer rounding. Temporary HP and XP are
unchanged, resource capacity recalculations preserve already-spent uses,
and the same runtime object is updated. All results are calculated before
any state mutation. For example, a Monk at level 3 with CON 14,
maximum/current HP 24/12 takes +2 CON at level 4: base growth is 7,
retroactive growth is 4, resulting HP is 18/35 (17.5 rounded half up).
The proportional current-HP adjustment is a Chronicles policy, not an
official rest/healing rule.

### Saved feature acquisitions

`FeatureAcquisition` stores a milestone (owning class/subclass revision,
class level and feature revision) and resolved selections. It is durable
character data, not an old character-state or HP history. A repeatable
milestone can occur at multiple class levels; consumers use distinct
`acquiredFeatureRefs()` for action entitlement and occurrence selections
where the rules require them. A grant is not a stacking modifier by itself.
`CharacterRuntimeSnapshot` persists the acquisition list; restoration
validates owner allocation, attained level, feature schedule, supported rule
and option identities/structure. Historical prerequisites are not rerun
against later scores; the restore input must come from trusted persistence,
not from the frontend or AI. Legacy snapshots with no acquisition list are
accepted without inventing earlier grants. Such snapshots (and creation
previews) are not evidence of a fully initialized playable character.
Creation finalization must record all origin/class grants and selected
proficiencies before play.

### Scope and remaining work

This is the first supported standard class/subclass advancement path, not
complete level-up for all 12 classes and 48 subclasses. Missing mandatory
feature rules, starting class entry/multiclass proficiency grants, unresolved
spell and equipment choices, feat selection other than ASI, permanent
feature stat changes not represented by supported rules, resource retirement
policies and complete creation remain fail-closed. The choice-free feature
allowlist must be expanded against the approved 2024 rules and owning
subsystems. No new dependencies, POM, server API, frontend or storage schema
changes. Future persistence must serialize the added acquisition data.
The authoritative application still serializes commands and coordinates
persistence transactions.

Sources checked for level-up and ASI:
- https://www.dndbeyond.com/sources/dnd/br-2024/creating-a-character
- https://www.dndbeyond.com/sources/dnd/br-2024/feats
- https://www.dndbeyond.com/sources/dnd/br-2024/character-classes
Only factual rule data/identifiers are represented in code.

Expected game-engine total: 110 tests (99 prior + 11 new grant checks).
New checks cover official Fighter unlocks, subclass selection, ASI caps and
repeatability, retroactive CON growth and proportional HP, approved custom
choices and score caps, resource resizing, restore, spell-choice blockers,
stale commands and atomic failures. No change to the agreed strict/custom
campaign settings.

Apply from the **repository root**, after increment 6 and its HP correction:
```powershell
git apply --check "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_07.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-03_Character_System_07.patch"
git diff --check
cd backend
.\mvnw.cmd -pl game-engine -am clean test
cd ..
```

## Increment 08 — Proficiency System

Baseline: CHR-03-03 increment 07 (`6c312f6` upstream).

### Domain and responsibilities

- `TrainingDefinition`: versioned identities for armor categories, weapons,
  weapon groups, individual tools, tool groups and the six saving throws.
  Existing skill and language definitions remain the canonical identities.
  Equipment statistics, effects and inventory ownership are separate concerns.
  Weapon group membership is explicit, never inferred from a display name.
- `TrainingProfile`: approved source-specific fixed training grants and mandatory
  choice groups. Distinguish starting class, multiclass entry, background,
  species, lineage and feature acquisition. Custom profiles may refer to
  approved custom skills, equipment groups and languages. A duplicate
  (owner, phase) or choice identity, unknown revision, invalid group membership,
  or invalid rank/target is rejected during catalog resolution.
- `ProficiencyState`: current ledger of grants with a source identity and,
  for acquired class features, an exact class/subclass level milestone.
  Different sources are retained even if they train the same target; they
  do not add proficiency bonuses together. Expertise requires ordinary
  proficiency in the same skill/tool, does not stack, and applies twice the
  proficiency bonus. Removing its last underlying source is rejected.
  This is current state, not a history of successive character objects.
  Tool+skill checks choose the greater applicable rank and contribute advantage
  if both are trained; the check service must still select the applicable
  ability/skill/tool and reconcile other advantage/disadvantage sources.
- `ProficiencySystem`: authoritative creation-training preview and resolver,
  multiclass-training preview, and advancement resolution. The player supplies
  only exact selections, not arbitrary ranks, sources or profile data.
  Fixed ordinary grants and ordinary choices are resolved before Expertise.
  Duplicate selections and unknown/missing choice groups fail before mutation.
  No automatic replacement is invented for overlapping fixed grants. Selected
  proficiency targets must not already be trained at that rank or higher.

### Official 2024 reference coverage

All twelve core class starting equipment-training profiles and all twelve
multiclass equipment/skill/tool training profiles are explicit. Starting
saving throws and skills remain the existing class metadata. Background
starting skills remain existing metadata; tool training is added for four
SRD backgrounds and twelve additional PHB-profile backgrounds. The SRD
catalog includes equipment-training identities for the standard simple and
martial weapon groups, armor and shields, artisan tools, instruments and
gaming sets; no weapon damage/equipment mechanics are implemented here.
The PHB extension remains separately selected via the pinned official
profile. No external dependencies are added.

Supported feature training profiles include Rogue/Bard/Ranger Expertise,
Ranger Deft Explorer, Wizard Scholar, Rogue Thieves' Cant and Slippery Mind,
Druidic, Elf Keen Senses, and Human Skillful. These are training data, not a
claim that every feature's combat, magic or narrative effect is executable.
For example, Bard's Jack of All Trades is contextual and is **not** resolved
by merely granting permanent half-proficiency to every skill.

Rules reference: D&D 2024 Basic Rules, character creation, core class
tables, multiclassing and equipment/tool checks:
https://www.dndbeyond.com/sources/dnd/br-2024/creating-a-character
https://www.dndbeyond.com/sources/dnd/br-2024/character-classes
https://www.dndbeyond.com/sources/dnd/br-2024/equipment

### Integration

Use `ProficiencySystem.previewCreation(campaign,catalog,draft,rolls,progression)`
to obtain the validated base draft, base training ledger and further required
choices. Then call `ProficiencySystem.creation(...,trainingChoices)` with
all required group IDs and selected target IDs. Results are **creation
previews**, not playable characters; the final creation service must resolve
remaining feats, origin effects, spell choices and equipment and carry the
ledger into a trusted runtime snapshot.

For level advancement, `CharacterState.previewAdvancement` includes
`trainingRequests`. The authoritative overload is
`advance(expectedLevel,targetClass,subclass,featureSelections,trainingChoices)`.
The old overload supplies no training choices and rejects advancements that
require them. New multiclass entry uses the separate multiclass profile, does
not receive initial-class saving throws or starting equipment, and may commit
only when all other required class features, numeric and spell changes are
supported. A legacy character with an empty ledger must first receive
validated initial training before multiclassing. A custom class must have its
explicit approved multiclass profile, including an explicitly empty one when
appropriate. All validation precedes HP/resource/class mutations; the
proportional HP policy from increment 06 stays unchanged.

`CharacterRuntimeSnapshot` now carries `proficiencies`. Earlier constructors
still create an empty ledger for legacy data. Trusted restore validates target
types, ranks, source identities, attained class/feature allocation and that
the target is declared by its source. It is not a client-facing validation
boundary, nor a full replay of historical origin and choice eligibility;
complete origin identity persistence and save migration are later tasks.

### Tests and limitations

Independent `CharacterProficiencyChecks` and JUnit wrapper cover duplicate
sources, Expertise, official profile coverage, multiclass vs starting
training, weapon groups, choice validation, approved custom targets and
profiles, creation with Human and Rogue training, atomic Rogue Expertise
advancement, supported Monk and custom multiclass entry, saved-source checks,
and invalid catalog profiles. The engine still blocks unimplemented
spell/feat/combat choices; e.g. Fighter multiclass proficiency preview
works, but full entry needs weapon mastery and fighting style resolution.
No new database/API/UI contract or final character creator is introduced.

## Increment 09 — Character Name Generator

Baseline: CHR-03-03 increment 08 (proficiency/training patch).

### Scope and data

The cosmetic generator is independent of game rules, class mechanics, AI,
external services, persistence and the gameplay dice source. It returns a
name proposal; it does not create or mutate a character, consume any game
resource, or require that character names be unique. Existing manual naming
and character identity contracts are unchanged.

The `characters.naming` package contains immutable `NameProfile`,
`NameTemplate`, `NameGenerationRequest` and `NameGenerationResult`;
`NameProfileCatalog` resolves available profiles and recommendations, and
`NameGenerator` selects a weighted template and combines its parts.
`NameValidator` validates a proposal without imposing an English-only
alphabet. The generator uses a separate Java random source; a separately
seeded source can be injected for repeatable tests.

Profiles are authored in the UTF-8 classpath resource
`dev/chronicles/engine/domain/characters/naming/profiles.properties`.
There are nine default profiles for the current SRD species, plus one
for Aasimar in the PHB profile. Each includes independently authored
ready-made given names, prefixes, middles and suffixes. Initial template
weights are 2:4:4 (ready, prefix+suffix, prefix+middle+suffix); they are
cosmetic tuning, not D&D rules. The mapping uses the exact versioned
species identity rather than a display name or a class. Official profiles
are available only when their mapped species is available in the resolved
character catalog. The player may explicitly choose any available profile
regardless of species. Different species may share a profile or have
additional available styles, and NPC generation can use just a profile.

In both Strict and Custom modes the trusted server may supply additional
immutable cosmetic profiles (without replacing built-in identities) and
species-to-profile recommendations. This is not a way to register new
species in Strict mode: the referenced species must already be in the
campaign's resolved character catalog. A custom species without a
recommendation requires explicit profile selection; it does not receive
an arbitrary automatic cultural assignment. No authorization UI,
serialization contract, API endpoint or database is introduced here.

### Engine integration

```java
var profiles = NameProfileCatalog.resolve(campaign, characterCatalog);
var generator = new NameGenerator(profiles);
var proposal = generator.generate(new NameGenerationRequest(
        Optional.of(selectedSpeciesRef), Optional.empty()));
String proposedName = proposal.name();
```

Use `profiles.profiles()` to enumerate available choices, and
`profiles.recommendation(speciesRef)` to preselect the recommendation.
Supply an explicit profile ID in the request to override it. Repeat
generation to redraw a name; random draws can repeat. For an NPC, a
request can omit species if a valid profile ID is supplied. Only the
selected final string should be passed into the normal character creation
flow when that flow is implemented. The generator never saves names.

### Verification and deferred scope

Tests exercise every supported species in both rules modes, independent
profile selection, explicit NPC input, unknown IDs and revisions, campaign
scope, deterministic seeded generation and diversity, custom species and
shared profiles, Strict-mode cosmetic extensions and invalid data.
No new dependency is needed. Full phonotactic rules, localized profiles,
surnames, titles, lineage/region recommendations, AI-assisted naming,
server API and Godot UI remain later work.

## Increment 10 — CS-15 Character Profile

Baseline: increment 09, upstream commit `12117a9`.

### Data and ownership

`CharacterProfile` is an immutable value object with a required given name,
optional family name, optional nonnegative integer age (years), appearance,
narrative backstory, personality traits, ideals, bonds, flaws, optional
`portraitMediaId` (UUID, consistent with the existing API concept), and a
dynamic map of additional text details. A missing age is different from zero;
there are no species-dependent age limits or age-based bonuses. Optional blank
text is normalized to absent. Narrative text permits paragraphs; name parts,
detail labels, and other control characters are structurally validated.
Additional detail keys are trimmed, case-sensitive and unique after trimming;
the map is defensively copied and unmodifiable.

The narrative backstory is not the mechanical background definition. Profile
fields and additional details never grant proficiencies, feats, classes,
languages, equipment, ability scores, or other mechanics, in either rules
mode. Portrait references identify media without storing image assets, URLs
or local file paths in the engine. Existence and campaign/user media access
must be checked by the authorized application service.

`CharacterState` stores only the current profile (no name field in parallel
and no profile history). `updateProfile(updated)` replaces its immutable
cosmetic value after application authorization, media validation and
state-version checking. Existing gameplay mutation and identity semantics
are unchanged. `PlayerCharacter` remains the backwards-compatible base
projection: its name is derived from `profile.displayName()`. The canonical
`CharacterRuntimeSnapshot` now carries the profile in addition to existing
mechanical data and rejects discrepancies between the projected name and
the profile name. Always use the complete runtime snapshot for saving and
restoring a character.

Legacy Java constructors still work: `CharacterProfile.fromDisplayName`
preserves the complete existing single name as its given-name value, with no
guessed surname or invented metadata. Invalid legacy names containing control
characters must be corrected explicitly. The new complete constructor and
both runtime restore paths preserve all profile fields. This is a domain
contract change; save-schema migration/serialization and API DTOs must be
handled when implementing persistence and transport. No existing database,
HTTP endpoint or Godot scene is modified by this increment.

### Engine integration

`CharacterProfile.fromDisplayName(proposal.name())` accepts a generated or
manually supplied name as an initial, otherwise empty profile. To create or
edit a full profile, construct the immutable value with the selected fields.
The trusted application supplies that value when restoring the complete
runtime snapshot or when invoking `state.updateProfile(profile)`. Read
`state.profile()` for an authorized view and preserve optional fields when
implementing partial edits. No final level-one creation service or AI context
projection is introduced here.

Profile data is user-generated narrative content, not system instructions to
an AI. In multiplayer the future application must expose only explicitly
authorized profile fields to other players and the Dungeon Master, respect
hidden backstories, validate user/media ownership, and bound untrusted text
and request sizes. Raw runtime snapshots are not public DTOs.

### Verification

Seven new check methods and JUnit wrappers cover legacy constructors and
name preservation, all fields surviving save/restore in both modes, metadata
updates without changes to identity or mechanical state, profile persistence
through allocated advancement, integration with name generation, malformed
data/mismatched snapshots, and immutable independent additional-detail maps.
No dependencies were added. CS-15 is implemented at engine level; complete
creation, API, frontend and persistent storage integration remain separate.

## Increment 11 — CS-18 Modifier System

Baseline: increment 10, upstream commit `884826b`.

### Ownership and contracts

The new `characters.modifiers` package is a pure resolution layer; it does not
grant or consume an effect, equip an item, alter HP or base ability scores,
track expiration, change resource capacities, execute a spell or feat, or
roll dice. Permanent and temporary contributions use the same computation;
their owners provide only currently effective applications (including
applications temporarily suppressed by overlapping stronger effects).
Application services must validate the source, definition version, active
lifetime, acquisition, ownership, target, rule profile and authorization,
then construct trusted source bundles. Neither player nor AI input is an
authoritative candidate list. The new package has no dependencies.

- `ModifierTarget` is a stable typed key: scalar VALUE or D20 test. Common
  values include ability scores, AC and walking speed; the owner supplies
  the correct base and can define additional keys. D20 queries include the
  common D20 target automatically, and the owning rule selects relevant
  specific targets (such as ability check, attack, save, skill, initiative,
  or custom context). One scalar query has exactly one target; roll queries
  may combine broad and narrow D20 targets.
- `ModifierSource` identifies the campaign, affected entity, unique active
  application, kind and versioned definition. The source kind SPELL is
  used even when the ongoing application is stored as an active effect of
  that spell. Duplicate application IDs, unknown target scope and explicitly
  HOMEBREW sources in Strict mode fail before calculation. Catalog approval
  and actual provenance of every source remain upstream responsibilities.
- `ModifierCondition` uses structured trusted fact keys: all required facts
  present and all forbidden facts absent. Contradictory conditions fail.
  No arbitrary scripts, client-supplied truth values or unverified AI decisions.
- `Modifier` supports numeric ADD, SET_BASE, MINIMUM and MAXIMUM operations,
  Advantage/Disadvantage contributions and signed extra D20 dice. Each
  contribution is identified within its source application. Roll-targeted
  numeric operations are additive; base replacement and bounds do not
  change rolled die faces or success criteria.

### Selection and numeric semantics

1. Within a spell definition identity, only the strongest active application
   contributes; for equal potency the later application wins. Definition
   revisions do not create a different spell identity. The owning spell
   service supplies the comparison potency and authoritative application
   order; the resolver must not guess strength from arbitrary numeric amounts.
   For other sources an explicit exclusive group is optional; independent
   eligible sources stack. Group winners are complete applications, selected
   before filtering target keys or conditions. This avoids taking the
   strongest component of multiple non-stacking applications. The weaker
   source can contribute again once the stronger one is no longer supplied.
2. After source selection, matching targets and conditions are evaluated.
   The scalar protocol applies a highest-priority base replacement, then
   sums signed additions, then applies explicit lower/upper bounds. This is
   a supported representation of resolved rule contributions, not a universal
   claimed ordering for all D&D effects. Owners must select their actual
   base formulas and explicit rules before constructing contributions. Equal
   highest priority with different values, inconsistent bounds, ambiguous
   equal potency/order, duplicate source IDs and numerical overflow are
   rejected; no silent arbitrary winner or truncation.
3. D20 Advantage and Disadvantage are independently present/absent, and
   cancel when both present. Multiple sources do not multiply the number of
   primary D20s. Signed extra dice are returned as descriptors with source
   provenance and are not rolled until DiceService is called.

The selection result contains immutable eligible contributions and
suppressed source identities. Eligible contributions can include non-binding
bounds and lower-priority base replacements; they are not a claim that each
one changed the final value. Separate spell IDs may combine subject to the
owning rule. Exclusive groups, potency and priorities must be determined by
resolved rules; no automatic blanket policies for every equipment or effect
identity. Modifiers use Java int scalar values, with wider intermediate sums
and overflow rejection unless an explicit bound limits the result.

Official rule references (2024 Basic Rules, not copied rules text):
https://www.dndbeyond.com/sources/dnd/br-2024/spells
(Combining Spell Effects)
https://www.dndbeyond.com/sources/dnd/br-2024/playing-the-game
(Advantage/Disadvantage and D20 Tests)

### Integration

Existing CharacterStatistics base methods remain source-compatible.
`effectiveAbilityScore` computes a contextual projection without mutating
base AbilityScores. It rejects a nonpositive result because score collapse
requires its owning rule/mechanical resolution. `resolveD20` takes the
chosen ability, one already resolved proficiency rank, proficiency bonus,
context and active bundles. It incorporates the effective ability score
and all eligible roll contributions without consuming dice. The caller
supplies the applicable specific targets and contextual facts.

```java
var result = CharacterStatistics.resolveD20(scores, chosenAbility,
        proficiencyBonus, chosenRank, context,
        Set.of(ModifierTarget.ABILITY_CHECK), activeBundles);
var roll = diceService.rollD20(result.rollMode(),
        result.extraDiceTerms(), result.rollModifiers());
```

For a scalar, resolve the correct base using the owning rules:

```java
var effective = ModifierResolver.resolve(context, baseArmorClass,
        Set.of(ModifierTarget.ARMOR_CLASS), activeBundles);
int armorClass = effective.value();
```

No active modifier ledger is persisted yet; collecting and expiring active
spell/feat/item/condition applications, calculating contextual proficiency
eligibility, alternative AC formulas, actual movement and HP/resource effects,
multipliers, more complicated replacement/ordering semantics, and contextual
passive checks are deferred to their owning modules. The generic resolver
cannot authorize these rules merely by receiving a structurally valid bundle.
No API, Godot UI, database or existing dice contract is changed.

### Verification

Eleven new checks and JUnit wrappers: independent additions, entire-source
non-stacking and recency for spells, exclusive groups, contextual facts,
base precedence and bounds/overflow, Advantage/Disadvantage and actual DiceService
integration, repeated spell dice suppression, effective ability projection
and unchanged base scores, scope/duplicate/target validation, dynamic Homebrew
targets, deterministic immutable results. CS-18 is implemented at engine
foundation level, not the complete behavior of all effect and rules subsystems.

## Increment 12 — CS-01 Character Creation assembly and origin persistence

Baseline: increment 11, upstream commit `800dcee`.

### Scope

`CharacterCreationPipeline` is a safe level-one assembly and readiness
service. It reuses the existing authoritative ability generation, origin
choices, proficiency profiles, feature acquisition and numerical resource
projection. It does not imply a complete playable official D&D character
creator while required feat effects, Magic, Inventory and other origin effects
remain unresolved. See [Feat System](FEAT_SYSTEM.md) for the subsequent
CHR-03-11 foundation. Existing preview APIs remain compatible.

The 2024 official origin includes a background feat; both class and
background grant starting equipment/currency. Their unresolved mandatory
requirements are deliberately blockers, not a silent empty inventory or an
unearned feature. Official 2024 Basic Rules reference:
https://www.dndbeyond.com/sources/dnd/br-2024/creating-a-character
(Determine Origin, Record Your Feat, Choose Starting Equipment).

For Custom D&D, the approved character catalog may contain a versioned
`EmptyStartingEquipment` declaration for a campaign-custom class or
background that intentionally grants neither items nor currency.
Both owners require their explicit policy before an empty inventory can be
initialized. Strict mode cannot admit such custom definitions, and the
policy cannot override official class/background identities even in Custom
mode. Unknown policies and duplicated owners are rejected by catalog
validation. This is explicit approved custom content, not a player checkbox
to skip official starting equipment or a grant of currency/items. Nonempty
equipment packages/purchases remain Inventory System work.
A custom class or level-one subclass with resource metrics must also have
an approved versioned `StartingResourcePolicy` covering exactly those keys.
Each balance is explicitly full or a fixed nonnegative amount (zero is
permitted). The policy cannot be attached to an official owner and fixed
amounts above the final calculated capacity are rejected.

### Shared validated origin

`CharacterOrigin` stores exact versioned starting class (and any level-one
subclass), species, size, background, lineage and lineage spellcasting ability,
initial class skill selections and the two additional origin languages.
Selection validation is shared by the original creation preview and origin
restore. Common is derived from the pinned catalog. Base speed is derived
from the selected species and lineage rather than duplicated as mutable data.
Neither narrative profile fields nor catalog display labels grant rules.

`CharacterRuntimeSnapshot` now has optional origin data. All previous
Java constructors are preserved (legacy snapshots have no known origin,
rather than fabricated choices). A known origin requires class allocation;
trusted restore verifies initial class/subclass, size, lineage, skills and
languages, and rejects absent starting base training or starting feature
acquisitions, and mismatched initial sources. It does not replay earlier
dice rolls or every historic proficiency/feature choice against current
statistics. The save is still trusted, not a public creation request.
Current runtime state retains one origin; profile edits, combat-resource
changes and level-up do not rewrite it. A future save migration/DTO must
persist this field explicitly.

### Preview and finalization

1. Use `CharacterCreationPipeline.preview(campaign,catalog,draft,rolls,progression)`.
   This validates the initial choices against the exact campaign/catalog and
   includes the base preview, origin, initial level-one class allocation,
   proficiency requests, supported feature acquisition rules and structured
   blockers (`BlockerCode`, owner reference, human-readable reason).
   `supported()` means that required subsystem paths are supported, NOT that
   all player choices have been validated yet.
2. Submit `Request(draft,profile,trainingSelections,featureSelections)` or
   its extended overload with `grantOrder` for ordered feature/feat grants.
   The server supplies the fresh authorized character UUID, trusted rolled
   session results (if selected), and custom progression. It must control
   replay/idempotency, ownership, media references and persistence.
3. `create` recomputes the preview; it rejects any blocker, unknown/missing
   training/feature choices or invalid prerequisite. It reuses the existing
   FeatureAdvancement grant resolution for starting class/subclass and
   origin feat sources, including supported ability increases, training and
   composite feats. Custom numerical
   rows must be explicitly approved for numeric-only resolution; unsupported
   numeric choice metrics or starting spellcasting block assembly. Unresolved
   origin feats, species/lineage traits and missing loadout policies remain
   blockers. No generic flag can mark unimplemented official requirements
   as complete.
4. After resolving all supported choices, compute starting maximum HP and
   full current HP from the starting hit die and the final Constitution
   modifier, level 1/XP 0/temporary HP 0. Initialize custom metric resources
   according to their explicitly approved balance policies and Hit Dice
   at the calculated level-one capacity. Preserve the
   profile, exact origin, acquisition ledger, proficiency state and initial
   class/subclass allocation in a complete snapshot. Restore using the same
   pinned catalog as the final consistency check. No runtime character
   escapes on failure.

```java
var preview = CharacterCreationPipeline.preview(campaign, catalog, draft,
        trustedRolls, progression);
if (!preview.supported()) {
    // Present unmet subsystem requirements; do not start a playable session.
}
var request = new CharacterCreationPipeline.Request(draft, profile,
        trainingSelections, featureSelections);
var state = CharacterCreationPipeline.create(campaign, catalog, assignedCharacterId,
        request, trustedRolls, progression); // rejects unresolved requirements
```

The successful path is verified with intentionally configured approved custom
definitions containing no unresolved species/background mechanics, explicit
empty starting loadouts, supported starting grants and explicit resource balance policies.
No claim is made that any current official class/species/background
combination can be finalized without the remaining modules. Later rule
services must replace the corresponding blockers with actual authoritative
selections/grants and inventory/spell state, not remove validation.

No database migration, public DTO, server session, Godot scene, new D&D
rules or external dependencies are introduced.

### Verification

Ten new test cases: completed custom creation with final ability/HP/resource
calculations, origin preservation during level-up/profile changes, official
blockers in both modes, no official loadout waiver, mandatory choices,
point-buy/rolled input revalidation, saved-origin checks and legacy
constructors, explicit custom resource balances and capacity limits, mandatory level-one subclass and persisted grants, and blocked
custom unresolved traits/spell choices. Existing tests remain unchanged.

## Increment 13 — CS-20 Character Sheet

`CharacterSheetProjector.project(state)` produces an immutable, internal read
projection from one deliberate runtime snapshot and the same versioned rules and
catalog used to restore the character. It is produced on demand; it is not an
additional authoritative character, retained history, persistence format, or
public API response. Reading the sheet never awards XP, rolls dice, refills
resources, advances the character, or changes its state. The application must
serialize the projection with authorized campaign commands.

The sheet contains:

- Identity, narrative profile, recorded origin, class/subclass allocation and
  catalog-backed display names, including approved custom definitions.
- Current level, XP, proficiency bonus, maximum campaign level, current and
  next thresholds, XP remaining and XP eligibility (not a grant of a level).
- Current maximum/current/temporary HP, base and effective ability scores,
  ability modifiers, saving-throw and skill ranks, fixed check bonuses,
  known weapon/armor/tool training and languages.
- Acquired class/subclass feature selections, separate from declared origin
  features. Acquisition is a recorded right, not a claim that its action is
  executable.
- Class/subclass numeric capacities, ordinary and pact slot capacities, and
  actual saved resource balances identified as Hit Dice, ordinary slots,
  pact slots, class/subclass metrics or other pools. Capacities do not imply
  learned or prepared spells, full resources, or available actions.
- Inventory, baseline passive Perception, base Dexterity initiative modifier,
  and walking speed (base and contextual) when origin is known.

`Coverage` distinguishes unallocated legacy snapshots, allocated legacy
snapshots without a recorded origin, and snapshots with recorded origin.
A legacy absent training rank is unknown, not falsely presented as NONE.
Known grants remain visible. Unknown origin, armor class, and dependent
values are represented by empty optionals. The recorded-origin designation
does not mean every later subsystem is implemented.

`project(state, facts, bundles)` accepts only trusted rule-service facts
and modifier bundles. Existing modifier resolution computes effective
ability scores, skill/saving-throw bonuses and roll mode/additional dice
descriptors, and contextual walking speed. New stable modifier targets
identify an individual ability check, save, or exact versioned skill.
The check values use each skill's usual ability; an actual action can need
a different ability, different facts and other conditions. No random draw
is made. Without supplied modifier bundles the sheet presents baseline
values; this increment does not implement effect lifecycle/storage.
Passive Perception is deliberately the existing baseline calculation
rather than a contextual passive-check engine. The Dexterity value is
only the base contribution, not a complete Initiative result. Class
capacities and persistent resource balances use the actual base ability
scores, not temporary score projections. Armor Class remains unavailable
pending owning combat/equipment logic; a modifier targeting AC without a
known base does not produce a fake AC.

The internal full profile can contain private narrative fields. The
reduced `summary()` returns identity, campaign, display name, level, class
labels, optional species and portrait ID without backstory, personal detail,
HP or other combat data. It still requires application-level authorization;
do not serialize either projection indiscriminately to clients.

No new dependencies, persistable schema, WebSocket/API contract, UI, spell
selection, equipment, feat or combat mechanics are added. The existing
mandatory creation blockers remain intact. The D&D 2024 passive Perception
and Initiative rules reference for future owning services is the official
Basic Rules, Creating a Character and Rules Glossary:
https://www.dndbeyond.com/sources/dnd/br-2024/creating-a-character
https://www.dndbeyond.com/sources/dnd/br-2024/rules-glossary

### Verification

Seven new JUnit wrapper cases verify custom origin and dynamically resolved
skills, live updates without mutating old read views or refilling resources,
unknown legacy state, ordinary/pact multiclass slot capacities versus actual
balances, conditional modifiers and scope validation, pinned custom XP
thresholds and level cap, immutable collections and a reduced profile summary.

## Increment 14 — foundation acceptance and integration verification

Baseline upstream: `e0b8e09` on
`feature/chr-03-03-character-system`. Increment 13 was confirmed by the
developer on 2026-12-22 with Maven: 163 tests, 0 failures, 0 errors, 0 skipped,
BUILD SUCCESS; its push was confirmed from `8e86f64` to `e0b8e09`.

The final increment introduces no new production mechanics. Four executable
cross-component acceptance cases share the existing test conventions
(`CharacterSystemAcceptanceChecks` and `CharacterSystemAcceptanceTest`):

1. A generated cosmetic name is selected for an approved custom species;
   a real level-one character is assembled with a selected profile, origin,
   training, approved feature and starting resource policy. Damage, temporary
   HP, healing, resource expenditure, XP and supported advancement are applied
   to the same runtime entity. Its complete supported state is restored from
   a snapshot, with the same Character Sheet, identity, origin and grants.
2. Every one of the twelve official classes is previewed with one valid
   Human/Criminal origin in each combination of Strict/Custom and SRD/PHB
   catalog profile (48 scenarios). Each preview exposes the unresolved
   starting loadouts and origin requirements and refuses final creation.
   This is not exhaustive testing of every species/background combination.
3. Invalid spending, XP, damage, healing, level-up, stale revision and
   wrong-scope modifier requests leave the authoritative snapshot and
   projection unchanged.
4. Restoration rejects wrong campaign/catalog, unapproved origin revision
   and mismatched managed resource capacity without changing the original.

The full set of 167 independent check methods shared with JUnit compiled
and ran successfully in the preparation environment using Java 21
(source/target 21), with no failed checks. The local copy is reconstructed
from the original archive and applied increments, not an independent
checkout of the private remote. No production source is modified by this
increment. Maven Wrapper full-reactor execution was attempted locally;
the Maven distribution could not be downloaded in this environment.
No Maven/JUnit or CI success for increment 14 is claimed until the
developers run the commands below.

### Acceptance gates

| Gate | Evidence/status before final developer verification |
|---|---|
| Foundation coverage | CS-01–CS-20 matrix above; limitations explicitly recorded |
| Authoritative runtime and read-only projections | Existing runtime, grant, proficiency and sheet tests; new lifecycle and atomic rejection scenarios |
| Rule mode and content provenance | Strict/Custom scope and exact revision tests; blocked official finalization in all tested class/profile/mode scenarios |
| Engine independence | Compared original backend POM, engine POM and server tree with the prepared tree; unchanged; no Spring/JDBC imports in engine production source |
| Regression checks | 167/167 shared check methods passed in Java 21 preparation environment |
| Final Maven engine test | Pending local developer run; expected 167 tests, zero failures/errors/skipped |
| Full backend Maven verify | Pending local developer run, including server tests |
| Pull Request and CI | Pending submission/review; compare feature branch against main and verify CI |
| Developer approval and merge | Pending; do not mark CHR-03-03 Done before both developers accept the foundation scope and merge |

### Ownership of deferred mechanics

The following are requirements for later owning implementations, not optional
shortcuts or successfully implemented D&D mechanics:

- Feat/feature rules: origin feats, executable species/lineage traits, complete
  class/subclass selections, feat eligibility and acquisition. Integrate with
  character creation/advancement before permitting those required paths.
  CHR-03-11 increments 1–6 provide the source-scoped catalog, prerequisite
  inspection, ordered acquisition, preview and trusted snapshot validation
  for supported feat benefits; see [Feat System](FEAT_SYSTEM.md).
  Unsupported feat effects and other origin features remain mandatory
  blockers until the owning rule systems resolve them.
- Inventory/equipment: starting item/currency packages, choices, ownership,
  transfers, equipment state and validated equipment-derived statistics.
- Magic/effects: actual learned/prepared spells, spell selections, casting and
  resource use, effect lifecycles, duration, concentration and temporary
  changes. Capacity is not spell ownership or authorization.
- Combat/rest: attack, AC, complete Initiative, damage/healing resolution,
  death, Hit Dice expenditure, recovery timing and class recharge rules.
- Server/storage/clients: controlled creation sessions/roll replay,
  authorization and privacy, persistence/migrations, command serialization,
  idempotency, media, API/WebSocket contracts, Godot screens and end-to-end
  multiplayer integration.
- Content governance: licensed material review, approved catalog loading,
  custom content review and validation before admission. Keep the SRD
  attribution and separately review non-SRD content before distribution.

The later owning systems must satisfy each mandatory blocker with validated
rule data and authoritative grants. They must not bypass or remove the
guard merely to make creation succeed. Strict and Custom modes remain
separate; no new Homebrew rules are introduced here.

### Final developer verification

Run from the repository root after applying increment 14:

```powershell
git status
git diff --check
.\backend\mvnw.cmd -f backend/pom.xml -pl game-engine -am clean test
.\backend\mvnw.cmd -f backend/pom.xml clean verify
```

After both commands succeed, review the intended diff, commit changes, push
the feature branch and open a Pull Request targeting `main`. Require CI and
review by both developers before merge. Do not mark a full playable character
builder complete: the scope is the Character System engine foundation with the
mandatory dependencies above recorded explicitly. A later feature branch
must integrate the missing rule services and validate complete character
creation before a standard D&D campaign can start.
