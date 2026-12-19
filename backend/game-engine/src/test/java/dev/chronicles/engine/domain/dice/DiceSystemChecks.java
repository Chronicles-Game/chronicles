package dev.chronicles.engine.domain.dice;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/** Pure Java checks, also invoked by DiceSystemTest through JUnit. */
final class DiceSystemChecks {
    private DiceSystemChecks() {}

    private static final class ScriptedRandom implements DiceRandom {
        private final ArrayDeque<Integer> faces = new ArrayDeque<>();
        private int calls;
        ScriptedRandom(Integer... faces) { this.faces.addAll(List.of(faces)); }
        @Override public int nextFace(int sides) {
            calls++;
            if (faces.isEmpty()) throw new AssertionError("Unexpected random draw");
            return faces.removeFirst();
        }
        int calls() { return calls; }
        void exhausted() { equal(0, faces.size()); }
    }

    private static void equal(Object want, Object got) {
        if (!want.equals(got)) throw new AssertionError("Expected " + want + ", got " + got);
    }

    private static void rejects(Class<? extends Throwable> type, Runnable action) {
        try { action.run(); }
        catch (Throwable t) {
            if (type.isInstance(t)) return;
            throw new AssertionError("Expected " + type + ", got " + t, t);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static DiceExpression expression(DiceTerm... terms) {
        return new DiceExpression(List.of(terms), List.of());
    }

    static void normalAndDynamicDice() {
        var rng = new ScriptedRandom(30, 6, 3, 100);
        var result = new DiceService(rng).roll(expression(new DiceTerm(1, 30),
                new DiceTerm(2, 6), new DiceTerm(1, 100)));
        equal(139L, result.total());
        equal(List.of(30, 6, 3, 100), result.dice().stream().map(DieResult::effectiveFace).toList());
        rng.exhausted();
    }

    static void mixedSignedTermsAndModifiers() {
        var rng = new ScriptedRandom(12, 4, 2);
        var result = new DiceService(rng).roll(new DiceExpression(List.of(new DiceTerm(1, 20),
                new DiceTerm(1, 4, 1, DiceSelection.all(), "Bless"),
                new DiceTerm(1, 4, -1, DiceSelection.all(), "Bane")),
                List.of(new RollModifier("Ability", 3), new RollModifier("Proficiency", 2))));
        equal(19L, result.total());
        rng.exhausted();
    }

    static void characterGenerationDropsLowest() {
        var rng = new ScriptedRandom(6,1,5,4, 2,2,2,2, 6,6,6,1,
                1,2,3,4, 5,5,4,3, 3,4,5,6);
        var service = new DiceService(rng);
        var expr = expression(new DiceTerm(4, 6, 1, DiceSelection.highest(3), "Ability generation"));
        var scores = new ArrayList<Long>();
        for (int i=0; i<6; i++) scores.add(service.roll(expr).total());
        equal(List.of(15L,6L,18L,9L,14L,15L), scores);
        rng.exhausted();
    }

    static void selectionIsDeterministicForTies() {
        var result = new DiceService(new ScriptedRandom(5,5,1,5))
                .roll(expression(new DiceTerm(4,6,1,DiceSelection.highest(2),"test")));
        equal(List.of(new DieRef(0,0), new DieRef(0,1)),
                result.selectedDice().stream().map(DieResult::ref).toList());
        equal(10L, result.total());
    }

    static void lowestAndExplicitSelection() {
        var service = new DiceService(new ScriptedRandom(6,1,4));
        var result = service.roll(expression(new DiceTerm(3,6,1,DiceSelection.lowest(2),"test")));
        equal(5L, result.total());
        var chosen = service.select(result,0,DiceSelection.explicit(List.of(0,2)),"authorized choice");
        equal(10L, chosen.total());
        equal(5L, result.total());
        equal(result.dice(), chosen.dice());
    }

    static void normalD20UsesOneDie() {
        var rng = new ScriptedRandom(20);
        var d20 = new DiceService(rng).rollD20(RollMode.NORMAL, List.of(), List.of(new RollModifier("ability",-3)));
        equal(17L,d20.total());
        equal(20,d20.effectiveD20Face());
        equal(OptionalInt.of(20),d20.selectedDie().lastGeneratedFace());
        equal(1,rng.calls());
    }

    static void advantageSelectsHigherAndDoesNotMultiplyModifier() {
        var result = new DiceService(new ScriptedRandom(2,17,4))
                .rollD20(RollMode.ADVANTAGE, List.of(new DiceTerm(1,4)),
                        List.of(new RollModifier("ability",3)));
        equal(17,result.effectiveD20Face());
        equal(new DieRef(0,1),result.selectedDie().ref());
        equal(24L,result.total());
    }

    static void disadvantageSelectsLower() {
        var result = new DiceService(new ScriptedRandom(19,1))
                .rollD20(RollMode.DISADVANTAGE,List.of(),List.of());
        equal(1,result.effectiveD20Face());
        equal(1L,result.total());
    }

    static void advantageAndDisadvantageCancel() {
        equal(RollMode.NORMAL,RollMode.fromSources(false,false));
        equal(RollMode.ADVANTAGE,RollMode.fromSources(true,false));
        equal(RollMode.DISADVANTAGE,RollMode.fromSources(false,true));
        equal(RollMode.NORMAL,RollMode.fromSources(true,true));
    }

    static void rerollReplacesOnlyChosenDieAndReselects() {
        var service = new DiceService(new ScriptedRandom(3,18,20));
        var d20 = service.rollD20(RollMode.ADVANTAGE,List.of(),List.of());
        var after = service.reroll(d20.roll(),List.of(new DieRef(0,0)),"Heroic Inspiration");
        equal(18L,d20.total());
        equal(20L,new D20RollResult(RollMode.ADVANTAGE,after).total());
        equal(List.of(3,20),after.die(new DieRef(0,0)).generatedFaces());
        equal(List.of(18),after.die(new DieRef(0,1)).generatedFaces());
        equal(new RollAdjustment.Rerolled(new DieRef(0,0),3,20,"Heroic Inspiration"),
                after.adjustments().getFirst());
        equal(List.of(3),d20.roll().die(new DieRef(0,0)).generatedFaces());
    }

    static void multipleRerollsMustUseNewFaces() {
        var service = new DiceService(new ScriptedRandom(6,2,4,1,3));
        var initial = service.roll(expression(new DiceTerm(3,6)));
        var after = service.reroll(initial,List.of(new DieRef(0,0),new DieRef(0,1)),"Empowered Spell");
        equal(8L,after.total());
        equal(List.of(6,1),after.die(new DieRef(0,0)).generatedFaces());
        equal(List.of(2,3),after.die(new DieRef(0,1)).generatedFaces());
        equal(2,after.adjustments().size());
    }

    static void treatmentDoesNotGenerateNewFace() {
        var rng = new ScriptedRandom(4);
        var service = new DiceService(rng);
        var initial = service.rollD20(RollMode.NORMAL,List.of(),List.of());
        var after = service.treatAs(initial.roll(),new DieRef(0,0),10,"Reliable Talent");
        equal(10L,after.total());
        equal(OptionalInt.of(4),after.die(new DieRef(0,0)).lastGeneratedFace());
        equal(1,rng.calls());
        equal(new RollAdjustment.TreatedAs(new DieRef(0,0),4,10,"Reliable Talent"),after.adjustments().getFirst());
    }

    static void replacementDoesNotGenerateNewFace() {
        var rng = new ScriptedRandom(3);
        var service = new DiceService(rng);
        var initial = service.roll(expression(new DiceTerm(1,20)));
        var updated = service.replace(initial,new DieRef(0,0),20,"authorized replacement");
        equal(20L,updated.total());
        equal(List.of(3),updated.dice().getFirst().generatedFaces());
        equal(1,rng.calls());
    }

    static void predeterminedFaceIsNotInventedAsRandomDraw() {
        var rng = new ScriptedRandom(4);
        var result = new DiceService(rng).rollWithPredetermined(
                expression(new DiceTerm(2,20,1,DiceSelection.highest(1),"D20")),
                Map.of(new DieRef(0,0),16),"Portent");
        equal(16L,result.total());
        equal(List.of(),result.die(new DieRef(0,0)).generatedFaces());
        equal(OptionalInt.empty(),result.die(new DieRef(0,0)).lastGeneratedFace());
        equal(new RollAdjustment.Replaced(new DieRef(0,0),OptionalInt.empty(),16,"Portent"),
                result.adjustments().getFirst());
        equal(1,rng.calls());
    }

    static void appendedDiceAndModifiersDoNotRepeatOriginalRoll() {
        var service = new DiceService(new ScriptedRandom(8,5));
        var initial = service.rollD20(RollMode.NORMAL,List.of(),List.of());
        var added = service.appendTerm(initial.roll(),new DiceTerm(1,6,1,DiceSelection.all(),"Bardic Inspiration"));
        added = service.appendModifier(added,new RollModifier("bonus",2));
        equal(15L,added.total());
        equal(8L,initial.total());
        equal(List.of(8),added.dice().getFirst().generatedFaces());
        equal(2,added.adjustments().size());
    }

    static void independentWholeRollsRemainAvailable() {
        var service = new DiceService(new ScriptedRandom(3,5,6,5));
        var expr = expression(new DiceTerm(2,6));
        var a = service.roll(expr);
        var b = service.roll(expr);
        equal(8L,a.total());
        equal(11L,b.total());
    }

    static void invalidInputFailsBeforeRng() {
        var rng = new ScriptedRandom();
        var service = new DiceService(rng,new DiceLimits(100, 4, 5, 3, 3, 3));
        rejects(IllegalArgumentException.class,()->new DiceTerm(0,6));
        rejects(IllegalArgumentException.class,()->new DiceTerm(1,1));
        rejects(IllegalArgumentException.class,()->new DiceTerm(2,6,1,DiceSelection.highest(3),"bad"));
        rejects(IllegalArgumentException.class,()->new DiceTerm(2,6,1,DiceSelection.explicit(List.of(0,0)),"bad"));
        rejects(IllegalArgumentException.class,()->service.roll(expression(new DiceTerm(5,6))));
        rejects(IllegalArgumentException.class,()->service.roll(expression(new DiceTerm(1,101))));
        rejects(IllegalArgumentException.class,()->service.rollWithPredetermined(expression(new DiceTerm(1,6)),
                Map.of(new DieRef(0,1),3),"bad"));
        rejects(IllegalArgumentException.class,()->service.rollWithPredetermined(expression(new DiceTerm(1,6)),
                Map.of(new DieRef(0,0),7),"bad"));
        equal(0,rng.calls());
    }

    static void adjustmentAndDrawLimitsAreCumulative() {
        var rng = new ScriptedRandom(1,2,3);
        var service = new DiceService(rng,new DiceLimits(100,3,3,5,4,4));
        var result = service.roll(expression(new DiceTerm(2,6)));
        var after = service.reroll(result,List.of(new DieRef(0,0)),"test");
        rejects(IllegalArgumentException.class,()->service.reroll(after,List.of(new DieRef(0,0)),"another"));
        rejects(IllegalArgumentException.class,()->service.appendTerm(after,new DiceTerm(1,6)));
        equal(3,rng.calls());

        var rng2 = new ScriptedRandom(1);
        var limited = new DiceService(rng2,new DiceLimits(100,3,6,1,4,4));
        var base = limited.roll(expression(new DiceTerm(1,6)));
        var changed = limited.treatAs(base,new DieRef(0,0),2,"test");
        rejects(IllegalArgumentException.class,()->limited.replace(changed,new DieRef(0,0),3,"test"));
        equal(1,rng2.calls());
    }

    static void invalidAdjustmentsAreRejectedAtomically() {
        var rng = new ScriptedRandom(1,2);
        var service = new DiceService(rng);
        var result = service.roll(expression(new DiceTerm(2,6)));
        rejects(IllegalArgumentException.class,()->service.reroll(result,List.of(new DieRef(0,0),new DieRef(0,2)),"test"));
        rejects(IllegalArgumentException.class,()->service.reroll(result,List.of(new DieRef(0,0),new DieRef(0,0)),"test"));
        rejects(IllegalArgumentException.class,()->service.replace(result,new DieRef(0,0),7,"test"));
        rejects(IllegalArgumentException.class,()->service.treatAs(result,new DieRef(0,0),0,"test"));
        rejects(IllegalArgumentException.class,()->service.select(result,0,DiceSelection.lowest(3),"test"));
        equal(2,rng.calls());
        equal(3L,result.total());
    }

    static void generatorOutOfRangeIsRejected() {
        rejects(IllegalStateException.class,()->new DiceService(sides->sides+1)
                .roll(expression(new DiceTerm(1,6))));
    }

    static void resultAndExpressionAreImmutable() {
        var terms = new ArrayList<>(List.of(new DiceTerm(1,6)));
        var expr = new DiceExpression(terms,List.of());
        terms.clear();
        var result = new DiceService(new ScriptedRandom(3)).roll(expr);
        equal(3L,result.total());
        rejects(UnsupportedOperationException.class,()->result.dice().clear());
        rejects(UnsupportedOperationException.class,()->result.dice().getFirst().generatedFaces().clear());
        rejects(UnsupportedOperationException.class,()->result.expression().terms().clear());
        rejects(UnsupportedOperationException.class,()->result.adjustments().clear());
    }

    static void totalIsNotLimitedToIntAndCanBeNegative() {
        var rng = new ScriptedRandom(Integer.MAX_VALUE,Integer.MAX_VALUE,1);
        var service = new DiceService(rng);
        equal(4294967294L,service.roll(expression(new DiceTerm(2,Integer.MAX_VALUE))).total());
        equal(-4L,service.roll(new DiceExpression(List.of(new DiceTerm(1,6)),
                List.of(new RollModifier("penalty",-5)))).total());
    }

    static void secureRandomProducesValidFaces() {
        var rng = new SecureDiceRandom();
        for (int sides : List.of(2,3,4,6,8,10,12,20,100,30,Integer.MAX_VALUE)) {
            for (int i=0;i<100;i++) {
                int value = rng.nextFace(sides);
                if (value<1 || value>sides) throw new AssertionError("Face outside die");
            }
        }
        rejects(IllegalArgumentException.class,()->rng.nextFace(1));
    }

    public static void main(String[] args) {
        List<Runnable> tests = List.of(
            DiceSystemChecks::normalAndDynamicDice,
            DiceSystemChecks::mixedSignedTermsAndModifiers,
            DiceSystemChecks::characterGenerationDropsLowest,
            DiceSystemChecks::selectionIsDeterministicForTies,
            DiceSystemChecks::lowestAndExplicitSelection,
            DiceSystemChecks::normalD20UsesOneDie,
            DiceSystemChecks::advantageSelectsHigherAndDoesNotMultiplyModifier,
            DiceSystemChecks::disadvantageSelectsLower,
            DiceSystemChecks::advantageAndDisadvantageCancel,
            DiceSystemChecks::rerollReplacesOnlyChosenDieAndReselects,
            DiceSystemChecks::multipleRerollsMustUseNewFaces,
            DiceSystemChecks::treatmentDoesNotGenerateNewFace,
            DiceSystemChecks::replacementDoesNotGenerateNewFace,
            DiceSystemChecks::predeterminedFaceIsNotInventedAsRandomDraw,
            DiceSystemChecks::appendedDiceAndModifiersDoNotRepeatOriginalRoll,
            DiceSystemChecks::independentWholeRollsRemainAvailable,
            DiceSystemChecks::invalidInputFailsBeforeRng,
            DiceSystemChecks::adjustmentAndDrawLimitsAreCumulative,
            DiceSystemChecks::invalidAdjustmentsAreRejectedAtomically,
            DiceSystemChecks::generatorOutOfRangeIsRejected,
            DiceSystemChecks::resultAndExpressionAreImmutable,
            DiceSystemChecks::totalIsNotLimitedToIntAndCanBeNegative,
            DiceSystemChecks::secureRandomProducesValidFaces);
        int passed = 0;
        for (var test : tests) { test.run(); passed++; }
        System.out.println("DiceSystemChecks: "+passed+"/"+tests.size()+" passed");
    }
}
