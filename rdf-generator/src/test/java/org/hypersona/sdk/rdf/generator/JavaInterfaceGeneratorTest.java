package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.model.DomainModel;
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
    private DomainModel model;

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
        var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
        assertThat(actual).isEqualTo(expectedResource("Person.java"));
    }

    @Test
    void generatesAddressInterface(@TempDir Path tempDir) throws IOException {
        generator.generate(model, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Address.java"));
        assertThat(actual).isEqualTo(expectedResource("Address.java"));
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
            var actual = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));
            assertThat(actual).isEqualTo(expectedResource("Meeting.java"));
        }

        @Test
        void generatesBaseEventWithMultipleContextsAndDateTimeAndBoolean(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);
            var actual = Files.readString(tempDir.resolve("com/example/domain/BaseEvent.java"));
            assertThat(actual).isEqualTo(expectedResource("BaseEvent.java"));
        }

        @Test
        void skipsPropertiesWithoutPathIri(@TempDir Path tempDir) throws IOException {
            generator.generate(extendedModel, tempDir);
            var content = Files.readString(tempDir.resolve("com/example/domain/Metadata.java"));

            // Should not contain @Predicate(null) — properties without pathIri are skipped
            assertThat(content).doesNotContain("@Predicate(null)");
            // But the interface should still be generated with @Rdf, @Id, and validate()
            assertThat(content).contains("@Rdf");
            assertThat(content).contains("String getId()");
            assertThat(content).contains("void validate()");
        }

        @Test
        void generatesCorrectNumberOfExtendedFiles(@TempDir Path tempDir) throws IOException {
            var files = generator.generate(extendedModel, tempDir);
            assertThat(files).hasSize(3);
        }
    }

    private String expectedResource(String fileName) throws IOException {
        try (var in = getClass().getResourceAsStream("/expected/" + fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
