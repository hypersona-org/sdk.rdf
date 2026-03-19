package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.model.DomainModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class JavaInterfaceGeneratorTest {

    private static final String PACKAGE = "com.example.domain";

    private JavaInterfaceGenerator generator;
    private org.hypersona.sdk.rdf.generator.model.DomainModel model;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JavaInterfaceGenerator(PACKAGE);
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            model = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void generatesPersonInterface(@TempDir Path tempDir) throws IOException {
        generator.generate(model, tempDir);

        var personFile = tempDir.resolve("com/example/domain/Person.java");
        assertThat(personFile).exists();
        var content = Files.readString(personFile);

        // Package declaration
        assertThat(content).contains("package com.example.domain;");

        // Class-level annotations
        assertThat(content).contains("@Rdf");
        assertThat(content).contains("@Type(\"https://example.org/ontology#Person\")");
        assertThat(content).contains("@JsonLdContext(\"https://example.org/contexts/person.jsonld\")");

        // @Id method
        assertThat(content).contains("@Id");
        assertThat(content).contains("String getId()");

        // Required string property
        assertThat(content).contains("@Predicate(\"https://example.org/ontology#name\")");
        assertThat(content).contains("String name()");

        // Optional integer property
        assertThat(content).contains("@Predicate(\"https://example.org/ontology#age\")");
        assertThat(content).contains("Optional<Integer> age()");

        // Multi-valued string property
        assertThat(content).contains("@Predicate(\"https://example.org/ontology#email\")");
        assertThat(content).contains("List<String> emails()");

        // Nested shape (optional)
        assertThat(content).contains("@Predicate(\"https://example.org/ontology#address\")");
        assertThat(content).contains("Optional<Address> address()");

        // Enum property (String for now)
        assertThat(content).contains("@Predicate(\"https://example.org/ontology#status\")");
        assertThat(content).contains("String status()");

        // URI reference (optional String)
        assertThat(content).contains("@Predicate(\"https://example.org/ontology#employer\")");
        assertThat(content).contains("Optional<String> employer()");

        // validate method
        assertThat(content).contains("void validate()");
    }

    @Test
    void generatesAddressInterface(@TempDir Path tempDir) throws IOException {
        generator.generate(model, tempDir);

        var addressFile = tempDir.resolve("com/example/domain/Address.java");
        assertThat(addressFile).exists();
        var content = Files.readString(addressFile);

        assertThat(content).contains("@Rdf");
        assertThat(content).contains("@Type(\"https://example.org/ontology#Address\")");

        // Required string properties
        assertThat(content).contains("String street()");
        assertThat(content).contains("String city()");
    }

    @Test
    void generatesCorrectNumberOfFiles(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(model, tempDir);
        assertThat(files).hasSize(2);
    }

    @Nested
    class ExtendedOntologyTests {

        private DomainModel extendedModel;

        @BeforeEach
        void setUpExtended() throws IOException {
            var parser = new OntologyParser();
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                extendedModel = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void generatesInterfaceWithInheritance(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);

            var meetingFile = tempDir.resolve("com/example/domain/Meeting.java");
            assertThat(meetingFile).exists();
            var content = Files.readString(meetingFile);

            // Extends BaseEvent
            assertThat(content).contains("interface Meeting extends BaseEvent");
        }

        @Test
        void generatesMultipleJsonLdContextAnnotation(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);

            var baseEventFile = tempDir.resolve("com/example/domain/BaseEvent.java");
            assertThat(baseEventFile).exists();
            var content = Files.readString(baseEventFile);

            assertThat(content).contains("@JsonLdContext(");
            assertThat(content).contains("https://example.org/contexts/event1.jsonld");
            assertThat(content).contains("https://example.org/contexts/event2.jsonld");
        }

        @Test
        void generatesDateTimeReturnType(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);

            var content = Files.readString(tempDir.resolve("com/example/domain/BaseEvent.java"));

            assertThat(content).contains("Optional<OffsetDateTime> startedAt()");
            assertThat(content).contains("import java.time.OffsetDateTime;");
        }

        @Test
        void generatesBooleanAsStringReturnType(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);

            var content = Files.readString(tempDir.resolve("com/example/domain/BaseEvent.java"));

            // boolean is mapped to String (deferred) and required
            assertThat(content).contains("String active()");
        }

        @Test
        void generatesStringFallbackForUnknownNestedShape(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);

            var content = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));

            // Unknown nodeShapeRef should fall back to Optional<String>
            assertThat(content).contains("Optional<String> venue()");
        }

        @Test
        void generatesShapeWithNoTargetClass(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);

            var metadataFile = tempDir.resolve("com/example/domain/Metadata.java");
            assertThat(metadataFile).exists();
            var content = Files.readString(metadataFile);

            assertThat(content).contains("@Rdf");
            assertThat(content).contains("@Type(\"https://example.org/ontology#Metadata\")");
        }
    }
}
