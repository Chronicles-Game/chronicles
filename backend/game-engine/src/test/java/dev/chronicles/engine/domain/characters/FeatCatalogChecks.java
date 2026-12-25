package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.FeatRule.*;
import dev.chronicles.engine.domain.characters.FeatEligibility.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.campaign.Campaign;
import java.nio.charset.StandardCharsets;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.Ability.*;

public final class FeatCatalogChecks {
    public static void srdContainsUnrepresentedFeatIdentities() {
        var catalog = baseline(campaign(RuleMode.STRICT_DND));
        // These are independent SRD definitions, not class-specific ASI milestones.
        for (String name : List.of("Skilled","Magic Initiate (Druid)","Grappler","Archery",
                "Defense","Great Weapon Fighting","Two-Weapon Fighting","Boon of Fate","Boon of Spell Recall")) {
            equal(true,catalog.definitions(FeatureDefinition.class).stream().anyMatch(f -> f.name().equals(name)));
        }
    }

    private static FeatureDefinition feat(CharacterCatalog catalog,String name) {
        return catalog.feats().stream().filter(f -> f.name().equals(name)).findFirst().orElseThrow();
    }
    private static DefinitionRef legacyPhb(String name) {
        return new DefinitionRef(UUID.nameUUIDFromBytes(("chronicles:phb-2024:feature:origin-feat:"+name)
                .getBytes(StandardCharsets.UTF_8)),1);
    }
    private static Context context(CharacterCatalog cat,String cls,int level,AbilityScores abilities,
                                   ProficiencyState training,Set<DefinitionRef> owned) {
        var c = named(cat,ClassDefinition.class,cls);
        var sub = level>=c.subclassLevel() && c.subclassLevel()>0
                ? Optional.of(cat.eligibleSubclasses(c.ref(),level).getFirst().ref()) : Optional.<DefinitionRef>empty();
        return new Context(new ClassLevels(List.of(new ClassLevels.Entry(c.ref(),level,sub))),abilities,training,owned);
    }
    private static Context ctx(CharacterCatalog cat,int level,AbilityScores abilities,DefinitionRef... owned) {
        return context(cat,"Fighter",level,abilities,ProficiencyState.empty(),Set.of(owned));
    }
    private static Status status(Campaign c,CharacterCatalog cat,String name,Context context) {
        return FeatEligibility.inspect(c,cat,feat(cat,name).ref(),context).status();
    }

    public static void srdFourCategoriesAndStableOriginIds() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        equal(19,cat.feats().size()); // 17 logical feats; Magic Initiate has three existing/explicit variants.
        equal(6L,cat.feats().stream().filter(f->f.kind()==FeatureKind.ORIGIN_FEAT).count());
        equal(2L,cat.feats().stream().filter(f->f.kind()==FeatureKind.GENERAL_FEAT).count());
        equal(4L,cat.feats().stream().filter(f->f.kind()==FeatureKind.FIGHTING_STYLE_FEAT).count());
        equal(7L,cat.feats().stream().filter(f->f.kind()==FeatureKind.EPIC_BOON_FEAT).count());
        equal(true,cat.feats().stream().allMatch(f->f.featRule().isPresent() && f.grantRule().isEmpty()));
        equal(SrdCharacterCatalog.ref("feature","background:Criminal:Alert"),feat(cat,"Alert").ref());
        equal(SrdCharacterCatalog.ref("feature","background:Acolyte:Magic Initiate (Cleric)"),feat(cat,"Magic Initiate (Cleric)").ref());
        equal(SrdCharacterCatalog.ref("feature","background:Sage:Magic Initiate (Wizard)"),feat(cat,"Magic Initiate (Wizard)").ref());
        equal(legacyPhb("Skilled"),feat(cat,"Skilled").ref());
        equal(legacyPhb("Magic Initiate (Druid)"),feat(cat,"Magic Initiate (Druid)").ref());
        equal(CharacterCatalog.Source.SRD_5_2_1,cat.sourceOf(feat(cat,"Skilled").ref()));
        var full=CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
        equal(feat(cat,"Skilled"),feat(full,"Skilled"));
        equal(Set.of(feat(cat,"Skilled").ref()),named(full,BackgroundDefinition.class,"Noble").originFeatRefs());
        equal(Set.of(feat(cat,"Magic Initiate (Druid)").ref()),named(full,BackgroundDefinition.class,"Guide").originFeatRefs());
        equal(CharacterCatalog.Source.PHB_2024,full.sourceOf(feat(full,"Tough").ref()));
        reject(()->cat.require(feat(full,"Tough").ref(),FeatureDefinition.class));
    }

    public static void levelAndAbilityAlternativesAreIndependent() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c);
        var strong=new AbilityScores(13,10,10,10,10,10);
        var agile=new AbilityScores(10,13,10,10,10,10);
        var weak=new AbilityScores(12,12,10,10,10,10);
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,"Grappler",ctx(cat,3,strong)));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,"Grappler",ctx(cat,4,strong)));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,"Grappler",ctx(cat,4,agile)));
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,"Grappler",ctx(cat,4,weak)));
        var result=FeatEligibility.inspect(c,cat,feat(cat,"Grappler").ref(),ctx(cat,3,weak));
        equal(List.of(Set.of(Missing.LEVEL,Missing.ABILITY),Set.of(Missing.LEVEL,Missing.ABILITY)),result.missingByAlternative());
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,"Boon of Fate",ctx(cat,18,strong)));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,"Boon of Fate",ctx(cat,19,strong)));
    }

    public static void requiresActualCapabilityNotNameOrClassLevel() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c); var scores=new AbilityScores(13,13,13,13,13,13);
        var style=SrdCharacterCatalog.ref("feature","class:Fighter:Fighting Style");
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,"Archery",ctx(cat,4,scores)));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,"Archery",ctx(cat,4,scores,style)));
        var spell=SrdCharacterCatalog.ref("feature","class:Wizard:Spellcasting");
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,"Boon of Spell Recall",context(cat,"Wizard",19,scores,ProficiencyState.empty(),Set.of())));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,"Boon of Spell Recall",context(cat,"Wizard",19,scores,ProficiencyState.empty(),Set.of(spell))));
        var pact=SrdCharacterCatalog.ref("feature","class:Warlock:Pact Magic");
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,"Boon of Spell Recall",context(cat,"Warlock",19,scores,ProficiencyState.empty(),Set.of(pact))));
        var customCampaign=campaign(RuleMode.CUSTOM_DND);
        var fake=new FeatureDefinition(ref(),"Fighting Style",FeatureKind.CLASS_FEATURE);
        var custom=CharacterCatalog.resolve(customCampaign,Optional.of(approved(customCampaign,fake)));
        equal(Status.PREREQUISITES_NOT_MET,status(customCampaign,custom,"Archery",ctx(custom,4,scores,fake.ref())));
    }

    public static void repeatabilityUsesStableIdentityAndVariant() {
        var c=campaign(RuleMode.STRICT_DND); var cat=baseline(c); var scores=new AbilityScores(13,13,13,13,13,13);
        var alert=feat(cat,"Alert"); var skilled=feat(cat,"Skilled"); var asi=feat(cat,"Ability Score Improvement");
        var cleric=feat(cat,"Magic Initiate (Cleric)"); var druid=feat(cat,"Magic Initiate (Druid)"); var wizard=feat(cat,"Magic Initiate (Wizard)");
        equal(Status.ALREADY_ACQUIRED,status(c,cat,"Alert",ctx(cat,4,scores,alert.ref())));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,"Skilled",ctx(cat,4,scores,skilled.ref())));
        equal(Status.MEETS_PREREQUISITES,FeatEligibility.inspect(c,cat,asi.ref(),ctx(cat,4,scores,asi.ref())).status());
        equal(Status.ALREADY_ACQUIRED,status(c,cat,cleric.name(),ctx(cat,4,scores,cleric.ref())));
        equal(Status.MEETS_PREREQUISITES,status(c,cat,druid.name(),ctx(cat,4,scores,cleric.ref())));
        equal(Status.ALREADY_ACQUIRED,status(c,cat,wizard.name(),ctx(cat,4,scores,cleric.ref(),wizard.ref())));
        equal(cleric.featRule().orElseThrow().variant().orElseThrow().familyId(),druid.featRule().orElseThrow().variant().orElseThrow().familyId());
        equal(3L,List.of(cleric,druid,wizard).stream().map(f->f.featRule().orElseThrow().variant().orElseThrow().choice()).distinct().count());
    }

    public static void approvedCustomRequirementsUseClassTrainingAndOwnedFeat() {
        var c=campaign(RuleMode.CUSTOM_DND); var base=baseline(c);
        var fighter=named(base,ClassDefinition.class,"Fighter");
        var alert=feat(base,"Alert");
        var armor=base.definitions(TrainingDefinition.class).stream().filter(d->d.kind()==TrainingDefinition.Kind.ARMOR).findFirst().orElseThrow();
        var req=new Requirement(new Prerequisite(4,Map.of(STRENGTH,13),Set.of(alert.ref())),
                Map.of(fighter.ref(),4),Set.of(armor.ref()),Set.of());
        var tal=FeatureDefinition.feat(ref(),"Homebrew Sentinel",FeatureKind.GENERAL_FEAT,
                new FeatRule(List.of(req),RepeatPolicy.ONCE,Optional.empty()));
        var cat=CharacterCatalog.resolve(c,Optional.of(approved(c,tal)));
        equal(CharacterCatalog.Source.CAMPAIGN_CUSTOM,cat.sourceOf(tal.ref()));
        var src=new ProficiencyState.Source(TrainingProfile.Phase.CLASS_START,fighter.ref(),Optional.empty());
        var training=new ProficiencyState(List.of(new ProficiencyState.Grant(armor.ref(),ProficiencyRank.PROFICIENT,src)));
        var scores=new AbilityScores(13,13,13,13,13,13);
        equal(Status.MEETS_PREREQUISITES,status(c,cat,tal.name(),context(cat,"Fighter",4,scores,training,Set.of(alert.ref()))));
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,tal.name(),ctx(cat,4,scores,alert.ref())));
        equal(Status.PREREQUISITES_NOT_MET,status(c,cat,tal.name(),context(cat,"Fighter",4,scores,training,Set.of())));
        var rogue=named(cat,ClassDefinition.class,"Rogue");
        var mixed=new Context(new ClassLevels(List.of(new ClassLevels.Entry(fighter.ref(),2,Optional.empty()),
                new ClassLevels.Entry(rogue.ref(),2,Optional.empty()))),scores,training,Set.of(alert.ref()));
        equal(Set.of(Missing.CLASS_LEVEL),FeatEligibility.inspect(c,cat,tal.ref(),mixed).missingByAlternative().getFirst());
        var strict=campaign(RuleMode.STRICT_DND);
        reject(()->CharacterCatalog.resolve(strict,Optional.of(approved(strict,tal))));
        reject(()->FeatEligibility.inspect(strict,cat,tal.ref(),mixed));
    }

    public static void malformedReferencesAndDuplicateVariantsFailClosed() {
        var c=campaign(RuleMode.CUSTOM_DND); var base=baseline(c);
        var unknown=new Requirement(new Prerequisite(1,Map.of(),Set.of(ref())),Map.of(),Set.of(),Set.of());
        var invalid=FeatureDefinition.feat(ref(),"Invalid",FeatureKind.GENERAL_FEAT,
                new FeatRule(List.of(unknown),RepeatPolicy.ONCE,Optional.empty()));
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,invalid))));
        var cleric=feat(base,"Magic Initiate (Cleric)");
        var duplicate=FeatureDefinition.feat(ref(),"Duplicate variant",FeatureKind.ORIGIN_FEAT,cleric.featRule().orElseThrow());
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,duplicate))));
        var unknownClass=new Requirement(Prerequisite.none(),Map.of(ref(),1),Set.of(),Set.of());
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,FeatureDefinition.feat(ref(),"Bad class",FeatureKind.GENERAL_FEAT,
                new FeatRule(List.of(unknownClass),RepeatPolicy.ONCE,Optional.empty()))))));
        var nonFeat=new FeatureDefinition(ref(),"Legacy origin",FeatureKind.ORIGIN_FEAT);
        var cat=CharacterCatalog.resolve(c,Optional.of(approved(c,nonFeat)));
        var context=ctx(cat,4,new AbilityScores(13,13,13,13,13,13));
        equal(Status.UNRESOLVED_RULE,FeatEligibility.inspect(c,cat,nonFeat.ref(),context).status());
        reject(()->FeatEligibility.inspect(c,cat,new DefinitionRef(cleric.ref().id(),2),context));
        reject(()->FeatEligibility.inspect(c,cat,SrdCharacterCatalog.ref("feature","class:Fighter:Fighting Style"),context));
        reject(()->new FeatRule(List.of(),RepeatPolicy.ONCE,Optional.empty()));
        reject(()->new FeatRule(List.of(Requirement.none()),RepeatPolicy.DISTINCT_VARIANT,Optional.empty()));
    }

    public static void realCharacterPreviewIsReadOnlyAndUsesCurrentState() {
        var f=CharacterCreationPipelineChecks.fixture(true);
        var character=CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),
                f.request(),List.of(),Optional.empty());
        var before=character.runtimeSnapshot();
        equal(Status.MEETS_PREREQUISITES,character.previewFeatRequirements(feat(f.catalog(),"Alert").ref()).status());
        equal(Status.PREREQUISITES_NOT_MET,character.previewFeatRequirements(feat(f.catalog(),"Grappler").ref()).status());
        equal(before,character.runtimeSnapshot());
        reject(()->character.previewFeatRequirements(ref()));
        equal(before,character.runtimeSnapshot());
    }

    public static void officialVariantFamilyCannotBeExtendedByCustomAlias() {
        var c=campaign(RuleMode.CUSTOM_DND); var cat=baseline(c);
        var original=feat(cat,"Magic Initiate (Cleric)").featRule().orElseThrow().variant().orElseThrow();
        var newVariant=new Variant(original.familyId(),named(cat,ClassDefinition.class,"Warlock").ref());
        var extra=FeatureDefinition.feat(ref(),"Magic Initiate (Warlock)",FeatureKind.ORIGIN_FEAT,
                new FeatRule(List.of(Requirement.none()),RepeatPolicy.DISTINCT_VARIANT,Optional.of(newVariant)));
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,extra))));
    }

    public static void prerequisiteDataCannotBeMutatedAndRejectsInvalidTypes() {
        var c=campaign(RuleMode.CUSTOM_DND); var cat=baseline(c);
        var alternatives=new ArrayList<>(List.of(Requirement.none()));
        var rule=new FeatRule(alternatives,RepeatPolicy.ONCE,Optional.empty());
        alternatives.clear();
        equal(1,rule.alternatives().size());
        try { rule.alternatives().clear(); throw new AssertionError("Mutable feat rule"); }
        catch (UnsupportedOperationException expected) { }
        var ability=new Prerequisite(1,Map.of(),Set.of(ref()));
        var invalid=new Requirement(ability,Map.of(),Set.of(),Set.of());
        var id=ability.requiredFeatures().iterator().next();
        var self=FeatureDefinition.feat(id,"Self",FeatureKind.GENERAL_FEAT,
                new FeatRule(List.of(invalid),RepeatPolicy.ONCE,Optional.empty()));
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,self))));
        var wrongTraining=new Requirement(Prerequisite.none(),Map.of(),Set.of(feat(cat,"Alert").ref()),Set.of());
        var wrong=FeatureDefinition.feat(ref(),"Invalid training",FeatureKind.GENERAL_FEAT,
                new FeatRule(List.of(wrongTraining),RepeatPolicy.ONCE,Optional.empty()));
        reject(()->CharacterCatalog.resolve(c,Optional.of(approved(c,wrong))));
        reject(()->FeatureDefinition.feat(ref(),"Not a feat",FeatureKind.SPECIES_TRAIT,FeatRule.once()));
    }
}
