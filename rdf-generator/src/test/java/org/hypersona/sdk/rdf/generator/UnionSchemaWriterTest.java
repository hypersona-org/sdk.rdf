package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class UnionSchemaWriterTest {

    @Test
    void synthesisedUnionUsesOneOfOfMemberSchemaRefs() throws IOException {
        var ontology = parse();
        var plan = UnionPlan.build(ontology, ontology.shapesByIri());
        var union = plan.unions().stream()
                .filter(u -> u.name().equals("CollectionItemsValue"))
                .findFirst()
                .orElseThrow();

        var schema = new UnionSchemaWriter().build(union);

        assertThat(schema.getTitle()).isEqualTo("CollectionItemsValue");
        assertThat(schema.getOneOf())
                .extracting(JsonSchema::getRef)
                .containsExactlyInAnyOrder("Container.schema.json", "DataResource.schema.json");
    }

    private static org.hypersona.sdk.rdf.generator.ontology.ParsedOntology parse() throws IOException {
        var parser = new OntologyParser();
        try (var in = UnionSchemaWriterTest.class.getResourceAsStream("/union-ontology.ttl")) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
