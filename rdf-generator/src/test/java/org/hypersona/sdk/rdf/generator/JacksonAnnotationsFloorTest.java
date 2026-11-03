package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JacksonAnnotationsFloorTest {

    @Test
    void runsOnTheJacksonAnnotationsFloorClasspath() {
        if (Boolean.getBoolean("jackson.annotations.floor")) {
            assertThatThrownBy(() -> Class.forName("com.fasterxml.jackson.annotation.JsonApplyView"))
                    .isInstanceOf(ClassNotFoundException.class);
        }
    }

    @Test
    void generatesSchemasWithJacksonAnnotationsFloor(@TempDir Path dir) throws IOException {
        var ontology = parse("/sample-ontology.ttl");

        var files = new JsonSchemaGenerator().generate(ontology, dir);

        assertThat(files).isNotEmpty();
    }

    @Test
    void generatesContextsWithJacksonAnnotationsFloor(@TempDir Path dir) throws IOException {
        var ontology = parse("/sample-ontology.ttl");

        var files = new JsonLdContextGenerator().generate(ontology, dir);

        assertThat(files).isNotEmpty();
    }

    @Test
    void buildsRuntimeArtefactsWithJacksonAnnotationsFloor() throws IOException {
        var ontology = parse("/todo-ontology.ttl");

        var schemas = new JsonSchemaGenerator().schemas(ontology, JsonSchemaGenerator.Bundling.SELF_CONTAINED);
        var contexts = new JsonLdContextGenerator().contexts(ontology);

        assertThat(schemas).isNotEmpty();
        assertThat(contexts).isNotEmpty();
    }

    private static org.hypersona.sdk.rdf.generator.ontology.ParsedOntology parse(String resource) throws IOException {
        try (var in = JacksonAnnotationsFloorTest.class.getResourceAsStream(resource)) {
            return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
