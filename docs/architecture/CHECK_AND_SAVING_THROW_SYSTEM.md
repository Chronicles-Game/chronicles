# Chronicles — Check and Saving Throw System

| Field | Value |
|---|---|
| Task | CHR-03-04 |
| Approval | Both developers approved ST-01–ST-10 |
| Date | 2026-12-23 |
| Baseline source archive | 7f3ba340822ea2432a69fc8dc17f2f05d9e04796 |
| Branch | feature/chr-03-04-checks-saving-throws |
| Increment | 1 — standard check resolution and trusted subject adapters |
| Status | In Progress; implementation increment, not full acceptance |

## Scope and prior decisions

The independent Java 21 game engine executes ability checks, skill/tool checks,
ordinary saving throws and contextual Passive Perception, using D&D 2024
mechanics. Existing character rules/catalog, proficiency ranks, modifier
resolution and DiceService are reused. No server, Godot, database, combat,
effect lifecycle or dependency changes are included.

Rules references:
- D&D 2024 Basic Rules, Playing the Game:
  https://www.dndbeyond.com/sources/dnd/br-2024/playing-the-game
- Rules Glossary:
  https://www.dndbeyond.com/sources/dnd/br-2024/rules-glossary
- SRD 5.2.1: https://www.dndbeyond.com/srd

Implementation uses original code and summaries of mechanics, with the existing
catalog attribution unchanged. Review non-SRD content before distribution.

## Architecture and contract

- `characters.CheckSubject` is an immutable internal calculation view, constructed
  immediately before the check. `fromCharacter` reads the actual pinned catalog,
  progression bonus, abilities and proficiency ledger from CharacterState.
  Unknown legacy training is not treated as known absence of training; only
  bare ability checks are possible without the required proficiency evidence.
  The caller serializes reads with runtime commands.
- `fromCreature` adapts a trusted complete ability/proficiency view of a
  CreatureInstance. It checks campaign/catalog scope, reference types and exact
  revisions. Its data must be resolved by the future creature/stat-block service;
  the current CreatureDefinition is only a header. This adapter does not
  authenticate, generate, validate all rules of, or persist a creature stat block.
  A creature with a missing ability score cannot yet be represented by AbilityScores.
- `checks.CheckRequest` identifies ability or saving throw, optional exact skill and
  tool refs, and DC. A different ability may be intentionally selected for a
  skill. A tool must be an individual TOOL, not a group, weapon or language.
  The owning service decides applicability, possession/use and whether a check
  is necessary. These inputs are trusted internal data, NOT public API DTOs.
- `checks.CheckService` resolves the relevant rank and modifier targets, invokes
  CharacterStatistics and DiceService, and returns `CheckResult`. Results
  include campaign/subject/rules identity, fixed request, provenance of D20
  modifiers, selected roll mode and optional complete dice result. Its numeric
  base includes the effective ability modifier and the applicable proficiency
  contribution; raw ability modifier-source provenance is not separately
  retained in this increment.
- For Passive Perception use `CheckService.passivePerception`; the existing
  CharacterSheetProjector field remains explicitly the base (not contextual)
  passive score.

## Rules implemented

- Standard checks succeed when the total is at least the supplied DC.
  Examples DC 5–30 are not an enum or clamp; the signed integer threshold is
  supplied by a trusted owner before the roll. An unmodified natural 1 or 20
  does not override the result of an ordinary check or save.
- Skills resolve by catalog identity and explicit ability. Rank contributes
  zero, half (rounded down), full or twice proficiency bonus as defined by the
  existing ledger. Ability checks without skill/tool use no automatic rank;
  a feature granting proficiency to additional checks requires its owning
  validated rule.
- A check involving both a skill and a tool uses the higher applicable rank
  once. Proficiency in both contributes advantage (half proficiency does not
  qualify). This contribution cancels any applicable disadvantage.
- For saving throws only the relevant saving-throw training is used.
  The trusted owning rule may supply automatic failure (checks/saves) or a
  voluntary failure (saves only); neither consumes randomness nor fabricates a
  face or total. Authorization and exact condition/choice timing remain the
  responsibility of owning rules and the application layer.
- Contextual sources use existing scoped ModifierBundle, ModifierContext and
  ModifierResolver; same spell and exclusive group stacking behavior is unchanged.
  Targets include generic D20, ability check/ability, skill, individual tool,
  or saving throw/ability. Tool target ID is revision-aware.
- Passive Perception uses 10 plus the contextual fixed Wisdom (Perception)
  bonus, modified by +5 for advantage or -5 for disadvantage. It rolls no dice.
  If an applicable extra-dice term remains after context resolution, it rejects
  the projection rather than inventing a random or average value. Owning
  effects must resolve applicability or provide an approved passive policy.
- No state is mutated. The existing DiceService supplies selected faces,
  generated faces, extra dice and roll modifiers; the engine never accepts
  a player-provided result as authoritative. The existing primitive cannot
  by itself establish that a caller is authorized.

## ST-01–ST-10 coverage after increment 1

| ID | Implemented | Remaining / limits |
|---|---|---|
| ST-01 | Ability, skill and tool checks, alternate ability, existing ranks | Feature-specific rank changes and full official playable origin integration |
| ST-02 | Fixed before roll, dynamic integer DC | DC derivation from individual rule definitions and trusted DM action validation |
| ST-03 | Standard threshold, natural-face boundary behavior, full roll result | Authorized post-roll adjustments and approved altered custom outcomes |
| ST-04 | Advantage/disadvantage, cancellation, tool-derived advantage | Feature-specific timing and consumption |
| ST-05 | Contextual fixed/dice/ability modifiers using existing resolver | Actual effect, feat, equipment and circumstance acquisition/authorization |
| ST-06 | Standard saves for six abilities, failure without roll | Automatic condition execution, save with absent ability, specific consequences |
| ST-07 | Contextual fixed Passive Perception | Explicit policy for any random bonus on passive scores; audience visibility |
| ST-08 | Both modes reuse standard mechanics; custom catalog skills, scoped modifiers, custom PB | Approved alternative check/outcome definitions and full registration/admission workflow |
| ST-09 | Internal result and resolved creature adapter, campaign/subject/revision checks | Authoritative command lifecycle, replay prevention, NPC stat-block admission, result projection/authorization |
| ST-10 | Clean ownership boundaries; no combat, effect or UI implementation | Integration with future owning systems |

Special attack/critical-hit handling, death saves, Initiative, concentration
triggers, effect-driven consequences, feature-specific rerolls and resource
costs remain with their approved owning systems. No ability to bypass an
unimplemented rule is introduced.

## Verification and application

New JUnit wrapper `CheckSystemTest` delegates to 12 independent checks in
`CheckSystemChecks`:
- exact DC, natural faces and thresholds outside example DC table;
- custom skill from real CharacterState, alternate ability, independent saves;
- creature Expertise/tool proficiency, no double counting; tool-specific
  disadvantage cancellation; half rank; conditional modifiers;
- automatic/voluntary failure, passive fixed/advantage/disadvantage calculation;
- strict Homebrew rejection, wrong campaign/catalog/revision/type, legacy
  unknown proficiency; invalid inputs consume no random draws.

Preparation: all 179 methods referenced by the engine's JUnit wrappers
(167 baseline + 12 new) compiled with Java 21 source/target and executed
directly with zero failures. The 12 new checks also ran independently.
Full Maven Wrapper verify was attempted but Maven 3.9.11 could not be downloaded
in the preparation environment. JUnit/Maven and full server verification still
require the developer's local run. No Maven success is claimed here.

From repository root in PowerShell, on the above feature branch:
```powershell
git status --short --branch
git rev-parse HEAD
git -c core.whitespace=cr-at-eol apply --check --whitespace=error "$env:USERPROFILE\Downloads\CHR-03-04_Check_System_01.patch"
git -c core.whitespace=cr-at-eol apply --whitespace=error "$env:USERPROFILE\Downloads\CHR-03-04_Check_System_01.patch"
git -c core.whitespace=cr-at-eol diff --check
.\backend\mvnw.cmd -f backend/pom.xml -pl game-engine -am clean test
.\backend\mvnw.cmd -f backend/pom.xml clean verify
git status --short
```

Existing modified Java files retain the archive's CRLF endings; the per-command
whitespace setting recognizes CRLF and does not change repository configuration.
Expected Maven engine count: 179; expected server count: 5 based on prior
developer verification, not a new server test result. Do not mark CHR-03-04
Done or merge this increment as the full task until remaining scope and CI are
reviewed with both developers.
