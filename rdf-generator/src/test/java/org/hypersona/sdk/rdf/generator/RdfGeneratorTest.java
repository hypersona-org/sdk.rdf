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

        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("sample.ttl"));
        }

        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE)
                .generateJsonLdContexts(true)
                .build());
        var model = generator.generate(sourceDir, outputDir, contextDir);

        assertThat(model.shapes()).hasSize(2);
        assertThat(model.enumerations()).hasSize(1);

        assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();
        assertThat(outputDir.resolve("com/example/domain/Address.java")).exists();
        assertThat(outputDir.resolve("com/example/domain/Status.java")).exists();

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

        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE).build());
        generator.generate(sourceDir, outputDir, contextDir);

        assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();
        assertThat(contextDir).doesNotExist();
    }

    @Test
    void generatesJsonSchemasWhenEnabled(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        var outputDir = tempDir.resolve("java");
        var contextDir = tempDir.resolve("contexts");
        var schemaDir = tempDir.resolve("schemas");
        Files.createDirectories(sourceDir);

        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("sample.ttl"));
        }

        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE)
                .generateJsonSchema(true)
                .build());
        generator.generate(sourceDir, outputDir, contextDir, schemaDir);

        assertThat(schemaDir.resolve("Person.schema.json")).exists();
        assertThat(schemaDir.resolve("Status.schema.json")).exists();
    }

    @Test
    void ignoresNonOntologyFiles(@TempDir Path tempDir) throws IOException {
        var sourceDir = tempDir.resolve("ontology");
        Files.createDirectories(sourceDir);

        try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("shapes.ttl"));
        }
        Files.writeString(sourceDir.resolve("readme.txt"), "ignore me");

        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE).build());
        var model = generator.generate(sourceDir, tempDir.resolve("java"), tempDir.resolve("ctx"));

        assertThat(model.shapes()).hasSize(2);
    }

    @Test
    void throwsOnNonExistentSourceDir(@TempDir Path tempDir) {
        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE)
                .generateJsonLdContexts(true)
                .build());
        var nonExistent = tempDir.resolve("does-not-exist");

        assertThatThrownBy(() -> generator.generate(nonExistent, tempDir.resolve("out"), tempDir.resolve("ctx")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Source directory does not exist");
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

        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE)
                .generateJsonLdContexts(true)
                .build());
        var model = generator.generate(sourceDir, tempDir.resolve("java"), tempDir.resolve("ctx"));

        assertThat(model.shapes()).hasSizeGreaterThanOrEqualTo(5);
        assertThat(model.enumerations()).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void packagesAreNotProjectedToAnyArtefact(@TempDir Path tempDir) throws IOException {
        // given
        var sourceDir = tempDir.resolve("ontology");
        var outputDir = tempDir.resolve("java");
        var contextDir = tempDir.resolve("contexts");
        var schemaDir = tempDir.resolve("schemas");
        Files.createDirectories(sourceDir);

        try (var in = getClass().getResourceAsStream("/package-ontology.ttl")) {
            Files.copy(in, sourceDir.resolve("package-ontology.ttl"));
        }

        var generator = new RdfGenerator(RdfGeneratorOptions.builder(PACKAGE)
                .generateJsonLdContexts(true)
                .generateJsonSchema(true)
                .build());

        // when
        var ontology = generator.generate(sourceDir, outputDir, contextDir, schemaDir);

        // then — the package WAS parsed
        assertThat(ontology.packages()).hasSize(1);

        // then — NO Java file references packages
        try (var javaFiles = Files.walk(outputDir)) {
            assertThat(javaFiles.filter(Files::isRegularFile))
                    .extracting(p -> p.getFileName().toString())
                    .noneMatch(name -> name.contains("Package")
                            || name.toLowerCase().contains("widgets"));
        }

        // then — NO context file references packages
        try (var contextFiles = Files.walk(contextDir)) {
            assertThat(contextFiles.filter(Files::isRegularFile))
                    .extracting(p -> p.getFileName().toString())
                    .noneMatch(name -> name.contains("Package")
                            || name.toLowerCase().contains("widgets"));
        }

        // then — NO schema file references packages
        try (var schemaFiles = Files.walk(schemaDir)) {
            assertThat(schemaFiles.filter(Files::isRegularFile))
                    .extracting(p -> p.getFileName().toString())
                    .noneMatch(name -> name.contains("Package")
                            || name.toLowerCase().contains("widgets"));
        }

        // then — Widget shape AND Sprocket enumeration DO generate
        assertThat(outputDir.resolve("com/example/domain/Widget.java")).exists();
        assertThat(outputDir.resolve("com/example/domain/Sprocket.java")).exists();
        assertThat(schemaDir.resolve("Widget.schema.json")).exists();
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
}
