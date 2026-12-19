package dev.chronicles.engine.domain.rules;

import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Pinned ruleset identity and version, resolved by the server's rule catalog. */
public record RuleSetRef(String id, String version, RuleMode mode) {
    public RuleSetRef {
        id = DomainValidation.nonBlank(id, "ruleset id");
        version = DomainValidation.nonBlank(version, "ruleset version");
        Objects.requireNonNull(mode, "mode");
    }
}
