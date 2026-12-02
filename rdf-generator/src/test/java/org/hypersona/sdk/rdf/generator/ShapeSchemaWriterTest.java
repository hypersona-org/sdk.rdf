package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.JsonSchemaGenerator.GenerationContext;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.math.BigInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ShapeSchemaWriterTest {

    private ShapeSchemaWriter writer;
    private ParsedOntology sample;

    @BeforeEach
    void setUp() throws IOException {
        writer = new ShapeSchemaWriter();
        sample = parse("/sample-ontology.ttl");
    }

    @Test
    void shapeHeaderHasDraft2020SchemaAndRelativeId() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));

        assertThat(schema.getSchemaUri()).isEqualTo("https://json-schema.org/draft/2020-12/schema");
        assertThat(schema.getId()).isEqualTo("Person.schema.json");
        assertThat(schema.getTitle()).isEqualTo("Person");
        assertThat(schema.getType()).isEqualTo("object");
    }

    @Test
    void framingPropertiesAreEmittedAndTypeUsesShortAlias() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        var props = schema.getProperties();

        assertThat(props).containsKeys("@context", "@id", "@type");
        assertThat(props.get("@type").getConstValue()).isEqualTo("Person");
        assertThat(schema.getRequired()).contains("@type");
    }

    @Test
    void idIsAnIriReferenceSoARelativeIdNamesTheDocument() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));

        assertThat(schema.getProperties().get("@id").getFormat()).isEqualTo("uri-reference");
    }

    @Test
    void contextDefaultsToShapeDeclaredJsonLdContexts() {
        // Person shape declares hsd:jsonLdContext <https://example.org/contexts/person.jsonld>
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        var contextSchema = schema.getProperties().get("@context");

        assertThat(contextSchema.getDefaultValue())
                .isEqualTo("https://example.org/contexts/person.jsonld");
    }

    @Test
    void contextDefaultsToArrayWhenMultipleContextsDeclared() throws IOException {
        // BaseEvent declares two hsd:jsonLdContext IRIs.
        var extended = parse("/extended-ontology.ttl");
        var schema = writer.build(findShape(extended, "BaseEvent"), GenerationContext.of(extended));
        var contextSchema = schema.getProperties().get("@context");

        assertThat(contextSchema.getDefaultValue())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(String.class))
                .containsExactly(
                        "https://example.org/contexts/event1.jsonld",
                        "https://example.org/contexts/event2.jsonld");
    }

    @Test
    void contextWithoutDeclaredJsonLdContextsIsEmpty() throws IOException {
        // Address shape has no hsd:jsonLdContext declared.
        var schema = writer.build(findShape(sample, "Address"), GenerationContext.of(sample));
        var contextSchema = schema.getProperties().get("@context");

        assertThat(contextSchema.getDefaultValue()).isNull();
    }

    static Stream<Arguments> personScalarPropertyCases() {
        return Stream.of(
                Arguments.of("name", "string", null, null),
                Arguments.of("employer", "string", "uri", null),
                Arguments.of("age", "integer", null, BigInteger.valueOf(Long.MIN_VALUE)));
    }

    @ParameterizedTest(name = "{0} -> type={1}, format={2}, minimum={3}")
    @MethodSource("personScalarPropertyCases")
    void scalarPropertiesMapToExpectedSchema(String propertyName, String expectedType,
                                             String expectedFormat, BigInteger expectedMinimum) {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        var prop = schema.getProperties().get(propertyName);
        assertThat(prop.getType()).isEqualTo(expectedType);
        assertThat(prop.getFormat()).isEqualTo(expectedFormat);
        assertThat(prop.getMinimum()).isEqualTo(expectedMinimum);
    }

    @Test
    void requiredPropertiesListedInRequired() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        assertThat(schema.getRequired())
                .contains("name", "status")
                .doesNotContain("age", "address", "employer");
    }

    @Test
    void multiValuedLiteralWrapsInArrayWithItems() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        var emails = schema.getProperties().get("emails");
        assertThat(emails.getType()).isEqualTo("array");
        assertThat(emails.getItems().getType()).isEqualTo("string");
    }

    @Test
    void enumerationPropertyRefsEnumSchema() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        assertThat(schema.getProperties().get("status").getRef()).isEqualTo("Status.schema.json");
    }

    @Test
    void nestedShapeAllowsIriStringOrEmbeddedObject() {
        var schema = writer.build(findShape(sample, "Person"), GenerationContext.of(sample));
        var address = schema.getProperties().get("address");
        var alternatives = address.getOneOf();
        assertThat(alternatives).hasSize(2);
        assertThat(alternatives.get(0).getType()).isEqualTo("string");
        assertThat(alternatives.get(0).getFormat()).isEqualTo("uri");
        assertThat(alternatives.get(1).getRef()).isEqualTo("Address.schema.json");
    }

    @Test
    void unionPropertyAllowsIriStringOrSyntheticUnionRef() throws IOException {
        var union = parse("/union-ontology.ttl");
        var schema = writer.build(findShape(union, "Collection"), GenerationContext.of(union));
        var items = schema.getProperties().get("items");
        assertThat(items.getType()).isEqualTo("array");
        var alternatives = items.getItems().getOneOf();
        assertThat(alternatives.get(1).getRef()).isEqualTo("CollectionItemsValue.schema.json");
    }

    @Nested
    class WithoutTargetClass {

        @Test
        void typePropertyAcceptsAnyUriAndIsNotRequired() throws IOException {
            var unresolvable = parse("/unresolvable-enum-ontology.ttl");
            var schema = writer.build(findShape(unresolvable, "Foo"),
                    GenerationContext.of(unresolvable));
            var typeProp = schema.getProperties().get("@type");
            assertThat(typeProp.getType()).isEqualTo("string");
            assertThat(typeProp.getFormat()).isEqualTo("uri");
            assertThat(typeProp.getConstValue()).isNull();
            // Foo's `type` property is required, so a `required` list IS emitted —
            // we just want to confirm @type isn't in it.
            assertThat(schema.getRequired()).contains("type").doesNotContain("@type");
        }
    }

    @Nested
    class Inheritance {

        @Test
        void extendedShapeIncludesInheritedProperties() throws IOException {
            var extended = parse("/extended-ontology.ttl");
            var schema = writer.build(findShape(extended, "Meeting"),
                    GenerationContext.of(extended));
            assertThat(schema.getProperties())
                    .containsKeys("title", "startedAt", "active", "priority")  // inherited
                    .containsKeys("organizer", "attendees");                   // own
            assertThat(schema.getRequired()).contains("title", "active", "organizer");
        }

        @Test
        void contextDefaultFlattensInheritedContexts() throws IOException {
            var extended = parse("/extended-ontology.ttl");
            var schema = writer.build(findShape(extended, "Meeting"), GenerationContext.of(extended));

            assertThat(schema.getProperties().get("@context").getDefaultValue())
                    .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(String.class))
                    .containsExactly(
                            "https://example.org/contexts/event1.jsonld",
                            "https://example.org/contexts/event2.jsonld");
        }

        @Test
        void skipsPropertiesWithoutPathIri() throws IOException {
            var extended = parse("/extended-ontology.ttl");
            var schema = writer.build(findShape(extended, "Metadata"),
                    GenerationContext.of(extended));
            assertThat(schema.getProperties()).doesNotContainKey("extra");
        }
    }

    @Nested
    class Fallbacks {

        @Test
        void nestedShapeRefNotFoundFallsBackToUriString() throws IOException {
            var extended = parse("/extended-ontology.ttl");
            var schema = writer.build(findShape(extended, "Meeting"),
                    GenerationContext.of(extended));
            var venue = schema.getProperties().get("venue");
            assertThat(venue.getType()).isEqualTo("string");
            assertThat(venue.getFormat()).isEqualTo("uri");
        }

        @Test
        void enumerationRefNotFoundFallsBackToUriString() throws IOException {
            var unresolvable = parse("/unresolvable-enum-ontology.ttl");
            var schema = writer.build(findShape(unresolvable, "Foo"),
                    GenerationContext.of(unresolvable));
            var typeProp = schema.getProperties().get("type");
            assertThat(typeProp.getType()).isEqualTo("string");
            assertThat(typeProp.getFormat()).isEqualTo("uri");
        }

        @Test
        void unionWithNoResolvableMembersFallsBackToUriString() throws IOException {
            var coverage = parse("/coverage-ontology.ttl");
            var schema = writer.build(findShape(coverage, "Ghost"),
                    GenerationContext.of(coverage));
            var choice = schema.getProperties().get("choice");
            assertThat(choice.getType()).isEqualTo("string");
            assertThat(choice.getFormat()).isEqualTo("uri");
        }
    }

    @Nested
    class ArrayCardinality {

        @Test
        void multiValuedPropertyEmitsMinAndMaxItems() throws IOException {
            var coverage = parse("/coverage-ontology.ttl");
            var schema = writer.build(findShape(coverage, "TagSet"),
                    GenerationContext.of(coverage));
            var tags = schema.getProperties().get("tags");
            assertThat(tags.getType()).isEqualTo("array");
            assertThat(tags.getMinItems()).isEqualTo(1);
            assertThat(tags.getMaxItems()).isEqualTo(5);
        }
    }

    private static HsdShape findShape(ParsedOntology ontology, String name) {
        return ontology.shapes().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + name));
    }

    private static ParsedOntology parse(String resource) throws IOException {
        var parser = new OntologyParser();
        try (var in = ShapeSchemaWriterTest.class.getResourceAsStream(resource)) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

}
