package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.util.*;

/**
 * Validates an advancement plan using trusted current character state and class allocation.
 * Planning does not commit a level, modify HP, grant abilities or execute effects.
 * Feature choices, grant/recovery policies and stat changes must be resolved before
 * CharacterState can atomically apply a supported advancement.
 */
public final class ClassAdvancement {
    private ClassAdvancement() {}

    /** Base fixed HP growth before feature, constitution-increase and other modifiers.
     * References are only the currently declared metadata, not complete acquired grants. */
    public record Plan(ClassLevels nextLevels,int proficiencyBonus,int hitDieSides,int fixedBaseHpIncrease,
                       Set<DefinitionRef> declaredFeatureRefs,Map<DefinitionRef,FeatureSelection> featureChoices) {
        public Plan(ClassLevels nextLevels,int proficiencyBonus,int hitDieSides,int fixedBaseHpIncrease,
                    Set<DefinitionRef> declaredFeatureRefs) {
            this(nextLevels,proficiencyBonus,hitDieSides,fixedBaseHpIncrease,declaredFeatureRefs,Map.of());
        }
        public Plan {
            Objects.requireNonNull(nextLevels,"nextLevels");
            declaredFeatureRefs = Set.copyOf(declaredFeatureRefs);
            featureChoices = Map.copyOf(featureChoices);
            if (!declaredFeatureRefs.containsAll(featureChoices.keySet())
                    || featureChoices.containsValue(FeatureSelection.UNSPECIFIED)) {
                throw new IllegalArgumentException("Invalid feat-selection milestone");
            }
        }
    }

    /**
     * Current character and allocation must come from the same trusted saved state,
     * NOT from a client request. Player input is the class and any newly required subclass.
     */
    public static Plan plan(Campaign campaign,CharacterCatalog catalog,PlayerCharacter current,ClassLevels levels,
                            DefinitionRef targetClass,Optional<DefinitionRef> newlyChosenSubclass,
                            Optional<CustomProgression> progression) {
        catalog.validateScope(campaign);
        campaign.validateCharacter(current);
        Objects.requireNonNull(newlyChosenSubclass,"newlyChosenSubclass");
        ProgressionRules rules = ProgressionRules.resolve(campaign.settings(),progression);
        int total = current.progression().level();
        levels.validate(catalog,total);
        long xp = current.progression().experiencePoints();
        if (xp < rules.xpForLevel(total) || total >= rules.maximumLevel()
                || xp < rules.xpForLevel(total+1)) {
            throw new IllegalArgumentException("Character is not eligible for another level");
        }

        ClassDefinition target = catalog.require(targetClass,ClassDefinition.class);
        List<ClassLevels.Entry> next = new ArrayList<>(levels.entries());
        int existing = -1;
        for (int i=0;i<next.size();i++) {
            if (next.get(i).characterClass().equals(target.ref())) existing = i;
        }
        int newClassLevel;
        Optional<DefinitionRef> previousSubclass;
        if (existing < 0) {
            if (!target.meetsMulticlassAbilityRequirement(current.abilities()) || next.stream().anyMatch(entry ->
                    !catalog.require(entry.characterClass(),ClassDefinition.class).meetsMulticlassAbilityRequirement(current.abilities()))) {
                throw new IllegalArgumentException("Multiclass ability prerequisites not satisfied");
            }
            newClassLevel = 1;
            previousSubclass = Optional.empty();
        } else {
            ClassLevels.Entry old = next.get(existing);
            if (old.level() >= target.maximumClassLevel()) throw new IllegalArgumentException("Class level cap reached");
            newClassLevel = old.level()+1;
            previousSubclass = old.subclass();
        }

        boolean unlock = target.subclassLevel() > 0 && newClassLevel == target.subclassLevel();
        if (unlock != newlyChosenSubclass.isPresent()) {
            throw new IllegalArgumentException("Missing or unexpected subclass choice");
        }
        Optional<DefinitionRef> subclass = unlock ? newlyChosenSubclass : previousSubclass;
        ClassLevels.Entry advanced = new ClassLevels.Entry(target.ref(),newClassLevel,subclass);
        if (existing < 0) next.add(advanced); else next.set(existing,advanced);
        ClassLevels allocation = new ClassLevels(next);
        allocation.validate(catalog,total+1);

        Set<DefinitionRef> features = new HashSet<>(target.declaredFeaturesByLevel().getOrDefault(newClassLevel,Set.of()));
        subclass.ifPresent(ref -> features.addAll(catalog.require(ref,SubclassDefinition.class)
                .declaredFeaturesByLevel().getOrDefault(newClassLevel,Set.of())));
        int hpIncrease = Math.max(1,Math.addExact(target.hitDieSides()/2 + 1,
                CharacterStatistics.abilityModifier(current.abilities(),Ability.CONSTITUTION)));
        Map<DefinitionRef,FeatureSelection> choices = new HashMap<>();
        for (DefinitionRef ref : features) {
            FeatureSelection selection = catalog.require(ref,FeatureDefinition.class).selection();
            if (selection != FeatureSelection.UNSPECIFIED) choices.put(ref,selection);
        }
        return new Plan(allocation,rules.proficiencyBonus(total+1),target.hitDieSides(),hpIncrease,features,choices);
    }
}
