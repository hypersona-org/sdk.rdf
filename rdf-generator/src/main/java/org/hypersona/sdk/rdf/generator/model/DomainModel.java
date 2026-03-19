package org.hypersona.sdk.rdf.generator.model;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The complete domain model parsed from one or more ontology files.
 *
 * @param shapes       all shape definitions
 * @param enumerations all enumeration definitions
 */
public record DomainModel(
        List<ShapeDefinition> shapes,
        List<EnumerationDefinition> enumerations
) {
    /** Index shapes by IRI for fast lookup. */
    public Map<String, ShapeDefinition> shapesByIri() {
        return shapes.stream()
                .collect(Collectors.toMap(ShapeDefinition::iri, Function.identity()));
    }

    /** Index enumerations by IRI for fast lookup. */
    public Map<String, EnumerationDefinition> enumerationsByIri() {
        return enumerations.stream()
                .collect(Collectors.toMap(EnumerationDefinition::iri, Function.identity()));
    }
}
