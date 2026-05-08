package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Orchestration-level tests: file emission and the returned path list.
 * Per-writer behaviour lives in {@link ShapeSchemaWriterTest},
 * {@link EnumSchemaWriterTest}, and {@link UnionSchemaWriterTest};
 * byte-exact output is covered by {@link JsonSchemaGoldenTest}.
 */
class JsonSchemaGeneratorTest {

    private JsonSchemaGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new JsonSchemaGenerator();
    }

    @Test
    void emitsOneFilePerShapeEnumAndUnion(@TempDir Path tempDir) throws IOException {
        generator.generate(parse("/union-ontology.ttl"), tempDir);

        assertThat(tempDir.resolve("Collection.schema.json")).exists();
        assertThat(tempDir.resolve("Container.schema.json")).exists();
        assertThat(tempDir.resolve("DataResource.schema.json")).exists();
        assertThat(tempDir.resolve("CollectionItemsValue.schema.json")).exists();
        assertThat(tempDir.resolve("CollectionPrimaryValue.schema.json")).exists();
    }

    @Test
    void emitsEnumerationSchema(@TempDir Path tempDir) throws IOException {
        generator.generate(parse("/sample-ontology.ttl"), tempDir);
        assertThat(tempDir.resolve("Status.schema.json")).exists();
    }

    @Test
    void writtenFileContainsExpectedKeys(@TempDir Path tempDir) throws IOException {
        generator.generate(parse("/sample-ontology.ttl"), tempDir);

        var content = Files.readString(tempDir.resolve("Person.schema.json"));
        assertThat(content)
                .contains("\"$schema\" : \"https://json-schema.org/draft/2020-12/schema\"")
                .contains("\"title\" : \"Person\"")
                .contains("\"name\"")
                .doesNotContain("\"additionalProperties\"");
    }

    @Test
    void returnedPathListEnumeratesEverythingWritten(@TempDir Path tempDir) throws IOException {
        var paths = generator.generate(parse("/sample-ontology.ttl"), tempDir);
        // 2 shapes + 1 enumeration = 3 files (single variant).
        assertThat(paths).hasSize(3).allSatisfy(p -> assertThat(p).exists());
    }

    private ParsedOntology parse(String resource) throws IOException {
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream(resource)) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
