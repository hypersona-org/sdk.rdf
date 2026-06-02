package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class OntologyDiagnosticTest {

    @Test
    void shouldReturnFieldsFromConstructor() {
        // given
        var diagnostic = new OntologyDiagnostic(
                OntologyDiagnostic.Severity.WARNING,
                "DANGLING_CONTAINS",
                "some message",
                "urn:ex:Package",
                "urn:ex:Missing",
                Optional.of("/some/file.ttl")
        );

        // when / then
        assertThat(diagnostic.code()).isEqualTo("DANGLING_CONTAINS");
        assertThat(diagnostic.severity()).isEqualTo(OntologyDiagnostic.Severity.WARNING);
        assertThat(diagnostic.sourceFile()).isEqualTo(Optional.of("/some/file.ttl"));
    }

    @Test
    void shouldAllowEmptySourceFile() {
        // given
        var diagnostic = new OntologyDiagnostic(
                OntologyDiagnostic.Severity.WARNING,
                "DANGLING_CONTAINS",
                "some message",
                "urn:ex:Package",
                "urn:ex:Missing",
                Optional.empty()
        );

        // when / then
        assertThat(diagnostic.sourceFile().isEmpty()).isTrue();
    }
}
