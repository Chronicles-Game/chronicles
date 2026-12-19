package dev.chronicles.engine.domain;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.*;
import dev.chronicles.engine.domain.combat.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.DiceRoll;
import dev.chronicles.engine.domain.effects.*;
import dev.chronicles.engine.domain.inventory.*;
import dev.chronicles.engine.domain.magic.*;
import dev.chronicles.engine.domain.rules.*;
import dev.chronicles.engine.domain.world.*;

import java.util.*;

/**
 * Shared, framework-independent checks, also invoked individually by JUnit.
 * The main entry point permits running the same assertions on a bare JDK.
 */
final class DomainChecks {
    private DomainChecks() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void rejects(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private static void immutable(Runnable operation) {
        try {
            operation.run();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError("Collection was externally mutable");
    }

    static void definitionVersionIsPositive() {
        UUID id = UUID.randomUUID();
        rejects(() -> new DefinitionRef(id, 0));
        check(!new DefinitionRef(id, 1).equals(new DefinitionRef(id, 2)),
                "Two revisions must have distinct references");
    }

    static void strictRulesLimitLevelAndRejectHomebrewProgression() {
        RuleSetRef strict = new RuleSetRef("dnd-2024", "srd-5.2.1", RuleMode.STRICT_DND);
        new CampaignSettings(strict, 20, Optional.empty());
        rejects(() -> new CampaignSettings(strict, 21, Optional.empty()));
        rejects(() -> new CampaignSettings(strict, 0, Optional.empty()));
        rejects(() -> new CampaignSettings(strict, 20,
                Optional.of(new DefinitionRef(UUID.randomUUID(), 1))));
    }

    static void customRulesRequireProgressionReferenceAboveTwenty() {
        RuleSetRef custom = new RuleSetRef("custom", "1", RuleMode.CUSTOM_DND);
        rejects(() -> new CampaignSettings(custom, 21, Optional.empty()));
        CampaignSettings settings = new CampaignSettings(custom, 35,
                Optional.of(new DefinitionRef(UUID.randomUUID(), 1)));
        check(settings.maxCharacterLevel() == 35, "Custom level cap was truncated");
    }

    static void hitPointsAreBounded() {
        HitPoints hp = new HitPoints(17, 0, 40);
        check(hp.current() == 0 && hp.temporary() == 40,
                "Zero current HP or temporary HP above maximum was lost");
        rejects(() -> new HitPoints(17, 18, 0));
        rejects(() -> new HitPoints(17, -1, 0));
        rejects(() -> new HitPoints(17, 1, -1));
        rejects(() -> new HitPoints(0, 0, 0));
    }

    static void abilityScoresAndProgressionRejectInvalidValues() {
        rejects(() -> new AbilityScores(0, 10, 10, 10, 10, 10));
        rejects(() -> new CharacterProgression(0, 0));
        rejects(() -> new CharacterProgression(1, -1));
        check(new CharacterProgression(35, 100000).level() == 35,
                "Character snapshot incorrectly applies Strict cap without campaign context");
    }

    static void inventoryPreservesIdentityAndDefensiveCopies() {
        UUID campaign = UUID.randomUUID();
        ItemDefinition definition = new ItemDefinition(new DefinitionRef(UUID.randomUUID(), 1), "Lantern");
        ItemInstance first = new ItemInstance(UUID.randomUUID(), campaign, definition.ref(), 1);
        ItemInstance second = new ItemInstance(UUID.randomUUID(), campaign, definition.ref(), 1);
        List<ItemInstance> source = new ArrayList<>(List.of(first, second));
        Inventory inventory = new Inventory(campaign, source);
        source.clear();
        check(inventory.items().size() == 2, "Caller changed inventory through original list");
        check(!first.id().equals(second.id()) && first.definition().equals(second.definition()),
                "Independent item instances should share only their definition");
        immutable(() -> inventory.items().clear());
        rejects(() -> new Inventory(campaign, List.of(first, first)));
        rejects(() -> new Inventory(UUID.randomUUID(), List.of(first)));
        rejects(() -> new ItemInstance(UUID.randomUUID(), campaign, definition.ref(), 0));
    }

    static void campaignValidatesCharacterOwnershipAndLevelCap() {
        UUID campaignId = UUID.randomUUID();
        Campaign campaign = new Campaign(campaignId, "Test",
                new CampaignSettings(new RuleSetRef("dnd-2024", "srd-5.2.1", RuleMode.STRICT_DND),
                        5, Optional.empty()), GameMode.EXPLORATION);
        campaign.validateCharacter(character(campaignId, 5));
        rejects(() -> campaign.validateCharacter(character(campaignId, 6)));
        rejects(() -> campaign.validateCharacter(character(UUID.randomUUID(), 5)));
        rejects(() -> new PlayerCharacter(UUID.randomUUID(), campaignId, "Test",
                new AbilityScores(10, 10, 10, 10, 10, 10), new HitPoints(10, 10, 0),
                new CharacterProgression(1, 0), new Inventory(UUID.randomUUID(), List.of())));
    }

    private static PlayerCharacter character(UUID campaignId, int level) {
        return new PlayerCharacter(UUID.randomUUID(), campaignId, "Test",
                new AbilityScores(10, 10, 10, 10, 10, 10), new HitPoints(10, 10, 0),
                new CharacterProgression(level, 0), new Inventory(campaignId, List.of()));
    }

    static void creatureInstancesHaveIndependentState() {
        UUID campaign = UUID.randomUUID();
        CreatureDefinition definition = new CreatureDefinition(new DefinitionRef(UUID.randomUUID(), 1), "Ash wisp");
        CreatureInstance a = new CreatureInstance(UUID.randomUUID(), campaign, definition.ref(), "First",
                new HitPoints(8, 8, 0));
        CreatureInstance b = new CreatureInstance(UUID.randomUUID(), campaign, definition.ref(), "Second",
                new HitPoints(8, 2, 0));
        check(!a.id().equals(b.id()) && a.definition().equals(b.definition()), "Creature identity lost");
        check(a.hitPoints().current() == 8 && b.hitPoints().current() == 2, "Creature HP was shared");
    }

    static void combatOrderIsImmutableAndValid() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        List<UUID> order = new ArrayList<>(List.of(first, second));
        CombatEncounter encounter = new CombatEncounter(UUID.randomUUID(), UUID.randomUUID(), order,
                new TurnState(2, 1));
        order.clear();
        check(encounter.currentParticipantId().equals(second), "Wrong active participant");
        immutable(() -> encounter.initiativeOrder().clear());
        rejects(() -> new CombatEncounter(UUID.randomUUID(), UUID.randomUUID(), List.of(first, first),
                new TurnState(1, 0)));
        rejects(() -> new CombatEncounter(UUID.randomUUID(), UUID.randomUUID(), List.of(first),
                new TurnState(1, 1)));
        rejects(() -> new CombatEncounter(UUID.randomUUID(), UUID.randomUUID(), List.of(),
                new TurnState(1, 0)));
        rejects(() -> new TurnState(0, 0));
        rejects(() -> new TurnState(1, -1));
    }

    static void diceResultsMustMatchDieSides() {
        List<Integer> faces = new ArrayList<>(List.of(1, 20));
        DiceRoll roll = new DiceRoll(20, faces);
        faces.clear();
        check(roll.faces().equals(List.of(1, 20)), "Original list mutated dice result");
        immutable(() -> roll.faces().clear());
        rejects(() -> new DiceRoll(20, List.of(21)));
        rejects(() -> new DiceRoll(20, List.of(0)));
        rejects(() -> new DiceRoll(1, List.of(1)));
        rejects(() -> new DiceRoll(6, List.of()));
    }

    static void magicAndEffectsRetainVersionedDefinitions() {
        DefinitionRef spellRef = new DefinitionRef(UUID.randomUUID(), 3);
        SpellDefinition spell = new SpellDefinition(spellRef, "Cinder light");
        check(spell.ref().revision() == 3, "Spell version was lost");
        UUID pool = UUID.randomUUID();
        SpellSlotPool slots = new SpellSlotPool(pool, 2, 3, 1);
        check(slots.available() == 1, "Available spell slots lost");
        rejects(() -> new SpellSlotPool(pool, 2, 3, 4));
        rejects(() -> new SpellSlotPool(pool, 2, 3, -1));
        rejects(() -> new SpellSlotPool(pool, 0, 3, 1));
        rejects(() -> new SpellSlotPool(pool, 2, -1, 0));
        DefinitionRef effectRef = new DefinitionRef(UUID.randomUUID(), 2);
        EffectDefinition effect = new EffectDefinition(effectRef, "Frost ward");
        UUID target = UUID.randomUUID();
        ActiveEffect active = new ActiveEffect(UUID.randomUUID(), UUID.randomUUID(), effect.ref(), target);
        check(active.targetId().equals(target) && active.definition().equals(effectRef),
                "Effect was not tied to the target and definition revision");
    }

    static void tacticalMapRejectsOutOfBoundsAndCopiesCells() {
        GridPosition position = new GridPosition(1, 1);
        Map<GridPosition, MapCell> source = new HashMap<>();
        source.put(position, new MapCell(false));
        TacticalMap map = new TacticalMap(UUID.randomUUID(), UUID.randomUUID(), 2, 2, source);
        source.clear();
        check(map.cells().get(position).traversable() == false, "Obstacle disappeared");
        check(!map.cells().containsKey(new GridPosition(0, 0)), "Unknown cell was silently invented");
        immutable(() -> map.cells().clear());
        rejects(() -> new GridPosition(-1, 0));
        rejects(() -> new TacticalMap(UUID.randomUUID(), UUID.randomUUID(), 2, 2,
                Map.of(new GridPosition(2, 0), new MapCell(true))));
        rejects(() -> new TacticalMap(UUID.randomUUID(), UUID.randomUUID(), 0, 2, Map.of()));
    }

    static void namesAndVersionsCannotBeBlank() {
        DefinitionRef definition = new DefinitionRef(UUID.randomUUID(), 1);
        rejects(() -> new ItemDefinition(definition, "  "));
        rejects(() -> new RuleSetRef("dnd-2024", " ", RuleMode.STRICT_DND));
        rejects(() -> new Location(UUID.randomUUID(), UUID.randomUUID(), ""));
    }

    public static void main(String[] args) {
        List<Runnable> checks = List.of(
                DomainChecks::definitionVersionIsPositive,
                DomainChecks::strictRulesLimitLevelAndRejectHomebrewProgression,
                DomainChecks::customRulesRequireProgressionReferenceAboveTwenty,
                DomainChecks::hitPointsAreBounded,
                DomainChecks::abilityScoresAndProgressionRejectInvalidValues,
                DomainChecks::inventoryPreservesIdentityAndDefensiveCopies,
                DomainChecks::campaignValidatesCharacterOwnershipAndLevelCap,
                DomainChecks::creatureInstancesHaveIndependentState,
                DomainChecks::combatOrderIsImmutableAndValid,
                DomainChecks::diceResultsMustMatchDieSides,
                DomainChecks::magicAndEffectsRetainVersionedDefinitions,
                DomainChecks::tacticalMapRejectsOutOfBoundsAndCopiesCells,
                DomainChecks::namesAndVersionsCannotBeBlank);
        for (int i = 0; i < checks.size(); i++) {
            checks.get(i).run();
            System.out.println("PASS check " + (i + 1));
        }
        System.out.println("Domain checks passed: " + checks.size() + "/" + checks.size());
    }
}
