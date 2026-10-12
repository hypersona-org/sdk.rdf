package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates that every IRI referenced by {@code hsd:dependsOn} on a {@code hsd:Package}
 * resolves to another known {@code hsd:Package}.
 * References that do not resolve produce a {@code DANGLING_DEPENDS_ON}
 * {@link OntologyDiagnostic.Severity#WARNING}.
 */
class DanglingDependsOnValidator implements OntologyValidator {

    @Override
    public List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx) {
        Set<String> knownPackageIris = new HashSet<>();
        ontology.packages().stream()
                .filter(p -> p.getId() != null)
                .map(p -> p.getId().toString())
                .forEach(knownPackageIris::add);

        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var pkg : ontology.packages()) {
            if (pkg.getId() == null) continue;  // skip blank-node packages
            String subjectIri = pkg.getId().toString();
            var sourceFile = ctx.sourceFileFor().apply(pkg);
            for (var dependsOnIri : pkg.dependsOn()) {
                if (!knownPackageIris.contains(dependsOnIri)) {
                    diagnostics.add(new OntologyDiagnostic(
                            OntologyDiagnostic.Severity.WARNING,
                            "DANGLING_DEPENDS_ON",
                            "hsd:dependsOn target '" + dependsOnIri + "' is not a known hsd:Package",
                            subjectIri,
                            dependsOnIri,
                            sourceFile));
                }
            }
        }
        return diagnostics;
    }
}
