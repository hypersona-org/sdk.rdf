package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Warns about an {@code hsd:class} on a property that is no link: the class says what a linked resource is, so it
 * means something only next to {@code hsd:uri true}. Such a property produces a {@code LINK_CLASS_WITHOUT_URI}
 * {@link OntologyDiagnostic.Severity#WARNING}, and the generators leave the class out (THU-552).
 */
class LinkClassValidator implements OntologyValidator {

    @Override
    public List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx) {
        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var shape : ontology.shapes()) {
            for (var prop : shape.properties()) {
                if (prop.linkClasses().isEmpty() || (prop.isUri() && !prop.isAnyValue())) {
                    continue;
                }
                var subject = prop.getId() == null ? null : prop.getId().toString();
                diagnostics.add(new OntologyDiagnostic(
                        OntologyDiagnostic.Severity.WARNING,
                        "LINK_CLASS_WITHOUT_URI",
                        "hsd:class on property '" + prop.name() + "' of shape '" + shape.name()
                                + "' needs hsd:uri true: only a link has the class of what it points to",
                        subject,
                        prop.linkClasses().getFirst(),
                        Optional.empty()));
            }
        }
        return diagnostics;
    }
}
