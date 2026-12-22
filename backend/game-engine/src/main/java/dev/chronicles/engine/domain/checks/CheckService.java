package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.characters.*;
import dev.chronicles.engine.domain.characters.modifiers.*;
import dev.chronicles.engine.domain.dice.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.modifiers.ModifierTarget.*;

/** Engine mechanics only. No action authorization, effects, resource use or persistence.
 * Inputs must come from trusted rule/application services, never a public DTO.
 */
public final class CheckService {
    public enum ResolutionMethod { ROLL, AUTOMATIC_FAILURE, VOLUNTARY_FAILURE }
    private final DiceService dice;
    public CheckService(DiceService dice) { this.dice=Objects.requireNonNull(dice); }

    private record Prepared(CharacterStatistics.D20Calculation calculation,RollMode mode,boolean toolSkillAdvantage) {
        ProficiencyRank rank() { return calculation.rank(); }
        ModifierResolution modifiers() { return calculation.roll(); }
    }

    public CheckResult resolve(CheckSubject subject,CheckRequest request,Set<String> facts,
                               Collection<ModifierBundle> bundles,ResolutionMethod method) {
        return resolveInternal(subject,request,facts,bundles,method,Optional.empty());
    }

    /** The supplied catalog is an authoritative, already-approved campaign snapshot.
     * A request reference alone never grants access to a custom rule.
     */
    public CheckResult resolve(CheckSubject subject,CheckRequest request,Set<String> facts,
                               Collection<ModifierBundle> bundles,ResolutionMethod method,CheckRuleCatalog catalog) {
        return resolveInternal(subject,request,facts,bundles,method,Optional.of(catalog));
    }

    private CheckResult resolveInternal(CheckSubject subject,CheckRequest request,Set<String> facts,
                                        Collection<ModifierBundle> bundles,ResolutionMethod method,
                                        Optional<CheckRuleCatalog> catalog) {
        Objects.requireNonNull(subject); Objects.requireNonNull(request); Objects.requireNonNull(method);
        catalog.ifPresent(c->c.validateScope(subject.campaign()));
        Optional<CheckOutcomeRule> outcome=request.outcomeRule().map(ref->
                catalog.orElseThrow(()->new IllegalArgumentException("Missing approved check rule catalog"))
                        .require(ref,request.kind()));
        if (method==ResolutionMethod.VOLUNTARY_FAILURE && request.kind()!=CheckRequest.Kind.SAVING_THROW)
            throw new IllegalArgumentException("Voluntary failure requires a saving throw");
        var p=prepare(subject,request,facts,bundles);
        Optional<D20RollResult> roll=method==ResolutionMethod.ROLL
                ?Optional.of(dice.rollD20(p.mode(),p.modifiers().extraDiceTerms(),p.modifiers().rollModifiers()))
                :Optional.empty();
        return new CheckResult(subject.campaign().id(),subject.id(),subject.campaign().settings().rules(),
                request,p.rank(),p.modifiers(),p.mode(),p.toolSkillAdvantage(),method,roll,outcome,Optional.of(p.calculation()));
    }

    private Prepared prepare(CheckSubject subject,CheckRequest request,Set<String> facts,
                             Collection<ModifierBundle> bundles) {
        Objects.requireNonNull(subject); Objects.requireNonNull(request);
        var context=new ModifierContext(subject.campaign(),subject.id(),facts);
        var ability=request.ability();
        Set<ModifierTarget> targets=new HashSet<>();
        ProficiencyRank rank=ProficiencyRank.NONE;
        boolean toolAdvantage=false;
        if (request.kind()==CheckRequest.Kind.SAVING_THROW) {
            targets.add(SAVING_THROW); targets.add(savingThrow(ability));
            rank=subject.rank(OfficialTrainingCatalog.savingThrowRef(ability));
        } else {
            targets.add(ABILITY_CHECK); targets.add(abilityCheck(ability));
            if (request.skill().isPresent()) {
                var ref=request.skill().orElseThrow();
                subject.requireCatalog().require(ref,SkillDefinition.class);
                rank=subject.rank(ref); targets.add(skill(ref));
            }
            if (request.tool().isPresent()) {
                var ref=request.tool().orElseThrow();
                if (subject.requireCatalog().require(ref,TrainingDefinition.class).kind()!=TrainingDefinition.Kind.TOOL)
                    throw new IllegalArgumentException("Expected individual tool");
                targets.add(tool(ref));
                if (request.skill().isPresent()) {
                    var training=subject.toolSkillTraining(request.skill().orElseThrow(),ref);
                    rank=training.rank(); toolAdvantage=training.advantage();
                } else rank=subject.rank(ref);
            }
        }
        var calculation=CharacterStatistics.resolveD20Detailed(subject.abilities(),ability,subject.proficiencyBonus(),
                rank,context,targets,bundles);
        var modifiers=calculation.roll();
        var mode=RollMode.fromSources(modifiers.hasAdvantage()||toolAdvantage,modifiers.hasDisadvantage());
        return new Prepared(calculation,mode,toolAdvantage);
    }

    public record PassivePerception(int score,ProficiencyRank rank,ModifierResolution modifiers,RollMode mode,
                                    Optional<CharacterStatistics.D20Calculation> calculation) {
        public PassivePerception(int score,ProficiencyRank rank,ModifierResolution modifiers,RollMode mode) {
            this(score,rank,modifiers,mode,Optional.empty());
        }
        public PassivePerception {
            Objects.requireNonNull(rank); Objects.requireNonNull(modifiers); Objects.requireNonNull(mode);
            Objects.requireNonNull(calculation);
            if(calculation.isPresent()) {
                var c=calculation.get();
                if(c.ability()!=Ability.WISDOM || c.rank()!=rank || !c.roll().equals(modifiers) || modifiers.rollMode()!=mode)
                    throw new IllegalArgumentException("Calculation evidence does not match passive perception");
            }
        }
    }

    /** A passive score is not a roll. Do not invent a value for unresolved extra dice. */
    public PassivePerception passivePerception(CheckSubject subject,Set<String> facts,
                                               Collection<ModifierBundle> bundles) {
        var request=new CheckRequest(CheckRequest.Kind.ABILITY_CHECK,Ability.WISDOM,
                Optional.of(subject.perceptionRef()),Optional.empty(),0);
        var p=prepare(subject,request,facts,bundles);
        if (!p.modifiers().extraDiceTerms().isEmpty())
            throw new IllegalArgumentException("Passive score requires a rule for applicable random modifiers");
        int modeOffset=switch(p.mode()) { case ADVANTAGE->5; case DISADVANTAGE->-5; case NORMAL->0; };
        return new PassivePerception(Math.addExact(Math.addExact(10,p.modifiers().value()),modeOffset),
                p.rank(),p.modifiers(),p.mode(),Optional.of(p.calculation()));
    }
}
