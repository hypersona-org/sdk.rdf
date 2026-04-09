package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdNamed;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonLdContextGeneratorTest {

    private JsonLdContextGenerator generator;
    private ParsedOntology ontology;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JsonLdContextGenerator();
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            ontology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void generatesContextForEachShape(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(ontology, tempDir);
        assertThat(files).hasSize(2);
        assertThat(tempDir.resolve("Person.context.jsonld")).exists();
        assertThat(tempDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    void personContextMapsLiteralProperties() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        assertThat(context).containsEntry("name", "https://example.org/ontology#name");
        assertThat(context).containsEntry("age", "https://example.org/ontology#age");
        assertThat(context).containsEntry("emails", "https://example.org/ontology#email");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedShapePropertyUsesIdType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        var addressDef = (Map<String, String>) context.get("address");
        assertThat(addressDef).containsEntry("@id", "https://example.org/ontology#address");
        assertThat(addressDef).containsEntry("@type", "@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void uriPropertyUsesIdType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        var employerDef = (Map<String, String>) context.get("employer");
        assertThat(employerDef).containsEntry("@id", "https://example.org/ontology#employer");
        assertThat(employerDef).containsEntry("@type", "@id");
    }

    @Test
    void addressContextMapsProperties() {
        var address = findShape("Address");
        var context = generator.buildContext(address);

        assertThat(context).containsEntry("street", "https://example.org/ontology#street");
        assertThat(context).containsEntry("city", "https://example.org/ontology#city");
    }

    @Test
    void contextIncludesShapeType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        assertThat(context).containsEntry("Person", "https://example.org/ontology#Person");

        var address = findShape("Address");
        var addressContext = generator.buildContext(address);

        assertThat(addressContext).containsEntry("Address", "https://example.org/ontology#Address");
    }

    @Test
    void generatedFileContainsValidJson(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var content = Files.readString(tempDir.resolve("Person.context.jsonld"));

        assertThat(content).contains("\"@context\"");
        assertThat(content).contains("\"Person\" : \"https://example.org/ontology#Person\"");
        assertThat(content).contains("\"name\" : \"https://example.org/ontology#name\"");
    }

    @Test
    void skipsPropertiesWithNullPathIri() throws IOException {
        var parser = new OntologyParser();
        ParsedOntology extended;
        try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
            extended = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
        var metadata = extended.shapes().stream()
                .filter(s -> s.name().equals("Metadata")).findFirst().orElseThrow();
        var context = generator.buildContext(metadata);

        assertThat(context).doesNotContainKey("extra");
    }

    @Test
    @SuppressWarnings("unchecked")
    void enumerationPropertyMappedAsIdType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        // Status is an enumeration — members are IRIs, so @type: @id mapping is correct
        var statusDef = (Map<String, String>) context.get("status");
        assertThat(statusDef).containsEntry("@id", "https://example.org/ontology#status");
        assertThat(statusDef).containsEntry("@type", "@id");
    }

    private HsdShape findShape(String name) {
        return ontology.shapes().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + name));
    }
}
