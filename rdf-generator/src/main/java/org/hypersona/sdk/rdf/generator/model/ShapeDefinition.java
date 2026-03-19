package org.hypersona.sdk.rdf.generator.model;

import java.util.List;

/**
 * Intermediate representation of a domain shape.
 *
 * @param iri             the IRI of this shape resource
 * @param name            type name (derived from rdfs:label or hsd:name)
 * @param targetClassIri  the rdf:type IRI (hsd:targetClass), or null
 * @param jsonLdContexts  JSON-LD context URIs (hsd:jsonLdContext)
 * @param extendsShapeRef IRI of the parent shape (hsd:extends), or null
 * @param properties      property definitions
 */
public record ShapeDefinition(
        String iri,
        String name,
        String targetClassIri,
        List<String> jsonLdContexts,
        String extendsShapeRef,
        List<PropertyDefinition> properties
) {}
