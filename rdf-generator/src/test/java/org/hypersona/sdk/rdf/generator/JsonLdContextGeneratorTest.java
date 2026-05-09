package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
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
        ontology = parse("/sample-ontology.ttl");
    }

    @Test
    void generatesContextForEachShape(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(ontology, tempDir);
        assertThat(files).hasSize(2);
        assertThat(tempDir.resolve("Person.context.jsonld")).exists();
        assertThat(tempDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    @SuppressWarnings("unchecked")
    void contextIsTypeScopedUnderShapeShortName() {
        var context = generator.buildContext(findShape("Person"));

        assertThat(context).containsOnlyKeys("Person");
        var personScope = (Map<String, Object>) context.get("Person");
        assertThat(personScope).containsEntry("@id", "https://example.org/ontology#Person");
        assertThat(personScope).containsKey("@context");
    }

    @Test
    @SuppressWarnings("unchecked")
    void typeScopedContextHoldsPropertyMappings() {
        var personScope = (Map<String, Object>) generator.buildContext(findShape("Person")).get("Person");
        var inner = (Map<String, Object>) personScope.get("@context");

        assertThat(inner)
                .containsEntry("name", "https://example.org/ontology#name")
                .containsEntry("age", "https://example.org/ontology#age")
                .containsEntry("emails", "https://example.org/ontology#email");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedShapePropertyUsesIdType() {
        var personScope = (Map<String, Object>) generator.buildContext(findShape("Person")).get("Person");
        var inner = (Map<String, Object>) personScope.get("@context");

        var addressDef = (Map<String, String>) inner.get("address");
        assertThat(addressDef)
                .containsEntry("@id", "https://example.org/ontology#address")
                .containsEntry("@type", "@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void uriPropertyUsesIdType() {
        var personScope = (Map<String, Object>) generator.buildContext(findShape("Person")).get("Person");
        var inner = (Map<String, Object>) personScope.get("@context");

        var employerDef = (Map<String, String>) inner.get("employer");
        assertThat(employerDef)
                .containsEntry("@id", "https://example.org/ontology#employer")
                .containsEntry("@type", "@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void enumerationPropertyMappedAsIdType() {
        var personScope = (Map<String, Object>) generator.buildContext(findShape("Person")).get("Person");
        var inner = (Map<String, Object>) personScope.get("@context");

        var statusDef = (Map<String, String>) inner.get("status");
        assertThat(statusDef)
                .containsEntry("@id", "https://example.org/ontology#status")
                .containsEntry("@type", "@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void unionPropertyMappedAsIdType() throws IOException {
        var unionOntology = parse("/union-ontology.ttl");
        var collectionScope = (Map<String, Object>) generator.buildContext(
                unionOntology.shapes().stream()
                        .filter(s -> s.name().equals("Collection"))
                        .findFirst().orElseThrow())
                .get("Collection");
        var inner = (Map<String, Object>) collectionScope.get("@context");

        var itemsDef = (Map<String, String>) inner.get("items");
        assertThat(itemsDef)
                .containsEntry("@id", "https://example.org/ontology#items")
                .containsEntry("@type", "@id");
    }

    @Test
    void generatedFileContainsValidJson(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var content = Files.readString(tempDir.resolve("Person.context.jsonld"));

        assertThat(content)
                .contains("\"@context\"")
                .contains("\"Person\"")
                .contains("\"@id\" : \"https://example.org/ontology#Person\"")
                .contains("\"name\" : \"https://example.org/ontology#name\"");
    }

    @Test
    @SuppressWarnings("unchecked")
    void shapeWithoutTargetClassFallsBackToFlatPropertyContext() throws IOException {
        var coverage = parse("/coverage-ontology.ttl");
        var ghost = coverage.shapes().stream()
                .filter(s -> s.name().equals("Ghost"))
                .findFirst().orElseThrow();
        var context = generator.buildContext(ghost);

        // No targetClass → no type-scoping; properties live at the top level.
        assertThat(context).doesNotContainKey("Ghost");
        var choiceDef = (Map<String, String>) context.get("choice");
        assertThat(choiceDef)
                .containsEntry("@id", "https://example.org/ontology#choice")
                .containsEntry("@type", "@id");
    }

    @Test
    @SuppressWarnings("unchecked")
    void skipsPropertiesWithNullPathIri() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var metadata = extended.shapes().stream()
                .filter(s -> s.name().equals("Metadata")).findFirst().orElseThrow();
        var metadataScope = (Map<String, Object>) generator.buildContext(metadata).get("Metadata");

        // Metadata's only property has no path IRI → @context inner map is omitted.
        assertThat(metadataScope).doesNotContainKey("@context");
    }

    @Test
    void doesNotGenerateContextForSyntheticUnions(@TempDir Path tempDir) throws IOException {
        var unionOntology = parse("/union-ontology.ttl");
        generator.generate(unionOntology, tempDir);

        assertThat(tempDir.resolve("Collection.context.jsonld")).exists();
        assertThat(tempDir.resolve("Container.context.jsonld")).exists();
        assertThat(tempDir.resolve("DataResource.context.jsonld")).exists();
        assertThat(tempDir.resolve("CollectionItemsValue.context.jsonld")).doesNotExist();
        assertThat(tempDir.resolve("CollectionPrimaryValue.context.jsonld")).doesNotExist();
    }

    private HsdShape findShape(String name) {
        return ontology.shapes().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + name));
    }

    private static ParsedOntology parse(String resource) throws IOException {
        var parser = new OntologyParser();
        try (var in = JsonLdContextGeneratorTest.class.getResourceAsStream(resource)) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
