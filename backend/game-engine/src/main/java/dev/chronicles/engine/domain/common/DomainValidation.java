package dev.chronicles.engine.domain.common;

import java.util.Objects;

/** Shared structural checks; campaign-dependent D&D rules belong in rule services. */
public final class DomainValidation {
    private DomainValidation() {}

    public static String nonBlank(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.strip();
    }
}
