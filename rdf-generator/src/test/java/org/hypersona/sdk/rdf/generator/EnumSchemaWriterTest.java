package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class EnumSchemaWriterTest {

    private EnumSchemaWriter writer;
    private ParsedOntology sample;

    @BeforeEach
    void setUp() throws IOException {
        writer = new EnumSchemaWriter();
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            sample = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void enumSchemaIsUriFormattedStringWithMemberIris() {
        var schema = writer.build(findEnum("Status"));

        assertThat(schema.getSchemaUri()).isEqualTo("https://json-schema.org/draft/2020-12/schema");
        assertThat(schema.getId()).isEqualTo("Status.schema.json");
        assertThat(schema.getTitle()).isEqualTo("Status");
        assertThat(schema.getType()).isEqualTo("string");
        assertThat(schema.getFormat()).isEqualTo("uri");
        assertThat(schema.getEnumValues())
                .isNotEmpty()
                .allSatisfy(v -> assertThat(v).startsWith("https://example.org/ontology#"));
    }

    private HsdEnumeration findEnum(String name) {
        return sample.enumerations().stream()
                .filter(e -> e.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Enumeration not found: " + name));
    }
}
