package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class JsonLdContextsTest {

    @Test
    void directDeclarationsStayOnTheShapeWhileFlatteningWalksExtends() throws IOException {
        var ontology = parseResource("/extended-ontology.ttl");
        var meeting = shape(ontology, "Meeting");

        assertThat(meeting.jsonLdContexts()).isEmpty();
        assertThat(JsonLdContexts.flatten(meeting, ontology.shapesByIri())).containsExactly(
                "https://example.org/contexts/event1.jsonld",
                "https://example.org/contexts/event2.jsonld");
    }

    @Test
    void childContextFollowsParentsAndARepeatedIriStaysWhereItFirstAppeared() throws IOException {
        var ontology = parse("""
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex: <https://example.org/store#> .
                ex:BaseShape a hsd:Shape ; rdfs:label "Base" ;
                    hsd:jsonLdContext <https://www.w3.org/ns/cid/v1> .
                ex:ChildShape a hsd:Shape ; rdfs:label "Child" ; hsd:extends ex:BaseShape ;
                    hsd:jsonLdContext <https://www.w3.org/ns/cid/v1> ;
                    hsd:jsonLdContext <https://www.w3.org/ns/lws/v1> .
                """);

        assertThat(JsonLdContexts.flatten(shape(ontology, "Child"), ontology.shapesByIri())).containsExactly(
                "https://www.w3.org/ns/cid/v1",
                "https://www.w3.org/ns/lws/v1");
    }

    @Test
    void cycleKeepsParentContextBeforeChild() throws IOException {
        var ontology = parse("""
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex: <https://example.org/store#> .
                ex:AShape a hsd:Shape ; rdfs:label "A" ; hsd:extends ex:BShape ;
                    hsd:jsonLdContext <https://example.org/a> .
                ex:BShape a hsd:Shape ; rdfs:label "B" ; hsd:extends ex:AShape ;
                    hsd:jsonLdContext <https://example.org/b> .
                """);

        assertThat(JsonLdContexts.flatten(shape(ontology, "A"), ontology.shapesByIri())).containsExactly(
                "https://example.org/b",
                "https://example.org/a");
    }

    @Test
    void missingParentKeepsTheShapeOwnContexts() throws IOException {
        var ontology = parse("""
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex: <https://example.org/store#> .
                ex:OrphanShape a hsd:Shape ; rdfs:label "Orphan" ; hsd:extends ex:Missing ;
                    hsd:jsonLdContext <https://example.org/own> .
                """);

        assertThat(JsonLdContexts.flatten(shape(ontology, "Orphan"), ontology.shapesByIri()))
                .containsExactly("https://example.org/own");
    }

    private static ParsedOntology parseResource(String resource) throws IOException {
        try (var in = JsonLdContextsTest.class.getResourceAsStream(resource)) {
            return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    private static ParsedOntology parse(String turtle) throws IOException {
        return new OntologyParser().parse(
                new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                RDFFormat.TURTLE,
                "https://example.org/store");
    }

    private static HsdShape shape(ParsedOntology ontology, String name) {
        return ontology.shapes().stream()
                .filter(candidate -> candidate.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
