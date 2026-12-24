package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reports an {@code hsd:minLength} that is not one non-negative integer. Such a property produces a
 * {@code MIN_LENGTH_INVALID} {@link OntologyDiagnostic.Severity#ERROR}, because the generators and the validator
 * then set no minimum, so data the author meant to refuse is accepted.
 */
class MinLengthValidator implements OntologyValidator {

    @Override
    public List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx) {
        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var shape : ontology.shapes()) {
            for (var prop : shape.properties()) {
                var values = prop.minLengthValues();
                // A property without a path is left out everywhere, so its minimum is too.
                if (values.isEmpty() || prop.minLength().isPresent() || prop.pathIri().isEmpty()) {
                    continue;
                }
                diagnostics.add(new OntologyDiagnostic(
                        OntologyDiagnostic.Severity.ERROR,
                        "MIN_LENGTH_INVALID",
                        "property '" + prop.name() + "' of shape '" + shape.name() + "' has "
                                + (values.size() > 1 ? "more than one hsd:minLength"
                                        : "an hsd:minLength that is not a non-negative integer"),
                        prop.getId() == null ? null : prop.getId().toString(),
                        null,
                        Optional.empty()));
            }
        }
        return diagnostics;
    }
}
