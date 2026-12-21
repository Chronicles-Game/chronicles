package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Pure capacity projection from trusted current or planned class levels.
 * This calculates base maxima only. It does not spend, refill, grant or
 * execute effects, or create a second CharacterState.
 */
public final class CharacterCapacity {
    private CharacterCapacity() {}

    public record ClassCapacity(ClassLevels.Entry entry,Map<String,Integer> classValues,
                                Map<String,Integer> subclassValues,Optional<Casting> spellcasting) {
        public ClassCapacity {
            Objects.requireNonNull(entry,"entry");
            classValues = Map.copyOf(classValues);
            subclassValues = Map.copyOf(subclassValues);
            Objects.requireNonNull(spellcasting,"spellcasting");
        }
    }

    public record Result(List<ClassCapacity> classes,SpellSlots ordinarySlots,
                         Map<DefinitionRef,PactSlots> pactSlots) {
        public Result {
            classes = List.copyOf(classes);
            Objects.requireNonNull(ordinarySlots,"ordinarySlots");
            pactSlots = Map.copyOf(pactSlots);
        }
    }

    public static Result project(Campaign campaign,CharacterCatalog catalog,ClassLevels levels,AbilityScores abilities) {
        Objects.requireNonNull(catalog,"catalog").validateScope(campaign);
        Objects.requireNonNull(abilities,"abilities");
        levels.validate(catalog,levels.totalLevel());
        if(levels.totalLevel()>campaign.settings().maxCharacterLevel()) throw new IllegalArgumentException("Campaign level cap exceeded");
        List<ClassCapacity> capacities = new ArrayList<>();
        List<Casting> ordinary = new ArrayList<>();
        Map<DefinitionRef,PactSlots> pact = new HashMap<>();
        int sharedLevel = 0;
        for(var entry : levels.entries()) {
            ClassDefinition definition = catalog.require(entry.characterClass(),ClassDefinition.class);
            Row base = definition.numericProgression().orElseThrow(
                    () -> new IllegalArgumentException("Missing explicit class numeric progression: "+definition.name())).at(entry.level());
            Optional<Row> sub = entry.subclass().flatMap(ref -> catalog.require(ref,SubclassDefinition.class)
                    .numericProgression()).map(s -> s.at(entry.level()));
            Optional<Casting> baseCasting = base.casting();
            Optional<Casting> subCasting = sub.flatMap(Row::casting);
            if(baseCasting.isPresent() && subCasting.isPresent()) {
                throw new IllegalArgumentException("Multiple casting tables in one class are not supported");
            }
            Optional<Casting> casting = baseCasting.or(() -> subCasting);
            if(casting.isPresent()) {
                Casting profile = casting.get();
                if(profile.pactSlots().isPresent()) pact.put(entry.characterClass(),profile.pactSlots().get());
                else {
                    ordinary.add(profile);
                    sharedLevel = Math.addExact(sharedLevel,profile.sharedCasterLevel());
                }
            }
            capacities.add(new ClassCapacity(entry,base.values(abilities),
                    sub.map(row -> row.values(abilities)).orElse(Map.of()),casting));
        }
        SpellSlots slots = switch(ordinary.size()) {
            case 0 -> SpellSlots.of();
            case 1 -> ordinary.getFirst().ordinarySlots();
            default -> catalog.multiclassSlots(sharedLevel);
        };
        return new Result(capacities,slots,pact);
    }
}
