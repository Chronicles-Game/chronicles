package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.modifiers.ModifierTarget.*;
import static dev.chronicles.engine.domain.characters.modifiers.ModifierCondition.ALWAYS;
import static dev.chronicles.engine.domain.characters.modifiers.Modifier.Operation.*;
import static dev.chronicles.engine.domain.characters.modifiers.ModifierSource.Kind.*;

public final class ModifierSystemChecks {
    private static ModifierContext context(RuleMode mode, Set<String> facts) {
        return new ModifierContext(new Campaign(UUID.randomUUID(), "Modifiers",
                new CampaignSettings(new RuleSetRef("dnd-2024", "5.2.1", mode), 20, Optional.empty()),
                GameMode.EXPLORATION), UUID.randomUUID(), facts);
    }
    private static ModifierContext context() { return context(RuleMode.STRICT_DND, Set.of()); }
    private static DefinitionRef def() { return new DefinitionRef(UUID.randomUUID(), 1); }
    private static ModifierSource source(ModifierContext c, ModifierSource.Kind kind, DefinitionRef def) {
        return new ModifierSource(c.campaign().id(), c.targetId(), UUID.randomUUID(), kind, def);
    }
    private static ModifierBundle bundle(ModifierContext c, ModifierSource.Kind kind, Modifier... modifiers) {
        return new ModifierBundle(source(c, kind, def()), Optional.empty(), 0, 0, List.of(modifiers));
    }
    private static Modifier.Numeric add(String id, ModifierTarget target, int value) {
        return new Modifier.Numeric(id, target, ALWAYS, ADD, value, 0);
    }
    private static Modifier.Numeric num(String id, ModifierTarget target, Modifier.Operation op, int value, int priority) {
        return new Modifier.Numeric(id, target, ALWAYS, op, value, priority);
    }
    private static ModifierResolution scalar(ModifierContext c, int base, ModifierTarget target, ModifierBundle... sources) {
        return ModifierResolver.resolve(c, base, Set.of(target), List.of(sources));
    }
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("Expected rejection");
    }

    public static void independentBonusesAndPenaltiesStackByTarget() {
        var c = context();
        var armor = bundle(c, EQUIPMENT, add("armor", ARMOR_CLASS, 2));
        var feature = bundle(c, CLASS_FEATURE, add("ac", ARMOR_CLASS, 1), add("speed", WALK_SPEED, 10));
        var penalty = bundle(c, ACTIVE_EFFECT, add("penalty", ARMOR_CLASS, -2));
        var result = scalar(c, 15, ARMOR_CLASS, armor, feature, penalty);
        equal(16, result.value());
        equal(3, result.contributions().size());
        equal(40, scalar(c, 30, WALK_SPEED, armor, feature, penalty).value());
        equal(15, scalar(c, 15, ARMOR_CLASS).value());
    }

    public static void sameSpellUsesStrongestWholeBundleThenMostRecent() {
        var c = context();
        var spell = def();
        var strong = new ModifierBundle(source(c, SPELL, spell), Optional.empty(), 4, 1,
                List.of(add("ac", ARMOR_CLASS, 4)));
        // A later revision of the same spell still cannot stack with itself.
        var weak = new ModifierBundle(source(c, SPELL, new DefinitionRef(spell.id(), 2)), Optional.empty(), 2, 99,
                List.of(add("ac", ARMOR_CLASS, 2), add("speed", WALK_SPEED, 20)));
        var different = bundle(c, SPELL, add("other", ARMOR_CLASS, 3));
        equal(17, scalar(c, 10, ARMOR_CLASS, strong, weak, different).value());
        equal(List.of(weak.source()), scalar(c, 10, ARMOR_CLASS, strong, weak).suppressedSources());
        // Select the entire strongest source, not individual stats from different applications.
        equal(30, scalar(c, 30, WALK_SPEED, strong, weak).value());
        equal(50, scalar(c, 30, WALK_SPEED, weak).value());
        var recent = new ModifierBundle(source(c, SPELL, spell), Optional.empty(), 4, 2,
                List.of(add("ac", ARMOR_CLASS, 5)));
        equal(15, scalar(c, 10, ARMOR_CLASS, strong, weak, recent).value());
        var ambiguous = new ModifierBundle(source(c, SPELL, spell), Optional.empty(), 4, 2,
                List.of(add("ac", ARMOR_CLASS, 1)));
        reject(() -> scalar(c, 10, ARMOR_CLASS, strong, recent, ambiguous));
        reject(() -> new ModifierBundle(strong.source(), Optional.of("different"), 4, 1, strong.modifiers()));
    }

    public static void exclusiveGroupsWorkAcrossExplicitSources() {
        var c = context();
        var first = new ModifierBundle(source(c, EQUIPMENT, def()), Optional.of("defense.family"), 2, 1,
                List.of(add("ac", ARMOR_CLASS, 2)));
        var other = new ModifierBundle(source(c, FEAT, def()), Optional.of("defense.family"), 3, 2,
                List.of(add("ac", ARMOR_CLASS, 3)));
        var stack = bundle(c, ACTIVE_EFFECT, add("ac", ARMOR_CLASS, 1));
        equal(14, scalar(c, 10, ARMOR_CLASS, first, other, stack).value());
        equal(List.of(first.source()), scalar(c, 10, ARMOR_CLASS, first, other, stack).suppressedSources());
    }

    public static void conditionalFactsAreRequiredAndForbidden() {
        var c = context(RuleMode.STRICT_DND, Set.of("attack.melee", "target.dragon"));
        var condition = new ModifierCondition(Set.of("attack.melee", "target.dragon"), Set.of("target.hidden"));
        var conditional = bundle(c, CLASS_FEATURE, new Modifier.Numeric("situational", ATTACK_ROLL, condition, ADD, 3, 0));
        equal(8, scalar(c, 5, ATTACK_ROLL, conditional).value());
        var missing = new ModifierContext(c.campaign(), c.targetId(), Set.of("attack.melee"));
        var forbidden = new ModifierContext(c.campaign(), c.targetId(), Set.of("attack.melee", "target.dragon", "target.hidden"));
        equal(5, scalar(missing, 5, ATTACK_ROLL, conditional).value());
        equal(5, scalar(forbidden, 5, ATTACK_ROLL, conditional).value());
        reject(() -> new ModifierCondition(Set.of("same"), Set.of("same")));
    }

    public static void replacementPrecedenceAndBoundsAreExplicit() {
        var c = context();
        var sources = bundle(c, EQUIPMENT,
                num("lower", ARMOR_CLASS, SET_BASE, 11, 1),
                num("higher", ARMOR_CLASS, SET_BASE, 16, 2),
                num("bonus", ARMOR_CLASS, ADD, 3, 0),
                num("floor", ARMOR_CLASS, MINIMUM, 14, 0),
                num("cap", ARMOR_CLASS, MAXIMUM, 18, 0));
        equal(18, scalar(c, 10, ARMOR_CLASS, sources).value());
        equal(10, scalar(c, 10, ARMOR_CLASS, bundle(c, EQUIPMENT,
                num("floor", ARMOR_CLASS, MINIMUM, 10, 0), add("down", ARMOR_CLASS, -8))).value());
        reject(() -> scalar(c, 10, ARMOR_CLASS, bundle(c, EQUIPMENT,
                num("first", ARMOR_CLASS, SET_BASE, 10, 1), num("second", ARMOR_CLASS, SET_BASE, 12, 1))));
        reject(() -> scalar(c, 10, ARMOR_CLASS, bundle(c, EQUIPMENT,
                num("floor", ARMOR_CLASS, MINIMUM, 20, 0), num("cap", ARMOR_CLASS, MAXIMUM, 10, 0))));
        reject(() -> scalar(c, Integer.MAX_VALUE, ARMOR_CLASS, bundle(c, EQUIPMENT, add("up", ARMOR_CLASS, 1))));
        equal(20, scalar(c, Integer.MAX_VALUE, ARMOR_CLASS, bundle(c, EQUIPMENT,
                add("up", ARMOR_CLASS, 1), num("cap", ARMOR_CLASS, MAXIMUM, 20, 0))).value());
        reject(() -> num("bad", ATTACK_ROLL, SET_BASE, 20, 1));
        reject(() -> num("bad", ARMOR_CLASS, ADD, 2, 1));
    }

    public static void d20SourcesCancelAndExtraDiceReachDiceServiceWithoutRerolling() {
        var c = context();
        var extra = bundle(c, SPELL, new Modifier.ExtraDice("extra", D20_TEST, ALWAYS, new DiceTerm(1,4)),
                add("bonus", ABILITY_CHECK, 2));
        var advA = bundle(c, CIRCUMSTANCE, new Modifier.RollTrait("adv", D20_TEST, ALWAYS, Modifier.Trait.ADVANTAGE));
        var advB = bundle(c, FEAT, new Modifier.RollTrait("adv", ABILITY_CHECK, ALWAYS, Modifier.Trait.ADVANTAGE));
        var dis = bundle(c, ACTIVE_EFFECT, new Modifier.RollTrait("dis", D20_TEST, ALWAYS, Modifier.Trait.DISADVANTAGE));
        var result = scalar(c, 3, ABILITY_CHECK, extra, advA, advB, dis);
        equal(true, result.hasAdvantage()); equal(true, result.hasDisadvantage());
        equal(RollMode.NORMAL, result.rollMode());
        equal(5, result.value());
        equal(1, result.extraDiceTerms().size());
        equal(2, result.rollModifiers().size());
        var adv = scalar(c, 3, ABILITY_CHECK, extra, advA, advB);
        equal(RollMode.ADVANTAGE, adv.rollMode());
        equal(RollMode.DISADVANTAGE, scalar(c, 3, ABILITY_CHECK, dis).rollMode());
        int[] draws = {0};
        var dice = new DiceService(sides -> { draws[0]++; return sides == 20 ? 10 : 4; });
        var rolled = dice.rollD20(result.rollMode(), result.extraDiceTerms(), result.rollModifiers());
        equal(2, draws[0]); equal(19L, rolled.total());
        equal(true, result.extraDiceTerms().getFirst().source().contains(extra.source().applicationId().toString()));
        reject(() -> new Modifier.RollTrait("bad", ARMOR_CLASS, ALWAYS, Modifier.Trait.ADVANTAGE));
    }

    public static void duplicateSpellDiceDoNotStackButDifferentSpellsCan() {
        var c = context();
        var spell = def();
        var older = new ModifierBundle(source(c, SPELL, spell), Optional.empty(), 1, 1,
                List.of(new Modifier.ExtraDice("bonus", D20_TEST, ALWAYS, new DiceTerm(1,4))));
        var newer = new ModifierBundle(source(c, SPELL, spell), Optional.empty(), 1, 2,
                List.of(new Modifier.ExtraDice("bonus", D20_TEST, ALWAYS, new DiceTerm(1,4))));
        var other = bundle(c, SPELL, new Modifier.ExtraDice("penalty", D20_TEST, ALWAYS,
                new DiceTerm(1,4,-1,DiceSelection.all(),"penalty")));
        var resolution = scalar(c, 2, SAVING_THROW, older, newer, other);
        equal(2, resolution.extraDiceTerms().size());
        equal(List.of(older.source()), resolution.suppressedSources());
        equal(1L, resolution.extraDiceTerms().stream().filter(term -> term.sign() == 1).count());
        equal(1L, resolution.extraDiceTerms().stream().filter(term -> term.sign() == -1).count());
        var dice = new DiceService(sides -> sides == 20 ? 10 : 4);
        equal(12L, dice.rollD20(resolution.rollMode(), resolution.extraDiceTerms(), resolution.rollModifiers()).total());
        equal(1, scalar(c, 2, SAVING_THROW, older).extraDiceTerms().size());
    }

    public static void abilityProjectionFeedsD20WithoutChangingBaseScores() {
        var c = context();
        var scores = new AbilityScores(10, 12, 14, 10, 10, 10);
        var mods = bundle(c, EQUIPMENT, add("strength", ability(Ability.STRENGTH), 4), add("attack", ATTACK_ROLL, 1));
        equal(14, CharacterStatistics.effectiveAbilityScore(scores, Ability.STRENGTH, c, List.of(mods)));
        var result = CharacterStatistics.resolveD20(scores, Ability.STRENGTH, 2, ProficiencyRank.PROFICIENT,
                c, Set.of(ATTACK_ROLL), List.of(mods));
        equal(5, result.value());
        equal(10, scores.strength());
        equal(0, CharacterStatistics.abilityModifier(scores, Ability.STRENGTH));
        reject(() -> CharacterStatistics.effectiveAbilityScore(scores, Ability.STRENGTH, c,
                List.of(bundle(c, ACTIVE_EFFECT, add("drain", ability(Ability.STRENGTH), -10)))));
    }

    public static void sourceScopeDuplicateAndKindAreValidated() {
        var c = context();
        var source = bundle(c, FEAT, add("bonus", ARMOR_CLASS, 2));
        reject(() -> scalar(c, 10, ARMOR_CLASS, source, source));
        reject(() -> scalar(context(), 10, ARMOR_CLASS, source));
        reject(() -> scalar(new ModifierContext(c.campaign(), UUID.randomUUID(), Set.of()), 10, ARMOR_CLASS, source));
        reject(() -> new ModifierBundle(source.source(), Optional.empty(), 0, 0,
                List.of(add("same", ARMOR_CLASS, 1), add("same", WALK_SPEED, 1))));
        reject(() -> ModifierResolver.resolve(c, 10, Set.of(ARMOR_CLASS, WALK_SPEED), List.of(source)));
        reject(() -> ModifierResolver.resolve(c, 10, Set.of(ARMOR_CLASS, ATTACK_ROLL), List.of(source)));
        reject(() -> ModifierResolver.resolve(c, 10, Set.of(), List.of(source)));
    }

    public static void dynamicTargetsAndHomebrewRespectRulesMode() {
        var target = value("custom.astral_resonance");
        var custom = context(RuleMode.CUSTOM_DND, Set.of());
        equal(8, scalar(custom, 5, target, bundle(custom, HOMEBREW, add("homebrew", target, 3))).value());
        var strict = context();
        reject(() -> scalar(strict, 5, target, bundle(strict, HOMEBREW, add("homebrew", target, 3))));
        equal(5, scalar(strict, 5, target).value());
    }

    public static void resultsAreDeterministicAndInputsAreImmutable() {
        var c = context();
        var a = bundle(c, FEAT, add("bonus", ARMOR_CLASS, 2));
        var b = bundle(c, EQUIPMENT, add("bonus", ARMOR_CLASS, 3));
        equal(scalar(c, 10, ARMOR_CLASS, a, b), scalar(c, 10, ARMOR_CLASS, b, a));
        List<Modifier> input = new ArrayList<>(List.of(add("ac", ARMOR_CLASS, 1)));
        var immutable = new ModifierBundle(source(c, EQUIPMENT, def()), Optional.empty(), 0, 0, input);
        input.add(add("other", ARMOR_CLASS, 99));
        equal(11, scalar(c, 10, ARMOR_CLASS, immutable).value());
        var result = scalar(c, 10, ARMOR_CLASS, immutable);
        try {
            result.contributions().clear();
            throw new AssertionError("Expected immutable resolution");
        } catch (UnsupportedOperationException expected) { }
    }
}
