package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.characters.Ability;
import dev.chronicles.engine.domain.common.DomainValidation;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Locale;
import java.util.Objects;

/** Stable rule-facing key, not a display label. New targets need no enum changes. */
public record ModifierTarget(Kind kind, String id) {
    public enum Kind { VALUE, D20 }
    public static final ModifierTarget ARMOR_CLASS = value("combat.armor_class");
    public static final ModifierTarget WALK_SPEED = value("movement.walk_speed");
    public static final ModifierTarget D20_TEST = d20("roll.d20");
    public static final ModifierTarget ABILITY_CHECK = d20("roll.ability_check");
    public static final ModifierTarget SAVING_THROW = d20("roll.saving_throw");
    public static final ModifierTarget ATTACK_ROLL = d20("roll.attack");
    public static final ModifierTarget INITIATIVE = d20("roll.initiative");

    public ModifierTarget {
        Objects.requireNonNull(kind, "kind");
        id = key(id);
    }
    static String key(String id) {
        String normalized = DomainValidation.nonBlank(id, "modifier key");
        if (!normalized.matches("[a-z][a-z0-9_.:-]*")) throw new IllegalArgumentException("Invalid modifier key: " + id);
        return normalized;
    }
    public static ModifierTarget value(String id) { return new ModifierTarget(Kind.VALUE, id); }
    public static ModifierTarget d20(String id) { return new ModifierTarget(Kind.D20, id); }
    public static ModifierTarget ability(Ability ability) {
        return value("ability." + abilityKey(ability));
    }
    public static ModifierTarget abilityCheck(Ability ability) {
        return d20("roll.ability_check." + abilityKey(ability));
    }
    public static ModifierTarget savingThrow(Ability ability) {
        return d20("roll.saving_throw." + abilityKey(ability));
    }
    public static ModifierTarget skill(DefinitionRef skill) {
        Objects.requireNonNull(skill, "skill");
        return d20("roll.skill." + skill.id() + "." + skill.revision());
    }
    public static ModifierTarget tool(DefinitionRef tool) {
        Objects.requireNonNull(tool, "tool");
        return d20("roll.tool." + tool.id() + "." + tool.revision());
    }
    private static String abilityKey(Ability ability) {
        return Objects.requireNonNull(ability).name().toLowerCase(Locale.ROOT);
    }
}
