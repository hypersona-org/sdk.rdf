package org.hypersona.sdk.rdf.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RdfGeneratorTest {

    private static final String PACKAGE = "com.example.domain";

    @Test
    void generatesPipelineWithJsonLdContexts(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        var outputDir = tempDir.resolve("java");
        var contextDir = tempDir.resolve("contexts");
        Files.createDirectories(sourceDir);

        // Copy sample ontology into source directory
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("sample.ttl"));
        }

        var generator = new RdfGenerator(PACKAGE, true, false);
        var model = generator.generate(sourceDir, outputDir, contextDir);

        assertThat(model.shapes()).hasSize(2);
        assertThat(model.enumerations()).hasSize(1);

        // Java interfaces generated
        assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();
        assertThat(outputDir.resolve("com/example/domain/Address.java")).exists();

        // Java enum generated
        assertThat(outputDir.resolve("com/example/domain/Status.java")).exists();

        // JSON-LD contexts generated
        assertThat(contextDir.resolve("Person.context.jsonld")).exists();
        assertThat(contextDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    void generatesPipelineWithoutJsonLdContexts(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        var outputDir = tempDir.resolve("java");
        var contextDir = tempDir.resolve("contexts");
        Files.createDirectories(sourceDir);

        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("sample.ttl"));
        }

        var generator = new RdfGenerator(PACKAGE, false, false);
        generator.generate(sourceDir, outputDir, contextDir);

        // Java interfaces generated
        assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();

        // JSON-LD contexts NOT generated
        assertThat(contextDir).doesNotExist();
    }

    @Test
    void ignoresNonOntologyFiles(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        Files.createDirectories(sourceDir);

        // Create .ttl file
        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("shapes.ttl"));
        }
        // Create non-matching file (should be ignored)
        Files.writeString(sourceDir.resolve("readme.txt"), "ignore me");

        var generator = new RdfGenerator(PACKAGE, false, false);
        var model = generator.generate(sourceDir, tempDir.resolve("java"), tempDir.resolve("ctx"));

        // Should have parsed shapes from the .ttl file only
        assertThat(model.shapes()).hasSize(2);
    }

    @Test
    void throwsOnNonExistentSourceDir(@TempDir Path tempDir) {
        var generator = new RdfGenerator(PACKAGE, true, false);
        var nonExistent = tempDir.resolve("does-not-exist");

        assertThatThrownBy(() -> generator.generate(nonExistent, tempDir.resolve("out"), tempDir.resolve("ctx")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Source directory does not exist");
    }

    @Test
    @SuppressWarnings("deprecation")
    void deprecatedTwoArgConstructorDefaultsToNoSetters(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        var outputDir = tempDir.resolve("java");
        Files.createDirectories(sourceDir);

        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("sample.ttl"));
        }

        var generator = new RdfGenerator(PACKAGE, false);
        generator.generate(sourceDir, outputDir, outputDir);

        assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();
        var personContent = Files.readString(outputDir.resolve("com/example/domain/Person.java"));
        assertThat(personContent).doesNotContain("void set");
    }

    @Test
    void mergesMultipleOntologyFiles(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        Files.createDirectories(sourceDir);

        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("sample.ttl"));
        }
        try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("extended.ttl"));
        }

        var generator = new RdfGenerator(PACKAGE, true, false);
        var model = generator.generate(sourceDir, tempDir.resolve("java"), tempDir.resolve("ctx"));

        // sample has 2 shapes + extended has 3 shapes = 5 total
        assertThat(model.shapes()).hasSizeGreaterThanOrEqualTo(5);
        // sample has 1 enum + extended has 1 enum = 2 total
        assertThat(model.enumerations()).hasSizeGreaterThanOrEqualTo(2);
    }
}
