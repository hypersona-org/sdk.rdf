package org.hypersona.sdk.rdf.generator.model;

import java.util.List;

/**
 * Intermediate representation of an enumeration (closed set of named values).
 *
 * @param iri     the IRI of this enumeration resource
 * @param name    type name (derived from rdfs:label or hsd:name)
 * @param members ordered list of member definitions
 */
public record EnumerationDefinition(
        String iri,
        String name,
        List<Member> members
) {
    /**
     * A single member of an enumeration.
     *
     * @param iri  the IRI of the member resource
     * @param name member name (derived from rdfs:label or hsd:name)
     */
    public record Member(String iri, String name) {}
}
