package dev.chronicles.engine.domain.characters.naming;

import dev.chronicles.engine.domain.common.DomainValidation;

/** Structural validation only; names are not character identities or rules prerequisites. */
public final class NameValidator {
    private NameValidator() {}

    public static String normalize(String value) {
        String name = DomainValidation.nonBlank(value, "character name");
        if (value.codePoints().anyMatch(Character::isISOControl)
                || value.codePoints().anyMatch(c -> c == 0x2028 || c == 0x2029)) {
            throw new IllegalArgumentException("Character name contains a control or line separator");
        }
        return name;
    }
}
