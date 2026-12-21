package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Prepares and validates acquisitions without mutating the character.
 * Only rules with explicit acquisition support are committable.
 */
public final class FeatureAdvancement {
    private FeatureAdvancement() {}
    private static final Set<String> OFFICIAL_NUMERIC_METRICS = Set.of(
            "attack.attackCount","bardicInspiration.dieSides","martialArts.dieSides",
            "rage.damage","sneakAttack.dice","sneakAttack.dieSides","unarmoredMovement.bonusFeet");

    public record Preview(ClassAdvancement.Plan plan,Map<Milestone,FeatureGrantRule> grants,List<String> blockers,
                          List<ProficiencySystem.Request> trainingRequests) {
        public Preview(ClassAdvancement.Plan plan,Map<Milestone,FeatureGrantRule> grants,List<String> blockers) {
            this(plan,grants,blockers,List.of());
        }
        public Preview {
            Objects.requireNonNull(plan,"plan");
            grants = Map.copyOf(grants);
            blockers = List.copyOf(blockers);
            trainingRequests = List.copyOf(trainingRequests);
        }
    }
    record Resolution(AbilityScores abilities,List<FeatureAcquisition> acquisitions) {
        Resolution { acquisitions = List.copyOf(acquisitions); }
    }

    static Preview preview(Campaign campaign,CharacterCatalog catalog,PlayerCharacter current,ClassLevels levels,
                           DefinitionRef targetClass,Optional<DefinitionRef> subclass,Optional<CustomProgression> progression) {
        var plan = ClassAdvancement.plan(campaign,catalog,current,levels,targetClass,subclass,progression);
        ClassDefinition definition = catalog.require(targetClass,ClassDefinition.class);
        var advanced = plan.nextLevels().entries().stream().filter(e -> e.characterClass().equals(targetClass)).findFirst().orElseThrow();
        List<String> blockers = new ArrayList<>();
        Map<Milestone,FeatureGrantRule> grants = new HashMap<>();
        collect(catalog,definition.ref(),advanced.level(),definition.declaredFeaturesByLevel(),grants,blockers);
        advanced.subclass().ifPresent(ref -> collect(catalog,ref,advanced.level(),
                catalog.require(ref,SubclassDefinition.class).declaredFeaturesByLevel(),grants,blockers));

        List<ProficiencySystem.Request> training = new ArrayList<>();
        var previous = levels.entries().stream().filter(e -> e.characterClass().equals(targetClass)).findFirst();
        if (previous.isEmpty()) {
            var profile = catalog.trainingProfile(targetClass,TrainingProfile.Phase.MULTICLASS);
            if (profile.isEmpty()) blockers.add("Missing approved multiclass proficiency profile");
            else training.add(ProficiencySystem.required(catalog,targetClass,TrainingProfile.Phase.MULTICLASS));
            if (definition.numericProgression().isEmpty()) blockers.add("Missing class numeric progression");
            else checkNumeric(catalog,targetClass,Optional.empty(),definition.numericProgression().get().at(1),current.abilities(),blockers);
            advanced.subclass().ifPresent(ref -> catalog.require(ref,SubclassDefinition.class).numericProgression()
                    .ifPresent(table -> checkNumeric(catalog,ref,Optional.empty(),table.at(1),current.abilities(),blockers)));
            var next = CharacterCapacity.project(campaign,catalog,plan.nextLevels(),current.abilities()).classes().stream()
                    .filter(x -> x.entry().characterClass().equals(targetClass)).findFirst().orElseThrow();
            if (next.spellcasting().isPresent()) blockers.add("New spell choices require Magic System resolution");
        } else {
            var old = previous.get();
            Optional<ClassNumericProgression> base = definition.numericProgression();
            if (base.isEmpty()) {
                blockers.add("Missing class numeric progression");
            } else {
                checkNumeric(catalog,definition.ref(),Optional.of(base.get().at(old.level())),
                        base.get().at(advanced.level()),current.abilities(),blockers);
            }
            advanced.subclass().ifPresent(ref -> {
                var sub = catalog.require(ref,SubclassDefinition.class);
                sub.numericProgression().ifPresent(table -> checkNumeric(catalog,ref,
                        old.subclass().isPresent()?Optional.of(table.at(old.level())):Optional.empty(),
                        table.at(advanced.level()),current.abilities(),blockers));
            });
            if (base.isPresent()) {
                // Compare the selected class's actual casting profile, including subclass casting.
                var before = CharacterCapacity.project(campaign,catalog,levels,current.abilities()).classes().stream()
                        .filter(x -> x.entry().characterClass().equals(targetClass)).findFirst().orElseThrow();
                var after = CharacterCapacity.project(campaign,catalog,plan.nextLevels(),current.abilities()).classes().stream()
                        .filter(x -> x.entry().characterClass().equals(targetClass)).findFirst().orElseThrow();
                if (!sameSpellChoices(before.spellcasting(),after.spellcasting())) {
                    blockers.add("New spell/cantrip choices or casting mode require Magic System resolution");
                }
            }
        }
        if(grants.values().stream().filter(r -> r.abilityIncrease().isPresent()).count()>1) {
            blockers.add("Multiple ability-increase milestones need an ordered resolution");
        }
        grants.keySet().stream().sorted(Comparator.comparing((Milestone m) -> m.owner().id())
                .thenComparingInt(Milestone::classLevel).thenComparing(m -> m.feature().id()))
                .forEach(m -> ProficiencySystem.featureRequest(catalog,m).ifPresent(training::add));
        return new Preview(plan,grants,blockers,training);
    }

    private static void collect(CharacterCatalog catalog,DefinitionRef owner,int level,
                                Map<Integer,Set<DefinitionRef>> schedule,Map<Milestone,FeatureGrantRule> grants,List<String> blockers) {
        for (DefinitionRef ref : schedule.getOrDefault(level,Set.of())) {
            FeatureDefinition feature = catalog.require(ref,FeatureDefinition.class);
            if (feature.grantRule().isEmpty()) blockers.add("Unresolved feature grant: "+feature.name()+" ("+ref.id()+")");
            else grants.put(new Milestone(owner,level,ref),feature.grantRule().get());
        }
    }

    static void checkNumeric(CharacterCatalog catalog,DefinitionRef owner,Optional<Row> old,Row next,
                                     AbilityScores scores,List<String> blockers) {
        boolean custom = catalog.sourceOf(owner)==CharacterCatalog.Source.CAMPAIGN_CUSTOM;
        if (custom && !next.numericOnlyAdvancement()) blockers.add("Custom numeric progression not explicitly approved for advancement");
        Map<String,Integer> before = old.map(row -> nonResources(row,scores)).orElse(Map.of());
        Map<String,Integer> after = nonResources(next,scores);
        Set<String> keys = new HashSet<>(before.keySet());
        keys.addAll(after.keySet());
        for (String key : keys) {
            if (!Objects.equals(before.get(key),after.get(key)) && (custom || !OFFICIAL_NUMERIC_METRICS.contains(key))) {
                blockers.add("Unresolved numeric choice or metric: "+key);
            }
        }
    }

    static Map<String,Integer> nonResources(Row row,AbilityScores scores) {
        Map<String,Integer> values = new HashMap<>(row.values(scores));
        row.resourceKeys().forEach(values::remove);
        return values;
    }

    static boolean sameSpellChoices(Optional<Casting> before,Optional<Casting> after) {
        if (before.isEmpty() || after.isEmpty()) return before.isEmpty() && after.isEmpty();
        Casting a = before.get(), b = after.get();
        return a.ability() == b.ability() && a.cantrips() == b.cantrips()
                && a.preparedSpells() == b.preparedSpells() && a.pactSlots().isPresent() == b.pactSlots().isPresent()
                && b.highestClassSlotLevel() >= a.highestClassSlotLevel();
    }

    static Resolution resolve(Preview preview,AbilityScores scores,List<FeatureAcquisition> current,
                              Map<Milestone,Selection> selections) {
        if (!preview.blockers().isEmpty()) throw new IllegalArgumentException(String.join("; ",preview.blockers()));
        return resolveGrants(preview.grants(), preview.plan().nextLevels().totalLevel(), scores, current, selections);
    }

    static Resolution resolveGrants(Map<Milestone,FeatureGrantRule> grants, int nextLevel, AbilityScores scores,
                                    List<FeatureAcquisition> current, Map<Milestone,Selection> selections) {
        selections = Map.copyOf(selections);
        Set<Milestone> required = new HashSet<>();
        grants.forEach((key,rule) -> { if (rule.requiresSelection()) required.add(key); });
        if (!required.equals(selections.keySet())) throw new IllegalArgumentException("Missing or unexpected feature selections");

        Set<DefinitionRef> acquired = new HashSet<>();
        Set<Milestone> existing = new HashSet<>();
        for (var item : current) {
            acquired.add(item.milestone().feature());
            existing.add(item.milestone());
        }
        // Independent choice groups use the new level and previously acquired features,
        // but not other unresolved choices from this same advancement.
        ChoiceContext context = new ChoiceContext(nextLevel,scores,acquired);
        AbilityScores resulting = scores;
        List<FeatureAcquisition> updated = new ArrayList<>(current);
        List<Milestone> ordered = grants.keySet().stream().sorted(
                Comparator.comparing((Milestone m) -> m.owner().id())
                        .thenComparingInt(Milestone::classLevel).thenComparing(m -> m.feature().id())).toList();
        for (Milestone key : ordered) {
            if (!existing.add(key)) throw new IllegalArgumentException("Feature milestone already acquired");
            FeatureGrantRule rule = grants.get(key);
            Selection selection = selections.getOrDefault(key,Selection.none());
            if (rule.abilityIncrease().isPresent()) {
                if (!selection.options().isEmpty()) throw new IllegalArgumentException("Unexpected group selection");
                resulting = rule.abilityIncrease().get().apply(nextLevel,resulting,selection.abilityIncreases());
            } else {
                if (!selection.abilityIncreases().isEmpty()) throw new IllegalArgumentException("Unexpected ability increase");
                ChoiceResolver.validate(rule.groups(),context,selection.options());
            }
            updated.add(new FeatureAcquisition(key,selection));
        }
        return new Resolution(resulting,updated);
    }

    /** Restore only catalog-backed acquisitions for actual attained class/subclass levels.
     * Historical prerequisites are not rerun against today's scores; the save is trusted
     * and selections are checked for identity, structure and the declared rule.
     */
    static void validateSaved(CharacterCatalog catalog,ClassLevels levels,List<FeatureAcquisition> acquisitions) {
        for (FeatureAcquisition acquisition : acquisitions) {
            Milestone milestone = acquisition.milestone();
            ClassLevels.Entry entry = levels.entries().stream()
                    .filter(e -> e.characterClass().equals(milestone.owner()) || e.subclass().filter(milestone.owner()::equals).isPresent())
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Feature owner is not allocated"));
            Map<Integer,Set<DefinitionRef>> schedule = entry.characterClass().equals(milestone.owner())
                    ? catalog.require(milestone.owner(),ClassDefinition.class).declaredFeaturesByLevel()
                    : catalog.require(milestone.owner(),SubclassDefinition.class).declaredFeaturesByLevel();
            if (entry.level()<milestone.classLevel() || !schedule.getOrDefault(milestone.classLevel(),Set.of()).contains(milestone.feature())) {
                throw new IllegalArgumentException("Feature is outside attained class schedule");
            }
            FeatureGrantRule rule = catalog.require(milestone.feature(),FeatureDefinition.class).grantRule()
                    .orElseThrow(() -> new IllegalArgumentException("Saved feature has no supported acquisition rule"));
            Selection selection = acquisition.selection();
            if (rule.abilityIncrease().isPresent()) {
                if (!selection.options().isEmpty() || levels.totalLevel()<rule.abilityIncrease().get().minimumTotalLevel()) {
                    throw new IllegalArgumentException("Invalid saved ability increase");
                }
                rule.abilityIncrease().get().validatePattern(selection.abilityIncreases());
            } else {
                if (!selection.abilityIncreases().isEmpty()) throw new IllegalArgumentException("Unexpected saved ability increase");
                Set<DefinitionRef> knownGroups = new HashSet<>();
                for (var group : rule.groups()) {
                    knownGroups.add(group.ref());
                    List<DefinitionRef> choices = selection.options().getOrDefault(group.ref(),List.of());
                    Set<DefinitionRef> allowed = new HashSet<>();
                    group.options().forEach(option -> allowed.add(option.ref()));
                    if (choices.size()<group.minimumChoices() || choices.size()>group.maximumChoices()
                            || new HashSet<>(choices).size()!=choices.size() || !allowed.containsAll(choices)) {
                        throw new IllegalArgumentException("Invalid saved feature options");
                    }
                }
                if (!knownGroups.containsAll(selection.options().keySet())) throw new IllegalArgumentException("Unknown saved choice group");
            }
        }
    }
}
