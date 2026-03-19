package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.model.DomainModel;
import org.hypersona.sdk.rdf.generator.model.PropertyDefinition;
import org.hypersona.sdk.rdf.generator.model.ShapeDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonLdContextGeneratorTest {

    private JsonLdContextGenerator generator;
    private DomainModel model;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JsonLdContextGenerator();
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            model = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void generatesContextForEachShape(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(model, tempDir);
        assertThat(files).hasSize(2);
        assertThat(tempDir.resolve("Person.context.jsonld")).exists();
        assertThat(tempDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    void personContextMapsLiteralProperties() throws IOException {
        var person = model.shapes().stream()
                .filter(s -> s.name().equals("Person")).findFirst().orElseThrow();
        var context = generator.buildContext(person);

        assertThat(context.get("name")).isEqualTo("https://example.org/ontology#name");
        assertThat(context.get("age")).isEqualTo("https://example.org/ontology#age");
        assertThat(context.get("emails")).isEqualTo("https://example.org/ontology#email");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedShapePropertyUsesIdType() throws IOException {
        var person = model.shapes().stream()
                .filter(s -> s.name().equals("Person")).findFirst().orElseThrow();
        var context = generator.buildContext(person);

        var addressDef = (Map<String, String>) context.get("address");
        assertThat(addressDef.get("@id")).isEqualTo("https://example.org/ontology#address");
        assertThat(addressDef.get("@type")).isEqualTo("@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void uriPropertyUsesIdType() throws IOException {
        var person = model.shapes().stream()
                .filter(s -> s.name().equals("Person")).findFirst().orElseThrow();
        var context = generator.buildContext(person);

        var employerDef = (Map<String, String>) context.get("employer");
        assertThat(employerDef.get("@id")).isEqualTo("https://example.org/ontology#employer");
        assertThat(employerDef.get("@type")).isEqualTo("@id");
    }

    @Test
    void addressContextMapsProperties() throws IOException {
        var address = model.shapes().stream()
                .filter(s -> s.name().equals("Address")).findFirst().orElseThrow();
        var context = generator.buildContext(address);

        assertThat(context.get("street")).isEqualTo("https://example.org/ontology#street");
        assertThat(context.get("city")).isEqualTo("https://example.org/ontology#city");
    }

    @Test
    void generatedFileContainsValidJson(@TempDir Path tempDir) throws IOException {
        generator.generate(model, tempDir);
        var content = Files.readString(tempDir.resolve("Person.context.jsonld"));

        assertThat(content).contains("\"@context\"");
        assertThat(content).contains("\"name\": \"https://example.org/ontology#name\"");
    }

    @Test
    void skipsPropertiesWithNullPathIri() {
        var propWithNullPath = new PropertyDefinition("extra", null, null, null, null, false, 0, 1);
        var propWithPath = new PropertyDefinition("name", "http://example.org/name", "http://www.w3.org/2001/XMLSchema#string", null, null, false, 1, 1);
        var shape = new ShapeDefinition("urn:test", "Test", null, List.of(), null,
                List.of(propWithNullPath, propWithPath));

        var context = generator.buildContext(shape);

        assertThat(context).doesNotContainKey("extra");
        assertThat(context).containsKey("name");
    }

    @Test
    void enumerationPropertyMappedAsSimpleString() {
        var enumProp = new PropertyDefinition("status", "http://example.org/status",
                null, null, "http://example.org/StatusEnum", false, 1, 1);
        var shape = new ShapeDefinition("urn:test", "Test", null, List.of(), null, List.of(enumProp));

        var context = generator.buildContext(shape);

        // Enumeration with pathIri is not a nested shape or URI, so maps as simple string
        assertThat(context.get("status")).isEqualTo("http://example.org/status");
    }
}
