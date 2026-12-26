package org.hypersona.sdk.rdf.generator.ontology;

import java.util.Locale;
import java.util.Optional;

/** How a property marked with {@code hsd:searchable} is searched. The mark holds the name in lower case. */
public enum SearchUse {
    /** By its whole value, or by a range of a date or a number. */
    VALUE,
    /** By the words in it. */
    TEXT;

    static Optional<SearchUse> of(String mark) {
        for (var use : values()) {
            if (use.name().toLowerCase(Locale.ROOT).equals(mark)) {
                return Optional.of(use);
            }
        }
        return Optional.empty();
    }
}
