package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.modifiers.ModifierResolution.Contribution;

/** Pure calculation on already-authorized active sources. No durations, effects, rolls or state mutations. */
public final class ModifierResolver {
    private ModifierResolver() {}

    /**
     * For a single scalar use one VALUE target. D20 queries may combine broad
     * and narrow targets: a contribution is considered once, not once per target.
     */
    public static ModifierResolution resolve(ModifierContext context, int base, Set<ModifierTarget> targets,
                                             Collection<ModifierBundle> bundles) {
        Objects.requireNonNull(context, "context");
        targets = Set.copyOf(targets);
        if (targets.isEmpty()) throw new IllegalArgumentException("Missing modifier target");
        ModifierTarget.Kind kind = targets.iterator().next().kind();
        if (targets.stream().anyMatch(t -> t.kind() != kind) ||
                kind == ModifierTarget.Kind.VALUE && targets.size() != 1) {
            throw new IllegalArgumentException("Incompatible modifier targets");
        }

        if (kind == ModifierTarget.Kind.D20) {
            Set<ModifierTarget> expanded = new HashSet<>(targets);
            expanded.add(ModifierTarget.D20_TEST);
            targets = Set.copyOf(expanded);
        }

        // Select complete source bundles BEFORE filtering by stat or situation.
        List<ModifierBundle> active = List.copyOf(bundles);
        Set<UUID> seen = new HashSet<>();
        Map<String, List<ModifierBundle>> groups = new HashMap<>();
        List<ModifierBundle> chosen = new ArrayList<>();
        List<ModifierSource> excluded = new ArrayList<>();
        for (ModifierBundle bundle : active) {
            ModifierSource source = bundle.source();
            if (!source.campaignId().equals(context.campaign().id()) || !source.targetId().equals(context.targetId())) {
                throw new IllegalArgumentException("Modifier source belongs to another campaign or entity");
            }
            if (source.kind() == ModifierSource.Kind.HOMEBREW
                    && context.campaign().settings().rules().mode() == RuleMode.STRICT_DND) {
                throw new IllegalArgumentException("Homebrew modifier source in Strict D&D");
            }
            if (!seen.add(source.applicationId())) throw new IllegalArgumentException("Duplicate active modifier source");
            if (bundle.group().isPresent()) {
                groups.computeIfAbsent(bundle.group().get(), ignored -> new ArrayList<>()).add(bundle);
            } else chosen.add(bundle);
        }
        Comparator<ModifierBundle> precedence = Comparator.comparingLong(ModifierBundle::potency)
                .thenComparingLong(ModifierBundle::applicationOrder).reversed();
        for (List<ModifierBundle> group : groups.values()) {
            group.sort(precedence);
            if (group.size() > 1 && precedence.compare(group.getFirst(), group.get(1)) == 0) {
                throw new IllegalArgumentException("Ambiguous exclusive modifier sources: equal potency and application order");
            }
            chosen.add(group.getFirst());
            group.stream().skip(1).map(ModifierBundle::source).forEach(excluded::add);
        }
        chosen.sort(Comparator.comparing(b -> b.source().applicationId()));
        excluded.sort(Comparator.comparing(ModifierSource::applicationId));

        List<Contribution> contributions = new ArrayList<>();
        for (ModifierBundle bundle : chosen) {
            for (Modifier modifier : bundle.modifiers().stream().sorted(Comparator.comparing(Modifier::id)).toList()) {
                if (targets.contains(modifier.target()) && modifier.condition().matches(context.facts())) {
                    contributions.add(new Contribution(bundle.source(), modifier));
                }
            }
        }

        // Explicit scalar semantics: replace base, add bonuses/penalties, apply inclusive bounds.
        Integer override = null;
        int overridePriority = Integer.MIN_VALUE;
        boolean conflictingOverride = false;
        long addition = 0;
        int minimum = Integer.MIN_VALUE;
        int maximum = Integer.MAX_VALUE;
        boolean advantage = false, disadvantage = false;
        boolean hasMinimum = false, hasMaximum = false;
        for (Contribution contribution : contributions) {
            if (contribution.modifier() instanceof Modifier.Numeric n) {
                switch (n.operation()) {
                    case ADD -> addition = Math.addExact(addition, n.amount());
                    case SET_BASE -> {
                        if (override == null || n.priority() > overridePriority) {
                            override = n.amount();
                            overridePriority = n.priority();
                            conflictingOverride = false;
                        } else if (n.priority() == overridePriority && override != n.amount()) {
                            conflictingOverride = true;
                        }
                    }
                    case MINIMUM -> {
                        hasMinimum = true;
                        minimum = Math.max(minimum, n.amount());
                    }
                    case MAXIMUM -> {
                        hasMaximum = true;
                        maximum = Math.min(maximum, n.amount());
                    }
                }
            } else if (contribution.modifier() instanceof Modifier.RollTrait trait) {
                advantage |= trait.trait() == Modifier.Trait.ADVANTAGE;
                disadvantage |= trait.trait() == Modifier.Trait.DISADVANTAGE;
            }
        }
        if (conflictingOverride) throw new IllegalArgumentException("Conflicting highest-priority base replacements");
        if (minimum > maximum) throw new IllegalArgumentException("Conflicting modifier bounds");
        long sum = Math.addExact((long)(override == null ? base : override), addition);
        // Implicit int representation limits must NOT silently clamp a roll or unbounded value.
        // Only explicitly declared bounds may clamp.
        if (hasMinimum) sum = Math.max(sum, minimum);
        if (hasMaximum) sum = Math.min(sum, maximum);
        return new ModifierResolution(kind, base, Math.toIntExact(sum), advantage, disadvantage, contributions, excluded);
    }
}
