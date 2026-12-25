package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.TrainingProfile.Phase;
import dev.chronicles.engine.domain.characters.ProficiencyState.*;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.Milestone;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.RollResult;
import java.util.*;
import static dev.chronicles.engine.domain.characters.ProficiencyRank.*;

/** Catalog-backed training resolution; commands supply only exact choice references. */
public final class ProficiencySystem {
    private ProficiencySystem() {}
    public record Request(TrainingProfile profile,Source source) {
        public Request {
            Objects.requireNonNull(profile); Objects.requireNonNull(source);
            if (profile.phase()!=source.phase() || !profile.owner().equals(source.owner()))
                throw new IllegalArgumentException("Training source mismatch");
        }
    }
    public record CreationPreview(CharacterCreation.Preview base,ProficiencyState initial,List<Request> requests) {
        public CreationPreview { requests = List.copyOf(requests); }
    }

    /** Resolve creation prerequisites before exposing further proficiency selections.
     * The resulting preview is NOT a playable character. */
    public static CreationPreview previewCreation(Campaign campaign,CharacterCatalog catalog,CharacterCreation.Draft draft,
                                                   List<RollResult> rolls,Optional<CustomProgression> progression) {
        var base = CharacterCreation.preview(campaign,catalog,draft,rolls,progression);
        List<Grant> grants = new ArrayList<>();
        var background = catalog.require(draft.background(),BackgroundDefinition.class);
        var cls = catalog.require(draft.characterClass(),ClassDefinition.class);
        var start = new Source(Phase.CLASS_START,cls.ref(),Optional.empty());
        var origin = new Source(Phase.BACKGROUND,background.ref(),Optional.empty());
        background.fixedSkills().forEach(skill -> grants.add(new Grant(skill,PROFICIENT,origin)));
        draft.classSkills().forEach(skill -> grants.add(new Grant(skill,PROFICIENT,start)));
        cls.savingThrows().forEach(ability -> grants.add(new Grant(OfficialTrainingCatalog.savingThrowRef(ability),PROFICIENT,start)));
        base.languages().forEach(lang -> grants.add(new Grant(lang,PROFICIENT,new Source(Phase.ORIGIN_LANGUAGE,lang,Optional.empty()))));
        List<Request> requests = new ArrayList<>();
        requests.add(required(catalog,background.ref(),Phase.BACKGROUND));
        requests.add(required(catalog,cls.ref(),Phase.CLASS_START));
        optional(catalog,draft.species(),Phase.SPECIES,requests);
        draft.lineage().ifPresent(ref -> optional(catalog,ref,Phase.LINEAGE,requests));
        for (var feature : base.declaredFeatureRefs().stream().sorted(Comparator.comparing(DefinitionRef::id)).toList()) {
            var def = catalog.require(feature,FeatureDefinition.class);
            if (def.kind()==FeatureKind.CLASS_FEATURE || def.kind()==FeatureKind.SUBCLASS_FEATURE) {
                DefinitionRef owner = def.kind()==FeatureKind.CLASS_FEATURE ? cls.ref() : draft.subclass().orElseThrow();
                featureRequest(catalog,new Milestone(owner,1,feature)).ifPresent(requests::add);
            } else if (!def.kind().isFeat()) optional(catalog,feature,Phase.FEATURE,requests);
        }
        return new CreationPreview(base,ProficiencyState.empty().withGrants(catalog,grants),requests);
    }

    public static ProficiencyState creation(Campaign campaign,CharacterCatalog catalog,CharacterCreation.Draft draft,
                                            List<RollResult> rolls,Optional<CustomProgression> progression,
                                            Map<DefinitionRef,List<DefinitionRef>> choices) {
        var preview = previewCreation(campaign,catalog,draft,rolls,progression);
        return resolve(catalog,preview.initial(),preview.requests(),choices);
    }

    /** Preview the training portion alone. Does not authorize a full multiclass level-up. */
    public static ProficiencyState multiclass(CharacterCatalog catalog,DefinitionRef targetClass,ProficiencyState current,
                                              Map<DefinitionRef,List<DefinitionRef>> choices) {
        return resolve(catalog,current,List.of(required(catalog,targetClass,Phase.MULTICLASS)),choices);
    }

    static Request required(CharacterCatalog catalog,DefinitionRef owner,Phase phase) {
        return new Request(catalog.trainingProfile(owner,phase).orElseThrow(() ->
                new IllegalArgumentException("Missing approved training profile for "+owner)),new Source(phase,owner,Optional.empty()));
    }
    private static void optional(CharacterCatalog catalog,DefinitionRef owner,Phase phase,List<Request> requests) {
        catalog.trainingProfile(owner,phase).ifPresent(profile -> requests.add(new Request(profile,new Source(phase,owner,Optional.empty()))));
    }
    static Optional<Request> featureRequest(CharacterCatalog catalog,Milestone milestone) {
        return catalog.trainingProfile(milestone.feature(),Phase.FEATURE)
                .map(profile -> new Request(profile,Source.feature(milestone)));
    }

    private record Pending(Request request,TrainingProfile.Choice choice) {}
    record NextChoice(DefinitionRef group,ProficiencyRank rank,int count,Set<DefinitionRef> eligible) {
        NextChoice { eligible = Set.copyOf(eligible); }
    }
    private record Resolution(ProficiencyState state,Optional<NextChoice> next) {}

    static ProficiencyState resolve(CharacterCatalog catalog,ProficiencyState current,List<Request> requests,
                                     Map<DefinitionRef,List<DefinitionRef>> selections) {
        return resolveChoices(catalog,current,requests,selections,false).state();
    }

    /** The first incomplete group, after applying fixed grants and the exact submitted prefix.
     * Empty means the supplied selections have been fully validated by the normal resolver.
     */
    static Optional<NextChoice> previewChoices(CharacterCatalog catalog,ProficiencyState current,Request request,
                                               Map<DefinitionRef,List<DefinitionRef>> selections) {
        return resolveChoices(catalog,current,List.of(request),selections,true).next();
    }

    private static Resolution resolveChoices(CharacterCatalog catalog,ProficiencyState current,List<Request> requests,
                                             Map<DefinitionRef,List<DefinitionRef>> selections,boolean partial) {
        current.validate(catalog);
        selections = Map.copyOf(selections);
        Set<DefinitionRef> expected = new HashSet<>();
        List<Grant> fixed = new ArrayList<>(), expertise = new ArrayList<>();
        List<Pending> choices = new ArrayList<>();
        Set<Source> sources = new HashSet<>();
        for (Request request : requests) {
            var profile = catalog.require(request.profile().ref(),TrainingProfile.class);
            if (!profile.equals(request.profile()) || !sources.add(request.source()))
                throw new IllegalArgumentException("Invalid or repeated training profile");
            for (var entry : profile.fixed().entrySet()) {
                var grant = new Grant(entry.getKey(),entry.getValue(),request.source());
                (entry.getValue()==EXPERTISE ? expertise : fixed).add(grant);
            }
            for (var choice : profile.choices()) {
                if (!expected.add(choice.ref())) throw new IllegalArgumentException("Repeated training choice group");
                choices.add(new Pending(request,choice));
            }
        }
        if (partial ? !expected.containsAll(selections.keySet()) : !expected.equals(selections.keySet())) throw new IllegalArgumentException("Missing or unexpected training selections");
        var result = current.withGrants(catalog,fixed);
        // All new ordinary training must be acquired before Expertise is resolved.
        choices.sort(Comparator.comparing(p -> p.choice().rank()));
        boolean appliedFixedExpertise = false;
        int processed = 0;
        for (Pending pending : choices) {
            var choice = pending.choice();
            if (choice.rank()==EXPERTISE && !appliedFixedExpertise) {
                result = result.withGrants(catalog,expertise); appliedFixedExpertise = true;
            }
            // A ledger source cannot grant the same target twice, even at different ranks.
            var eligible = new HashSet<>(choice.eligible(catalog,result));
            result.grants().stream().filter(g -> g.source().equals(pending.request().source()))
                    .forEach(g -> eligible.remove(g.target()));
            if (!selections.containsKey(choice.ref())) {
                if (!partial) throw new IllegalArgumentException("Missing training selection");
                if (processed != selections.size()) throw new IllegalArgumentException("Training choices must follow group order");
                return new Resolution(result,Optional.of(new NextChoice(choice.ref(),choice.rank(),choice.count(),eligible)));
            }
            processed++;
            var selected = List.copyOf(selections.get(choice.ref()));
            if (selected.size()!=choice.count() || new HashSet<>(selected).size()!=selected.size()
                    || !eligible.containsAll(selected))
                throw new IllegalArgumentException("Unavailable or duplicate training choice: "+choice.ref());
            result = result.withGrants(catalog,selected.stream().map(t -> new Grant(t,choice.rank(),pending.request().source())).toList());
        }
        return new Resolution(appliedFixedExpertise ? result : result.withGrants(catalog,expertise),Optional.empty());
    }
}
