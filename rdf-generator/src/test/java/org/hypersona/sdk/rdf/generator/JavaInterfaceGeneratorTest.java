package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class JavaInterfaceGeneratorTest {

    private static final String PACKAGE = "com.example.domain";

    private JavaInterfaceGenerator generator;
    private ParsedOntology ontology;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JavaInterfaceGenerator(PACKAGE, false);
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            ontology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void generatesPersonInterface(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
        assertThat(actual).isEqualTo(expectedResource("Person.java"));
    }

    @Test
    void generatesAddressInterface(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Address.java"));
        assertThat(actual).isEqualTo(expectedResource("Address.java"));
    }

    @Test
    void generatesCorrectNumberOfFiles(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(ontology, tempDir);
        assertThat(files).hasSize(2);
    }

    @Test
    @SuppressWarnings("deprecation")
    void deprecatedSingleArgConstructorDefaultsToNoSetters(@TempDir Path tempDir) throws IOException {
        var legacyGenerator = new JavaInterfaceGenerator(PACKAGE);
        legacyGenerator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
        assertThat(actual).isEqualTo(expectedResource("Person.java"));
    }

    @Test
    void fallsBackToUriForUnresolvableEnumRef(@TempDir Path tempDir) throws IOException {
        var parser = new OntologyParser();
        ParsedOntology unresolvableOntology;
        try (var in = getClass().getResourceAsStream("/unresolvable-enum-ontology.ttl")) {
            unresolvableOntology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
        generator.generate(unresolvableOntology, tempDir);
        var content = Files.readString(tempDir.resolve("com/example/domain/Foo.java"), StandardCharsets.UTF_8);
        assertThat(content).contains("URI type()");
    }

    @Nested
    class ExtendedOntologyTests {

        private ParsedOntology extendedOntology;

        @BeforeEach
        void setUpExtended() throws IOException {
            var parser = new OntologyParser();
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                extendedOntology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void generatesInterfaceWithInheritance(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedOntology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));
            assertThat(actual).isEqualTo(expectedResource("Meeting.java"));
        }

        @Test
        void generatesBaseEventWithMultipleContextsAndDateTimeAndBoolean(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedOntology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/BaseEvent.java"));
            assertThat(actual).isEqualTo(expectedResource("BaseEvent.java"));
        }

        @Test
        void skipsPropertiesWithoutPathIri(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedOntology, tempDir);
            var content = Files.readString(tempDir.resolve("com/example/domain/Metadata.java"));

            assertThat(content).doesNotContain("@Predicate(null)");
            assertThat(content).contains("@Rdf");
            assertThat(content).contains("String getId()");
            assertThat(content).contains("void validate()");
            assertThat(content).contains("ValidationResult validationResult()");
        }

        @Test
        void generatesCorrectNumberOfExtendedFiles(@TempDir Path tempDir) throws IOException {
            var files = generator.generate(extendedOntology, tempDir);
            assertThat(files).hasSize(3);
        }
    }

    @Nested
    class SetterGenerationTests {

        private JavaInterfaceGenerator mutableGenerator;
        private ParsedOntology extendedOntology;

        @BeforeEach
        void setUpMutable() throws IOException {
            mutableGenerator = new JavaInterfaceGenerator(PACKAGE, true);
            var parser = new OntologyParser();
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                extendedOntology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void settersDisabledFlagProducesNoSetters(@TempDir Path tempDir) throws IOException {
            generator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            assertThat(actual).isEqualTo(expectedResource("Person.java"));
        }

        @Test
        void settersEnabledForPersonMatchesFixture(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            assertThat(actual).isEqualTo(expectedWithSetters("Person.java"));
        }

        @Test
        void settersEnabledForAddressMatchesFixture(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Address.java"));
            assertThat(actual).isEqualTo(expectedWithSetters("Address.java"));
        }

        @Test
        void settersEnabledForBaseEventMatchesFixture(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(extendedOntology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/BaseEvent.java"));
            assertThat(actual).isEqualTo(expectedWithSetters("BaseEvent.java"));
        }

        @Test
        void settersEnabledForMeetingMatchesFixtureAndDoesNotInheritSetters(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(extendedOntology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));
            assertThat(actual).isEqualTo(expectedWithSetters("Meeting.java"));
        }
    }

    private String expectedResource(String fileName) throws IOException {
        try (var in = getClass().getResourceAsStream("/expected/" + fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String expectedWithSetters(String fileName) throws IOException {
        try (var in = getClass().getResourceAsStream("/expected/with-setters/" + fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
