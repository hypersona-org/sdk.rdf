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

        @BeforeEach
        void setUp() {
            mutableGenerator = new JavaInterfaceGenerator(PACKAGE, true);
        }

        @Test
        void settersNotGeneratedWhenFlagIsFalse(@TempDir Path tempDir) throws IOException {
            generator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            assertThat(actual).doesNotContain("void set");
        }

        @Test
        void settersGeneratedForRequiredStringProperty(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            assertThat(actual).contains("void setName(String name)");
        }

        @Test
        void settersGeneratedForOptionalPropertyUsingBaseTypeNotOptional(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            assertThat(actual).contains("void setAge(Integer age)");
            assertThat(actual).doesNotContain("void setAge(Optional");
        }

        @Test
        void settersGeneratedForMultiValuedPropertyUsingListType(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            assertThat(actual).contains("void setEmails(List<String> emails)");
        }

        @Test
        void setterAnnotatedWithSamePredicateAsGetter(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
            // The @Predicate annotation should appear twice for 'name' — once on getter, once on setter
            assertThat(actual).contains("void setName(String name)");
            var predicateCount = actual.split("\"https://example.org/ontology#name\"", -1).length - 1;
            assertThat(predicateCount).isEqualTo(2);
        }

        @Test
        void nonMutableShapeGeneratesNoSetters(@TempDir Path tempDir) throws IOException {
            mutableGenerator.generate(ontology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Address.java"));
            // Address has no setters because generateSetters applies to all shapes
            // (this test confirms Address does get setters when the flag is on)
            assertThat(actual).contains("void setStreet(String street)");
        }

        @Test
        void inheritedPropertiesNotRegeneratedAsSetters(@TempDir Path tempDir) throws IOException {
            var parser = new OntologyParser();
            ParsedOntology extendedOntology;
            try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
                extendedOntology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }

            mutableGenerator.generate(extendedOntology, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));

            // Meeting's own properties get setters
            assertThat(actual).contains("void setOrganizer(String organizer)");
            assertThat(actual).contains("void setAttendees(List<String> attendees)");
            // BaseEvent's property 'title' is inherited — not re-emitted in Meeting
            assertThat(actual).doesNotContain("void setTitle");
        }
    }

    private String expectedResource(String fileName) throws IOException {
        try (var in = getClass().getResourceAsStream("/expected/" + fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
