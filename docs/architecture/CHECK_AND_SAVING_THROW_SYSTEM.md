# Chronicles — Check and Saving Throw System

| Field | Value |
|---|---|
| Task | CHR-03-04 |
| Approval | Both developers approved ST-01–ST-10 |
| Date | 2026-12-23 |
| Baseline source archive | 7f3ba340822ea2432a69fc8dc17f2f05d9e04796 |
| Branch | feature/chr-03-04-checks-saving-throws |
| Increment | 3 — calculation provenance and foundation acceptance |
| Status | Engine foundation acceptance candidate; final Maven/CI, review and merge pending |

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

## Increment 2 — approved custom check outcomes

Increment 1 was confirmed by the developer on 2026-12-23: Maven
`-pl game-engine -am clean test` reported 179 tests, zero failures, errors
or skipped tests, and BUILD SUCCESS. The feature branch was pushed to
`origin/feature/chr-03-04-checks-saving-throws`. The developer did not
supply the actual commit hash or the full backend verify log. This
increment is prepared against the original source archive plus the
exact delivered increment 1 patch.

### Implementation

- `CheckOutcomeRule` is an immutable, versioned declarative definition:
  identity, name, allowed check kinds, threshold comparator, and optional
  explicit selected-primary-D20 face overrides. Comparators are AT_LEAST,
  GREATER_THAN, AT_MOST, LESS_THAN, EQUAL and NOT_EQUAL. No arbitrary Java,
  shell, DSL expressions, callbacks or executable code enter the engine.
- `ApprovedCheckRuleContent` and `CheckRuleCatalog` implement the same
  trusted content boundary as ApprovedCharacterContent. A catalog is
  immutable, bound to campaign ID and exact settings/rules reference,
  rejects duplicate IDs (even different revisions), malformed definitions,
  and unknown or stale rule references. Strict D&D cannot admit it.
  The application still owns author identity, content review, approval,
  persistence and pinning to a single authenticated campaign rules version.
  Constructing a record is not proof of real-world approval.
- CheckRequest adds an optional versioned outcome-rule reference;
  its previous five-argument constructor remains supported. The owner
  selects a rule before the roll. The request alone is not authorization.
- The existing CheckService.resolve signature continues to resolve
  standard checks. The overload with a CheckRuleCatalog validates
  campaign/settings, definition identity and allowed kind before touching
  randomness. A request with a rule reference but no approved catalog
  fails, rather than silently performing standard mechanics.
- CheckResult retains the exact resolved immutable rule definition to
  reproduce the comparison later. The previous constructor remains
  supported for ordinary checks. Strict results reject custom definitions
  and rule references must match.
- Explicit automatic/voluntary failure takes precedence over any outcome
  policy. No face or roll total is fabricated. Passive Perception remains
  a score calculation, not an outcome comparison.

### Resolution semantics

Default if no definition selected, in either mode: success iff total >= DC.
Custom comparator compares the signed long total with the integer DC, without
a clamp or overflow-prone subtraction. A specified face override wins over the
comparator, but only on the **selected effective primary D20 face**. A discarded
advantage/disadvantage die, an extra die, or the modified total is irrelevant.
This contract is intentionally not called an original/natural-face test because
future authorized die treatments and replacements can change an effective face.
Specific post-roll effect timing and adjustment permission remain with owning
rule services.

Example of a hypothetical custom rule definition (not loaded, not enabled):

```java
var policy = new CheckOutcomeRule(
    new DefinitionRef(customRuleId, 1),
    "Example override policy",
    Set.of(CheckRequest.Kind.ABILITY_CHECK),
    CheckOutcomeRule.Comparison.AT_LEAST,
    Map.of(1, CheckOutcomeRule.Outcome.FAILURE,
           20, CheckOutcomeRule.Outcome.SUCCESS)
);
```

For this example only, selected D20 20 succeeds with total 20 against DC 30.
In Strict D&D the same ordinary check fails. The example is not a campaign
rule and no Homebrew is installed or activated by this patch.

### Coverage update

ST-03 and ST-08 now have versioned, scoped custom binary-outcome policies,
including comparison operators and face overrides. Default standard mechanics
are unchanged; custom definitions are explicitly selected and resolved.
Partial success, custom dice distributions, general scripted predicates,
automatic application of custom rules and global rule-selection strategies
are not implemented. Any such extension needs an approved typed policy.

No new formula, special D&D feat, spell, or other Homebrew content is
automatically granted. The registration and authorization workflow will be
owned by the future Rule/Homebrew and application layers. Combat, death saves,
effect-specific consequences, action legality, replay prevention, public
DTOs, secret-data visibility, and stat-block admission remain as documented
above. This increment does not implement them by implication.

### Verification

Eight new JUnit wrappers and corresponding independent checks cover custom
comparators and ordinary defaults, selected face versus total/discarded face,
all inclusive/exclusive comparator boundaries, long totals beyond int range,
missing/unknown/stale definitions, wrong check kind, Strict D&D rejection,
cross-campaign and revision rejection, duplicate identity, immutable content,
and forced/voluntary failure without random draws.

In the preparation environment 187 independent methods corresponding to all
engine JUnit wrappers (179 baseline + 8 new) compiled with Java 21 source/target
and ran: 187 passed, zero failures. Maven Wrapper verify was attempted but could
not download Maven 3.9.11. Developer-side Maven and CI are still required.
The prior developer-provided log verified only the engine Maven command.

Expected Maven engine count: 187, zero failures/errors/skipped. Apply on the
existing feature branch after increment 1 has been committed.

```powershell
git status --short --branch
git apply --check "$env:USERPROFILE\Downloads\CHR-03-04_Check_System_02.patch"
git apply "$env:USERPROFILE\Downloads\CHR-03-04_Check_System_02.patch"
git diff --check
.\backend\mvnw.cmd -f backend/pom.xml -pl game-engine -am clean test
.\backend\mvnw.cmd -f backend/pom.xml clean verify
git status --short
```

## Increment 3 — calculation provenance and foundation acceptance

Developer confirmation: increment 1 was pushed as `3b2f393`; increment 2
was pushed as `d29e706` (remote update `3b2f393..d29e706`).
The developer's increment 2 Maven engine log on 2026-12-23 reported
187 tests, zero failures, errors or skipped, BUILD SUCCESS. The source
used for preparation is the original archive plus the exact prior two
delivered patches, not a live checkout of the private remote.

### Calculation evidence

CharacterStatistics now exposes a detailed, purely calculated D20Calculation
view. The previous resolveD20 call delegates to the same implementation and
returns the original ModifierResolution as before. No new calculation formula
or change to roll distribution is introduced.

Both CheckResult and contextual PassivePerception now retain detailed
calculation evidence from the actual authoritative calculation, not a
recomputed estimate. It includes:
- selected ability;
- base score, effective score, and the ability-score modifier resolution
  (including applied contributions and suppressed sources);
- original proficiency bonus, applicable rank and contributed proficiency;
- derived ability modifier and D20 modifier resolution with provenance.

Example: INT 14 is increased to 16 by an applied source (+2); ability modifier
becomes +3. Proficiency bonus +2 at PROFICIENT adds +2; the base roll modifier
is +5. Another applied fixed +1 makes the fixed modifier +6. D20 10 plus D4 3
and the fixed +6 yields 19. The result retains each calculation component and
the source for the ability-score change. No state mutation or duplicate die
draw is introduced.

Legacy Java constructors remain available and report Optional.empty() for
historically absent calculation evidence. New results returned by CheckService
contain this evidence. A mismatched detailed calculation is rejected. These
internal records are not application DTOs or proof of authorization.

### Current ST-01–ST-10 foundation acceptance matrix

| ID | Verified reusable engine responsibility | Owning integration still required |
|---|---|---|
| ST-01 | All six ability checks, versioned skill/tool identities, alternate abilities, rank contributions and tool/skill interaction | Actual action eligibility, class/feat-specific proficiency grants and inventory/tool possession |
| ST-02 | Immutable signed integer DC before any roll; no example-table clamp | Dynamic difficulty selection of rules and validated DM intent; command lifecycle |
| ST-03 | Standard threshold, natural-face treatment, immutable complete dice result, custom comparator and face override | Finalization after approved reactions/adjustments and special effect timing |
| ST-04 | Normal, advantage, disadvantage, cancellation including tool contribution, existing DiceService | Circumstance/feature/condition application by owning systems |
| ST-05 | Existing modifier resolution; ability and roll contributions now independently retained with sources | Effects, items, feats, environmental facts and stacking groups must be supplied by trusted owning services |
| ST-06 | All six saving throws and their distinct training; trusted automatic/voluntary failures without RNG | Rule-governed triggers and permission, missing ability in future creature stat block, specific consequences |
| ST-07 | Fixed contextual passive Perception, advantage/disadvantage offset, no RNG, detailed calculation | If an applicable random bonus remains, reject until owning rule defines permitted treatment; audience visibility |
| ST-08 | Strict/Custom standard logic; scoped validated custom skills, modifier bundles, custom PB and versioned explicit custom binary outcome rules | Content admission and approval workflow; rule selection; extensions to other mechanics need their approved types |
| ST-09 | Common character/creature subject view, exact references and campaign scope; detailed immutable mechanical result for audit | Actual creature stat-block service, command serialization/authorization/idempotency, persistence, secrecy-filtered API projection |
| ST-10 | Ownership boundaries retained; no attack/death/initiative/condition/spell/feat execution or Godot changes | Integration by future owning systems per approved architecture |

The deferred items are real limitations/dependencies, not implemented
mechanics or optional bypasses. In particular an owning rule must authorize
automatic failure and not expose the internal method or rule-catalog data
to untrusted clients or AI. This acceptance is of the reusable game-engine
foundation only; a fully playable campaign or complete D&D implementation
is not claimed. Both developers must explicitly review this scope.

### Final verification gates

Four new cross-component acceptance methods exercise a completed approved
custom character's live calculation without mutation, active/passive
calculation parity and no passive RNG, all six abilities and ordinary saves
against a trusted Strict creature adapter, and inconsistent calculation
evidence rejection while preserving previous internal constructors.

Preparation environment: 191 independent methods corresponding to all engine
JUnit wrappers (187 previous + 4 new), compiled and executed with Java 21
source/target; 191 passed, zero failed. All three patches were applied in order
to the clean input archive. The Maven Wrapper could not download Maven 3.9.11
here; no new developer-side Maven/CI success is asserted.

| Gate | Status |
|---|---|
| Engine foundation coverage | Matrix above, 191 direct independent checks |
| Developer Maven engine tests | Pending for increment 3, expected 191 |
| Developer full backend verify | Pending supplied result, including 5 earlier server tests |
| Final diff and developer review | Pending |
| Pull Request and CI | Pending |
| Joint approval and merge into main | Pending |

Apply from repository root on the existing feature branch after increment 2
was committed and pushed. Existing modified CharacterStatistics.java retains
CRLF, so recognize CRLF in the whitespace checker without changing git config.

```powershell
git status --short --branch
git rev-parse --short HEAD
git -c core.whitespace=cr-at-eol apply --check --whitespace=error "$env:USERPROFILE\Downloads\CHR-03-04_Check_System_03.patch"
git -c core.whitespace=cr-at-eol apply --whitespace=error "$env:USERPROFILE\Downloads\CHR-03-04_Check_System_03.patch"
git -c core.whitespace=cr-at-eol diff --check
.\backend\mvnw.cmd -f backend/pom.xml -pl game-engine -am clean test
.\backend\mvnw.cmd -f backend/pom.xml clean verify
git status --short
```

After successful local verification, review intended changes, commit/push,
open a PR against main, require green CI and both developers' review/acceptance.
Only mark CHR-03-04 Done after merge and explicit acceptance of the documented
foundation and owning-system dependencies.
