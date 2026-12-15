package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A property of datatype {@code rdf:JSON} holds one JSON value: the context types its term {@code @json}, the schema
 * accepts any JSON, and the Java binding carries the JSON text as a {@code String} whose setter writes an
 * {@code rdf:JSON} literal.
 */
class JsonLiteralGenerationTest {

    private static final String ONTOLOGY = """
            @prefix hsd:  <https://hypersona.org/sdk/domain#> .
            @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
            @prefix rdf:  <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
            @prefix ex:   <https://example.org/ontology#> .

            ex:KeyShape a hsd:Shape ;
                rdfs:label "Key" ;
                hsd:targetClass ex:Key ;
                hsd:jsonLdContext <https://example.org/v1> ;
                hsd:property ex:KeyShape_publicKeyJwk .

            ex:KeyShape_publicKeyJwk a hsd:Property ;
                rdfs:label "publicKeyJwk" ;
                hsd:path ex:publicKeyJwk ;
                hsd:datatype rdf:JSON ;
                hsd:minCount 1 ;
                hsd:maxCount 1 .
            """;

    @Test
    void aJsonPropertyIsTypedJsonInEveryArtefact(@TempDir Path dir) throws IOException {
        var source = Files.createDirectories(dir.resolve("ontology"));
        Files.writeString(source.resolve("key.ttl"), ONTOLOGY);
        var java = dir.resolve("java");
        var contexts = dir.resolve("contexts");
        var schemas = dir.resolve("schemas");

        new RdfGenerator(RdfGeneratorOptions.builder("com.example.keys")
                .generateJsonLdContexts(true)
                .generateSetters(true)
                .generateJsonSchema(true)
                .build()).generate(source, java, contexts, schemas);

        var context = Files.readString(contexts.resolve("Key.context.jsonld")).replaceAll("\\s", "");
        assertThat(context)
                .contains("\"publicKeyJwk\":{\"@id\":\"https://example.org/ontology#publicKeyJwk\","
                        + "\"@type\":\"@json\"}")
                .doesNotContain("xsd");

        var schema = Files.readString(schemas.resolve("Key.schema.json")).replaceAll("\\s", "");
        assertThat(schema).contains("\"publicKeyJwk\":{}");

        var binding = Files.readString(java.resolve("com/example/keys/Key.java"));
        assertThat(binding)
                .contains("String publicKeyJwk()")
                .contains("void setPublicKeyJwk(String publicKeyJwk)")
                .contains("datatype = \"http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON\"");
    }
}
