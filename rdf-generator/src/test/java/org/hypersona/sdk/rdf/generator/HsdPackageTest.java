package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.ontology.HsdPackage;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lightweight binding test for {@link HsdPackage}.
 *
 * <p>Verifies that a minimal {@code hsd:Package} resource can be read through the
 * {@link RdfProxy} without going through {@link OntologyParser} — this is the TDD
 * red-phase companion for Task B (introducing the {@code HsdPackage} proxy interface).
 * Deeper parsing-level coverage lives in {@link OntologyParserTest}.
 */
class HsdPackageTest {

    private static final String TURTLE = """
            @prefix hsd: <https://hypersona.org/sdk/domain#> .
            @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
            <urn:test:pkg> a hsd:Package ;
                hsd:slug "mypkg" ;
                hsd:packageVersion "2.0.0" ;
                hsd:packageOwner "did:example:owner"^^xsd:anyURI .
            """;

    private static final String SUBJECT_IRI = "urn:test:pkg";

    private HsdPackage bindPackage(String turtle) throws IOException {
        var model = Rio.parse(
                new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                "urn:test:",
                RDFFormat.TURTLE);
        var subject = SimpleValueFactory.getInstance().createIRI(SUBJECT_IRI);
        return new RdfProxy(model, subject).as(HsdPackage.class);
    }

    @Test
    void shouldReadSlugWhenPresent() throws IOException {
        // given
        var pkg = bindPackage(TURTLE);

        // when / then
        assertThat(pkg.slug()).isEqualTo(Optional.of("mypkg"));
    }

    @Test
    void shouldReadVersionWhenPresent() throws IOException {
        // given
        var pkg = bindPackage(TURTLE);

        // when / then
        assertThat(pkg.version()).isEqualTo(Optional.of("2.0.0"));
    }

    @Test
    void shouldReadOwnerWhenPresent() throws IOException {
        // given
        var pkg = bindPackage(TURTLE);

        // when / then
        assertThat(pkg.owner()).isEqualTo(Optional.of("did:example:owner"));
    }

    @Test
    void shouldReturnEmptyContainsListWhenNoContainsTriple() throws IOException {
        // given
        var pkg = bindPackage(TURTLE);

        // when / then
        assertThat(pkg.contains()).isEmpty();
    }

    @Test
    void shouldReturnEmptyDependsOnListWhenNoDependsOnTriple() throws IOException {
        // given
        var pkg = bindPackage(TURTLE);

        // when / then
        assertThat(pkg.dependsOn()).isEmpty();
    }

    @Test
    void shouldReadContainsAndDependsOnWhenPresent() throws IOException {
        // given
        var turtle = """
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                <urn:test:pkg> a hsd:Package ;
                    hsd:contains <urn:member:a>, <urn:member:b> ;
                    hsd:dependsOn <urn:dep:x> .
                """;
        var pkg = bindPackage(turtle);

        // when / then
        assertThat(pkg.contains())
                .hasSize(2)
                .containsExactlyInAnyOrder("urn:member:a", "urn:member:b");
        assertThat(pkg.dependsOn())
                .containsExactly("urn:dep:x");
    }

    @Test
    void shouldExposeIdFromHsdNamed() throws IOException {
        // given
        var pkg = bindPackage(TURTLE);

        // when / then
        assertThat(pkg.getId()).isNotNull();
        assertThat(pkg.getId()).hasToString(SUBJECT_IRI);
    }

    @Test
    void shouldReturnEmptyOptionalWhenSlugAbsent() throws IOException {
        // given
        var turtle = """
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                <urn:test:pkg> a hsd:Package .
                """;
        var pkg = bindPackage(turtle);

        // when / then
        assertThat(pkg.slug()).isEmpty();
    }

    @Test
    void shouldReturnEmptyOptionalWhenVersionAbsent() throws IOException {
        // given
        var turtle = """
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                <urn:test:pkg> a hsd:Package .
                """;
        var pkg = bindPackage(turtle);

        // when / then
        assertThat(pkg.version()).isEmpty();
    }

    @Test
    void shouldReturnEmptyOptionalWhenOwnerAbsent() throws IOException {
        // given
        var turtle = """
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                <urn:test:pkg> a hsd:Package .
                """;
        var pkg = bindPackage(turtle);

        // when / then
        assertThat(pkg.owner()).isEmpty();
    }
}
