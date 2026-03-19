package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.model.EnumerationDefinition;
import org.hypersona.sdk.rdf.generator.model.PropertyDefinition;
import org.hypersona.sdk.rdf.generator.model.ShapeDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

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
}
