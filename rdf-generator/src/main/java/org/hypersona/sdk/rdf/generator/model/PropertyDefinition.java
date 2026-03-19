package org.hypersona.sdk.rdf.generator.model;

/**
 * Intermediate representation of a single property within a domain shape.
 *
 * @param name          accessor name (derived from rdfs:label or hsd:name)
 * @param pathIri       the predicate IRI (hsd:path)
 * @param datatype      XSD datatype IRI, or null if not a literal property
 * @param nodeShapeRef  IRI of the referenced hsd:Shape, or null
 * @param enumerationRef IRI of the referenced hsd:Enumeration, or null
 * @param isUri         true if this property holds an external URI reference
 * @param minCount      minimum cardinality (0 = optional, 1+ = required)
 * @param maxCount      maximum cardinality (1 = single, -1 = unbounded)
 */
public record PropertyDefinition(
        String name,
        String pathIri,
        String datatype,
        String nodeShapeRef,
        String enumerationRef,
        boolean isUri,
        int minCount,
        int maxCount
) {
    public boolean isRequired() {
        return minCount >= 1;
    }

    public boolean isMultiValued() {
        return maxCount != 1;
    }

    public boolean isLiteral() {
        return datatype != null;
    }

    public boolean isNestedShape() {
        return nodeShapeRef != null;
    }

    public boolean isEnumeration() {
        return enumerationRef != null;
    }
}
