package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;
import java.nio.charset.StandardCharsets;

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
                profile.requireRankCap(campaign.settings().maxSpellLevel());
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
        slots.requireRankCap(campaign.settings().maxSpellLevel());
        return new Result(capacities,slots,pact);
    }

    /** Only explicitly spendable metrics, Hit Dice, ordinary slots and pact pools.
     * Other numeric metrics (e.g. attack count or choice count) are not balances.
     */
    public static Map<DefinitionRef,Integer> managedResources(Campaign campaign,CharacterCatalog catalog,
                                                               ClassLevels levels,AbilityScores abilities) {
        Result capacity = project(campaign,catalog,levels,abilities);
        Map<DefinitionRef,Integer> result = new HashMap<>();
        for (ClassCapacity cls : capacity.classes()) {
            var entry = cls.entry();
            ClassDefinition definition = catalog.require(entry.characterClass(),ClassDefinition.class);
            Row row = definition.numericProgression().orElseThrow().at(entry.level());
            putMetrics(result,definition.ref(),row,cls.classValues());
            entry.subclass().ifPresent(ref -> catalog.require(ref,SubclassDefinition.class).numericProgression()
                    .ifPresent(table -> putMetrics(result,ref,table.at(entry.level()),cls.subclassValues())));
            addPool(result,hitDiceResourceRef(entry.characterClass()),entry.level());
        }
        capacity.ordinarySlots().counts().forEach((rank,count) -> addPool(result,ordinarySlotResourceRef(rank),count));
        capacity.pactSlots().forEach((ref,slots) -> addPool(result,pactResourceRef(ref),slots.count()));
        return Map.copyOf(result);
    }

    private static void putMetrics(Map<DefinitionRef,Integer> result,DefinitionRef owner,Row row,Map<String,Integer> values) {
        row.resourceKeys().forEach(key -> addPool(result,metricResourceRef(owner,key),values.get(key)));
    }

    private static void addPool(Map<DefinitionRef,Integer> result,DefinitionRef ref,int count) {
        if (result.putIfAbsent(ref,count) != null) throw new IllegalArgumentException("Managed resource identity collision");
    }

    public static DefinitionRef ordinarySlotResourceRef(int rank) {
        if (rank < 1) throw new IllegalArgumentException("Invalid spell rank");
        return resourceRef("ordinary-slot:"+rank,1);
    }
    /** Stable across a Pact Magic slot-rank upgrade. */
    public static DefinitionRef pactResourceRef(DefinitionRef cls) {
        return resourceRef("pact:"+cls.id(),cls.revision());
    }
    public static DefinitionRef hitDiceResourceRef(DefinitionRef cls) {
        return resourceRef("hit-dice:"+cls.id(),cls.revision());
    }
    public static DefinitionRef metricResourceRef(DefinitionRef owner,String key) {
        if (key.isBlank()) throw new IllegalArgumentException("Blank metric key");
        return resourceRef("metric:"+owner.id()+":"+key,owner.revision());
    }
    private static DefinitionRef resourceRef(String key,int revision) {
        return new DefinitionRef(UUID.nameUUIDFromBytes(("chronicles:character-pool:v1:"+key)
                .getBytes(StandardCharsets.UTF_8)),revision);
    }
}
