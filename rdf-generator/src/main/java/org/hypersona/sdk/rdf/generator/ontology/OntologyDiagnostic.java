package org.hypersona.sdk.rdf.generator.ontology;

import java.util.Optional;

public record OntologyDiagnostic(
        Severity severity,
        String code,
        String message,
        String subjectIri,
        String targetIri,
        Optional<String> sourceFile
) {
    public enum Severity { WARNING, ERROR }
}
