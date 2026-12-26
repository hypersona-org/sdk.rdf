package org.hypersona.sdk.rdf.generator.validation;

import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.ontology.SearchUse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * Finds the {@code hsd:searchable} marks that cannot work. The parser does not run this check and leaves such a mark
 * out ({@link HsdPropertyDef#searchable()}), because a mark says nothing about valid data: a registry refuses it when
 * a package is published, and still loads a version it stored before.
 */
public final class SearchMarks {

    private SearchMarks() {}

    /**
     * One {@code SEARCHABLE_INVALID} per property whose mark cannot work, and one {@code SEARCHABLE_TWO_USES} per
     * property that marks a path of its shape for another use than an earlier property does.
     */
    public static List<OntologyDiagnostic> problems(ParsedOntology ontology) {
        var problems = new ArrayList<OntologyDiagnostic>();
        for (var shape : ontology.shapes()) {
            var uses = new HashMap<String, SearchUse>();
            for (var property : shape.properties()) {
                property.searchableProblem().ifPresent(reason -> problems.add(problem("SEARCHABLE_INVALID", shape,
                        property, reason, null)));
                property.searchable().ifPresent(use -> {
                    var path = property.pathIri().orElseThrow();
                    var other = uses.putIfAbsent(path, use);
                    if (other != null && other != use) {
                        problems.add(problem("SEARCHABLE_TWO_USES", shape, property,
                                "but another property marks the path " + path + " for another use, and a path has one use",
                                path));
                    }
                });
            }
        }
        return List.copyOf(problems);
    }

    private static OntologyDiagnostic problem(String code, HsdShape shape, HsdPropertyDef property, String reason,
                                              String target) {
        return new OntologyDiagnostic(OntologyDiagnostic.Severity.WARNING, code,
                "property '" + property.name() + "' of shape '" + shape.name() + "' is marked with hsd:searchable, "
                        + reason,
                property.getId() == null ? null : property.getId().toString(), target, Optional.empty());
    }
}
