package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.CharacterCreationPipeline.Request;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.Ability.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class FeatSourceChecks {
    private static FeatureDefinition feat(CharacterCatalog cat,String name) {
        return cat.feats().stream().filter(f -> f.name().equals(name)).findFirst().orElseThrow();
    }
    private static FeatPreview.Candidate candidate(FeatPreview.Result r,DefinitionRef ref) {
        return r.candidates().stream().filter(c -> c.feat().equals(ref)).findFirst().orElseThrow();
    }
    private static List<Milestone> first(CharacterCreationPipeline.Preview preview,Milestone key) {
        List<Milestone> order = new ArrayList<>(); order.add(key);
        preview.orderedGrantCandidates().stream().filter(m -> !m.equals(key)).forEach(order::add);
        return List.copyOf(order);
    }
    private static FeatureDefinition originTrait(String name,FeatureGrantRule rule) {
        return new FeatureDefinition(ref(),name,FeatureKind.SPECIES_TRAIT,FeatureSelection.ORIGIN_FEAT_CHOICE,Optional.of(rule));
    }
    private static FeatBenefit.AbilityIncrease growth() {
        return new FeatBenefit.AbilityIncrease(FeatureGrantRule.AbilityIncrease.uncapped(1,List.of(List.of(2))),Set.of(DEXTERITY));
    }

    public static void humanAndOfficialFightingStyleExposeSeparateAuthorizedChoices() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        var draft=CharacterCreationChecks.criminal(cat,CharacterCreationChecks.increases(),
                CharacterCreationChecks.classSkills(cat),CharacterCreationChecks.languages(cat));
        var p=CharacterCreationPipeline.preview(c,cat,draft,List.of(),Optional.empty());
        var species=new Milestone(draft.species(),1,SrdCharacterCatalog.ref("feature","species:Human:Versatile"));
        var style=new Milestone(draft.characterClass(),1,SrdCharacterCatalog.ref("feature","class:Fighter:Fighting Style"));
        var bg=new Milestone(draft.background(),1,feat(cat,"Alert").ref());
        equal(Set.of(species,style,bg),Set.copyOf(p.orderedGrantCandidates()));
        equal(true,p.requiresGrantOrder());
        var group=p.proficiency().requests().stream().flatMap(r -> r.profile().choices().stream()).findFirst().orElseThrow();
        var training=Map.of(group.ref(),List.of(named(cat,SkillDefinition.class,"History").ref()));
        var result=CharacterCreationPipeline.previewFeats(c,cat,draft,List.of(),Optional.empty(),
                new FeatPreview.Request(species,Map.of(),training,first(p,species)));
        equal(FeatPreview.Status.TRAINING_CHOICES_REQUIRED,candidate(result,feat(cat,"Skilled").ref()).status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(result,feat(cat,"Archery").ref()).status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(result,feat(cat,"Ability Score Improvement").ref()).status());
        equal(false,result.blockers().isEmpty());
        var styleResult=CharacterCreationPipeline.previewFeats(c,cat,draft,List.of(),Optional.empty(),
                new FeatPreview.Request(style,Map.of(),training,first(p,style)));
        equal(FeatPreview.Status.UNRESOLVED_BENEFIT,candidate(styleResult,feat(cat,"Archery").ref()).status());
        equal(FeatEligibility.Status.MEETS_PREREQUISITES,candidate(styleResult,feat(cat,"Archery").ref()).assessment().orElseThrow().status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(styleResult,feat(cat,"Skilled").ref()).status());
        reject(() -> CharacterCreationPipeline.previewFeats(c,cat,draft,List.of(),Optional.empty(),
                new FeatPreview.Request(new Milestone(draft.species(),2,species.feature()),Map.of(),training,first(p,species))));
        // Definition labels and unowned trait refs do not authorize grants.
        equal(FeatureSelection.FIGHTING_STYLE_FEAT_CHOICE,cat.require(
                SrdCharacterCatalog.ref("feature","subclass:Fighter:Champion:Additional Fighting Style"),FeatureDefinition.class).selection());
    }

    private record OriginFixture(CharacterCreationPipelineChecks.Fixture base,CharacterCatalog catalog,
                                 Milestone ordinary,Milestone species,Milestone lineage,DefinitionRef skilled,
                                 DefinitionRef customFeat,Map<DefinitionRef,List<DefinitionRef>> skilledChoices) {
        List<Milestone> order() { return List.of(ordinary,species,lineage); }
        Map<Milestone,Selection> prefix() {
            var choices=new HashMap<>(base.features());
            choices.put(species,Selection.feat(skilled,skilledChoices,Map.of())); return Map.copyOf(choices);
        }
        Request request(Map<Milestone,Selection> selections,List<Milestone> order) {
            return new Request(base.draft(),base.profile(),base.training(),selections,order);
        }
        CharacterState create(Map<Milestone,Selection> selections,List<Milestone> order) {
            return CharacterCreationPipeline.create(base.campaign(),catalog,UUID.randomUUID(),request(selections,order),List.of(),Optional.empty());
        }
    }
    private static OriginFixture customOrigin() {
        var f=CharacterCreationPipelineChecks.fixture(true); var c=f.campaign(); var cat=f.catalog();
        var skilled=feat(cat,"Skilled").ref();
        var perception=named(cat,SkillDefinition.class,"Perception").ref();
        var stealth=named(cat,SkillDefinition.class,"Stealth").ref();
        var medicine=named(cat,SkillDefinition.class,"Medicine").ref();
        var group=cat.trainingProfile(skilled,TrainingProfile.Phase.FEATURE).orElseThrow().choices().getFirst().ref();
        var custom=FeatureDefinition.feat(ref(),"Navigator's insight",FeatureKind.ORIGIN_FEAT,
                new FeatRule(List.of(new FeatRule.Requirement(new Prerequisite(1,Map.of(CONSTITUTION,18),Set.of(skilled)),
                        Map.of(),Set.of(perception),Set.of())),FeatRule.RepeatPolicy.ONCE,Optional.empty(),Optional.of(growth())));
        var late=FeatureDefinition.feat(ref(),"Late origin",FeatureKind.ORIGIN_FEAT,new FeatRule(
                List.of(new FeatRule.Requirement(new Prerequisite(2,Map.of(),Set.of()),Map.of(),Set.of(),Set.of())),
                FeatRule.RepeatPolicy.ONCE,Optional.empty(),Optional.of(growth())));
        var lateBenefit=FeatureDefinition.feat(ref(),"Late benefit",FeatureKind.ORIGIN_FEAT,FeatRule.once().withBenefit(
                new FeatBenefit.AbilityIncrease(FeatureGrantRule.AbilityIncrease.uncapped(2,List.of(List.of(2))),Set.of(DEXTERITY))));
        var speciesTrait=originTrait("Training gift",FeatureGrantRule.fixedOriginFeat(skilled));
        var lineageTrait=originTrait("Heritage gift",FeatureGrantRule.featChoice(Set.of(FeatureKind.ORIGIN_FEAT)));
        var sp=f.species(); var lin=cat.require(f.draft().lineage().orElseThrow(),LineageDefinition.class);
        var defs=new ArrayList<CharacterDefinition>(f.definitions().stream()
                .filter(d -> !d.ref().equals(sp.ref()) && !d.ref().equals(lin.ref())).toList());
        defs.addAll(List.of(custom,late,lateBenefit,speciesTrait,lineageTrait,
                new SpeciesDefinition(sp.ref(),sp.name(),sp.sizes(),sp.baseSpeedFeet(),Set.of(speciesTrait.ref())),
                new LineageDefinition(lin.ref(),lin.name(),lin.parentSpecies(),lin.speedOverrideFeet(),Set.of(lineageTrait.ref()),lin.spellcastingAbilities())));
        var updated=CharacterCatalog.resolve(c,Optional.of(new ApprovedCharacterContent(c.id(),c.settings().rules(),defs)));
        return new OriginFixture(f,updated,new Milestone(f.cls().ref(),1,f.feature().ref()),
                new Milestone(sp.ref(),1,speciesTrait.ref()),new Milestone(lin.ref(),1,lineageTrait.ref()),skilled,custom.ref(),
                Map.of(group,List.of(perception,stealth,medicine)));
    }

    public static void homebrewSpeciesAndLineageResolveOrderedBenefitsAndRestore() {
        var f=customOrigin(); var b=f.base(); var c=b.campaign(); var cat=f.catalog();
        var p=CharacterCreationPipeline.preview(c,cat,b.draft(),List.of(),Optional.empty());
        equal(true,p.supported()); equal(true,p.requiresGrantOrder());
        equal(Set.copyOf(f.order()),Set.copyOf(p.orderedGrantCandidates()));
        var candidate=candidate(CharacterCreationPipeline.previewFeats(c,cat,b.draft(),List.of(),Optional.empty(),
                new FeatPreview.Request(f.lineage(),f.prefix(),b.training(),f.order())),f.customFeat());
        equal(FeatPreview.Status.AVAILABLE,candidate.status());
        equal(14,candidate.abilityOptions().getFirst().resultingScores().dexterity());
        var selections=new HashMap<>(f.prefix()); selections.put(f.lineage(),Selection.feat(f.customFeat(),Map.of(),Map.of(DEXTERITY,2)));
        reject(() -> f.create(selections,List.of(f.ordinary(),f.lineage(),f.species())));
        var forged=new HashMap<>(selections); forged.put(f.species(),Selection.feat(f.customFeat(),Map.of(),Map.of(DEXTERITY,2)));
        reject(() -> f.create(forged,f.order()));
        var st=f.create(selections,f.order());
        equal(14,st.snapshot().abilities().dexterity()); equal(18,st.snapshot().abilities().constitution());
        equal(Set.of(f.skilled(),f.customFeat()),st.acquiredFeatRefs());
        equal(3L,st.proficiencies().grants().stream().filter(g -> g.source().equals(ProficiencyState.Source.feat(f.species(),f.skilled()))).count());
        var snapshot=st.runtimeSnapshot();
        equal(snapshot,CharacterState.restore(c,snapshot,Optional.empty(),cat).runtimeSnapshot());
        st.awardExperience(300); st.advanceNumeric(1,b.cls().ref());
        var level2=st.runtimeSnapshot();
        equal(level2,CharacterState.restore(c,level2,Optional.empty(),cat).runtimeSnapshot());
        equal(14,level2.character().abilities().dexterity());
        equal(Set.of(f.skilled(),f.customFeat()),st.acquiredFeatRefs());
    }

    public static void restoreRejectsForgedOriginOwnersAndMissingGrants() {
        var f=customOrigin(); var b=f.base();
        var selections=new HashMap<>(f.prefix()); selections.put(f.lineage(),Selection.feat(f.customFeat(),Map.of(),Map.of(DEXTERITY,2)));
        var saved=f.create(selections,f.order()).runtimeSnapshot();
        var missing=saved.featureAcquisitions().stream().filter(a -> !a.milestone().equals(f.lineage())).toList();
        reject(() -> CharacterState.restore(b.campaign(),replace(saved,missing),Optional.empty(),f.catalog()));
        for (Milestone forged:List.of(new Milestone(f.species().owner(),1,f.lineage().feature()),
                new Milestone(f.lineage().owner(),2,f.lineage().feature()),
                new Milestone(new DefinitionRef(f.lineage().owner().id(),2),1,f.lineage().feature()))) {
            var acquisitions=new ArrayList<>(missing);
            acquisitions.add(new FeatureAcquisition(forged,selections.get(f.lineage())));
            reject(() -> CharacterState.restore(b.campaign(),replace(saved,acquisitions),Optional.empty(),f.catalog()));
        }
        var actual=CharacterState.restore(b.campaign(),saved,Optional.empty(),f.catalog());
        equal(saved,actual.runtimeSnapshot());
    }

    private static CharacterRuntimeSnapshot replace(CharacterRuntimeSnapshot saved,List<FeatureAcquisition> acquisitions) {
        return new CharacterRuntimeSnapshot(saved.character(),saved.resources(),saved.classLevels(),acquisitions,
                saved.proficiencies(),saved.profile(),saved.origin());
    }

    public static void customGrantDefinitionsRejectInvalidCategoryAndOrphanTraining() {
        var c=campaign(RuleMode.CUSTOM_DND); var base=baseline(c);
        reject(() -> originTrait("Bad categories",FeatureGrantRule.featChoice(Set.of(FeatureKind.GENERAL_FEAT))));
        var invalidFixed=originTrait("Unresolved fixed identity",FeatureGrantRule.fixedOriginFeat(ref()));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,invalidFixed))));
        var wrongFixed=originTrait("Wrong fixed category",FeatureGrantRule.fixedOriginFeat(feat(base,"Ability Score Improvement").ref()));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,wrongFixed))));
        var skilled=feat(base,"Skilled");
        var trait=originTrait("Inherited choice",FeatureGrantRule.fixedOriginFeat(skilled.ref()));
        var parent=new SpeciesDefinition(ref(),"Custom species",Set.of(Size.MEDIUM),30,Set.of(trait.ref()));
        var duplicate=new LineageDefinition(ref(),"Duplicate lineage",parent.ref(),OptionalInt.empty(),Set.of(trait.ref()));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,trait,parent,duplicate))));
        var custom=FeatureDefinition.feat(ref(),"Unbound training",FeatureKind.ORIGIN_FEAT,FeatRule.once());
        var profile=new TrainingProfile(ref(),"Orphan",custom.ref(),TrainingProfile.Phase.FEATURE,
                Map.of(named(base,SkillDefinition.class,"Perception").ref(),ProficiencyRank.PROFICIENT),List.of());
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,custom,profile))));
        var unexpected=new TrainingProfile(ref(),"Extra",trait.ref(),TrainingProfile.Phase.FEATURE,Map.of(),List.of());
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,trait,unexpected))));
    }

    public static void customFightingStyleChoiceGrantsCapabilityOnlyFromExplicitSource() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var style=FeatureDefinition.feat(ref(),"Trained style",FeatureKind.FIGHTING_STYLE_FEAT,new FeatRule(
                List.of(new FeatRule.Requirement(Prerequisite.none(),Map.of(),Set.of(),Set.of(FeatureCapability.FIGHTING_STYLE))),
                FeatRule.RepeatPolicy.ONCE,Optional.empty(),Optional.of(growth())));
        var source=new FeatureDefinition(ref(),"Approved style source",FeatureKind.CLASS_FEATURE,FeatureSelection.FIGHTING_STYLE_FEAT_CHOICE,
                Optional.of(FeatureGrantRule.featChoice(Set.of(FeatureKind.FIGHTING_STYLE_FEAT))),Optional.empty(),Set.of(FeatureCapability.FIGHTING_STYLE));
        reject(() -> new FeatureDefinition(ref(),"No capability",FeatureKind.CLASS_FEATURE,FeatureSelection.FIGHTING_STYLE_FEAT_CHOICE,
                Optional.of(FeatureGrantRule.featChoice(Set.of(FeatureKind.FIGHTING_STYLE_FEAT)))));
        var general=new FeatureDefinition(ref(),"General source",FeatureKind.CLASS_FEATURE,FeatureSelection.ELIGIBLE_FEAT,
                Optional.of(FeatureGrantRule.featChoice()));
        var numeric=new ClassNumericProgression(1,List.of(
                new ClassNumericProgression.Row(1,Map.of(),Map.of(),Optional.empty(),Set.of(),true),
                new ClassNumericProgression.Row(2,Map.of(),Map.of(),Optional.empty(),Set.of(),true)));
        var cls=new ClassDefinition(ref(),"Custom style class",8,2,0,List.of(Map.of()),Set.of(),0,Set.of(),
                Map.of(2,Set.of(source.ref(),general.ref())),Optional.of(numeric));
        var cat=CharacterCatalog.resolve(c,Optional.of(approved(c,style,source,general,cls)));
        var levels=ClassLevels.start(cat,cls.ref(),Optional.empty());
        var state=state(c,cat,levels,300);
        var a=new Milestone(cls.ref(),2,source.ref()); var b=new Milestone(cls.ref(),2,general.ref());
        var before=state.runtimeSnapshot();
        var wrong=state.previewFeats(1,cls.ref(),Optional.empty(),new FeatPreview.Request(b,Map.of(),Map.of(),List.of(b,a)));
        equal(FeatPreview.Status.PREREQUISITES_NOT_MET,candidate(wrong,style.ref()).status());
        var right=state.previewFeats(1,cls.ref(),Optional.empty(),new FeatPreview.Request(a,Map.of(),Map.of(),List.of(a,b)));
        equal(FeatPreview.Status.AVAILABLE,candidate(right,style.ref()).status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(right,feat(cat,"Skilled").ref()).status());
        var skill=feat(cat,"Skilled"); var choice=cat.trainingProfile(skill.ref(),TrainingProfile.Phase.FEATURE).orElseThrow().choices().getFirst().ref();
        var training=Map.of(choice,List.of("Stealth","Perception","History").stream().map(n -> named(cat,SkillDefinition.class,n).ref()).toList());
        var selections=Map.of(a,Selection.feat(style.ref(),Map.of(),Map.of(DEXTERITY,2)),b,Selection.feat(skill.ref(),training,Map.of()));
        equal(before,state.runtimeSnapshot());
        state.advance(1,cls.ref(),Optional.empty(),selections,Map.of(),List.of(a,b));
        equal(16,state.snapshot().abilities().dexterity());
        equal(FeatEligibility.Status.MEETS_PREREQUISITES,state.previewFeatRequirements(feat(cat,"Archery").ref()).status());
        var saved=state.runtimeSnapshot();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }

    private static CharacterState state(Campaign c,CharacterCatalog cat,ClassLevels levels,long xp) {
        var scores=new AbilityScores(14,14,14,14,14,14);
        var pc=new PlayerCharacter(UUID.randomUUID(),c.id(),"Test",scores,new HitPoints(30,30,0),
                new CharacterProgression(levels.totalLevel(),xp),new Inventory(c.id(),List.of()));
        var resources=CharacterCapacity.managedResources(c,cat,levels,scores).entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(),e.getValue(),e.getValue())).toList();
        return CharacterState.restore(c,new CharacterRuntimeSnapshot(pc,resources,Optional.of(levels)),Optional.empty(),cat);
    }

    public static void epicBoonLevel19IsAuthorizedButUnimplementedEffectsCannotCommit() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        var cls=named(cat,ClassDefinition.class,"Monk");
        var sub=named(cat,SubclassDefinition.class,"Warrior of the Open Hand");
        var state=state(c,cat,new ClassLevels(List.of(new ClassLevels.Entry(cls.ref(),18,Optional.of(sub.ref())))),305000);
        var key=new Milestone(cls.ref(),19,SrdCharacterCatalog.ref("feature","class:Monk:Epic Boon"));
        var preview=state.previewFeats(18,cls.ref(),Optional.empty(),new FeatPreview.Request(key,Map.of(),Map.of(),List.of()));
        equal(19,preview.proposedLevel()); equal(List.of(),preview.blockers());
        var boon=feat(cat,"Boon of Fate");
        equal(FeatPreview.Status.UNRESOLVED_BENEFIT,candidate(preview,boon.ref()).status());
        var before=state.runtimeSnapshot();
        reject(() -> state.advance(18,cls.ref(),Optional.empty(),Map.of(key,Selection.feat(boon.ref(),Map.of(),Map.of()))));
        equal(before,state.runtimeSnapshot());
        var asi=feat(cat,"Ability Score Improvement");
        equal(FeatPreview.Status.AVAILABLE,candidate(preview,asi.ref()).status());
        state.advance(18,cls.ref(),Optional.empty(),Map.of(key,Selection.feat(asi.ref(),Map.of(),Map.of(DEXTERITY,2))));
        equal(19,state.level()); equal(16,state.snapshot().abilities().dexterity());
    }

    public static void restoreCannotBackdateLevelTwoFeatIntoLevelOneOrigin() {
        var f=customOrigin(); var b=f.base();
        var selections=new HashMap<>(f.prefix()); selections.put(f.lineage(),Selection.feat(f.customFeat(),Map.of(),Map.of(DEXTERITY,2)));
        var state=f.create(selections,f.order());
        state.awardExperience(300); state.advanceNumeric(1,b.cls().ref());
        var saved=state.runtimeSnapshot();
        for (String name:List.of("Late origin","Late benefit")) {
            var invalid=feat(f.catalog(),name).ref();
            var acquisitions=saved.featureAcquisitions().stream().map(a -> a.milestone().equals(f.lineage())
                    ? new FeatureAcquisition(f.lineage(),Selection.feat(invalid,Map.of(),Map.of(DEXTERITY,2))) : a).toList();
            reject(() -> CharacterState.restore(b.campaign(),replace(saved,acquisitions),Optional.empty(),f.catalog()));
        }
        equal(saved,CharacterState.restore(b.campaign(),saved,Optional.empty(),f.catalog()).runtimeSnapshot());
    }
}
