package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OntologyParserTest {

    private OntologyParser parser;

    @BeforeEach
    void setUp() {
        parser = new OntologyParser();
    }

    private ParsedOntology parseSampleOntology() throws IOException {
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Nested
    class Shapes {

        @Test
        void extractsBothShapes() throws IOException {
            var ontology = parseSampleOntology();

            assertThat(ontology.shapes()).hasSize(2);
            assertThat(ontology.shapes())
                    .extracting(HsdNamed::name)
                    .containsExactlyInAnyOrder("Person", "Address");
        }

        @Test
        void parsesPersonShape() throws IOException {
            var ontology = parseSampleOntology();
            var person = findShape(ontology, "Person");

            assertThat(person.targetClass()).hasValue("https://example.org/ontology#Person");
            assertThat(person.jsonLdContexts()).containsExactly("https://example.org/contexts/person.jsonld");
            assertThat(person.properties()).hasSize(7);
        }

        @Test
        void parsesAddressShape() throws IOException {
            var ontology = parseSampleOntology();
            var address = findShape(ontology, "Address");

            assertThat(address.targetClass()).hasValue("https://example.org/ontology#Address");
            assertThat(address.jsonLdContexts()).isEmpty();
            assertThat(address.properties()).hasSize(2);
        }
    }

    @Nested
    class Properties {

        @Test
        void parsesRequiredStringProperty() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "name");

            assertThat(prop.pathIri()).hasValue("https://example.org/ontology#name");
            assertThat(prop.datatype()).hasValue("http://www.w3.org/2001/XMLSchema#string");
            assertThat(prop.isRequired()).isTrue();
            assertThat(prop.isMultiValued()).isFalse();
            assertThat(prop.isLiteral()).isTrue();
        }

        @Test
        void parsesOptionalIntegerProperty() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "age");

            assertThat(prop.datatype()).hasValue("http://www.w3.org/2001/XMLSchema#integer");
            assertThat(prop.isRequired()).isFalse();
            assertThat(prop.isMultiValued()).isFalse();
        }

        @Test
        void parsesMultiValuedProperty() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "emails");

            assertThat(prop.datatype()).hasValue("http://www.w3.org/2001/XMLSchema#string");
            assertThat(prop.isMultiValued()).isTrue();
        }

        @Test
        void parsesNestedShapeProperty() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "address");

            assertThat(prop.nodeShapeRef()).hasValue("https://example.org/ontology#AddressShape");
            assertThat(prop.isNestedShape()).isTrue();
            assertThat(prop.isRequired()).isFalse();
        }

        @Test
        void parsesEnumerationProperty() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "status");

            assertThat(prop.enumerationRef()).hasValue("https://example.org/ontology#StatusEnum");
            assertThat(prop.isEnumeration()).isTrue();
            assertThat(prop.isRequired()).isTrue();
        }

        @Test
        void parsesUriReferenceProperty() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "employer");

            assertThat(prop.isUri()).isTrue();
            assertThat(prop.isRequired()).isFalse();
        }
    }

    @Nested
    class Enumerations {

        @Test
        void parsesEnumeration() throws IOException {
            var ontology = parseSampleOntology();

            assertThat(ontology.enumerations()).hasSize(1);
            var statusEnum = ontology.enumerations().get(0);
            assertThat(statusEnum.name()).isEqualTo("Status");
            assertThat(statusEnum.members()).hasSize(3);
            assertThat(statusEnum.members())
                    .extracting(HsdNamed::name)
                    .containsExactlyInAnyOrder("active", "inactive", "pending");
        }
    }

    @Nested
    class Indexing {

        @Test
        void shapesByIriIndexesCorrectly() throws IOException {
            var ontology = parseSampleOntology();
            var index = ontology.shapesByIri();

            assertThat(index).hasSize(2);
            assertThat(index).containsKey("https://example.org/ontology#PersonShape");
            assertThat(index).containsKey("https://example.org/ontology#AddressShape");
        }

        @Test
        void enumerationsByIriIndexesCorrectly() throws IOException {
            var ontology = parseSampleOntology();
            var index = ontology.enumerationsByIri();

            assertThat(index).hasSize(1);
            assertThat(index).containsKey("https://example.org/ontology#StatusEnum");
        }
    }

    @Nested
    class FileParsing {

        @Test
        void parsesFromFilePath(@TempDir Path tempDir) throws IOException {
            var file = tempDir.resolve("test.ttl");
            try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
                Files.copy(in, file);
            }

            var ontology = parser.parse(file);

            assertThat(ontology.shapes()).hasSize(2);
            assertThat(ontology.enumerations()).hasSize(1);
        }

        @Test
        void parseAllMergesMultipleFiles(@TempDir Path tempDir) throws IOException {
            var file1 = tempDir.resolve("sample.ttl");
            var file2 = tempDir.resolve("extended.ttl");
            try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
                Files.copy(in, file1);
            }
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                Files.copy(in, file2);
            }

            var ontology = parser.parseAll(List.of(file1, file2));

            assertThat(ontology.shapes()).hasSize(5);
            assertThat(ontology.enumerations()).hasSize(2);
        }

        @Test
        void throwsOnUnsupportedFormat(@TempDir Path tempDir) throws IOException {
            var file = tempDir.resolve("bad.xyz");
            Files.writeString(file, "some content");

            assertThatThrownBy(() -> parser.parse(file))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unsupported RDF format");
        }
    }

    @Nested
    class ExtendedOntology {

        private ParsedOntology parseExtendedOntology() throws IOException {
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void parsesShapeInheritance() throws IOException {
            var meeting = findShape(parseExtendedOntology(), "Meeting");

            assertThat(meeting.extendsShape())
                    .hasValue("https://example.org/ontology#BaseEventShape");
        }

        @Test
        void parsesMultipleJsonLdContexts() throws IOException {
            var baseEvent = findShape(parseExtendedOntology(), "BaseEvent");

            assertThat(baseEvent.jsonLdContexts()).hasSize(2);
            assertThat(baseEvent.jsonLdContexts()).containsExactlyInAnyOrder(
                    "https://example.org/contexts/event1.jsonld",
                    "https://example.org/contexts/event2.jsonld");
        }

        @Test
        void parsesDateTimeProperty() throws IOException {
            var prop = findProperty(parseExtendedOntology(), "BaseEvent", "startedAt");

            assertThat(prop.datatype()).hasValue("http://www.w3.org/2001/XMLSchema#dateTime");
            assertThat(prop.isRequired()).isFalse();
        }

        @Test
        void parsesBooleanProperty() throws IOException {
            var prop = findProperty(parseExtendedOntology(), "BaseEvent", "active");

            assertThat(prop.datatype()).hasValue("http://www.w3.org/2001/XMLSchema#boolean");
            assertThat(prop.isRequired()).isTrue();
        }

        @Test
        void parsesShapeWithHsdNameInsteadOfLabel() throws IOException {
            var ontology = parseExtendedOntology();

            assertThat(ontology.shapes())
                    .extracting(HsdNamed::name)
                    .contains("BaseEvent", "Meeting");
        }

        @Test
        void parsesPropertyWithNoPathIri() throws IOException {
            var prop = findProperty(parseExtendedOntology(), "Metadata", "extra");

            assertThat(prop.pathIri()).isEmpty();
            assertThat(prop.datatype()).isEmpty();
        }
    }

    @Nested
    class Unions {

        private ParsedOntology parseUnionOntology() throws IOException {
            try (var in = getClass().getResourceAsStream("/union-ontology.ttl")) {
                return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void parsesOneOfRefs() throws IOException {
            var prop = findProperty(parseUnionOntology(), "Collection", "items");

            assertThat(prop.oneOfRefs()).containsExactlyInAnyOrder(
                    "https://example.org/ontology#ContainerShape",
                    "https://example.org/ontology#DataResourceShape");
            assertThat(prop.isUnion()).isTrue();
            assertThat(prop.isMultiValued()).isTrue();
        }

        @Test
        void parsesSingleValuedUnionProperty() throws IOException {
            var prop = findProperty(parseUnionOntology(), "Collection", "primary");

            assertThat(prop.isUnion()).isTrue();
            assertThat(prop.isMultiValued()).isFalse();
            assertThat(prop.isRequired()).isFalse();
        }

        @Test
        void nonUnionPropertyReportsEmptyOneOfRefs() throws IOException {
            var prop = findProperty(parseSampleOntology(), "Person", "name");

            assertThat(prop.oneOfRefs()).isEmpty();
            assertThat(prop.isUnion()).isFalse();
        }
    }

    @Nested
    class NameFallback {

        @Test
        void fallsBackToIriHashFragment() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <https://example.org/ontology#UnlabeledShape> rdf:type hsd:Shape .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            assertThat(ontology.shapes()).hasSize(1);
            assertThat(ontology.shapes().get(0).name()).isEqualTo("UnlabeledShape");
        }

        @Test
        void fallsBackToIriSlashSegment() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <https://example.org/ontology/SlashShape> rdf:type hsd:Shape .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            assertThat(ontology.shapes().get(0).name()).isEqualTo("SlashShape");
        }

        @Test
        void fallsBackToFullIriWhenEndsWithHash() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <https://example.org/ontology#> rdf:type hsd:Shape .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            // IRI ends with # — no fragment after hash, falls through to slash check
            assertThat(ontology.shapes().get(0).name()).isEqualTo("ontology#");
        }

        @Test
        void fallsBackToFullIriWhenEndsWithSlash() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <https://example.org/> rdf:type hsd:Shape .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            // IRI ends with / — no segment after slash, returns full IRI
            assertThat(ontology.shapes().get(0).name()).isEqualTo("https://example.org/");
        }

        @Test
        void fallsBackToUnknownForBlankNodeSubject() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    [] rdf:type hsd:Shape .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            // blank-node subject has no IRI → name falls back to "unknown"
            assertThat(ontology.shapes().get(0).name()).isEqualTo("unknown");
        }

        @Test
        void prefersHsdNameOverLabel() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <urn:shape> rdf:type hsd:Shape ;
                        hsd:name "ExplicitName" ;
                        rdfs:label "LabelName" .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            assertThat(ontology.shapes().get(0).name()).isEqualTo("ExplicitName");
        }

        @Test
        void prefersLabelOverIriFallback() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <https://example.org/ontology#SomeShape> rdf:type hsd:Shape ;
                        rdfs:label "FromLabel" .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            assertThat(ontology.shapes().get(0).name()).isEqualTo("FromLabel");
        }

        @Test
        void memberNameFallsBackToIri() throws IOException {
            var ttl = """
                    @prefix hsd: <https://hypersona.org/sdk/domain#> .
                    @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    <urn:enum> rdf:type hsd:Enumeration ;
                        hsd:name "TestEnum" ;
                        hsd:member <https://example.org/ontology#UnlabeledMember> .
                    """;
            var ontology = parser.parse(
                    new java.io.ByteArrayInputStream(ttl.getBytes()),
                    org.eclipse.rdf4j.rio.RDFFormat.TURTLE, "https://example.org/");

            assertThat(ontology.enumerations().get(0).members()).hasSize(1);
            assertThat(ontology.enumerations().get(0).members().get(0).name())
                    .isEqualTo("UnlabeledMember");
        }
    }

    private static HsdShape findShape(ParsedOntology ontology, String name) {
        return ontology.shapes().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + name));
    }

    private static HsdPropertyDef findProperty(ParsedOntology ontology,
                                                 String shapeName, String propName) {
        return findShape(ontology, shapeName).properties().stream()
                .filter(p -> p.name().equals(propName))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Property %s not found on shape %s".formatted(propName, shapeName)));
    }
}
