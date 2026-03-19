package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.model.DomainModel;
import org.hypersona.sdk.rdf.generator.model.EnumerationDefinition;
import org.hypersona.sdk.rdf.generator.model.PropertyDefinition;
import org.hypersona.sdk.rdf.generator.model.ShapeDefinition;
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

    private org.hypersona.sdk.rdf.generator.model.DomainModel parseSampleOntology() throws IOException {
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Nested
    class Shapes {

        @Test
        void extractsBothShapes() throws IOException {
            var model = parseSampleOntology();

            assertThat(model.shapes()).hasSize(2);
            assertThat(model.shapes())
                    .extracting(ShapeDefinition::name)
                    .containsExactlyInAnyOrder("Person", "Address");
        }

        @Test
        void parsesPersonShape() throws IOException {
            var model = parseSampleOntology();
            var person = model.shapes().stream()
                    .filter(s -> s.name().equals("Person"))
                    .findFirst().orElseThrow();

            assertThat(person.targetClassIri()).isEqualTo("https://example.org/ontology#Person");
            assertThat(person.jsonLdContexts()).containsExactly("https://example.org/contexts/person.jsonld");
            assertThat(person.properties()).hasSize(6);
        }

        @Test
        void parsesAddressShape() throws IOException {
            var model = parseSampleOntology();
            var address = model.shapes().stream()
                    .filter(s -> s.name().equals("Address"))
                    .findFirst().orElseThrow();

            assertThat(address.targetClassIri()).isEqualTo("https://example.org/ontology#Address");
            assertThat(address.jsonLdContexts()).isEmpty();
            assertThat(address.properties()).hasSize(2);
        }
    }

    @Nested
    class Properties {

        @Test
        void parsesRequiredStringProperty() throws IOException {
            var model = parseSampleOntology();
            var prop = findProperty(model, "Person", "name");

            assertThat(prop.pathIri()).isEqualTo("https://example.org/ontology#name");
            assertThat(prop.datatype()).isEqualTo("http://www.w3.org/2001/XMLSchema#string");
            assertThat(prop.isRequired()).isTrue();
            assertThat(prop.isMultiValued()).isFalse();
            assertThat(prop.isLiteral()).isTrue();
        }

        @Test
        void parsesOptionalIntegerProperty() throws IOException {
            var model = parseSampleOntology();
            var prop = findProperty(model, "Person", "age");

            assertThat(prop.datatype()).isEqualTo("http://www.w3.org/2001/XMLSchema#integer");
            assertThat(prop.isRequired()).isFalse();
            assertThat(prop.isMultiValued()).isFalse();
        }

        @Test
        void parsesMultiValuedProperty() throws IOException {
            var model = parseSampleOntology();
            var prop = findProperty(model, "Person", "emails");

            assertThat(prop.datatype()).isEqualTo("http://www.w3.org/2001/XMLSchema#string");
            assertThat(prop.isMultiValued()).isTrue();
        }

        @Test
        void parsesNestedShapeProperty() throws IOException {
            var model = parseSampleOntology();
            var prop = findProperty(model, "Person", "address");

            assertThat(prop.nodeShapeRef()).isEqualTo("https://example.org/ontology#AddressShape");
            assertThat(prop.isNestedShape()).isTrue();
            assertThat(prop.isRequired()).isFalse();
        }

        @Test
        void parsesEnumerationProperty() throws IOException {
            var model = parseSampleOntology();
            var prop = findProperty(model, "Person", "status");

            assertThat(prop.enumerationRef()).isEqualTo("https://example.org/ontology#StatusEnum");
            assertThat(prop.isEnumeration()).isTrue();
            assertThat(prop.isRequired()).isTrue();
        }

        @Test
        void parsesUriReferenceProperty() throws IOException {
            var model = parseSampleOntology();
            var prop = findProperty(model, "Person", "employer");

            assertThat(prop.isUri()).isTrue();
            assertThat(prop.isRequired()).isFalse();
        }

        private PropertyDefinition findProperty(org.hypersona.sdk.rdf.generator.model.DomainModel model,
                                                 String shapeName, String propName) {
            return model.shapes().stream()
                    .filter(s -> s.name().equals(shapeName))
                    .flatMap(s -> s.properties().stream())
                    .filter(p -> p.name().equals(propName))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "Property %s not found on shape %s".formatted(propName, shapeName)));
        }
    }

    @Nested
    class Enumerations {

        @Test
        void parsesEnumeration() throws IOException {
            var model = parseSampleOntology();

            assertThat(model.enumerations()).hasSize(1);
            var statusEnum = model.enumerations().get(0);
            assertThat(statusEnum.name()).isEqualTo("Status");
            assertThat(statusEnum.members()).hasSize(3);
            assertThat(statusEnum.members())
                    .extracting(EnumerationDefinition.Member::name)
                    .containsExactlyInAnyOrder("active", "inactive", "pending");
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

            var model = parser.parse(file);

            assertThat(model.shapes()).hasSize(2);
            assertThat(model.enumerations()).hasSize(1);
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

            var model = parser.parseAll(List.of(file1, file2));

            // sample: 2 shapes + extended: 3 shapes = 5
            assertThat(model.shapes()).hasSize(5);
            // sample: 1 enum + extended: 1 enum = 2
            assertThat(model.enumerations()).hasSize(2);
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

        private DomainModel parseExtendedOntology() throws IOException {
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void parsesShapeInheritance() throws IOException {
            var model = parseExtendedOntology();
            var meeting = model.shapes().stream()
                    .filter(s -> s.name().equals("Meeting"))
                    .findFirst().orElseThrow();

            assertThat(meeting.extendsShapeRef())
                    .isEqualTo("https://example.org/ontology#BaseEventShape");
        }

        @Test
        void parsesMultipleJsonLdContexts() throws IOException {
            var model = parseExtendedOntology();
            var baseEvent = model.shapes().stream()
                    .filter(s -> s.name().equals("BaseEvent"))
                    .findFirst().orElseThrow();

            assertThat(baseEvent.jsonLdContexts()).hasSize(2);
            assertThat(baseEvent.jsonLdContexts()).containsExactlyInAnyOrder(
                    "https://example.org/contexts/event1.jsonld",
                    "https://example.org/contexts/event2.jsonld");
        }

        @Test
        void parsesDateTimeProperty() throws IOException {
            var model = parseExtendedOntology();
            var prop = findPropertyInModel(model, "BaseEvent", "startedAt");

            assertThat(prop.datatype()).isEqualTo("http://www.w3.org/2001/XMLSchema#dateTime");
            assertThat(prop.isRequired()).isFalse();
        }

        @Test
        void parsesBooleanProperty() throws IOException {
            var model = parseExtendedOntology();
            var prop = findPropertyInModel(model, "BaseEvent", "active");

            assertThat(prop.datatype()).isEqualTo("http://www.w3.org/2001/XMLSchema#boolean");
            assertThat(prop.isRequired()).isTrue();
        }

        @Test
        void parsesShapeWithHsdNameInsteadOfLabel() throws IOException {
            var model = parseExtendedOntology();

            // BaseEvent uses hsd:name instead of rdfs:label
            assertThat(model.shapes())
                    .extracting(ShapeDefinition::name)
                    .contains("BaseEvent", "Meeting");
        }

        @Test
        void parsesPropertyWithNoPathIri() throws IOException {
            var model = parseExtendedOntology();
            var prop = findPropertyInModel(model, "Metadata", "extra");

            assertThat(prop.pathIri()).isNull();
            assertThat(prop.datatype()).isNull();
        }

        private PropertyDefinition findPropertyInModel(DomainModel model,
                                                        String shapeName, String propName) {
            return model.shapes().stream()
                    .filter(s -> s.name().equals(shapeName))
                    .flatMap(s -> s.properties().stream())
                    .filter(p -> p.name().equals(propName))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "Property %s not found on shape %s".formatted(propName, shapeName)));
        }
    }
}
