package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Read-only, source-scoped inspection. A preview is never an acquisition authorization. */
public final class FeatPreview {
    private FeatPreview() {}

    public enum Status {
        SOURCE_RESTRICTED, UNRESOLVED_RULE, PREREQUISITES_NOT_MET, ALREADY_ACQUIRED,
        UNRESOLVED_BENEFIT, NO_ABILITY_CHOICES, NO_TRAINING_CHOICES,
        INVALID_TRAINING_SELECTION, TRAINING_CHOICES_REQUIRED, AVAILABLE
    }

    public record TrainingDraft(DefinitionRef feat,Map<DefinitionRef,List<DefinitionRef>> selections) {
        public TrainingDraft {
            Objects.requireNonNull(feat);
            selections = copyChoices(selections);
        }
    }

    /** Previous grants must be the exact required selections before the target in grantOrder.
     * A training draft is optional and applies exclusively to the named candidate.
     */
    public record Request(Milestone milestone,Map<Milestone,Selection> earlierSelections,
                          Map<DefinitionRef,List<DefinitionRef>> baseTrainingSelections,List<Milestone> grantOrder,
                          Optional<TrainingDraft> trainingDraft) {
        public Request(Milestone milestone,Map<Milestone,Selection> earlierSelections,
                       Map<DefinitionRef,List<DefinitionRef>> baseTrainingSelections,List<Milestone> grantOrder) {
            this(milestone,earlierSelections,baseTrainingSelections,grantOrder,Optional.empty());
        }
        public Request {
            Objects.requireNonNull(milestone);
            earlierSelections = Map.copyOf(earlierSelections);
            baseTrainingSelections = copyChoices(baseTrainingSelections);
            grantOrder = List.copyOf(grantOrder);
            Objects.requireNonNull(trainingDraft);
        }
    }

    private static Map<DefinitionRef,List<DefinitionRef>> copyChoices(Map<DefinitionRef,List<DefinitionRef>> choices) {
        Map<DefinitionRef,List<DefinitionRef>> copy = new HashMap<>();
        choices.forEach((ref,values) -> copy.put(ref,List.copyOf(values)));
        return Map.copyOf(copy);
    }

    /** A complete legal ability selection and its actual projected scores (including strict caps). */
    public record AbilityOption(Map<Ability,Integer> increases,AbilityScores resultingScores) {
        public AbilityOption { increases = Map.copyOf(increases); Objects.requireNonNull(resultingScores); }
    }

    /** Exactly the first unselected group in resolver order. Later groups depend on the chosen prefix.
     * Candidate targets are legal for this group, not a promise that every later group can be completed.
     */
    public record TrainingChoice(DefinitionRef group,ProficiencyRank rank,int count,List<DefinitionRef> eligible) {
        public TrainingChoice { eligible = List.copyOf(eligible); }
    }

    public record Candidate(DefinitionRef feat,FeatureKind kind,String displayName,Status status,
                            Optional<FeatEligibility.Assessment> assessment,List<AbilityOption> abilityOptions,
                            Map<DefinitionRef,ProficiencyRank> fixedTraining,Optional<TrainingChoice> nextTrainingChoice,
                            Optional<String> detail) {
        public Candidate {
            Objects.requireNonNull(feat); Objects.requireNonNull(kind); Objects.requireNonNull(displayName);
            Objects.requireNonNull(status); Objects.requireNonNull(assessment);
            abilityOptions = List.copyOf(abilityOptions);
            fixedTraining = Map.copyOf(fixedTraining);
            Objects.requireNonNull(nextTrainingChoice); Objects.requireNonNull(detail);
        }
    }

    /** AVAILABLE means a legal ability option exists (if required) and training choices are resolved.
     * Operation-wide blockers still prohibit final creation or advancement.
     */
    public record Result(Milestone milestone,int proposedLevel,List<String> blockers,List<Candidate> candidates) {
        public Result { blockers = List.copyOf(blockers); candidates = List.copyOf(candidates); }
    }

    static Result inspect(Campaign campaign,CharacterCatalog catalog,Map<Milestone,FeatureGrantRule> grants,
                          ClassLevels levels,AbilityScores scores,ProficiencyState training,
                          List<FeatureAcquisition> current,Request request,List<String> blockers) {
        var before = FeatureAdvancement.resolveBeforeFeat(campaign,catalog,grants,levels,scores,training,current,request);
        if (before.acquisitions().stream().anyMatch(a -> a.milestone().equals(request.milestone())))
            throw new IllegalArgumentException("Feature milestone already acquired");
        var grant = grants.get(request.milestone()).featGrant().orElseThrow();
        request.trainingDraft().ifPresent(draft -> {
            if (!catalog.require(draft.feat(),FeatureDefinition.class).kind().isFeat())
                throw new IllegalArgumentException("Training draft is not a feat");
        });
        var context = new FeatEligibility.Context(levels,before.abilities(),before.proficiencies(),
                FeatAcquisitionService.allRefs(catalog,before.acquisitions()));
        var candidates = catalog.feats().stream()
                .sorted(Comparator.comparing((FeatureDefinition f) -> catalog.displayName(f.ref()),String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(f -> f.ref().id()))
                .map(feat -> candidate(campaign,catalog,context,request,grant,feat)).toList();
        return new Result(request.milestone(),levels.totalLevel(),blockers,candidates);
    }

    private static Candidate candidate(Campaign campaign,CharacterCatalog catalog,FeatEligibility.Context context,
                                       Request request,FeatureGrantRule.FeatGrant grant,FeatureDefinition feat) {
        if (!grant.allowedKinds().contains(feat.kind()) || grant.fixedFeat().filter(ref -> !ref.equals(feat.ref())).isPresent())
            return blocked(catalog,feat,Status.SOURCE_RESTRICTED,Optional.empty());
        var assessment = FeatAcquisitionService.assessment(campaign,catalog,feat.ref(),context,request.milestone());
        var status = switch (assessment.status()) {
            case MEETS_PREREQUISITES -> Status.AVAILABLE;
            case PREREQUISITES_NOT_MET -> Status.PREREQUISITES_NOT_MET;
            case ALREADY_ACQUIRED -> Status.ALREADY_ACQUIRED;
            case UNRESOLVED_RULE -> Status.UNRESOLVED_RULE;
        };
        if (status != Status.AVAILABLE) return blocked(catalog,feat,status,Optional.of(assessment));
        var benefit = feat.featRule().orElseThrow().benefit();
        if (benefit.isEmpty()) return blocked(catalog,feat,Status.UNRESOLVED_BENEFIT,Optional.of(assessment));

        var ability = benefit.get().abilityBenefit();
        List<AbilityOption> options = ability.map(a -> abilityOptions(campaign,catalog,context,feat.ref(),a)).orElse(List.of());
        if (ability.isPresent() && options.isEmpty())
            return blocked(catalog,feat,Status.NO_ABILITY_CHOICES,Optional.of(assessment));

        var selected = request.trainingDraft().filter(draft -> draft.feat().equals(feat.ref()))
                .map(TrainingDraft::selections).orElse(Map.of());
        Map<DefinitionRef,ProficiencyRank> fixed = Map.of();
        Optional<TrainingChoice> next = Optional.empty();
        Optional<String> detail = Optional.empty();
        if (benefit.get().trainingBenefit().isPresent()) {
            var profile = catalog.require(benefit.get().trainingBenefit().orElseThrow().profile(),TrainingProfile.class);
            fixed = profile.fixed();
            try {
                next = ProficiencySystem.previewChoices(catalog,context.proficiencies(),
                                new ProficiencySystem.Request(profile,ProficiencyState.Source.feat(request.milestone(),feat.ref())),selected)
                        .map(choice -> new TrainingChoice(choice.group(),choice.rank(),choice.count(),choice.eligible().stream()
                                .sorted(Comparator.comparing((DefinitionRef ref) -> catalog.displayName(ref),String.CASE_INSENSITIVE_ORDER)
                                        .thenComparing(DefinitionRef::id)).toList()));
                if (next.isPresent()) {
                    var group = next.orElseThrow();
                    status = group.eligible().size()<group.count() ? Status.NO_TRAINING_CHOICES : Status.TRAINING_CHOICES_REQUIRED;
                }
            } catch (IllegalArgumentException e) {
                status = selected.isEmpty() ? Status.NO_TRAINING_CHOICES : Status.INVALID_TRAINING_SELECTION;
                detail = Optional.ofNullable(e.getMessage());
            }
        } else if (!selected.isEmpty()) {
            status = Status.INVALID_TRAINING_SELECTION;
            detail = Optional.of("Unexpected feat training selections");
        }
        return new Candidate(feat.ref(),feat.kind(),catalog.displayName(feat.ref()),status,Optional.of(assessment),options,fixed,next,detail);
    }

    private static Candidate blocked(CharacterCatalog catalog,FeatureDefinition feat,Status status,
                                     Optional<FeatEligibility.Assessment> assessment) {
        return new Candidate(feat.ref(),feat.kind(),catalog.displayName(feat.ref()),status,assessment,List.of(),Map.of(),
                Optional.empty(),Optional.empty());
    }

    private static List<AbilityOption> abilityOptions(Campaign campaign,CharacterCatalog catalog,FeatEligibility.Context context,
                                                      DefinitionRef ref,FeatBenefit.AbilityIncrease benefit) {
        var unique = new LinkedHashMap<Map<Ability,Integer>,AbilityOption>();
        var source = catalog.sourceOf(ref);
        for (var pattern : benefit.rule().patterns()) {
            enumerate(benefit.allowed(),pattern,0,new EnumMap<>(Ability.class),increases -> {
                if (unique.containsKey(increases)) return;
                try {
                    var result = benefit.rule().apply(context.levels().totalLevel(),context.abilities(),increases,
                            campaign.settings().rules().mode(),source);
                    unique.put(increases,new AbilityOption(increases,result));
                } catch (IllegalArgumentException | ArithmeticException invalid) {
                    // No legal result for this assignment under the pinned rule and current scores.
                }
            });
        }
        return List.copyOf(unique.values());
    }

    /** At most 6 distinct abilities per configured pattern. Never enumerate combinations of tools/skills. */
    private static void enumerate(Set<Ability> allowed,List<Integer> pattern,int index,EnumMap<Ability,Integer> current,
                                  java.util.function.Consumer<Map<Ability,Integer>> consumer) {
        if (index==pattern.size()) { consumer.accept(Map.copyOf(current)); return; }
        for (Ability ability : Ability.values()) {
            if (allowed.contains(ability) && !current.containsKey(ability)) {
                current.put(ability,pattern.get(index));
                enumerate(allowed,pattern,index+1,current,consumer);
                current.remove(ability);
            }
        }
    }
}
