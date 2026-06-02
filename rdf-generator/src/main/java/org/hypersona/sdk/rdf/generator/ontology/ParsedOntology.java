package org.hypersona.sdk.rdf.generator.ontology;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Container for parsed ontology data: shapes, enumerations, packages, and diagnostics
 * backed by RdfProxy proxies.
 */
public record ParsedOntology(
        List<HsdShape> shapes,
        List<HsdEnumeration> enumerations,
        List<HsdPackage> packages,
        List<OntologyDiagnostic> diagnostics) {

    /** Backward-compatible convenience: no packages, no diagnostics. */
    public ParsedOntology(List<HsdShape> shapes, List<HsdEnumeration> enumerations) {
        this(shapes, enumerations, List.of(), List.of());
    }

    public Map<String, HsdShape> shapesByIri() {
        return shapes.stream().collect(Collectors.toMap(s -> s.getId().toString(), s -> s));
    }

    public Map<String, HsdEnumeration> enumerationsByIri() {
        return enumerations.stream().collect(Collectors.toMap(e -> e.getId().toString(), e -> e));
    }

    public Map<String, HsdPackage> packagesByIri() {
        return packages.stream()
                .filter(p -> p.getId() != null)
                .collect(Collectors.toMap(p -> p.getId().toString(), p -> p));
    }
}
