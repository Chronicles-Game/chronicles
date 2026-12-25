package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.TrainingProfile.Phase;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.Milestone;
import java.util.*;

/** Immutable ledger of independent grants. The character retains only the current ledger. */
public record ProficiencyState(List<Grant> grants) {
    public record Source(Phase phase,DefinitionRef owner,Optional<Milestone> milestone) {
        public Source {
            Objects.requireNonNull(phase); Objects.requireNonNull(owner); Objects.requireNonNull(milestone);
            if (milestone.isPresent() && phase!=Phase.FEATURE)
                throw new IllegalArgumentException("Invalid feature training source");
        }
        public static Source feat(Milestone milestone,DefinitionRef feat) {
            return new Source(Phase.FEATURE,feat,Optional.of(milestone));
        }
        public static Source feature(Milestone milestone) {
            return new Source(Phase.FEATURE,milestone.feature(),Optional.of(milestone));
        }
    }
    public record Grant(DefinitionRef target,ProficiencyRank rank,Source source) {
        public Grant { Objects.requireNonNull(target); Objects.requireNonNull(rank); Objects.requireNonNull(source); }
    }
    private record Key(DefinitionRef target,Source source) {}
    public ProficiencyState { grants = List.copyOf(grants); }
    public static ProficiencyState empty() { return new ProficiencyState(List.of()); }

    public ProficiencyRank rank(CharacterCatalog catalog,DefinitionRef target) {
        var definition = catalog.require(target,CharacterDefinition.class);
        Set<DefinitionRef> applicable = new HashSet<>();
        applicable.add(target);
        if (definition instanceof TrainingDefinition d && d.kind()==TrainingDefinition.Kind.WEAPON) applicable.addAll(d.groups());
        return grants.stream().filter(g -> applicable.contains(g.target())).map(Grant::rank)
                .max(Comparator.naturalOrder()).orElse(ProficiencyRank.NONE);
    }
    public SkillProficiencies skills(CharacterCatalog catalog) {
        Map<DefinitionRef,ProficiencyRank> ranks = new HashMap<>();
        for (var skill : catalog.definitions(SkillDefinition.class)) {
            var rank = rank(catalog,skill.ref());
            if (rank!=ProficiencyRank.NONE) ranks.put(skill.ref(),rank);
        }
        return new SkillProficiencies(ranks);
    }
    /** For an ability check that legitimately uses both a skill and a tool.
     * The caller must determine the check context; proficiency bonuses do not stack.
     * This flag is only the advantage contribution from simultaneous proficiency.
     */
    public record ToolSkillTraining(ProficiencyRank rank,boolean advantage) {}
    public ToolSkillTraining toolSkillTraining(CharacterCatalog catalog,DefinitionRef skill,DefinitionRef tool) {
        catalog.require(skill,SkillDefinition.class);
        if (catalog.require(tool,TrainingDefinition.class).kind()!=TrainingDefinition.Kind.TOOL)
            throw new IllegalArgumentException("Expected individual tool");
        return combineToolSkillTraining(rank(catalog,skill),rank(catalog,tool));
    }
    static ToolSkillTraining combineToolSkillTraining(ProficiencyRank a,ProficiencyRank b) {
        return new ToolSkillTraining(a.ordinal()>=b.ordinal()?a:b,
                a.ordinal()>=ProficiencyRank.PROFICIENT.ordinal() && b.ordinal()>=ProficiencyRank.PROFICIENT.ordinal());
    }
    public boolean knowsLanguage(CharacterCatalog catalog,DefinitionRef language) {
        catalog.require(language,LanguageDefinition.class);
        return rank(catalog,language)==ProficiencyRank.PROFICIENT;
    }
    public boolean savingThrow(CharacterCatalog catalog,Ability ability) {
        return rank(catalog,OfficialTrainingCatalog.savingThrowRef(ability))==ProficiencyRank.PROFICIENT;
    }

    /** Trusted rule-service operation, never a client command. */
    public ProficiencyState withGrants(CharacterCatalog catalog,List<Grant> additional) {
        List<Grant> next = new ArrayList<>(grants); next.addAll(additional);
        var result = new ProficiencyState(next); result.validate(catalog); return result;
    }
    public ProficiencyState withoutSource(CharacterCatalog catalog,Source source) {
        var result = new ProficiencyState(grants.stream().filter(g -> !g.source().equals(source)).toList());
        result.validate(catalog); return result;
    }
    static void validateTarget(CharacterCatalog catalog,DefinitionRef ref,ProficiencyRank rank) {
        var target = catalog.require(ref,CharacterDefinition.class);
        boolean skill = target instanceof SkillDefinition;
        boolean tool = target instanceof TrainingDefinition d && d.kind()==TrainingDefinition.Kind.TOOL;
        boolean valid = skill || target instanceof LanguageDefinition || target instanceof TrainingDefinition d
                && d.kind()!=TrainingDefinition.Kind.TOOL_GROUP;
        if (!valid || rank==ProficiencyRank.NONE || rank==ProficiencyRank.HALF && !skill
                || rank==ProficiencyRank.EXPERTISE && !(skill || tool))
            throw new IllegalArgumentException("Invalid proficiency target or rank");
    }
    void validate(CharacterCatalog catalog) {
        Set<Key> seen = new HashSet<>();
        for (Grant grant : grants) {
            validateTarget(catalog,grant.target(),grant.rank());
            var owner = catalog.require(grant.source().owner(),TrainingProfile.ownerType(grant.source().phase()));
            if (grant.source().milestone().isPresent() && !grant.source().owner().equals(grant.source().milestone().get().feature())
                    && !(owner instanceof FeatureDefinition f && f.kind().isFeat()))
                throw new IllegalArgumentException("Training source mismatches milestone");
            if (!seen.add(new Key(grant.target(),grant.source()))) throw new IllegalArgumentException("Duplicate source grant");
            if (grant.rank()==ProficiencyRank.EXPERTISE && grants.stream().noneMatch(g ->
                    g.target().equals(grant.target()) && g.rank()==ProficiencyRank.PROFICIENT))
                throw new IllegalArgumentException("Expertise requires underlying proficiency");
            if (grant.source().phase()==Phase.ORIGIN_LANGUAGE && (!grant.source().owner().equals(grant.target())
                    || grant.rank()!=ProficiencyRank.PROFICIENT))
                throw new IllegalArgumentException("Invalid origin language grant");
        }
    }
    void validateRuntime(CharacterCatalog catalog,ClassLevels levels,List<FeatureAcquisition> acquisitions) {
        validate(catalog);
        for (Grant grant : grants) {
            var source = grant.source();
            if (source.phase()==Phase.CLASS_START && !levels.entries().getFirst().characterClass().equals(source.owner()))
                throw new IllegalArgumentException("Starting training source is not the first class");
            if (source.phase()==Phase.MULTICLASS && levels.entries().stream().skip(1)
                    .noneMatch(e -> e.characterClass().equals(source.owner())))
                throw new IllegalArgumentException("Multiclass training source not allocated");
            if (source.phase()==Phase.FEATURE) {
                var feature = catalog.require(source.owner(),FeatureDefinition.class);
                if (feature.kind().isFeat()) {
                    var milestone = source.milestone().orElseThrow(() -> new IllegalArgumentException("Missing feat training milestone"));
                    if (acquisitions.stream().noneMatch(a -> a.milestone().equals(milestone)
                            && a.selection().selectedFeat().filter(source.owner()::equals).isPresent()))
                        throw new IllegalArgumentException("Unacquired feat training");
                } else if (feature.kind()==FeatureKind.CLASS_FEATURE || feature.kind()==FeatureKind.SUBCLASS_FEATURE) {
                    var milestone = source.milestone().orElseThrow(() -> new IllegalArgumentException("Missing training milestone"));
                    if (acquisitions.stream().noneMatch(a -> a.milestone().equals(milestone))) {
                        // Initial features are validated against the starting class/subclass schedule.
                        var first = levels.entries().getFirst();
                        var schedule = first.characterClass().equals(milestone.owner())
                                ? catalog.require(milestone.owner(),ClassDefinition.class).declaredFeaturesByLevel()
                                : first.subclass().filter(milestone.owner()::equals).isPresent()
                                  ? catalog.require(milestone.owner(),SubclassDefinition.class).declaredFeaturesByLevel() : Map.<Integer,Set<DefinitionRef>>of();
                        if (milestone.classLevel()!=1 || !schedule.getOrDefault(1,Set.of()).contains(source.owner()))
                            throw new IllegalArgumentException("Unacquired training feature");
                    }
                }
            }
            if (!authorizedTarget(catalog,grant))
                throw new IllegalArgumentException("Training target not declared by source");
        }
    }
    private static boolean authorizedTarget(CharacterCatalog catalog,Grant g) {
        var s = g.source(); var target = g.target();
        if (s.phase()==Phase.ORIGIN_LANGUAGE)
            return catalog.require(target,LanguageDefinition.class).standardChoice();
        if (g.rank()==ProficiencyRank.PROFICIENT && s.phase()==Phase.CLASS_START) {
            var c = catalog.require(s.owner(),ClassDefinition.class);
            if (c.skillOptions().contains(target) || c.savingThrows().stream().anyMatch(a -> OfficialTrainingCatalog.savingThrowRef(a).equals(target))) return true;
        }
        if (g.rank()==ProficiencyRank.PROFICIENT && s.phase()==Phase.BACKGROUND
                && catalog.require(s.owner(),BackgroundDefinition.class).fixedSkills().contains(target)) return true;
        return catalog.trainingProfile(s.owner(),s.phase()).map(p ->
                p.fixed().get(target)==g.rank() || p.choices().stream().anyMatch(c -> c.rank()==g.rank() && c.candidates(catalog).contains(target)))
                .orElse(false);
    }
}
