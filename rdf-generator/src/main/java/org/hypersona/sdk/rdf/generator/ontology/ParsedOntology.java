package org.hypersona.sdk.rdf.generator.ontology;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Container for parsed ontology data: shapes and enumerations backed by RdfReader proxies.
 */
public record ParsedOntology(List<HsdShape> shapes, List<HsdEnumeration> enumerations) {

    public Map<String, HsdShape> shapesByIri() {
        return shapes.stream().collect(Collectors.toMap(HsdNamed::getId, s -> s));
    }

    public Map<String, HsdEnumeration> enumerationsByIri() {
        return enumerations.stream().collect(Collectors.toMap(HsdNamed::getId, e -> e));
    }
}
