package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates that every IRI referenced by {@code hsd:contains} on a {@code hsd:Package}
 * resolves to a known {@code hsd:Shape} or {@code hsd:Enumeration}.
 * References that do not resolve produce a {@code DANGLING_CONTAINS}
 * {@link OntologyDiagnostic.Severity#WARNING}.
 */
class DanglingContainsValidator implements OntologyValidator {

    @Override
    public List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx) {
        Set<String> knownIris = new HashSet<>();
        ontology.shapes().stream()
                .filter(s -> s.getId() != null)
                .map(s -> s.getId().toString())
                .forEach(knownIris::add);
        ontology.enumerations().stream()
                .filter(e -> e.getId() != null)
                .map(e -> e.getId().toString())
                .forEach(knownIris::add);

        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var pkg : ontology.packages()) {
            if (pkg.getId() == null) continue;  // skip blank-node packages
            String subjectIri = pkg.getId().toString();
            var sourceFile = ctx.sourceFileFor().apply(pkg);
            for (var containsIri : pkg.contains()) {
                if (!knownIris.contains(containsIri)) {
                    diagnostics.add(new OntologyDiagnostic(
                            OntologyDiagnostic.Severity.WARNING,
                            "DANGLING_CONTAINS",
                            "hsd:contains target '" + containsIri + "' is not a known hsd:Shape or hsd:Enumeration",
                            subjectIri,
                            containsIri,
                            sourceFile));
                }
            }
        }
        return diagnostics;
    }
}
