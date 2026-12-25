package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterCreationPipeline.Request;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.Row;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.Ability.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

/** Checks for explicitly ordered authorization and atomic, multi-benefit feats. */
public final class FeatCombinationChecks {
    private static final AbilityScores SCORES = new AbilityScores(14,14,14,14,14,14);

    private record Advancement(Campaign campaign,CharacterCatalog catalog,CharacterState state,ClassDefinition cls) {
        Milestone key(FeatureDefinition grant) { return new Milestone(cls.ref(),2,grant.ref()); }
        CharacterRuntimeSnapshot saved() { return state.runtimeSnapshot(); }
        void advance(Map<Milestone,Selection> selections,List<Milestone> order) {
            state.advance(1,cls.ref(),Optional.empty(),selections,Map.of(),order);
        }
    }
    private static FeatureDefinition choice(String name,Set<FeatureKind> allowed) {
        return new FeatureDefinition(ref(),name,FeatureKind.CLASS_FEATURE,FeatureSelection.ELIGIBLE_FEAT,
                Optional.of(FeatureGrantRule.featChoice(allowed)));
    }
    private static FeatBenefit.AbilityIncrease ability(Ability score,int delta) {
        return new FeatBenefit.AbilityIncrease(FeatureGrantRule.AbilityIncrease.uncapped(1,List.of(List.of(delta))),Set.of(score));
    }
    private static FeatureDefinition feat(String name,FeatureKind kind,FeatBenefit benefit,Prerequisite requirement) {
        return FeatureDefinition.feat(ref(),name,kind,new FeatRule(
                List.of(new FeatRule.Requirement(requirement,Map.of(),Set.of(),Set.of())),
                FeatRule.RepeatPolicy.ONCE,Optional.empty(),Optional.of(benefit)));
    }
    private static Advancement advancement(Campaign c,List<FeatureDefinition> grants,List<CharacterDefinition> extra) {
        Set<DefinitionRef> refs=new HashSet<>();
        grants.forEach(g->refs.add(g.ref()));
        var cls=new ClassDefinition(ref(),"Custom",8,2,0,List.of(Map.of()),Set.of(),0,Set.of(),Map.of(2,refs),
                Optional.of(new ClassNumericProgression(1,List.of(
                        new Row(1,Map.of(),Map.of(),Optional.empty(),Set.of(),true),
                        new Row(2,Map.of(),Map.of(),Optional.empty(),Set.of(),true)))));
        List<CharacterDefinition> defs=new ArrayList<>(grants);
        defs.add(cls); defs.addAll(extra);
        var cat=CharacterCatalog.resolve(c,Optional.of(new ApprovedCharacterContent(c.id(),c.settings().rules(),defs)));
        var levels=new ClassLevels(List.of(new ClassLevels.Entry(cls.ref(),1,Optional.empty())));
        var player=new PlayerCharacter(UUID.randomUUID(),c.id(),"Test",SCORES,new HitPoints(10,5,0),
                new CharacterProgression(1,300),new Inventory(c.id(),List.of()));
        var pools=CharacterCapacity.managedResources(c,cat,levels,SCORES).entrySet().stream()
                .map(e->new ResourcePoolSnapshot(e.getKey(),e.getValue(),e.getValue())).toList();
        var state=CharacterState.restore(c,new CharacterRuntimeSnapshot(player,pools,Optional.of(levels)),Optional.empty(),cat);
        return new Advancement(c,cat,state,cls);
    }

    public static void compositeFeatAppliesBothBenefitsAtomicallyAndRestores() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var base=baseline(c);
        var skill=named(base,SkillDefinition.class,"Perception").ref();
        var other=named(base,SkillDefinition.class,"History").ref();
        var featRef=ref(); var profileRef=ref(); var choiceRef=ref();
        var profile=new TrainingProfile(profileRef,"Course",featRef,TrainingProfile.Phase.FEATURE,Map.of(),
                List.of(new TrainingProfile.Choice(choiceRef,ProficiencyRank.PROFICIENT,1,TrainingProfile.Options.EXPLICIT,Set.of(skill))));
        var combo=FeatureDefinition.feat(featRef,"Custom Conditioning",FeatureKind.GENERAL_FEAT,
                FeatRule.once().withBenefit(new FeatBenefit.Composite(ability(CONSTITUTION,2),new FeatBenefit.Training(profileRef))));
        var grant=choice("General choice",Set.of(FeatureKind.GENERAL_FEAT));
        var fixture=advancement(c,List.of(grant),List.of(combo,profile));
        var key=fixture.key(grant); var before=fixture.saved();
        var training=Map.of(choiceRef,List.of(skill));
        reject(()->fixture.advance(Map.of(key,Selection.feat(featRef,Map.of(),Map.of(CONSTITUTION,2))),List.of()));
        reject(()->fixture.advance(Map.of(key,Selection.feat(featRef,training,Map.of())),List.of()));
        reject(()->fixture.advance(Map.of(key,Selection.feat(featRef,Map.of(choiceRef,List.of(other)),Map.of(CONSTITUTION,2))),List.of()));
        reject(()->fixture.advance(Map.of(key,Selection.feat(featRef,training,Map.of(STRENGTH,2))),List.of()));
        equal(before,fixture.saved());
        fixture.advance(Map.of(key,Selection.feat(featRef,training,Map.of(CONSTITUTION,2))),List.of());
        equal(16,fixture.state().snapshot().abilities().constitution());
        equal(19,fixture.state().maximumHp());
        equal(10,fixture.state().currentHp());
        equal(ProficiencyRank.PROFICIENT,fixture.state().proficiencies().rank(fixture.catalog(),skill));
        equal(Set.of(featRef),fixture.state().acquiredFeatRefs());
        equal(1,fixture.state().featureAcquisitions().size());
        var after=fixture.saved();
        equal(after,CharacterState.restore(c,after,Optional.empty(),fixture.catalog()).runtimeSnapshot());
        var forged=new CharacterRuntimeSnapshot(after.character(),after.resources(),after.classLevels(),after.featureAcquisitions(),
                ProficiencyState.empty(),after.profile(),after.origin());
        reject(()->CharacterState.restore(c,forged,Optional.empty(),fixture.catalog()));
        var invalidSelection=new FeatureAcquisition(key,Selection.feat(featRef,training,Map.of()));
        var forgedSelection=new CharacterRuntimeSnapshot(after.character(),after.resources(),after.classLevels(),List.of(invalidSelection),
                after.proficiencies(),after.profile(),after.origin());
        reject(()->CharacterState.restore(c,forgedSelection,Optional.empty(),fixture.catalog()));
    }

    public static void compositeCannotUseUnrelatedTrainingProfile() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var base=baseline(c);
        var skilled=base.feats().stream().filter(f->f.name().equals("Skilled")).findFirst().orElseThrow();
        var profile=base.trainingProfile(skilled.ref(),TrainingProfile.Phase.FEATURE).orElseThrow();
        var forged=feat("Forged course",FeatureKind.GENERAL_FEAT,new FeatBenefit.Composite(ability(STRENGTH,1),
                new FeatBenefit.Training(profile.ref())),Prerequisite.none());
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,forged))));
    }

    public static void orderedFeatGrantsRespectDependenciesAndRejectForgedOrder() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var first=feat("Foundational training",FeatureKind.GENERAL_FEAT,ability(STRENGTH,2),Prerequisite.none());
        var second=feat("Advanced training",FeatureKind.ORIGIN_FEAT,ability(WISDOM,1),
                new Prerequisite(1,Map.of(STRENGTH,16),Set.of(first.ref())));
        var a=choice("General choice",Set.of(FeatureKind.GENERAL_FEAT));
        var b=choice("Origin choice",Set.of(FeatureKind.ORIGIN_FEAT));
        var fixture=advancement(c,List.of(a,b),List.of(first,second));
        var x=fixture.key(a); var y=fixture.key(b);
        var selections=Map.of(x,Selection.feat(first.ref(),Map.of(),Map.of(STRENGTH,2)),
                y,Selection.feat(second.ref(),Map.of(),Map.of(WISDOM,1)));
        var before=fixture.saved();
        var preview=fixture.state().previewAdvancement(fixture.cls().ref(),Optional.empty());
        equal(true,preview.blockers().isEmpty()); equal(true,preview.requiresGrantOrder());
        equal(Set.of(x,y),Set.copyOf(preview.orderedGrantCandidates()));
        reject(()->fixture.advance(selections,List.of()));
        reject(()->fixture.advance(selections,List.of(x,x)));
        reject(()->fixture.advance(selections,List.of(x)));
        reject(()->fixture.advance(selections,List.of(x,new Milestone(fixture.cls().ref(),3,b.ref()))));
        reject(()->fixture.advance(selections,List.of(y,x))); // unmet prerequisites in reversed order
        equal(before,fixture.saved());
        fixture.advance(selections,List.of(x,y));
        equal(16,fixture.state().snapshot().abilities().strength());
        equal(15,fixture.state().snapshot().abilities().wisdom());
        equal(List.of(x,y),fixture.state().featureAcquisitions().stream().map(FeatureAcquisition::milestone).toList());
        equal(Set.of(first.ref(),second.ref()),fixture.state().acquiredFeatRefs());
        var saved=fixture.saved();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),fixture.catalog()).runtimeSnapshot());
    }

    public static void grantCategoriesAreAuthoritativeAtAcquisitionAndRestore() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var general=feat("General training",FeatureKind.GENERAL_FEAT,ability(STRENGTH,1),Prerequisite.none());
        var origin=feat("Origin training",FeatureKind.ORIGIN_FEAT,ability(STRENGTH,1),Prerequisite.none());
        reject(()->FeatureGrantRule.featChoice(Set.of()));
        reject(()->FeatureGrantRule.featChoice(Set.of(FeatureKind.CLASS_FEATURE)));
        var grant=choice("Origin only",Set.of(FeatureKind.ORIGIN_FEAT));
        var fixture=advancement(c,List.of(grant),List.of(general,origin));
        var key=fixture.key(grant);
        var before=fixture.saved();
        reject(()->fixture.advance(Map.of(key,Selection.feat(general.ref(),Map.of(),Map.of(STRENGTH,1))),List.of()));
        equal(before,fixture.saved());
        fixture.advance(Map.of(key,Selection.feat(origin.ref(),Map.of(),Map.of(STRENGTH,1))),List.of());
        equal(15,fixture.state().snapshot().abilities().strength());
        var after=fixture.saved();
        var wrong=new FeatureAcquisition(key,Selection.feat(general.ref(),Map.of(),Map.of(STRENGTH,1)));
        reject(()->CharacterState.restore(c,new CharacterRuntimeSnapshot(after.character(),after.resources(),after.classLevels(),
                List.of(wrong),after.proficiencies(),after.profile(),after.origin()),Optional.empty(),fixture.catalog()));
    }

    public static void repeatedSkilledInSameAdvancementRequiresDistinctNewTraining() {
        var c=campaign(RuleMode.CUSTOM_DND); var cat=baseline(c);
        var skilled=cat.feats().stream().filter(f->f.name().equals("Skilled")).findFirst().orElseThrow();
        var profile=cat.trainingProfile(skilled.ref(),TrainingProfile.Phase.FEATURE).orElseThrow();
        var group=profile.choices().getFirst().ref();
        var skills=List.of("Stealth","Perception","History","Insight","Medicine","Survival").stream()
                .map(n->named(cat,SkillDefinition.class,n).ref()).toList();
        var a=choice("First origin choice",Set.of(FeatureKind.ORIGIN_FEAT));
        var b=choice("Second origin choice",Set.of(FeatureKind.ORIGIN_FEAT));
        var fixture=advancement(c,List.of(a,b),List.of());
        var x=fixture.key(a); var y=fixture.key(b);
        var first=Selection.feat(skilled.ref(),Map.of(group,skills.subList(0,3)),Map.of());
        var wrong=Selection.feat(skilled.ref(),Map.of(group,List.of(skills.get(0),skills.get(4),skills.get(5))),Map.of());
        var second=Selection.feat(skilled.ref(),Map.of(group,skills.subList(3,6)),Map.of());
        var before=fixture.saved();
        reject(()->fixture.advance(Map.of(x,first,y,wrong),List.of(x,y)));
        equal(before,fixture.saved());
        fixture.advance(Map.of(x,first,y,second),List.of(x,y));
        equal(2,fixture.state().featureAcquisitions().size());
        equal(6,fixture.state().proficiencies().grants().size());
        equal(Set.of(skilled.ref()),fixture.state().acquiredFeatRefs());
        for (var skill:skills) equal(ProficiencyRank.PROFICIENT,fixture.state().proficiencies().rank(fixture.catalog(),skill));
        var saved=fixture.saved();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),fixture.catalog()).runtimeSnapshot());
    }

    public static void creationRequiresExactOrderAcrossAbilityAndMultipleOriginGrants() {
        var fixture=CharacterCreationPipelineChecks.fixture(true);
        var c=fixture.campaign();
        var first=feat("Origin foundation",FeatureKind.ORIGIN_FEAT,ability(DEXTERITY,1),Prerequisite.none());
        var second=feat("Origin mastery",FeatureKind.ORIGIN_FEAT,ability(WISDOM,1),
                new Prerequisite(1,Map.of(DEXTERITY,13),Set.of(first.ref())));
        var bg=fixture.background();
        var updated=new BackgroundDefinition(bg.ref(),bg.name(),bg.boostAbilities(),bg.boostPatterns(),
                bg.maximumStartingAbility(),bg.fixedSkills(),Set.of(first.ref(),second.ref()));
        var defs=new ArrayList<CharacterDefinition>(fixture.definitions().stream().filter(d->!d.ref().equals(bg.ref())).toList());
        defs.addAll(List.of(updated,first,second));
        var cat=CharacterCatalog.resolve(c,Optional.of(new ApprovedCharacterContent(c.id(),c.settings().rules(),defs)));
        var original=new Milestone(fixture.cls().ref(),1,fixture.feature().ref());
        var a=new Milestone(bg.ref(),1,first.ref()); var b=new Milestone(bg.ref(),1,second.ref());
        var choices=new HashMap<>(fixture.features());
        choices.put(a,Selection.feat(first.ref(),Map.of(),Map.of(DEXTERITY,1)));
        choices.put(b,Selection.feat(second.ref(),Map.of(),Map.of(WISDOM,1)));
        var preview=CharacterCreationPipeline.preview(c,cat,fixture.draft(),List.of(),Optional.empty());
        equal(true,preview.supported()); equal(true,preview.requiresGrantOrder());
        equal(Set.of(original,a,b),Set.copyOf(preview.orderedGrantCandidates()));
        for (var order:List.of(List.<Milestone>of(),List.of(a,original,b),List.of(original,b,a),List.of(original,a,a))) {
            reject(()->CharacterCreationPipeline.create(c,cat,UUID.randomUUID(),
                    new Request(fixture.draft(),fixture.profile(),fixture.training(),choices,order),List.of(),Optional.empty()));
        }
        var id=UUID.randomUUID();
        var st=CharacterCreationPipeline.create(c,cat,id,new Request(fixture.draft(),fixture.profile(),fixture.training(),choices,
                List.of(original,a,b)),List.of(),Optional.empty());
        equal(id,st.id()); equal(18,st.snapshot().abilities().constitution());
        equal(13,st.snapshot().abilities().dexterity()); equal(11,st.snapshot().abilities().wisdom());
        equal(Set.of(first.ref(),second.ref()),st.acquiredFeatRefs());
        equal(List.of(original,a,b),st.featureAcquisitions().stream().map(FeatureAcquisition::milestone).toList());
        var saved=st.runtimeSnapshot();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }

    public static void multipleOrdinaryIncreasesRequireExplicitOrderAndRemainAtomic() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var first=new FeatureDefinition(ref(),"First growth",FeatureKind.CLASS_FEATURE,FeatureSelection.UNSPECIFIED,
                Optional.of(FeatureGrantRule.abilityIncrease(new FeatureGrantRule.AbilityIncrease(1,16,List.of(List.of(2))))));
        var second=new FeatureDefinition(ref(),"Second growth",FeatureKind.CLASS_FEATURE,FeatureSelection.UNSPECIFIED,
                Optional.of(FeatureGrantRule.abilityIncrease(new FeatureGrantRule.AbilityIncrease(1,20,List.of(List.of(1))))));
        var fixture=advancement(c,List.of(first,second),List.of());
        var a=fixture.key(first); var b=fixture.key(second);
        var selections=Map.of(a,new Selection(Map.of(),Map.of(STRENGTH,2)),b,new Selection(Map.of(),Map.of(STRENGTH,1)));
        equal(true,fixture.state().previewAdvancement(fixture.cls().ref(),Optional.empty()).requiresGrantOrder());
        var before=fixture.saved();
        reject(()->fixture.advance(selections,List.of()));
        reject(()->fixture.advance(selections,List.of(b,a))); // first conditional cap reached incorrectly
        equal(before,fixture.saved());
        fixture.advance(selections,List.of(a,b));
        equal(17,fixture.state().snapshot().abilities().strength());
        var saved=fixture.saved();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),fixture.catalog()).runtimeSnapshot());
    }

    private static FeatPreview.Candidate candidate(FeatPreview.Result preview,DefinitionRef ref) {
        return preview.candidates().stream().filter(c -> c.feat().equals(ref)).findFirst().orElseThrow();
    }

    public static void previewResolvesOrderedPrefixWithoutMutatingCharacter() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var first=feat("Foundation",FeatureKind.GENERAL_FEAT,ability(STRENGTH,2),Prerequisite.none());
        var second=feat("Advanced",FeatureKind.GENERAL_FEAT,ability(WISDOM,1),
                new Prerequisite(2,Map.of(STRENGTH,16),Set.of(first.ref())));
        var a=choice("First choice",Set.of(FeatureKind.GENERAL_FEAT));
        var b=choice("Second choice",Set.of(FeatureKind.GENERAL_FEAT));
        var fixture=advancement(c,List.of(a,b),List.of(first,second)); var st=fixture.state();
        var x=fixture.key(a); var y=fixture.key(b); var saved=fixture.saved();
        var firstSelection=Selection.feat(first.ref(),Map.of(),Map.of(STRENGTH,2));
        var firstPreview=st.previewFeats(1,fixture.cls().ref(),Optional.empty(),new FeatPreview.Request(x,Map.of(),Map.of(),List.of(x,y)));
        equal(FeatPreview.Status.PREREQUISITES_NOT_MET,candidate(firstPreview,second.ref()).status());
        var secondPreview=st.previewFeats(1,fixture.cls().ref(),Optional.empty(),new FeatPreview.Request(y,Map.of(x,firstSelection),Map.of(),List.of(x,y)));
        equal(FeatPreview.Status.ALREADY_ACQUIRED,candidate(secondPreview,first.ref()).status());
        equal(FeatPreview.Status.AVAILABLE,candidate(secondPreview,second.ref()).status());
        equal(16,candidate(secondPreview,second.ref()).abilityOptions().getFirst().resultingScores().strength());
        reject(() -> st.previewFeats(1,fixture.cls().ref(),Optional.empty(),new FeatPreview.Request(y,Map.of(),Map.of(),List.of(x,y))));
        reject(() -> st.previewFeats(1,fixture.cls().ref(),Optional.empty(),new FeatPreview.Request(x,Map.of(y,firstSelection),Map.of(),List.of(x,y))));
        reject(() -> st.previewFeats(1,fixture.cls().ref(),Optional.empty(),new FeatPreview.Request(y,Map.of(x,firstSelection),Map.of(),List.of(x,x))));
        equal(saved,fixture.saved());
        fixture.advance(Map.of(x,firstSelection,y,Selection.feat(second.ref(),Map.of(),Map.of(WISDOM,1))),List.of(x,y));
        equal(15,st.snapshot().abilities().wisdom());
    }

    public static void previewRepeatableSkilledExcludesEarlierTraining() {
        var c=campaign(RuleMode.CUSTOM_DND); var cat=baseline(c);
        var skilled=cat.feats().stream().filter(f -> f.name().equals("Skilled")).findFirst().orElseThrow();
        var group=cat.trainingProfile(skilled.ref(),TrainingProfile.Phase.FEATURE).orElseThrow().choices().getFirst().ref();
        var skills=List.of("Stealth","Perception","History").stream().map(n -> named(cat,SkillDefinition.class,n).ref()).toList();
        var a=choice("First",Set.of(FeatureKind.ORIGIN_FEAT)); var b=choice("Second",Set.of(FeatureKind.ORIGIN_FEAT));
        var fixture=advancement(c,List.of(a,b),List.of()); var x=fixture.key(a); var y=fixture.key(b);
        var saved=fixture.saved();
        var preview=fixture.state().previewFeats(1,fixture.cls().ref(),Optional.empty(),new FeatPreview.Request(y,
                Map.of(x,Selection.feat(skilled.ref(),Map.of(group,skills),Map.of())),Map.of(),List.of(x,y)));
        var entry=candidate(preview,skilled.ref());
        equal(FeatPreview.Status.TRAINING_CHOICES_REQUIRED,entry.status());
        equal(true,Collections.disjoint(skills,entry.nextTrainingChoice().orElseThrow().eligible()));
        equal(saved,fixture.saved());
    }

    public static void previewTrainingGroupsAreSequentialAndDetectDeadEnds() {
        var c=campaign(RuleMode.CUSTOM_DND); var cat=baseline(c);
        var skill=named(cat,SkillDefinition.class,"Stealth").ref();
        var other=named(cat,SkillDefinition.class,"Perception").ref();
        var featRef=ref(); var profileRef=ref(); var first=ref(); var second=ref();
        var profile=new TrainingProfile(profileRef,"Narrow training",featRef,TrainingProfile.Phase.FEATURE,Map.of(),List.of(
                new TrainingProfile.Choice(first,ProficiencyRank.PROFICIENT,1,TrainingProfile.Options.EXPLICIT,Set.of(skill,other)),
                new TrainingProfile.Choice(second,ProficiencyRank.PROFICIENT,1,TrainingProfile.Options.EXPLICIT,Set.of(skill))));
        var feat=FeatureDefinition.feat(featRef,"Narrow feat",FeatureKind.GENERAL_FEAT,FeatRule.once().withBenefit(new FeatBenefit.Training(profileRef)));
        var grant=choice("Training",Set.of(FeatureKind.GENERAL_FEAT));
        var f=advancement(c,List.of(grant),List.of(feat,profile)); var key=f.key(grant);
        var saved=f.saved();
        var bad=new FeatPreview.Request(key,Map.of(),Map.of(),List.of(),Optional.of(new FeatPreview.TrainingDraft(featRef,Map.of(first,List.of(skill)))));
        var result=candidate(f.state().previewFeats(1,f.cls().ref(),Optional.empty(),bad),featRef);
        equal(FeatPreview.Status.NO_TRAINING_CHOICES,result.status());
        equal(second,result.nextTrainingChoice().orElseThrow().group());
        var skipped=new FeatPreview.Request(key,Map.of(),Map.of(),List.of(),Optional.of(new FeatPreview.TrainingDraft(featRef,Map.of(second,List.of(skill)))));
        equal(FeatPreview.Status.INVALID_TRAINING_SELECTION,candidate(f.state().previewFeats(1,f.cls().ref(),Optional.empty(),skipped),featRef).status());
        var good=new FeatPreview.Request(key,Map.of(),Map.of(),List.of(),Optional.of(new FeatPreview.TrainingDraft(featRef,Map.of(first,List.of(other)))));
        var next=candidate(f.state().previewFeats(1,f.cls().ref(),Optional.empty(),good),featRef);
        equal(FeatPreview.Status.TRAINING_CHOICES_REQUIRED,next.status());
        equal(List.of(skill),next.nextTrainingChoice().orElseThrow().eligible());
        var complete=Map.of(first,List.of(other),second,List.of(skill));
        var ready=new FeatPreview.Request(key,Map.of(),Map.of(),List.of(),Optional.of(new FeatPreview.TrainingDraft(featRef,complete)));
        equal(FeatPreview.Status.AVAILABLE,candidate(f.state().previewFeats(1,f.cls().ref(),Optional.empty(),ready),featRef).status());
        equal(saved,f.saved());
        f.advance(Map.of(key,Selection.feat(featRef,complete,Map.of())),List.of());
        equal(2,f.state().proficiencies().grants().size());
    }

    public static void previewRejectsAllOverCapCustomAbilityOptions() {
        var c=campaign(RuleMode.CUSTOM_DND);
        var capped=new FeatBenefit.AbilityIncrease(new FeatureGrantRule.AbilityIncrease(1,15,List.of(List.of(2))),Set.of(STRENGTH));
        var feat=feat("Limited growth",FeatureKind.GENERAL_FEAT,capped,Prerequisite.none());
        var grant=choice("General",Set.of(FeatureKind.GENERAL_FEAT));
        var f=advancement(c,List.of(grant),List.of(feat)); var key=f.key(grant); var saved=f.saved();
        var result=f.state().previewFeats(1,f.cls().ref(),Optional.empty(),new FeatPreview.Request(key,Map.of(),Map.of(),List.of()));
        equal(FeatPreview.Status.NO_ABILITY_CHOICES,candidate(result,feat.ref()).status());
        equal(List.of(),candidate(result,feat.ref()).abilityOptions());
        equal(saved,f.saved());
    }
}
