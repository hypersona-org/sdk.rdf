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

        assertThat(context.get("name")).isEqualTo("https://example.org/ontology#name");
        assertThat(context.get("age")).isEqualTo("https://example.org/ontology#age");
        assertThat(context.get("emails")).isEqualTo("https://example.org/ontology#email");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedShapePropertyUsesIdType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        var addressDef = (Map<String, String>) context.get("address");
        assertThat(addressDef.get("@id")).isEqualTo("https://example.org/ontology#address");
        assertThat(addressDef.get("@type")).isEqualTo("@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void uriPropertyUsesIdType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        var employerDef = (Map<String, String>) context.get("employer");
        assertThat(employerDef.get("@id")).isEqualTo("https://example.org/ontology#employer");
        assertThat(employerDef.get("@type")).isEqualTo("@id");
    }

    @Test
    void addressContextMapsProperties() {
        var address = findShape("Address");
        var context = generator.buildContext(address);

        assertThat(context.get("street")).isEqualTo("https://example.org/ontology#street");
        assertThat(context.get("city")).isEqualTo("https://example.org/ontology#city");
    }

    @Test
    void contextIncludesShapeType() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        assertThat(context.get("Person")).isEqualTo("https://example.org/ontology#Person");

        var address = findShape("Address");
        var addressContext = generator.buildContext(address);

        assertThat(addressContext.get("Address")).isEqualTo("https://example.org/ontology#Address");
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
    void enumerationPropertyMappedAsSimpleString() {
        var person = findShape("Person");
        var context = generator.buildContext(person);

        // Status is an enumeration with pathIri — mapped as simple string, not @id
        assertThat(context.get("status")).isEqualTo("https://example.org/ontology#status");
    }

    private HsdShape findShape(String name) {
        return ontology.shapes().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + name));
    }
}
