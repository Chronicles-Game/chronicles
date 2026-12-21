package dev.chronicles.engine.domain.characters.naming;

/** Preview only: the caller may use, change or discard the proposed name. */
public record NameGenerationResult(String profileId, String name) {
    public NameGenerationResult {
        name = NameValidator.normalize(name);
    }
}
