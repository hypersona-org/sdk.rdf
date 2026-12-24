package org.hypersona.sdk.rdf.generator.ontology;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code hsd:minLength} of each property of one shape, with what it inherits. A child's property replaces a
 * parent's of the same name, but what the parent asks of the same path still holds: the higher minimum counts.
 * Pass the properties of the farthest parent first.
 */
public final class MinLengths {

    private final Map<Field, Integer> minimums = new HashMap<>();

    /** Adds {@code property} and returns the minimum that holds for it. */
    public Optional<Integer> add(HsdPropertyDef property) {
        var field = new Field(property.name(), property.pathIri());
        property.minLength().ifPresent(min -> minimums.merge(field, min, Math::max));
        return Optional.ofNullable(minimums.get(field));
    }

    private record Field(String name, Optional<String> path) {}
}
