package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPackage;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link ParsedOntology} record's new components and methods
 * introduced in THU-213 Task D: {@code packages}, {@code diagnostics}, and
 * {@code packagesByIri()}.
 */
class ParsedOntologyTest {

    // ── Test 1: 4-arg constructor ──────────────────────────────────────────

    @Test
    void fourArgConstructorYieldsAllComponents() throws IOException {
        // given
        var shapes = List.<HsdShape>of();
        var enumerations = List.<HsdEnumeration>of();
        var diagnostic = new OntologyDiagnostic(
                OntologyDiagnostic.Severity.WARNING,
                "TEST_CODE",
                "test message",
                "urn:subject",
                "urn:target",
                Optional.empty());

        var pkg = parseSinglePackage();
        var packages = List.of(pkg);
        var diagnostics = List.of(diagnostic);

        // when
        var ontology = new ParsedOntology(shapes, enumerations, packages, diagnostics);

        // then
        assertThat(ontology.shapes()).isEmpty();
        assertThat(ontology.enumerations()).isEmpty();
        assertThat(ontology.packages()).containsExactly(pkg);
        assertThat(ontology.diagnostics()).containsExactly(diagnostic);
    }

    // ── Test 2: 2-arg convenience constructor ─────────────────────────────

    @Test
    void twoArgConstructorYieldsEmptyPackagesAndDiagnostics() {
        // given / when
        var ontology = new ParsedOntology(List.of(), List.of());

        // then
        assertThat(ontology.packages()).isEmpty();
        assertThat(ontology.diagnostics()).isEmpty();
    }

    // ── Test 3: packagesByIri index ───────────────────────────────────────

    @Test
    void packagesByIriIndexesPackageByIriString() throws IOException {
        // given
        var pkg = parseSinglePackage();
        var ontology = new ParsedOntology(List.of(), List.of(), List.of(pkg), List.of());

        // when
        var index = ontology.packagesByIri();

        // then
        assertThat(index).hasSize(1);
        assertThat(index).containsKey(pkg.getId().toString());
        assertThat(index).containsValue(pkg);
    }

    @Test
    void packagesByIriIsEmptyWhenNoPackagesPresent() {
        // given
        var ontology = new ParsedOntology(List.of(), List.of());

        // when
        var index = ontology.packagesByIri();

        // then
        assertThat(index).isEmpty();
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    /**
     * Parses a minimal Turtle snippet that declares one {@code hsd:Package} resource
     * and returns the proxy-backed {@link HsdPackage} instance via {@link OntologyParser}.
     */
    private HsdPackage parseSinglePackage() throws IOException {
        var ttl = """
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                <https://example.org/packages#CorePackage> rdf:type hsd:Package ;
                    hsd:name "Core" .
                """;
        var parser = new OntologyParser();
        var ontology = parser.parse(
                new ByteArrayInputStream(ttl.getBytes()),
                RDFFormat.TURTLE,
                "https://example.org/");
        assertThat(ontology.packages())
                .as("OntologyParser must surface hsd:Package resources")
                .hasSize(1);
        return ontology.packages().get(0);
    }
}
