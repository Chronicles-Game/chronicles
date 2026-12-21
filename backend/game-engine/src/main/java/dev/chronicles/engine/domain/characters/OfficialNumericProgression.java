package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import java.util.*;
import java.util.stream.IntStream;
import static dev.chronicles.engine.domain.characters.Ability.*;

/** Independent numeric representation of the 2024 class tables (SRD 5.2.1)
 * and third-caster spell progression (PHB 2024 optional reference profile).
 * No copied descriptions or effect execution.
 */
final class OfficialNumericProgression {
    private OfficialNumericProgression() {}

    private static final List<SpellSlots> FULL_SLOTS = List.of(
            SpellSlots.of(2),SpellSlots.of(3),SpellSlots.of(4,2),SpellSlots.of(4,3),
            SpellSlots.of(4,3,2),SpellSlots.of(4,3,3),SpellSlots.of(4,3,3,1),SpellSlots.of(4,3,3,2),
            SpellSlots.of(4,3,3,3,1),SpellSlots.of(4,3,3,3,2),
            SpellSlots.of(4,3,3,3,2,1),SpellSlots.of(4,3,3,3,2,1),
            SpellSlots.of(4,3,3,3,2,1,1),SpellSlots.of(4,3,3,3,2,1,1),
            SpellSlots.of(4,3,3,3,2,1,1,1),SpellSlots.of(4,3,3,3,2,1,1,1),
            SpellSlots.of(4,3,3,3,2,1,1,1,1),SpellSlots.of(4,3,3,3,3,1,1,1,1),
            SpellSlots.of(4,3,3,3,3,2,1,1,1),SpellSlots.of(4,3,3,3,3,2,2,1,1));
    private static final int[] FULL_PREPARED = {4,5,6,7,9,10,11,12,14,15,16,16,17,17,18,18,19,20,21,22};
    private static final int[] HALF_PREPARED = {2,3,4,5,6,6,7,7,9,9,10,10,11,11,12,12,14,14,15,15};
    private static final int[] SORCERER_PREPARED = {2,4,6,7,9,10,11,12,14,15,16,16,17,17,18,18,19,20,21,22};
    private static final int[] WIZARD_PREPARED = {4,5,6,7,9,10,11,12,14,15,16,16,17,18,19,21,22,23,24,25};
    private static final int[] WARLOCK_PREPARED = {2,3,4,5,6,7,8,9,10,10,11,11,12,12,13,13,14,14,15,15};
    private static final int[] WARLOCK_INVOCATIONS = {1,3,3,3,5,5,6,6,7,7,7,8,8,8,9,9,9,10,10,10};
    // Index zero corresponds to class level 3.
    private static final int[] THIRD_PREPARED = {3,4,4,4,5,6,6,7,8,8,9,10,10,11,11,11,12,13};

    static SpellSlots fullCasterSlots(int level) {
        if(level<1 || level>FULL_SLOTS.size()) throw new IllegalArgumentException("No official shared slot table for caster level "+level);
        return FULL_SLOTS.get(level-1);
    }

    static ClassNumericProgression forClass(String name) {
        return new ClassNumericProgression(1,IntStream.rangeClosed(1,20)
                .mapToObj(level -> classRow(name,level)).toList());
    }

    static Optional<ClassNumericProgression> forSubclass(String name) {
        if(!name.equals("Eldritch Knight") && !name.equals("Arcane Trickster")) return Optional.empty();
        int initialCantrips = name.equals("Arcane Trickster")?3:2;
        return Optional.of(new ClassNumericProgression(3,IntStream.rangeClosed(3,20).mapToObj(level ->
                new Row(level,Map.of(),Map.of(),Optional.of(Casting.ordinary(INTELLIGENCE,
                        initialCantrips+(level>=10?1:0),THIRD_PREPARED[level-3],
                        level/3,fullCasterSlots((level+2)/3))))).toList()));
    }

    private static Row classRow(String name,int l) {
        int i = l-1;
        int commonCantripDelta = (l>=4?1:0)+(l>=10?1:0);
        return switch(name) {
            case "Barbarian" -> row(l,Map.of("rage.uses",l>=17?6:l>=12?5:l>=6?4:l>=3?3:2,
                    "rage.damage",l>=16?4:l>=9?3:2,"weaponMastery.choices",l>=10?4:l>=4?3:2,
                    "attack.attackCount",l>=5?2:1));
            case "Bard" -> new Row(l,Map.of("bardicInspiration.dieSides",l>=15?12:l>=10?10:l>=5?8:6),
                    Map.of("bardicInspiration.uses",CHARISMA),
                    Optional.of(full(CHARISMA,2+commonCantripDelta,FULL_PREPARED[i],l)),Set.of("bardicInspiration.uses"),false);
            case "Cleric" -> row(l,Map.of("channelDivinity.uses",l>=18?4:l>=6?3:l>=2?2:0),
                    full(WISDOM,3+commonCantripDelta,FULL_PREPARED[i],l));
            case "Druid" -> row(l,Map.of("wildShape.uses",l>=17?4:l>=6?3:l>=2?2:0),
                    full(WISDOM,2+commonCantripDelta,FULL_PREPARED[i],l));
            case "Fighter" -> row(l,Map.of("secondWind.uses",l>=10?4:l>=4?3:2,
                    "weaponMastery.choices",l>=16?6:l>=10?5:l>=4?4:3,
                    "actionSurge.uses",l>=17?2:l>=2?1:0,"indomitable.uses",l>=17?3:l>=13?2:l>=9?1:0,
                    "attack.attackCount",l>=20?4:l>=11?3:l>=5?2:1));
            case "Monk" -> row(l,Map.of("martialArts.dieSides",l>=17?12:l>=11?10:l>=5?8:6,
                    "focus.points",l>=2?l:0,"unarmoredMovement.bonusFeet",
                    l>=18?30:l>=14?25:l>=10?20:l>=6?15:l>=2?10:0,
                    "attack.attackCount",l>=5?2:1));
            case "Paladin" -> row(l,Map.of("channelDivinity.uses",l>=11?3:l>=3?2:0,
                    "layOnHands.points",5*l,"weaponMastery.choices",2,"attack.attackCount",l>=5?2:1),
                    half(CHARISMA,HALF_PREPARED[i],l));
            case "Ranger" -> row(l,Map.of("favoredEnemy.uses",l>=17?6:l>=13?5:l>=9?4:l>=5?3:2,
                    "weaponMastery.choices",2,"attack.attackCount",l>=5?2:1),half(WISDOM,HALF_PREPARED[i],l));
            case "Rogue" -> row(l,Map.of("sneakAttack.dice",(l+1)/2,"sneakAttack.dieSides",6,"weaponMastery.choices",2));
            case "Sorcerer" -> row(l,Map.of("sorcery.points",l>=2?l:0,"metamagic.choices",l>=17?6:l>=10?4:l>=2?2:0,
                    "innateSorcery.uses",2),full(CHARISMA,4+commonCantripDelta,SORCERER_PREPARED[i],l));
            case "Warlock" -> row(l,Map.of("invocations.choices",WARLOCK_INVOCATIONS[i],
                    "mysticArcanum.choices",l>=11?(l-9)/2:0),
                    Casting.pact(CHARISMA,2+commonCantripDelta,WARLOCK_PREPARED[i],
                            new PactSlots(Math.min(5,(l+1)/2),l>=17?4:l>=11?3:l>=2?2:1)));
            case "Wizard" -> row(l,Map.of("spellbook.baseSpells",6+2*(l-1)),
                    full(INTELLIGENCE,3+commonCantripDelta,WIZARD_PREPARED[i],l));
            default -> throw new IllegalArgumentException("Unknown official class: "+name);
        };
    }

    private static Casting full(Ability ability,int cantrips,int prepared,int level) {
        return Casting.ordinary(ability,cantrips,prepared,level,fullCasterSlots(level));
    }

    private static Casting half(Ability ability,int prepared,int level) {
        int contribution = (level+1)/2;
        return Casting.ordinary(ability,0,prepared,contribution,fullCasterSlots(contribution));
    }

    private static Set<String> resources(Map<String,Integer> values) {
        Set<String> keys = new HashSet<>(Set.of("rage.uses","channelDivinity.uses","wildShape.uses",
                "secondWind.uses","actionSurge.uses","indomitable.uses","focus.points",
                "layOnHands.points","favoredEnemy.uses","sorcery.points","innateSorcery.uses"));
        keys.retainAll(values.keySet());
        return keys;
    }

    private static Row row(int level,Map<String,Integer> values) {
        return new Row(level,values,Map.of(),Optional.empty(),resources(values),false);
    }

    private static Row row(int level,Map<String,Integer> values,Casting casting) {
        return new Row(level,values,Map.of(),Optional.of(casting),resources(values),false);
    }
}
