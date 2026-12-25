# Chronicles — Feat System (increments 1–6)

| Field | Value |
|---|---|
| Task | CHR-03-11 |
| Base source archive | d8f909ed3b0a9171dd18e7efe1dde58f382efef1 |
| Target branch | feature/chr-03-11-feat-system |
| Approved design | FT-01–FT-08 |
| Increment | 6 — origin and fighting-style grant sources, Homebrew validation, restore and final foundation verification |
| Status | Foundation implementation complete; developer Maven verification passed; review and merge pending |
| Date | 2026-12-26 |

## Scope

The Feat System extends the existing campaign-scoped `CharacterCatalog`.
It does not add another physical module, mutable character entity, database,
dependency or parallel feat ledger. All content still uses `DefinitionRef`
(identity plus exact revision). Approved Custom D&D definitions come from
`ApprovedCharacterContent`; Strict D&D rejects custom definitions.

### Definitions and compatibility

- `FeatureDefinition` retains the previous constructors and has optional
  `FeatRule` metadata. `FeatureKind` now distinguishes Origin, General,
  Fighting Style and Epic Boon feats. Class feature selection milestones
  are separate from the feat definitions.
- `CharacterCatalog.feats()` returns those feature definitions from the same
  pinned catalog. Legacy origin definitions without an explicit feat rule
  remain unresolved; they cannot silently become usable.
- The existing origin feat references for Acolyte, Sage, Criminal and Soldier
  are unchanged. Skilled and Magic Initiate (Druid) are SRD feats; their
  old PHB-profile IDs are retained and the definitions are now included in
  the SRD profile as well. PHB backgrounds reference these same identities.
  Increment 1 enriched selection metadata; increment 2 retains prior identities
  and does not replay saved effects.
- The SRD catalog has **17 logical feats represented by 19 definitions**.
  Magic Initiate has three explicit spell-list variants (Cleric, Druid,
  Wizard); one shared family UUID and different catalog-backed choices.
  This represents one repeatable feat with distinct allowed lists, not
  three unrelated talents. The reference profile continues to contain
  its six additional origin feat entries (Crafter, Musician, Tough, Healer,
  Lucky, Tavern Brawler), for 25 definitions total. It is not a complete PHB
  feat catalog. Of the 19 SRD definitions, ASI and Skilled currently have
  executable benefits; the remaining 17 are explicit unresolved effects.

| Category | SRD entries |
|---|---|
| Origin | Alert; Magic Initiate (three variants); Savage Attacker; Skilled |
| General | Ability Score Improvement; Grappler |
| Fighting Style | Archery; Defense; Great Weapon Fighting; Two-Weapon Fighting |
| Epic Boon | Boon of Combat Prowess; Boon of Dimensional Travel; Boon of Fate; Boon of Irresistible Offense; Boon of Spell Recall; Boon of the Night Spirit; Boon of Truesight |

### Requirements and repeatability

`FeatRule` contains a nonempty list of OR alternatives; all predicates
inside one alternative are ANDed. An unconditional feat declares one
empty requirement explicitly.

An alternative reuses the existing `Prerequisite` for total level,
permanent ability scores and acquired feature IDs, and adds:

- minimum level in each specified class (not total character level);
- required proficiency targets, with a minimum of `PROFICIENT`;
- required explicit class-feature capabilities (Fighting Style and Spellcasting).

Catalog admission validates referenced definition types and revisions, class
level limits, self-references, duplicate family/choice pairs and consistent
family categories. Existing reserved official definition IDs stay protected.
Custom definitions also cannot extend an official feat family; they may define
their own unique families. Custom variants may reference approved catalog
definitions. Custom rules configure predicates and repeatability rather than
providing executable code.

A feature capability is assigned to approved class/subclass feature
definitions when the official schedule is built, not inferred at runtime
from display names or a class name alone. In particular, Spellcasting and
Pact Magic are not conflated. Modifiers from temporary effects are not used
by this initial permanent-score prerequisite context. Any rule-specific
prerequisite exemptions must be handled explicitly by the grant
resolver, not by a generic client flag.

Repeat policies:

- `ONCE`: one acquisition of the exact identity.
- `REPEATABLE`: repeat acquisition allowed when an authorized new grant exists.
- `DISTINCT_VARIANT`: one acquisition of each approved family variant; the
  family/choice pair cannot be duplicated in the catalog.

`FeatEligibility.inspect` returns a read-only `Assessment`, including
missing predicate categories for each alternative. Its `MEETS_PREREQUISITES`
status never means that the character has an available feat grant or that
the effects are supported. Input context is trusted engine state. The
application must not accept this context from a client or AI as authority.

`CharacterState.previewFeatRequirements(featRef)` derives the context from
the actual current character, class allocation, permanent scores, proficiency
ledger and acquired feature refs. It neither mutates state nor creates or
consumes an acquisition. For prospective creation and advancement, the
owning rule services must construct the correctly ordered context.

## Increment 2 — authorized acquisitions and permanent benefits

Historical first implementation; increments 4–6 below extend grant ordering,
preview and origin sources.

- A class/subclass feat-selection milestone carries a `FeatureGrantRule.FeatGrant`.
  Official ASI and Epic Boon/eligible-feat milestones expose a feat choice;
  only effects explicitly supported by the engine are committable. The previous
  ASI increase-only input is accepted on official ASI milestones and normalized
  to the actual ASI definition. Custom content must declare its grant rule.
- A background's fixed Origin Feat is resolved during creation only if an
  executable benefit exists. Its saved milestone is owned by that background
  at level 1. A caller cannot substitute another origin feat. Increments 5–6
  expose even unresolved fixed grants in preview and add feat-granting traits
  of species and lineages; other unresolved trait effects remain blockers.
- `Selection.selectedFeat` records the actual feat reference at its authorized
  occurrence. No new mutable ledger is introduced. `acquiredFeatRefs()` returns
  distinct selected feat refs while `acquiredFeatureRefs()` retains its existing
  milestone semantics. Requirement inspection uses both. The character sheet
  exposes the actual selected feat name and reference, including a legacy ASI
  whose saved selection predates the explicit feat ID.
- The resolver uses actual prospective levels, ordinary training and previously
  or newly resolved ordinary grants before the feat. Independent ordinary choice
  groups retain their previous validation context. More than one feat grant or
  more than one ordinary ability-increase grant in one operation is blocked
  pending explicit ordering (implemented in increment 4). All validation precedes mutation; unsupported
  effects, invalid requirements, duplicate or forged selections and stale
  level-up commands fail without changing the character.
- Supported effects: **Ability Score Improvement** (existing score patterns and
  cap 20 in Strict D&D; see increment 3 for cap handling; existing constitution-dependent HP/resource recalculation) and
  **Skilled** (three distinct currently available individual skills/tools via the
  existing training profile system; repeatable at distinct authorized sources).
  Approved custom feats can use an explicit ability increase or a catalog-backed
  training profile. No free-form executable custom effect is accepted.
- Save/restore checks source ownership, occurrence, selected feat identity,
  repetition and choice shape, and exact proficiency grants per feat source.
  Training grants cannot attach to an unacquired feat. Historic ASI selections
  without an explicit feat ID remain readable; benefits are never replayed.
  Restore assumes trusted saved state; it cannot reconstruct historic
  prerequisites or historical score values from the current snapshot.
- `FeatureGrantRule`, `Selection` and `FeatureView` retain compatibility
  constructors for older engine callers. No server DTO, persistence schema,
  frontend interface, POM, or dependency is added in this increment.

## Increment 3 — campaign content modes and score limits

The campaign content mode is distinct from the existing mechanical RuleMode and from
the ten runtime GameMode values. Existing CampaignSettings constructors retain their
meaning: Strict D&D defaults to CLASSIC and Custom D&D defaults to HOMEBREW.

| Content mode | Mechanical RuleMode | Presentation |
|---|---|---|
| CLASSIC | STRICT_DND | Original definitions, no presentation override profile |
| ADAPTED | STRICT_DND | Required version-pinned approved presentation profile; official mechanics unchanged |
| HOMEBREW | CUSTOM_DND | Approved custom rule content and optional pinned presentation profile |

`CampaignContentMode` and `CampaignSettings` reject incompatible combinations.
`ApprovedCharacterPresentation` is a trusted, immutable campaign-scoped bundle
containing only display labels and optional descriptions. It is pinned by
DefinitionRef and exact ruleset revision, and the CharacterCatalog rejects
missing, mismatched or unknown-revision profiles/targets. A target must exist in
the resolved official/custom catalog. It is not a new executable rule definition.
The sheet projects names through `CharacterCatalog.displayName` while the original
name, identity, prerequisites, class schedules, selected feats and runtime snapshots
remain unchanged. `displayDescription` is a presentation accessor; labels and
descriptions must be treated as untrusted text by a frontend or AI.

The engine does not fetch or ingest a lore website, generate presentation text,
authorize approvals, expose API/UI settings, or persist profiles to storage in
this increment. Import, approval and storage are later integration work. A future
resolver must pin the exact immutable bundle and keep protected source content
out of distributed assets unless licensed.

Ability increases now use the campaign's mechanical RuleMode and the definition's
resolved provenance, not a UI value or feat name:

- Strict (Classic and Adapted): apply at most the remaining distance to the
  ability increase rule's explicit cap. Standard ASI has cap 20; other rules may
  declare their own cap (e.g., a future implemented Epic Boon with cap 30).
  19 + 2 = 20. A score already at/above the cap does not decrease. Unused
  increases are not automatically reallocated. Selection patterns and eligibility
  are still fully validated; the acquisition records the requested selection,
  and saved benefits are not replayed.
- Homebrew (Custom D&D): there is no inherited official ability-increase cap;
  the official ASI effect permits 19 + 2 = 21. An approved custom ability-increase
  definition can declare an explicit positive maximum (overflow rejects the
  operation atomically) or use `AbilityIncrease.uncapped(...)`. Ordinary
  feature-grant increases also use the same policy. Initial ability generation,
  background boosts, spell ranks and level limits are separate rules and unchanged.
- Changing the cap logic does not implement other feat benefits. Combat-related
  traits, feats and features will be integrated within the Combat System task;
  dependencies on Magic, Rest and other owning rule services remain explicit.

## Increment 4 — ordered, composite benefits

- A feat may combine an explicit permanent ability increase and a catalog-backed
  training profile as a `FeatBenefit.Composite`. Both parts must validate
  in one resolution; unsupported effect combinations still cannot be granted.
- Grants can restrict the permitted feat categories. Fixed background sources
  restrict the choice to their exact origin feat. Ordinary class and subclass
  grants may declare explicit category constraints.
- Independent ordinary choices resolve before ordinary ability increases,
  which resolve before feats. Multiple ordered milestones in either sensitive
  phase require the caller to submit the exact authorized permutation
  (`grantOrder`); phase order cannot be changed. Preview exposes
  `orderedGrantCandidates()` and `requiresGrantOrder()`. Feat prerequisites,
  score patterns, previous feats and proficiency choices use the validated
  preceding state, not unordered map/UUID iteration.
- Character creation and advancement accept the explicit order while retaining
  older overloads for operations that do not need one. Failure is atomic.

## Increment 5 — dynamic feat catalog preview

Use `CharacterState.previewFeats(expectedLevel, targetClass, subclass, request)`
for advancement or
`CharacterCreationPipeline.previewFeats(campaign,catalog,draft,trustedRolls,progression,request)`
for an initial character. Both derive the milestone from the authoritative
plan, use the proposed total level, apply the base training choices and
resolve the exact required prefix through the same grant resolver as commit.
No fake level, feat milestone, or arbitrary grant context is accepted.

`FeatPreview.Request` contains the selected milestone, earlier required
feature selections, base training selections, explicit grant order when
required, and an optional draft of the named candidate's completed training
groups. The result lists catalog identities, approved display names,
candidate status, prerequisite alternatives, complete legal ability choices
and projected scores, fixed training, and the next unselected training group.

Statuses distinguish source restriction, missing metadata, missing
prerequisites, prior acquisition, unresolved benefit, no ability or training
choices, invalid training selection, required training choices and availability.
A training group is evaluated after the preceding groups, in resolver order:
its individual candidates are legal now, not a guarantee that every possible
combination will satisfy all subsequent groups. `AVAILABLE` requires an
executable benefit, at least one valid ability choice if applicable, and
resolved training choices. Global creation/advancement blockers remain in
the result and always prevent actual commit. Preview is informational, not
an authorization or a reservation.

## Increment 6 — source completion and validation

The current domain-supported feat-grant sources are:

| Source | Authorized choice | Current execution |
|---|---|---|
| Background | Its exact declared Origin Feat at level 1 | Supported benefits only |
| Human / Versatile | Origin Feat, at level 1 | Supported benefits only |
| Approved Homebrew species or lineage trait | Explicit fixed or selectable Origin Feat at level 1 | Supported benefits only |
| Class/subclass ASI or explicitly approved feat milestone | Eligible feat and any declared category restriction | Supported benefits only |
| Fighting Style / Additional Fighting Style | Fighting Style Feat only | Official style effects unresolved; approved supported custom benefits allowed |
| Class level-19 Epic Boon milestone | Epic Boon or another eligible feat | Official boons unresolved; another eligible supported feat may resolve |

Species and lineage grants use their actual origin owner, level 1 and the
declared trait reference as the milestone. They are not independent player
awards. A Homebrew trait must explicitly declare `ORIGIN_FEAT_CHOICE` and
its Origin-only grant rule; a fixed ref must resolve to a valid Origin Feat.
Ordinary species/lineage effects remain outside this acquisition foundation.
A lineage cannot duplicate a feat-granting trait of its parent species;
two deliberate grants require distinct declared trait identities.
The background, species and lineage occurrences enter the same ordered
resolver, preserving repeatability and prerequisites.

The designated Fighting Style choice feature supplies the Fighting Style
prerequisite capability for its own authorized category-scoped selection.
A generic grant, a display name, or an unrelated class cannot manufacture
this capability. Official Fighting Style benefits are still not executable;
the capability does not make their combat effects available. The existing
level-19 Epic Boon source remains a choice, not an automatic effect or
additional character level.

Homebrew catalog validation additionally rejects wrong/unknown fixed-feat
identities, wrong category or capability on special grant sources, a
duplicated lineage grant source, a standalone feat training profile not
referenced by that feat's actual benefit, and independent training attached
to a feat-selection milestone. Custom content remains campaign-scoped and
cannot overwrite reserved official identities. No executable snippets,
arbitrary game-state mutations or client-defined grant sources are accepted.

Trusted snapshot restore requires matching starting origin grants and
ownership, exact source identity/revision, declared occurrence, category,
repeat policy, structural choices and training ledger. Origin grants are
checked at their actual level-one allocation; later levels cannot justify
backdated origin acquisitions. Other saved level predicates must at least
be possible at the attained allocation. Effects are not replayed; current
permanent scores and resource balances remain authoritative. This cannot
prove all historic scores, eligibility or ordered choices from a current
snapshot alone and is not a public save-import security validator.

## Foundation acceptance coverage (FT-01–FT-08)

| Decision | Domain coverage |
|---|---|
| FT-01 Dynamic catalog | Same pinned catalog, versioned refs and custom definitions; current SRD and partial reference profile |
| FT-02 Acquisition | Authorized origin and class/subclass occurrences, atomic commit |
| FT-03 Eligibility | Structured alternatives, level, scores, class requirements, proficiencies and acquired capabilities |
| FT-04 Selection / repetition | Exact variants and source restrictions; repeat policies and ordered choices |
| FT-05 Mechanical effects | Permanent ASI, Skilled, supported Homebrew ability/training/composite effects; other effects explicitly deferred |
| FT-06 State | Actual selected refs, source occurrence, choices, proficiency ledger and trusted runtime snapshot/restore (not database persistence) |
| FT-07 Strict / Custom | Classic, Adapted, Homebrew; pinned display-only adaptation, rule-specific caps and scoped validated custom definitions |
| FT-08 Completeness / license | SRD fact catalog and attribution; no claim of complete official PHB catalog or executable rules |

## Explicitly deferred

The scope of CHR-03-11 is the feat foundation, not the complete implementation
of every official feat effect. The following remain required in the owning
systems rather than silently becoming obtainable:

1. Combat System: combat feats, fighting-style effects, combat-related
   species traits and class features; condition/action/timing integration.
2. Magic & Effect System: Magic Initiate and spell/trigger effects, including
   relevant Epic Boons. Other remaining effects depend on Dice, Checks,
   Rest, Inventory or their corresponding owning systems. Implement each
   complete benefit before making it committable.
3. Further licensed official reference-profile content and optional
   post-level-20 feat award policies (no automatic extra grant and no
   change to the strict level-20 maximum here). Homebrew progression above
   20 requires the separately approved progression rules.
4. Server authorization, database serialization/migrations, Godot choice UI,
   full save/import and end-to-end lifecycle. Current snapshots are domain
   objects; no disk/database persistence or AI lore import/approval workflow
   is added by CHR-03-11.

The current official creation pipeline can still be blocked by mandatory
starting equipment, ordinary species features, class features or spells.
Neither preview nor confirmation bypasses those blockers.

## Sources and attribution

Rules facts and SRD scope: System Reference Document 5.2.1, Feats,
pages 87–89, https://www.dndbeyond.com/srd and
https://media.dndbeyond.com/compendium-images/srd/5.2/SRD_CC_v5.2.1.pdf.

This work includes material from the System Reference Document 5.2.1
("SRD 5.2.1") by Wizards of the Coast LLC, available at
https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the
Creative Commons Attribution 4.0 International License, available at
https://creativecommons.org/licenses/by/4.0/legalcode.

Metadata is independently represented; no non-SRD feat descriptions or
artwork are copied. Optional non-SRD reference-profile material remains
separate and subject to license review before distribution.

## Verification and acceptance

| Increment | Game Engine checks | Local developer Maven result |
|---|---:|---|
| 1 | 201 | 201 engine tests, success |
| 2 | 209 | Intermediate direct Java checks |
| 3 | 214 | 214 engine tests, success |
| 4 | 221 | 221 engine + 5 server, success (226 total) |
| 5 | 228 | 228 engine + 5 server, success (233 total) |
| 6 | 235 | 235 engine + 5 server, success (240 total; 2026-12-26, 14.353 s) |

The direct Java 21 harness compiles production and check sources and invokes
the same check methods used by all JUnit test wrappers. Increment 6 adds
seven tests for Human and Fighting Style sources; ordered Homebrew origin
benefits, progression and restore; forged/omitted origin occurrences;
catalog validation; capability authorization; level-19 boon availability
without unresolved effects; and rejecting backdated level-two origin feats.
The full direct run passed: 235 checks, zero failures. Patch applicability
and an identical replay are verified from increment 5. No dependencies, POM,
server or frontend files are changed by increment 6.

Local developer verification from the repository root:

```powershell
git status --short --branch
git -c core.whitespace=cr-at-eol diff --check
.\backend\mvnw.cmd -f backend/pom.xml clean test
```

Both developers' acceptance, feature
branch commit/push, Pull Request, CI and review/merge remain pending.
Do not mark the complete feat effects, full official creation or CHR-03-11
as accepted/merged until these checks and the agreed foundation acceptance
are confirmed.
