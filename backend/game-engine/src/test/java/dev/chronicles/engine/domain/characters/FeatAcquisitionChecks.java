package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.CharacterCreationPipeline.Request;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.Row;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.Ability.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class FeatAcquisitionChecks {
    private static final AbilityScores SCORES = new AbilityScores(14,14,14,14,14,14);
    private record Scenario(Campaign campaign,CharacterCatalog catalog,CharacterState state,ClassDefinition cls,Milestone key) {}
    private static FeatureDefinition feat(CharacterCatalog cat,String name) {
        return cat.feats().stream().filter(f->f.name().equals(name)).findFirst().orElseThrow();
    }
    private static CharacterState state(Campaign c,CharacterCatalog cat,ClassLevels levels,long xp,int hp) {
        return state(c,cat,levels,xp,hp,SCORES);
    }
    private static CharacterState state(Campaign c,CharacterCatalog cat,ClassLevels levels,long xp,int hp,AbilityScores scores) {
        var player=new PlayerCharacter(UUID.randomUUID(),c.id(),"Test",scores,new HitPoints(hp,hp/2,0),
                new CharacterProgression(levels.totalLevel(),xp),new Inventory(c.id(),List.of()));
        var pools=CharacterCapacity.managedResources(c,cat,levels,scores).entrySet().stream()
                .map(e->new ResourcePoolSnapshot(e.getKey(),e.getValue(),e.getValue())).toList();
        return CharacterState.restore(c,new CharacterRuntimeSnapshot(player,pools,Optional.of(levels)),Optional.empty(),cat);
    }
    private static Scenario monk() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        return monk(c,cat,SCORES);
    }
    private static Scenario monk(Campaign c,CharacterCatalog cat,AbilityScores scores) {
        var cls=named(cat,ClassDefinition.class,"Monk");
        var sub=named(cat,SubclassDefinition.class,"Warrior of the Open Hand");
        var st=state(c,cat,new ClassLevels(List.of(new ClassLevels.Entry(cls.ref(),3,Optional.of(sub.ref())))),2700,24,scores);
        var key=new Milestone(cls.ref(),4,SrdCharacterCatalog.ref("feature","class:Monk:Ability Score Improvement"));
        return new Scenario(c,cat,st,cls,key);
    }
    private static DefinitionRef skill(CharacterCatalog cat,String name) { return named(cat,SkillDefinition.class,name).ref(); }
    private static DefinitionRef tool(CharacterCatalog cat,String name) { return named(cat,TrainingDefinition.class,name).ref(); }
    private static Map<DefinitionRef,List<DefinitionRef>> skilledChoices(CharacterCatalog cat,List<DefinitionRef> targets) {
        var p=cat.trainingProfile(feat(cat,"Skilled").ref(),TrainingProfile.Phase.FEATURE).orElseThrow();
        return Map.of(p.choices().getFirst().ref(),targets);
    }
    private static Map<DefinitionRef,List<DefinitionRef>> skilledChoices(CharacterCatalog cat) {
        return skilledChoices(cat,List.of(skill(cat,"Stealth"),skill(cat,"Perception"),tool(cat,"Lute")));
    }
    private static Selection skilled(CharacterCatalog cat,Map<DefinitionRef,List<DefinitionRef>> choices) {
        return Selection.feat(feat(cat,"Skilled").ref(),choices,Map.of());
    }
    private static CharacterRuntimeSnapshot savedWith(CharacterRuntimeSnapshot before,List<FeatureAcquisition> acquisitions,ProficiencyState training) {
        return new CharacterRuntimeSnapshot(before.character(),before.resources(),before.classLevels(),acquisitions,training,before.profile(),before.origin());
    }

    public static void classMilestoneSelectsActualAsiAndPersistsWithoutReapplying() {
        var f=monk(); var st=f.state(); var asi=feat(f.catalog(),"Ability Score Improvement");
        var before=st.runtimeSnapshot();
        equal(true,st.previewAdvancement(f.cls().ref(),Optional.empty()).blockers().isEmpty());
        reject(()->st.advance(3,f.cls().ref(),Optional.empty(),Map.of()));
        reject(()->st.advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(asi.ref(),Map.of(),Map.of(CONSTITUTION,3)))));
        equal(before,st.runtimeSnapshot());
        st.advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(asi.ref(),Map.of(),Map.of(CONSTITUTION,2))));
        equal(4,st.level()); equal(16,st.snapshot().abilities().constitution()); equal(35,st.maximumHp()); equal(18,st.currentHp());
        equal(Set.of(asi.ref()),st.acquiredFeatRefs());
        equal("Ability Score Improvement",CharacterSheetProjector.project(st).acquiredFeatures().stream()
                .flatMap(v->v.selectedFeat().stream()).findFirst().orElseThrow().name());
        equal(Optional.of(asi.ref()),st.featureAcquisitions().stream().filter(a->a.milestone().equals(f.key())).findFirst().orElseThrow().selection().selectedFeat());
        var saved=st.runtimeSnapshot();
        equal(saved,CharacterState.restore(f.campaign(),saved,Optional.empty(),f.catalog()).runtimeSnapshot());
        reject(()->st.advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(asi.ref(),Map.of(),Map.of(CONSTITUTION,2)))));
        equal(saved,st.runtimeSnapshot());
    }

    public static void unsupportedFeatIsNotAFreeUnlockAndUnqualifiedChoiceFails() {
        var f=monk(); var st=f.state(); var before=st.runtimeSnapshot();
        for (String name:List.of("Alert","Grappler","Boon of Fate","Magic Initiate (Cleric)")) {
            var ref=feat(f.catalog(),name).ref();
            reject(()->st.advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(ref,Map.of(),Map.of()))));
            equal(before,st.runtimeSnapshot());
        }
        reject(()->st.advance(3,f.cls().ref(),Optional.empty(),Map.of(
                new Milestone(f.cls().ref(),5,f.key().feature()),Selection.feat(feat(f.catalog(),"Ability Score Improvement").ref(),Map.of(),Map.of(CONSTITUTION,2)))));
        equal(before,st.runtimeSnapshot());
    }

    private record OriginFixture(Campaign campaign,CharacterCatalog catalog,Request request,Milestone key) {}
    private static OriginFixture origin(FeatureDefinition chosen) {
        var f=CharacterCreationPipelineChecks.fixture(true);
        var bg=f.background();
        var next=new BackgroundDefinition(bg.ref(),bg.name(),bg.boostAbilities(),bg.boostPatterns(),bg.maximumStartingAbility(),bg.fixedSkills(),Set.of(chosen.ref()));
        var defs=new ArrayList<CharacterDefinition>(f.definitions().stream().filter(d->!d.ref().equals(bg.ref())).toList());
        defs.add(next);
        if (chosen.ref().equals(feat(f.catalog(),"Skilled").ref()) == false) defs.add(chosen);
        var cat=CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(f.campaign().id(),f.campaign().settings().rules(),defs)));
        return new OriginFixture(f.campaign(),cat,f.request(),new Milestone(bg.ref(),1,chosen.ref()));
    }
    private static OriginFixture skilledOrigin() {
        var base=baseline(campaign(RuleMode.CUSTOM_DND));
        return origin(feat(base,"Skilled"));
    }
    private static CharacterState create(OriginFixture f,Selection choice) {
        var selected=new HashMap<>(f.request().featureSelections()); selected.put(f.key(),choice);
        var request=new Request(f.request().draft(),f.request().profile(),f.request().trainingSelections(),selected);
        return CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),request,List.of(),Optional.empty());
    }

    public static void backgroundSkilledGrantsThreeSkillsOrToolsThroughCreation() {
        var f=skilledOrigin(); var cat=f.catalog();
        var preview=CharacterCreationPipeline.preview(f.campaign(),cat,f.request().draft(),List.of(),Optional.empty());
        equal(true,preview.supported());
        equal(true,preview.featureGrants().containsKey(f.key()));
        var selections=skilledChoices(cat);
        var st=create(f,skilled(cat,selections));
        equal(Set.of(feat(cat,"Skilled").ref()),st.acquiredFeatRefs());
        for (var target:selections.values().iterator().next()) equal(ProficiencyRank.PROFICIENT,st.proficiencies().rank(cat,target));
        equal(3L,st.proficiencies().grants().stream().filter(g->g.source().milestone().filter(f.key()::equals).isPresent()).count());
        var saved=st.runtimeSnapshot();
        equal(saved,CharacterState.restore(f.campaign(),saved,Optional.empty(),cat).runtimeSnapshot());
        // Training becomes mechanically visible to the existing skill projection.
        equal(ProficiencyRank.PROFICIENT,st.proficiencies().skills(cat).ranks().get(skill(cat,"Stealth")));
    }

    public static void fixedOriginRejectsMissingForgedAndInvalidSelections() {
        var f=skilledOrigin(); var cat=f.catalog();
        reject(()->CharacterCreationPipeline.create(f.campaign(),cat,UUID.randomUUID(),f.request(),List.of(),Optional.empty()));
        reject(()->create(f,Selection.feat(feat(cat,"Alert").ref(),skilledChoices(cat),Map.of())));
        var a=skill(cat,"Stealth"); var b=skill(cat,"Perception"); var c=tool(cat,"Lute");
        reject(()->create(f,skilled(cat,skilledChoices(cat,List.of(a,b)))));
        reject(()->create(f,skilled(cat,skilledChoices(cat,List.of(a,a,c)))));
        reject(()->create(f,skilled(cat,skilledChoices(cat,List.of(a,b,tool(cat,"Longsword"))))));
        reject(()->create(f,skilled(cat,skilledChoices(cat,List.of(a,b,skill(cat,"History"))))));
        reject(()->create(f,Selection.feat(feat(cat,"Skilled").ref(),skilledChoices(cat),Map.of(DEXTERITY,1))));
    }

    private static Scenario customLevelUps(FeatureDefinition... extras) {
        var c=campaign(RuleMode.CUSTOM_DND);
        var milestone=new FeatureDefinition(ref(),"Custom talent choice",FeatureKind.CLASS_FEATURE,FeatureSelection.ELIGIBLE_FEAT,
                Optional.of(FeatureGrantRule.featChoice()));
        var cls=new ClassDefinition(ref(),"Custom",8,3,0,List.of(Map.of()),Set.of(),0,Set.of(),Map.of(2,Set.of(milestone.ref()),3,Set.of(milestone.ref())),
                Optional.of(new ClassNumericProgression(1,List.of(
                        new Row(1,Map.of(),Map.of(),Optional.empty(),Set.of(),true),
                        new Row(2,Map.of(),Map.of(),Optional.empty(),Set.of(),true),
                        new Row(3,Map.of(),Map.of(),Optional.empty(),Set.of(),true)))));
        List<CharacterDefinition> defs=new ArrayList<>(List.of(milestone,cls)); defs.addAll(List.of(extras));
        var cat=CharacterCatalog.resolve(c,Optional.of(new ApprovedCharacterContent(c.id(),c.settings().rules(),defs)));
        var st=state(c,cat,new ClassLevels(List.of(new ClassLevels.Entry(cls.ref(),1,Optional.empty()))),900,10);
        return new Scenario(c,cat,st,cls,new Milestone(cls.ref(),2,milestone.ref()));
    }

    public static void skilledCanRepeatWithNewTargetsAtDistinctMilestones() {
        var f=customLevelUps(); var cat=f.catalog(); var st=f.state();
        var first=skilledChoices(cat);
        st.advance(1,f.cls().ref(),Optional.empty(),Map.of(f.key(),skilled(cat,first)));
        var secondKey=new Milestone(f.cls().ref(),3,f.key().feature());
        var before=st.runtimeSnapshot();
        reject(()->st.advance(2,f.cls().ref(),Optional.empty(),Map.of(secondKey,skilled(cat,first))));
        equal(before,st.runtimeSnapshot());
        var second=skilledChoices(cat,List.of(skill(cat,"Insight"),skill(cat,"Investigation"),tool(cat,"Flute")));
        st.advance(2,f.cls().ref(),Optional.empty(),Map.of(secondKey,skilled(cat,second)));
        equal(3,st.level()); equal(2,st.featureAcquisitions().size());
        equal(Set.of(feat(cat,"Skilled").ref()),st.acquiredFeatRefs());
        equal(6,st.proficiencies().grants().size());
        var saved=st.runtimeSnapshot();
        equal(saved,CharacterState.restore(f.campaign(),saved,Optional.empty(),cat).runtimeSnapshot());
    }

    public static void restoreRejectsMissingOrExtraFeatProficienciesAndUnownedOrigin() {
        var f=skilledOrigin(); var cat=f.catalog(); var st=create(f,skilled(cat,skilledChoices(cat)));
        var saved=st.runtimeSnapshot();
        var fewer=saved.proficiencies().grants().stream().filter(g->!g.target().equals(tool(cat,"Lute"))).toList();
        reject(()->CharacterState.restore(f.campaign(),savedWith(saved,saved.featureAcquisitions(),new ProficiencyState(fewer)),Optional.empty(),cat));
        var extra=new ArrayList<>(saved.proficiencies().grants());
        extra.add(new ProficiencyState.Grant(tool(cat,"Flute"),ProficiencyRank.PROFICIENT,
                ProficiencyState.Source.feat(f.key(),feat(cat,"Skilled").ref())));
        reject(()->CharacterState.restore(f.campaign(),savedWith(saved,saved.featureAcquisitions(),new ProficiencyState(extra)),Optional.empty(),cat));
        var removed=saved.featureAcquisitions().stream().filter(a->!a.milestone().equals(f.key())).toList();
        reject(()->CharacterState.restore(f.campaign(),savedWith(saved,removed,saved.proficiencies()),Optional.empty(),cat));
        var noOrigin=new CharacterRuntimeSnapshot(saved.character(),saved.resources(),saved.classLevels(),saved.featureAcquisitions(),saved.proficiencies(),saved.profile());
        reject(()->CharacterState.restore(f.campaign(),noOrigin,Optional.empty(),cat));
    }

    private static FeatureDefinition customAbilityFeat(FeatureKind kind) {
        return FeatureDefinition.feat(ref(),"Custom Physical Training",kind,
                FeatRule.once().withBenefit(new FeatBenefit.AbilityIncrease(
                        new FeatureGrantRule.AbilityIncrease(1,20,List.of(List.of(1))),Set.of(DEXTERITY))));
    }

    public static void homebrewFeatAbilityBenefitAndRepeatPolicyAreAuthoritative() {
        var feat=customAbilityFeat(FeatureKind.GENERAL_FEAT); var f=customLevelUps(feat); var st=f.state();
        var before=st.runtimeSnapshot();
        reject(()->st.advance(1,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(feat.ref(),Map.of(),Map.of(STRENGTH,1)))));
        equal(before,st.runtimeSnapshot());
        st.advance(1,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(feat.ref(),Map.of(),Map.of(DEXTERITY,1))));
        equal(15,st.snapshot().abilities().dexterity());
        var second=new Milestone(f.cls().ref(),3,f.key().feature()); var saved=st.runtimeSnapshot();
        reject(()->st.advance(2,f.cls().ref(),Optional.empty(),Map.of(second,Selection.feat(feat.ref(),Map.of(),Map.of(DEXTERITY,1)))));
        equal(saved,st.runtimeSnapshot());
    }

    public static void strictAsiStopsAtCapWithoutRedistributionOrReduction() {
        for (int start : List.of(19,20,21)) {
            var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
            var f=monk(c,cat,new AbilityScores(start,14,14,14,14,14));
            var asi=feat(cat,"Ability Score Improvement");
            f.state().advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(asi.ref(),Map.of(),Map.of(STRENGTH,2))));
            equal(Math.max(20,start),f.state().snapshot().abilities().strength());
            equal(14,f.state().snapshot().abilities().dexterity());
            var saved=f.state().runtimeSnapshot();
            equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
        }
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        var f=monk(c,cat,new AbilityScores(20,19,14,14,14,14));
        f.state().advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(feat(cat,"Ability Score Improvement").ref(),
                Map.of(),Map.of(STRENGTH,1,DEXTERITY,1))));
        equal(20,f.state().snapshot().abilities().strength());
        equal(20,f.state().snapshot().abilities().dexterity());
    }

    public static void homebrewOfficialAsiIsNotAutomaticallyCappedAtTwenty() {
        var c=campaign(RuleMode.CUSTOM_DND); var cat=baseline(c);
        var f=monk(c,cat,new AbilityScores(19,14,14,14,14,14));
        f.state().advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(feat(cat,"Ability Score Improvement").ref(),
                Map.of(),Map.of(STRENGTH,2))));
        equal(21,f.state().snapshot().abilities().strength());
        var saved=f.state().runtimeSnapshot();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }

    public static void customAbilityCapsAreExplicitAndStrictCapsAreRuleSpecific() {
        var before=new AbilityScores(29,14,14,14,14,14);
        var increases=Map.of(STRENGTH,2);
        var cap30=new FeatureGrantRule.AbilityIncrease(1,30,List.of(List.of(2)));
        equal(30,cap30.apply(1,before,increases,RuleMode.STRICT_DND,CharacterCatalog.Source.SRD_5_2_1).strength());
        reject(()->cap30.apply(1,before,increases,RuleMode.CUSTOM_DND,CharacterCatalog.Source.CAMPAIGN_CUSTOM));
        var uncapped=FeatureGrantRule.AbilityIncrease.uncapped(1,List.of(List.of(2)));
        equal(31,uncapped.apply(1,before,increases,RuleMode.CUSTOM_DND,CharacterCatalog.Source.CAMPAIGN_CUSTOM).strength());
        reject(()->uncapped.apply(1,before,increases,RuleMode.STRICT_DND,CharacterCatalog.Source.SRD_5_2_1));
    }

    public static void adaptedModeAliasesPreserveFeatIdentityAndStrictMechanics() {
        var classic=campaign(RuleMode.STRICT_DND);
        var base=baseline(classic);
        var monk=named(base,ClassDefinition.class,"Monk");
        var asi=feat(base,"Ability Score Improvement");
        var pack=ref();
        var settings=new CampaignSettings(classic.settings().rules(),20,Optional.empty(),9,CampaignContentMode.ADAPTED,Optional.of(pack));
        var c=new Campaign(classic.id(),"Adapted",settings,GameMode.EXPLORATION);
        var labels=new ApprovedCharacterPresentation(c.id(),settings.rules(),pack,Map.of(
                monk.ref(),new ApprovedCharacterPresentation.DisplayText("Void Sentinel",Optional.empty()),
                asi.ref(),new ApprovedCharacterPresentation.DisplayText("Augmentation",Optional.of("A narrative label"))));
        var cat=CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.SRD_5_2_1,Optional.empty(),Optional.of(labels));
        equal("Monk",cat.require(monk.ref(),ClassDefinition.class).name());
        equal("Void Sentinel",cat.displayName(monk.ref()));
        equal(Optional.of("A narrative label"),cat.displayDescription(asi.ref()));
        var f=monk(c,cat,new AbilityScores(19,14,14,14,14,14));
        var preview=f.state().previewFeats(3,monk.ref(),Optional.empty(),new FeatPreview.Request(f.key(),Map.of(),Map.of(),List.of()));
        var entry=candidate(preview,asi.ref());
        equal("Augmentation",entry.displayName());
        equal(asi.ref(),entry.feat());
        equal(20,entry.abilityOptions().stream().filter(o -> o.increases().equals(Map.of(STRENGTH,2))).findFirst().orElseThrow().resultingScores().strength());
        f.state().advance(3,monk.ref(),Optional.empty(),Map.of(f.key(),Selection.feat(asi.ref(),Map.of(),Map.of(STRENGTH,2))));
        equal(20,f.state().snapshot().abilities().strength());
        equal(Set.of(asi.ref()),f.state().acquiredFeatRefs());
        var sheet=CharacterSheetProjector.project(f.state());
        equal("Void Sentinel",sheet.classes().getFirst().characterClass().name());
        equal("Augmentation",sheet.acquiredFeatures().stream().flatMap(v->v.selectedFeat().stream()).findFirst().orElseThrow().name());
        equal(asi.ref(),sheet.acquiredFeatures().stream().flatMap(v->v.selectedFeat().stream()).findFirst().orElseThrow().ref());
        equal("Ability Score Improvement",base.displayName(asi.ref()));
        var saved=f.state().runtimeSnapshot();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }

    public static void campaignContentModesAndPinnedPresentationRejectWrongScope() {
        var classic=campaign(RuleMode.STRICT_DND); var homebrew=campaign(RuleMode.CUSTOM_DND);
        equal(CampaignContentMode.CLASSIC,classic.settings().contentMode());
        equal(CampaignContentMode.HOMEBREW,homebrew.settings().contentMode());
        var strict=classic.settings().rules(); var custom=homebrew.settings().rules(); var pack=ref();
        reject(()->new CampaignSettings(strict,20,Optional.empty(),9,CampaignContentMode.HOMEBREW,Optional.empty()));
        reject(()->new CampaignSettings(custom,20,Optional.empty(),9,CampaignContentMode.ADAPTED,Optional.of(pack)));
        reject(()->new CampaignSettings(strict,20,Optional.empty(),9,CampaignContentMode.ADAPTED,Optional.empty()));
        reject(()->new CampaignSettings(strict,20,Optional.empty(),9,CampaignContentMode.CLASSIC,Optional.of(pack)));
        var adapted=new Campaign(classic.id(),"World",new CampaignSettings(strict,20,Optional.empty(),9,
                CampaignContentMode.ADAPTED,Optional.of(pack)),GameMode.EXPLORATION);
        var profile=CharacterCatalog.OfficialProfile.SRD_5_2_1;
        var bundle=new ApprovedCharacterPresentation(adapted.id(),strict,pack,Map.of());
        reject(()->CharacterCatalog.resolve(adapted,Optional.empty()));
        reject(()->CharacterCatalog.resolve(classic,profile,Optional.empty(),Optional.of(bundle)));
        reject(()->CharacterCatalog.resolve(adapted,profile,Optional.empty(),Optional.of(new ApprovedCharacterPresentation(UUID.randomUUID(),strict,pack,Map.of()))));
        reject(()->CharacterCatalog.resolve(adapted,profile,Optional.empty(),Optional.of(new ApprovedCharacterPresentation(adapted.id(),custom,pack,Map.of()))));
        reject(()->CharacterCatalog.resolve(adapted,profile,Optional.empty(),Optional.of(new ApprovedCharacterPresentation(adapted.id(),strict,new DefinitionRef(pack.id(),2),Map.of()))));
        reject(()->CharacterCatalog.resolve(adapted,profile,Optional.empty(),Optional.of(new ApprovedCharacterPresentation(adapted.id(),strict,pack,
                Map.of(ref(),new ApprovedCharacterPresentation.DisplayText("Unknown",Optional.empty()))))));
        reject(()->CharacterCatalog.resolve(adapted,profile,Optional.of(new ApprovedCharacterContent(adapted.id(),strict,List.of())),Optional.of(bundle)));
        var cat=CharacterCatalog.resolve(adapted,profile,Optional.empty(),Optional.of(bundle));
        reject(()->cat.validateScope(classic));
        var homebrewWithPack=new Campaign(homebrew.id(),"Custom",new CampaignSettings(custom,20,Optional.empty(),9,
                CampaignContentMode.HOMEBREW,Optional.of(pack)),GameMode.EXPLORATION);
        var own=new LanguageDefinition(ref(),"Astral Speech",true);
        var customContent=new ApprovedCharacterContent(homebrew.id(),custom,List.of(own));
        var overrides=new HashMap<DefinitionRef,ApprovedCharacterPresentation.DisplayText>();
        overrides.put(own.ref(),new ApprovedCharacterPresentation.DisplayText("Star Cant",Optional.empty()));
        var approved=new ApprovedCharacterPresentation(homebrew.id(),custom,pack,overrides);
        overrides.clear();
        var homeCat=CharacterCatalog.resolve(homebrewWithPack,profile,Optional.of(customContent),Optional.of(approved));
        equal("Star Cant",homeCat.displayName(own.ref()));
        equal("Astral Speech",homeCat.require(own.ref(),LanguageDefinition.class).name());
    }

    public static void previousImplicitAsiSaveStillRestoresAndProjectsFeat() {
        var f=monk(); var st=f.state();
        // The compatibility input has no selected feat ID.
        st.advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),new Selection(Map.of(),Map.of(CONSTITUTION,2))));
        var saved=st.runtimeSnapshot();
        var old=saved.featureAcquisitions().stream().map(a->a.milestone().equals(f.key())
                ?new FeatureAcquisition(a.milestone(),new Selection(Map.of(),Map.of(CONSTITUTION,2))):a).toList();
        var legacy=savedWith(saved,old,saved.proficiencies());
        var restored=CharacterState.restore(f.campaign(),legacy,Optional.empty(),f.catalog());
        equal(legacy,restored.runtimeSnapshot());
        equal(Set.of(feat(f.catalog(),"Ability Score Improvement").ref()),restored.acquiredFeatRefs());
        equal(16,restored.snapshot().abilities().constitution());
        equal("Ability Score Improvement",CharacterSheetProjector.project(restored).acquiredFeatures().stream()
                .flatMap(v->v.selectedFeat().stream()).findFirst().orElseThrow().name());
    }

    private static FeatPreview.Candidate candidate(FeatPreview.Result result,DefinitionRef ref) {
        return result.candidates().stream().filter(c -> c.feat().equals(ref)).findFirst().orElseThrow();
    }

    public static void previewUsesProspectiveLevelAndExactScoreResults() {
        for (var mode:RuleMode.values()) {
            var c=campaign(mode); var cat=baseline(c);
            var f=monk(c,cat,new AbilityScores(19,14,14,14,14,14));
            var saved=f.state().runtimeSnapshot();
            var asi=feat(cat,"Ability Score Improvement").ref();
            equal(FeatEligibility.Status.PREREQUISITES_NOT_MET,f.state().previewFeatRequirements(asi).status());
            var request=new FeatPreview.Request(f.key(),Map.of(),Map.of(),List.of());
            var result=f.state().previewFeats(3,f.cls().ref(),Optional.empty(),request);
            equal(4,result.proposedLevel()); equal(List.of(),result.blockers());
            equal(cat.feats().size(),result.candidates().size());
            var entry=candidate(result,asi);
            equal(FeatPreview.Status.AVAILABLE,entry.status());
            equal(21,entry.abilityOptions().size()); // six +2 and fifteen +1/+1
            var option=entry.abilityOptions().stream().filter(a -> a.increases().equals(Map.of(STRENGTH,2))).findFirst().orElseThrow();
            equal(mode==RuleMode.STRICT_DND?20:21,option.resultingScores().strength());
            equal(14,option.resultingScores().dexterity());
            equal(FeatPreview.Status.UNRESOLVED_BENEFIT,candidate(result,feat(cat,"Alert").ref()).status());
            var boon=candidate(result,feat(cat,"Boon of Fate").ref());
            equal(FeatPreview.Status.PREREQUISITES_NOT_MET,boon.status());
            equal(true,boon.assessment().orElseThrow().missingByAlternative().stream().anyMatch(s -> s.contains(FeatEligibility.Missing.LEVEL)));
            reject(() -> f.state().previewFeats(2,f.cls().ref(),Optional.empty(),request));
            reject(() -> f.state().previewFeats(3,f.cls().ref(),Optional.empty(),new FeatPreview.Request(
                    new Milestone(f.cls().ref(),5,f.key().feature()),Map.of(),Map.of(),List.of())));
            equal(saved,f.state().runtimeSnapshot());
            f.state().advance(3,f.cls().ref(),Optional.empty(),Map.of(f.key(),Selection.feat(asi,Map.of(),option.increases())));
            equal(option.resultingScores(),f.state().snapshot().abilities());
        }
    }

    public static void previewFixedOriginAndTrainingChoicesUseActualCreationDraft() {
        var f=skilledOrigin(); var cat=f.catalog(); var skilled=feat(cat,"Skilled").ref();
        var draft=f.request().draft();
        var request=new FeatPreview.Request(f.key(),f.request().featureSelections(),f.request().trainingSelections(),List.of());
        var result=CharacterCreationPipeline.previewFeats(f.campaign(),cat,draft,List.of(),Optional.empty(),request);
        equal(1,result.proposedLevel()); equal(List.of(),result.blockers());
        var entry=candidate(result,skilled);
        equal(FeatPreview.Status.TRAINING_CHOICES_REQUIRED,entry.status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(result,feat(cat,"Ability Score Improvement").ref()).status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(result,feat(cat,"Alert").ref()).status());
        var next=entry.nextTrainingChoice().orElseThrow();
        equal(3,next.count());
        equal(false,next.eligible().contains(skill(cat,"Athletics")));
        equal(false,next.eligible().contains(skill(cat,"History")));
        equal(true,next.eligible().contains(tool(cat,"Lute")));
        var choices=skilledChoices(cat);
        var complete=new FeatPreview.Request(f.key(),f.request().featureSelections(),f.request().trainingSelections(),List.of(),
                Optional.of(new FeatPreview.TrainingDraft(skilled,choices)));
        var ready=candidate(CharacterCreationPipeline.previewFeats(f.campaign(),cat,draft,List.of(),Optional.empty(),complete),skilled);
        equal(FeatPreview.Status.AVAILABLE,ready.status()); equal(Optional.empty(),ready.nextTrainingChoice());
        var wrong=new FeatPreview.Request(f.key(),f.request().featureSelections(),f.request().trainingSelections(),List.of(),
                Optional.of(new FeatPreview.TrainingDraft(skilled,skilledChoices(cat,List.of(skill(cat,"Athletics"),skill(cat,"Stealth"),tool(cat,"Lute"))))));
        equal(FeatPreview.Status.INVALID_TRAINING_SELECTION,candidate(CharacterCreationPipeline.previewFeats(
                f.campaign(),cat,draft,List.of(),Optional.empty(),wrong),skilled).status());
        var st=create(f,Selection.feat(skilled,choices,Map.of()));
        equal(Set.of(skilled),st.acquiredFeatRefs());
    }

    public static void previewReportsUnresolvedOfficialOriginAndCreationBlockers() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        var draft=CharacterCreationChecks.criminal(cat,CharacterCreationChecks.increases(),
                CharacterCreationChecks.classSkills(cat),CharacterCreationChecks.languages(cat));
        var preview=CharacterCreationPipeline.preview(c,cat,draft,List.of(),Optional.empty());
        var alert=feat(cat,"Alert").ref(); var key=new Milestone(draft.background(),1,alert);
        equal(true,preview.featureGrants().containsKey(key));
        var humanChoice=preview.proficiency().requests().stream().flatMap(r -> r.profile().choices().stream()).findFirst().orElseThrow();
        var order=new ArrayList<Milestone>();
        order.add(key); preview.orderedGrantCandidates().stream().filter(m -> !m.equals(key)).forEach(order::add);
        var request=new FeatPreview.Request(key,Map.of(),Map.of(humanChoice.ref(),List.of(skill(cat,"History"))),order);
        var result=CharacterCreationPipeline.previewFeats(c,cat,draft,List.of(),Optional.empty(),request);
        equal(false,result.blockers().isEmpty());
        equal(true,result.blockers().stream().anyMatch(b -> b.startsWith("STARTING_EQUIPMENT")));
        equal(FeatPreview.Status.UNRESOLVED_BENEFIT,candidate(result,alert).status());
        equal(FeatPreview.Status.SOURCE_RESTRICTED,candidate(result,feat(cat,"Skilled").ref()).status());
        reject(() -> CharacterCreationPipeline.create(c,cat,UUID.randomUUID(),new Request(draft,
                CharacterProfile.fromDisplayName("Test"),Map.of(),Map.of(key,Selection.feat(alert,Map.of(),Map.of()))),List.of(),Optional.empty()));
    }
}
