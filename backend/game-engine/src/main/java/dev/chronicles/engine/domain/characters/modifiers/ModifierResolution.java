package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.dice.*;
import java.util.*;

/** Immutable calculation result; includes provenance, not an authoritative command or saved roll. */
public record ModifierResolution(ModifierTarget.Kind kind, int base, int value,
                                 boolean hasAdvantage, boolean hasDisadvantage,
                                 List<Contribution> contributions, List<ModifierSource> suppressedSources) {
    public record Contribution(ModifierSource source, Modifier modifier) {
        public Contribution {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(modifier, "modifier");
        }
    }
    public ModifierResolution {
        Objects.requireNonNull(kind, "kind");
        contributions = List.copyOf(contributions);
        suppressedSources = List.copyOf(suppressedSources);
    }
    public RollMode rollMode() {
        requireD20();
        return RollMode.fromSources(hasAdvantage, hasDisadvantage);
    }
    public List<DiceTerm> extraDiceTerms() {
        requireD20();
        return contributions.stream().filter(c -> c.modifier() instanceof Modifier.ExtraDice)
                .map(c -> {
                    Modifier.ExtraDice extra = (Modifier.ExtraDice)c.modifier();
                    DiceTerm term = extra.term();
                    return new DiceTerm(term.count(), term.sides(), term.sign(), term.selection(),
                            c.source().applicationId() + ":" + extra.id() + ":" + term.source());
                }).toList();
    }
    /** Contains base and signed additions separately for the existing DiceService. */
    public List<RollModifier> rollModifiers() {
        requireD20();
        List<RollModifier> result = new ArrayList<>();
        result.add(new RollModifier("base", base));
        for (Contribution c : contributions) {
            if (c.modifier() instanceof Modifier.Numeric numeric) {
                result.add(new RollModifier(c.source().applicationId() + ":" + numeric.id(), numeric.amount()));
            }
        }
        return List.copyOf(result);
    }
    private void requireD20() {
        if (kind != ModifierTarget.Kind.D20) throw new IllegalStateException("Not a D20 resolution");
    }
}
