package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Resolves an authorized milestone, never an independent player-supplied grant. */
final class FeatAcquisitionService {
    private FeatAcquisitionService() {}
    private static final DefinitionRef ASI = SrdCharacterCatalog.ref("feat","Ability Score Improvement");
    record Result(AbilityScores abilities,ProficiencyState proficiency,Selection selection) {}

    static DefinitionRef selected(FeatureGrantRule.FeatGrant grant,Selection selection) {
        DefinitionRef ref = selection.selectedFeat().orElseGet(() -> grant.legacyAsi() && !selection.abilityIncreases().isEmpty()
                ? ASI : grant.fixedFeat().orElseThrow(() -> new IllegalArgumentException("Missing selected feat")));
        if (grant.fixedFeat().isPresent() && !grant.fixedFeat().get().equals(ref))
            throw new IllegalArgumentException("Feat is not granted by origin");
        return ref;
    }

    static FeatRule rule(CharacterCatalog catalog,DefinitionRef ref,FeatureGrantRule.FeatGrant grant) {
        var feat = catalog.require(ref,FeatureDefinition.class);
        if (!grant.allowedKinds().contains(feat.kind()))
            throw new IllegalArgumentException("Unavailable feat category");
        return feat.featRule().filter(r -> r.benefit().isPresent())
                .orElseThrow(() -> new IllegalArgumentException("Unresolved feat benefit: "+feat.name()));
    }

    static Set<DefinitionRef> acquiredFeatRefs(CharacterCatalog catalog,List<FeatureAcquisition> acquisitions) {
        Set<DefinitionRef> result = new HashSet<>();
        for (var acquisition : acquisitions) {
            acquiredFeatRef(catalog,acquisition).ifPresent(result::add);
        }
        return Set.copyOf(result);
    }

    static Optional<DefinitionRef> acquiredFeatRef(CharacterCatalog catalog,FeatureAcquisition acquisition) {
        var selection = acquisition.selection();
        if (selection.selectedFeat().isPresent()) return selection.selectedFeat();
        var feature = catalog.require(acquisition.milestone().feature(),FeatureDefinition.class);
        return feature.grantRule().flatMap(FeatureGrantRule::featGrant)
                .filter(FeatureGrantRule.FeatGrant::legacyAsi).map(g -> selected(g,selection));
    }

    static Set<DefinitionRef> allRefs(CharacterCatalog catalog,List<FeatureAcquisition> acquisitions) {
        Set<DefinitionRef> refs = new HashSet<>(acquiredFeatRefs(catalog,acquisitions));
        acquisitions.forEach(a -> refs.add(a.milestone().feature()));
        return Set.copyOf(refs);
    }

    /** A fighting-style source itself confers the prerequisite capability for its own choice.
     * Only the explicitly authorized, category-scoped milestone can do this; generic feat
     * grants and name-matched features do not confer the capability.
     */
    static FeatEligibility.Assessment assessment(Campaign campaign,CharacterCatalog catalog,DefinitionRef ref,
                                                 FeatEligibility.Context context,Milestone milestone) {
        var source = catalog.require(milestone.feature(),FeatureDefinition.class);
        if (source.selection()==FeatureSelection.FIGHTING_STYLE_FEAT_CHOICE
                && catalog.require(ref,FeatureDefinition.class).kind()==FeatureKind.FIGHTING_STYLE_FEAT) {
            Set<DefinitionRef> features = new HashSet<>(context.acquiredFeatures());
            features.add(source.ref());
            context = new FeatEligibility.Context(context.levels(),context.abilities(),context.proficiencies(),features);
        }
        return FeatEligibility.inspect(campaign,catalog,ref,context);
    }

    static Result resolve(Campaign campaign,CharacterCatalog catalog,ClassLevels levels,AbilityScores before,
                          ProficiencyState training,List<FeatureAcquisition> current,Milestone milestone,
                          FeatureGrantRule.FeatGrant grant,Selection selection) {
        DefinitionRef ref = selected(grant,selection);
        FeatRule rule = rule(catalog,ref,grant);
        var assessment = assessment(campaign,catalog,ref,
                new FeatEligibility.Context(levels,before,training,allRefs(catalog,current)),milestone);
        if (assessment.status()!=FeatEligibility.Status.MEETS_PREREQUISITES)
            throw new IllegalArgumentException("Feat is not eligible: "+assessment.status());
        var benefit = rule.benefit().orElseThrow();
        if (benefit.abilityBenefit().isPresent()) {
            var increase = benefit.abilityBenefit().orElseThrow();
            increase.validateSelection(selection.abilityIncreases());
            before = increase.rule().apply(levels.totalLevel(),before,selection.abilityIncreases(),
                    campaign.settings().rules().mode(),catalog.sourceOf(ref));
        } else if (!selection.abilityIncreases().isEmpty()) {
            throw new IllegalArgumentException("Unexpected feat ability change");
        }
        if (benefit.trainingBenefit().isPresent()) {
            var profile = catalog.require(benefit.trainingBenefit().orElseThrow().profile(),TrainingProfile.class);
            training = ProficiencySystem.resolve(catalog,training,
                    List.of(new ProficiencySystem.Request(profile,ProficiencyState.Source.feat(milestone,ref))),selection.options());
        } else if (!selection.options().isEmpty()) {
            throw new IllegalArgumentException("Unexpected feat options");
        }
        return new Result(before,training,Selection.feat(ref,selection.options(),selection.abilityIncreases()));
    }

    /** Trusted save: check structural choices and exact training ledger; do not reapply effects. */
    static DefinitionRef validateSaved(CharacterCatalog catalog,ClassLevels levels,ProficiencyState training,
                                       FeatureAcquisition acquisition,FeatureGrantRule.FeatGrant grant,Set<DefinitionRef> seen) {
        var selection = acquisition.selection();
        if (selection.selectedFeat().isEmpty() && !grant.legacyAsi())
            throw new IllegalArgumentException("Missing saved feat identity");
        var ref = selected(grant,selection);
        var rule = rule(catalog,ref,grant);
        // Levels can only increase. Reject impossible level predicates in a trusted save,
        // but never reconstruct historic ability scores, proficiency or feature prerequisites.
        var levelPossible = rule.alternatives().stream().anyMatch(r -> levels.totalLevel() >= r.common().minimumLevel()
                && r.minimumClassLevels().entrySet().stream().allMatch(req -> levels.entries().stream()
                        .anyMatch(e -> e.characterClass().equals(req.getKey()) && e.level() >= req.getValue())));
        if (!levelPossible) throw new IllegalArgumentException("Saved feat level prerequisites impossible");
        if (!seen.add(ref) && rule.repeatPolicy()!=FeatRule.RepeatPolicy.REPEATABLE)
            throw new IllegalArgumentException("Duplicate saved non-repeatable feat");
        var source = ProficiencyState.Source.feat(acquisition.milestone(),ref);
        Set<ProficiencyState.Grant> expected = new HashSet<>();
        var benefit = rule.benefit().orElseThrow();
        if (benefit.abilityBenefit().isPresent()) {
            var increase = benefit.abilityBenefit().orElseThrow();
            if (levels.totalLevel()<increase.rule().minimumTotalLevel())
                throw new IllegalArgumentException("Invalid saved feat ability change");
            increase.validateSelection(selection.abilityIncreases());
        } else if (!selection.abilityIncreases().isEmpty()) {
            throw new IllegalArgumentException("Unexpected saved feat increase");
        }
        if (benefit.trainingBenefit().isPresent()) {
            var profile = catalog.require(benefit.trainingBenefit().orElseThrow().profile(),TrainingProfile.class);
            profile.fixed().forEach((target,rank) -> expected.add(new ProficiencyState.Grant(target,rank,source)));
            Set<DefinitionRef> groups = new HashSet<>();
            for (var choice : profile.choices()) {
                groups.add(choice.ref());
                var options = selection.options().getOrDefault(choice.ref(),List.of());
                if (options.size()!=choice.count() || new HashSet<>(options).size()!=options.size()
                        || !choice.candidates(catalog).containsAll(options))
                    throw new IllegalArgumentException("Invalid saved feat training choices");
                for (var target : options)
                    if (!expected.add(new ProficiencyState.Grant(target,choice.rank(),source)))
                        throw new IllegalArgumentException("Repeated saved feat training target");
            }
            if (!groups.equals(selection.options().keySet())) throw new IllegalArgumentException("Unknown saved feat choice group");
        } else if (!selection.options().isEmpty()) {
            throw new IllegalArgumentException("Unexpected saved feat options");
        }
        Set<ProficiencyState.Grant> actual = new HashSet<>();
        training.grants().stream().filter(g -> g.source().equals(source)).forEach(actual::add);
        if (!expected.equals(actual)) throw new IllegalArgumentException("Saved feat training does not match selection");
        return ref;
    }
}
