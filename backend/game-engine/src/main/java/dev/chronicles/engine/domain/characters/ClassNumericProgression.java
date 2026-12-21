package dev.chronicles.engine.domain.characters;

import java.util.*;

/** Explicit, immutable numeric class-level data. Not current resource balances.
 * A class table covers every class level; a subclass table covers every level
 * from its unlock through the parent's cap. No fallback or extrapolation.
 */
public record ClassNumericProgression(int firstLevel,List<ClassNumericProgression.Row> rows) {
    public ClassNumericProgression {
        rows = List.copyOf(rows);
        if (firstLevel < 1 || rows.isEmpty()) throw new IllegalArgumentException("Empty or invalid numeric progression");
        for (int i=0;i<rows.size();i++) {
            if (rows.get(i).level() != Math.addExact(firstLevel,i)) {
                throw new IllegalArgumentException("Numeric progression must contain consecutive levels");
            }
        }
    }

    public Row at(int level) {
        if (level < firstLevel || level > lastLevel()) throw new IllegalArgumentException("Level outside numeric progression");
        return rows.get(level-firstLevel);
    }

    public int lastLevel() { return Math.addExact(firstLevel,rows.size()-1); }

    void requireCoverage(int first,int last) {
        if (firstLevel != first || lastLevel() != last) {
            throw new IllegalArgumentException("Numeric progression must cover the complete class range");
        }
    }

    /** Sparse positive ranks: the campaign rules, not the value type, impose the cap. */
    public record SpellSlots(Map<Integer,Integer> counts) {
        public SpellSlots {
            Map<Integer,Integer> positive = new HashMap<>();
            for (var entry : Map.copyOf(counts).entrySet()) {
                if (entry.getKey() < 1 || entry.getValue() < 0) {
                    throw new IllegalArgumentException("Invalid spell rank or slot count");
                }
                if (entry.getValue() > 0) positive.put(entry.getKey(),entry.getValue());
            }
            counts = Map.copyOf(positive);
        }

        public static SpellSlots of(int... counts) {
            Map<Integer,Integer> values = new HashMap<>();
            for (int i=0;i<counts.length;i++) values.put(i+1,counts[i]);
            return new SpellSlots(values);
        }

        public int count(int spellLevel) {
            if (spellLevel < 1) throw new IllegalArgumentException("Invalid spell rank");
            return counts.getOrDefault(spellLevel,0);
        }

        public int highestLevel() {
            return counts.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        }

        void requireRankCap(int cap) {
            if (highestLevel() > cap) throw new IllegalArgumentException("Spell slots exceed campaign spell rank cap");
        }
    }

    /** A pact pool has one slot rank and a count, separate from ordinary slots. */
    public record PactSlots(int level,int count) {
        public PactSlots {
            if(level<1 || count<1) throw new IllegalArgumentException("Invalid pact slot pool");
        }
    }

    /** The class/subclass's own base preparation and cantrip counts.
     * Shared caster contribution is explicit per row (not inferred by label);
     * pact casting contributes zero ordinary caster levels.
     * Additional always-prepared, species, feat and replacement rules are separate.
     */
    public record Casting(Ability ability,int cantrips,int preparedSpells,int sharedCasterLevel,
                          SpellSlots ordinarySlots,Optional<PactSlots> pactSlots) {
        public Casting {
            Objects.requireNonNull(ability,"ability");
            Objects.requireNonNull(ordinarySlots,"ordinarySlots");
            Objects.requireNonNull(pactSlots,"pactSlots");
            if(cantrips<0 || preparedSpells<0 || sharedCasterLevel<0) {
                throw new IllegalArgumentException("Invalid base spellcasting capacity");
            }
            if(pactSlots.isPresent()) {
                if(sharedCasterLevel!=0 || ordinarySlots.highestLevel()!=0) {
                    throw new IllegalArgumentException("Pact casting must not contribute ordinary slots");
                }
            } else if(sharedCasterLevel<1 || ordinarySlots.highestLevel()==0) {
                throw new IllegalArgumentException("Ordinary casting requires a contribution and own slots");
            }
        }

        public static Casting ordinary(Ability ability,int cantrips,int prepared,int contribution,SpellSlots slots) {
            return new Casting(ability,cantrips,prepared,contribution,slots,Optional.empty());
        }

        public static Casting pact(Ability ability,int cantrips,int prepared,PactSlots slots) {
            return new Casting(ability,cantrips,prepared,0,SpellSlots.of(),Optional.of(slots));
        }

        void requireRankCap(int cap) {
            ordinarySlots.requireRankCap(cap);
            if (pactSlots.isPresent() && pactSlots.get().level() > cap) {
                throw new IllegalArgumentException("Pact slots exceed campaign spell rank cap");
            }
        }

        public int highestClassSlotLevel() {
            return pactSlots.map(PactSlots::level).orElseGet(ordinarySlots::highestLevel);
        }
    }

    /** Metric keys are stable identifiers local to their owning definition,
     * not user-facing names and not globally merged resource pools.
     * Modifier-based use counts implement the explicitly declared max(1, ability modifier) rule.
     */
    public record Row(int level,Map<String,Integer> fixedValues,Map<String,Ability> modifierUses,
                      Optional<Casting> casting,Set<String> resourceKeys,boolean numericOnlyAdvancement) {
        /** Legacy/official metadata defaults to no permission to commit advancement. */
        public Row(int level,Map<String,Integer> fixedValues,Map<String,Ability> modifierUses,
                   Optional<Casting> casting) {
            this(level,fixedValues,modifierUses,casting,Set.of(),false);
        }
        public Row {
            resourceKeys = Set.copyOf(resourceKeys);
            if(level < 1) throw new IllegalArgumentException("Invalid class level");
            fixedValues = Map.copyOf(fixedValues);
            modifierUses = Map.copyOf(modifierUses);
            Objects.requireNonNull(casting,"casting");
            if(fixedValues.entrySet().stream().anyMatch(e -> e.getKey().isBlank() || e.getValue()<0)
                    || modifierUses.keySet().stream().anyMatch(String::isBlank) || !Collections.disjoint(modifierUses.keySet(),fixedValues.keySet())) {
                throw new IllegalArgumentException("Invalid or duplicate numeric metric");
            }
            Set<String> keys = new HashSet<>(fixedValues.keySet());
            keys.addAll(modifierUses.keySet());
            if (!keys.containsAll(resourceKeys)) throw new IllegalArgumentException("Resource keys must refer to declared metrics");
            if(casting.isPresent() && casting.get().sharedCasterLevel()>level) {
                throw new IllegalArgumentException("Caster contribution cannot exceed owning class level");
            }
        }

        public Map<String,Integer> values(AbilityScores scores) {
            Objects.requireNonNull(scores,"scores");
            Map<String,Integer> values = new HashMap<>(fixedValues);
            modifierUses.forEach((key,ability) -> values.put(key,
                    Math.max(1,CharacterStatistics.abilityModifier(scores,ability))));
            return Map.copyOf(values);
        }
    }
}
