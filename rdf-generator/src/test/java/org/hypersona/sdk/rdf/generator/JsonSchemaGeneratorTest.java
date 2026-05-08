package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonSchemaGeneratorTest {

    private JsonSchemaGenerator generator;
    private ParsedOntology sample;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JsonSchemaGenerator();
        sample = parse("/sample-ontology.ttl");
    }

    @Test
    void emitsPlainAndJsonLdFilesPerShapeEnumAndUnion(@TempDir Path tempDir) throws IOException {
        var union = parse("/union-ontology.ttl");
        generator.generate(union, tempDir);

        // Per shape (plain + jsonld)
        for (var sub : List.of("plain", "jsonld")) {
            assertThat(tempDir.resolve(sub).resolve("Collection.schema.json")).exists();
            assertThat(tempDir.resolve(sub).resolve("Container.schema.json")).exists();
            assertThat(tempDir.resolve(sub).resolve("DataResource.schema.json")).exists();
            // Synthetic unions
            assertThat(tempDir.resolve(sub).resolve("CollectionItemsValue.schema.json")).exists();
            assertThat(tempDir.resolve(sub).resolve("CollectionPrimaryValue.schema.json")).exists();
        }
    }

    @Test
    void emitsEnumerationSchemasForBothVariants(@TempDir Path tempDir) throws IOException {
        generator.generate(sample, tempDir);

        assertThat(tempDir.resolve("plain/Status.schema.json")).exists();
        assertThat(tempDir.resolve("jsonld/Status.schema.json")).exists();
    }

    @Test
    void plainShapeHasDraft2020SchemaAndObjectType() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        assertThat(schema)
                .containsEntry("$schema", "https://json-schema.org/draft/2020-12/schema")
                .containsEntry("$id", "https://example.org/ontology#Person")
                .containsEntry("title", "Person")
                .containsEntry("type", "object")
                .containsEntry("additionalProperties", false);
    }

    @Test
    @SuppressWarnings("unchecked")
    void plainStringPropertyMapsToTypeString() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("name"))
                .containsEntry("type", "string");
    }

    @Test
    @SuppressWarnings("unchecked")
    void requiredPropertiesListedInRequired() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        assertThat((List<String>) schema.get("required"))
                .contains("name", "status")
                .doesNotContain("age", "address", "employer");
    }

    @Test
    @SuppressWarnings("unchecked")
    void multiValuedLiteralWrapsInArrayWithItems() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        var emails = (Map<String, Object>) props.get("emails");
        assertThat(emails).containsEntry("type", "array");
        assertThat((Map<String, Object>) emails.get("items")).containsEntry("type", "string");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedShapeRefsByRelativeFile() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("address"))
                .containsEntry("$ref", "Address.schema.json");
    }

    @Test
    @SuppressWarnings("unchecked")
    void enumerationPropertyRefsEnumSchema() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("status"))
                .containsEntry("$ref", "Status.schema.json");
    }

    @Test
    @SuppressWarnings("unchecked")
    void uriPropertyMapsToStringWithUriFormat() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("employer"))
                .containsEntry("type", "string")
                .containsEntry("format", "uri");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nonNegativeIntegerLiteralEmitsMinimumZero() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("score"))
                .containsEntry("type", "integer")
                .containsEntry("minimum", 0);
    }

    @Test
    @SuppressWarnings("unchecked")
    void unionPropertyRefsSyntheticUnionSchema() throws IOException {
        var union = parse("/union-ontology.ttl");
        var collection = findShape(union, "Collection");
        var schema = generator.buildShapeSchema(collection, union.shapesByIri(),
                union.enumerationsByIri(), unionPlan(union), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        var items = (Map<String, Object>) props.get("items");
        assertThat(items).containsEntry("type", "array");
        assertThat((Map<String, Object>) items.get("items"))
                .containsEntry("$ref", "CollectionItemsValue.schema.json");
    }

    @Test
    @SuppressWarnings("unchecked")
    void syntheticUnionFileUsesOneOfWithMemberRefs(@TempDir Path tempDir) throws IOException {
        var union = parse("/union-ontology.ttl");
        generator.generate(union, tempDir);

        var plan = unionPlan(union);
        var u = plan.unions().stream()
                .filter(x -> x.name().equals("CollectionItemsValue"))
                .findFirst().orElseThrow();
        var doc = generator.buildUnionSchema(u);

        assertThat(doc).containsEntry("title", "CollectionItemsValue");
        var oneOf = (List<Map<String, Object>>) doc.get("oneOf");
        assertThat(oneOf).extracting(m -> m.get("$ref"))
                .containsExactlyInAnyOrder("Container.schema.json", "DataResource.schema.json");
    }

    @Test
    void plainEnumSchemaUsesMemberNames() {
        var statusEnum = findEnum(sample, "Status");
        var schema = generator.buildEnumSchema(statusEnum, JsonSchemaGenerator.Variant.PLAIN);

        assertThat(schema)
                .containsEntry("type", "string")
                .containsEntry("title", "Status")
                .doesNotContainKey("format");
        @SuppressWarnings("unchecked")
        var values = (List<String>) schema.get("enum");
        assertThat(values).containsExactlyInAnyOrder("active", "inactive", "pending");
    }

    @Test
    void framedEnumSchemaUsesMemberIrisWithUriFormat() {
        var statusEnum = findEnum(sample, "Status");
        var schema = generator.buildEnumSchema(statusEnum, JsonSchemaGenerator.Variant.JSON_LD);

        assertThat(schema)
                .containsEntry("type", "string")
                .containsEntry("format", "uri");
        @SuppressWarnings("unchecked")
        var values = (List<String>) schema.get("enum");
        assertThat(values).allSatisfy(v -> assertThat(v).startsWith("https://example.org/ontology#"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void framedShapeAddsContextIdAndTypeProperties() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.JSON_LD);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat(props).containsKeys("@context", "@id", "@type");
        assertThat((Map<String, Object>) props.get("@type"))
                .containsEntry("const", "https://example.org/ontology#Person");
        assertThat((List<String>) schema.get("required")).contains("@type");
    }

    @Test
    @SuppressWarnings("unchecked")
    void framedNestedShapeAllowsIriStringOrEmbeddedObject() {
        var person = findShape(sample, "Person");
        var schema = generator.buildShapeSchema(person, sample.shapesByIri(),
                sample.enumerationsByIri(), unionPlan(sample), JsonSchemaGenerator.Variant.JSON_LD);

        var props = (Map<String, Object>) schema.get("properties");
        var address = (Map<String, Object>) props.get("address");
        var oneOf = (List<Map<String, Object>>) address.get("oneOf");
        assertThat(oneOf).hasSize(2);
        assertThat(oneOf.get(0))
                .containsEntry("type", "string")
                .containsEntry("format", "uri");
        assertThat(oneOf.get(1)).containsEntry("$ref", "Address.schema.json");
    }

    @Test
    void extendedShapeIncludesInheritedProperties() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var meeting = findShape(extended, "Meeting");
        var schema = generator.buildShapeSchema(meeting, extended.shapesByIri(),
                extended.enumerationsByIri(), unionPlan(extended), JsonSchemaGenerator.Variant.PLAIN);

        @SuppressWarnings("unchecked")
        var props = (Map<String, Object>) schema.get("properties");
        // Inherited from BaseEvent
        assertThat(props).containsKeys("title", "startedAt", "active", "priority");
        // Own
        assertThat(props).containsKeys("organizer", "attendees");

        @SuppressWarnings("unchecked")
        var required = (List<String>) schema.get("required");
        assertThat(required).contains("title", "active", "organizer");
    }

    @Test
    void skipsPropertiesWithoutPathIri() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var metadata = findShape(extended, "Metadata");
        var schema = generator.buildShapeSchema(metadata, extended.shapesByIri(),
                extended.enumerationsByIri(), unionPlan(extended), JsonSchemaGenerator.Variant.PLAIN);

        @SuppressWarnings("unchecked")
        var props = (Map<String, Object>) schema.get("properties");
        assertThat(props).doesNotContainKey("extra");
    }

    @Test
    void writtenFileContainsExpectedKeys(@TempDir Path tempDir) throws IOException {
        generator.generate(sample, tempDir);

        var content = Files.readString(tempDir.resolve("plain/Person.schema.json"));
        assertThat(content)
                .contains("\"$schema\" : \"https://json-schema.org/draft/2020-12/schema\"")
                .contains("\"title\" : \"Person\"")
                .contains("\"name\"")
                .contains("\"additionalProperties\" : false");
    }

    @Test
    @SuppressWarnings("unchecked")
    void dateTimePropertyMapsToStringWithDateTimeFormat() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var baseEvent = findShape(extended, "BaseEvent");
        var schema = generator.buildShapeSchema(baseEvent, extended.shapesByIri(),
                extended.enumerationsByIri(), unionPlan(extended), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("startedAt"))
                .containsEntry("type", "string")
                .containsEntry("format", "date-time");
    }

    @Test
    @SuppressWarnings("unchecked")
    void booleanPropertyMapsToTypeBoolean() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var baseEvent = findShape(extended, "BaseEvent");
        var schema = generator.buildShapeSchema(baseEvent, extended.shapesByIri(),
                extended.enumerationsByIri(), unionPlan(extended), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("active")).containsEntry("type", "boolean");
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedShapeRefNotFoundFallsBackToStringSchema() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var meeting = findShape(extended, "Meeting");
        var schema = generator.buildShapeSchema(meeting, extended.shapesByIri(),
                extended.enumerationsByIri(), unionPlan(extended), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        // venue points at NonExistentShape — should fall back to a string body
        assertThat((Map<String, Object>) props.get("venue")).containsEntry("type", "string");
    }

    @Test
    @SuppressWarnings("unchecked")
    void enumerationRefNotFoundFallsBackToUriString() throws IOException {
        var unresolvable = parse("/unresolvable-enum-ontology.ttl");
        var foo = findShape(unresolvable, "Foo");
        var schema = generator.buildShapeSchema(foo, unresolvable.shapesByIri(),
                unresolvable.enumerationsByIri(), unionPlan(unresolvable),
                JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("type"))
                .containsEntry("type", "string")
                .containsEntry("format", "uri");
    }

    @Test
    void framedShapeWithoutTargetClassUsesUriTypeForType() throws IOException {
        var unresolvable = parse("/unresolvable-enum-ontology.ttl");
        var foo = findShape(unresolvable, "Foo");
        var schema = generator.buildShapeSchema(foo, unresolvable.shapesByIri(),
                unresolvable.enumerationsByIri(), unionPlan(unresolvable),
                JsonSchemaGenerator.Variant.JSON_LD);

        @SuppressWarnings("unchecked")
        var props = (Map<String, Object>) schema.get("properties");
        @SuppressWarnings("unchecked")
        var typeProp = (Map<String, Object>) props.get("@type");
        assertThat(typeProp)
                .containsEntry("type", "string")
                .containsEntry("format", "uri")
                .doesNotContainKey("const");
        assertThat(schema).doesNotContainKey("$id");
        // @type must NOT be required when no targetClass is known.
        // Foo's `type` property is required, so a `required` list IS emitted —
        // we just want to confirm @type isn't in it.
        @SuppressWarnings("unchecked")
        var required = (List<String>) schema.get("required");
        assertThat(required).isNotNull().doesNotContain("@type");
    }

    @Test
    @SuppressWarnings("unchecked")
    void multiValuedPropertyEmitsMinAndMaxItems() throws IOException {
        var coverage = parse("/coverage-ontology.ttl");
        var tagSet = findShape(coverage, "TagSet");
        var schema = generator.buildShapeSchema(tagSet, coverage.shapesByIri(),
                coverage.enumerationsByIri(), unionPlan(coverage), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        var tags = (Map<String, Object>) props.get("tags");
        assertThat(tags)
                .containsEntry("type", "array")
                .containsEntry("minItems", 1)
                .containsEntry("maxItems", 5);
    }

    @Test
    @SuppressWarnings("unchecked")
    void unknownLiteralDatatypeFallsBackToString() throws IOException {
        var coverage = parse("/coverage-ontology.ttl");
        var tagSet = findShape(coverage, "TagSet");
        var schema = generator.buildShapeSchema(tagSet, coverage.shapesByIri(),
                coverage.enumerationsByIri(), unionPlan(coverage), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("weight"))
                .containsEntry("type", "string")
                .doesNotContainKey("format");
    }

    @Test
    @SuppressWarnings("unchecked")
    void unionWithNoResolvableMembersFallsBackToString() throws IOException {
        var coverage = parse("/coverage-ontology.ttl");
        var ghost = findShape(coverage, "Ghost");
        var schema = generator.buildShapeSchema(ghost, coverage.shapesByIri(),
                coverage.enumerationsByIri(), unionPlan(coverage), JsonSchemaGenerator.Variant.PLAIN);

        var props = (Map<String, Object>) schema.get("properties");
        assertThat((Map<String, Object>) props.get("choice")).containsEntry("type", "string");
    }

    private UnionPlan unionPlan(ParsedOntology ontology) {
        return UnionPlan.build(ontology, ontology.shapesByIri());
    }

    private HsdShape findShape(ParsedOntology ontology, String name) {
        return ontology.shapes().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + name));
    }

    private HsdEnumeration findEnum(ParsedOntology ontology, String name) {
        return ontology.enumerations().stream()
                .filter(e -> e.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Enumeration not found: " + name));
    }

    private ParsedOntology parse(String resource) throws IOException {
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream(resource)) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
