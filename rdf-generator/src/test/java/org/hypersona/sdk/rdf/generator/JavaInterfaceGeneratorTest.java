package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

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

    @Test
    void skipsTheExtendsClauseForAnUnknownParent(@TempDir Path tempDir) throws IOException {
        var ttl = """
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                <urn:shape:Child> rdf:type hsd:Shape ;
                    hsd:name "Child" ;
                    hsd:extends <urn:shape:Missing> .
                """;
        var orphan = new OntologyParser().parse(
                new java.io.ByteArrayInputStream(ttl.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                "https://example.org/");

        generator.generate(orphan, tempDir);

        var content = Files.readString(tempDir.resolve("com/example/domain/Child.java"), StandardCharsets.UTF_8);
        assertThat(content).contains("public interface Child {").doesNotContain("extends");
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

            assertThat(content)
                    .doesNotContain("@Predicate(null)")
                    .contains("@Rdf")
                    .contains("URI getId()")
                    .contains("void validate()")
                    .contains("ValidationResult validationResult()");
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

    @Nested
    class Unions {

        private ParsedOntology unionOntology;

        @BeforeEach
        void setUpUnion() throws IOException {
            var parser = new OntologyParser();
            try (var in = getClass().getResourceAsStream("/union-ontology.ttl")) {
                unionOntology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }

        @Test
        void enclosingShapePropertyTypedAsSyntheticUnion(@TempDir Path tempDir) throws IOException {
            generator.generate(unionOntology, tempDir);
            var content = Files.readString(tempDir.resolve("com/example/domain/Collection.java"));

            assertThat(content)
                    .contains("List<CollectionItemsValue> items()")
                    .contains("Optional<CollectionPrimaryValue> primary()");
        }

        @Test
        void memberShapesAreNonSealedAndImplementSyntheticUnions(@TempDir Path tempDir) throws IOException {
            generator.generate(unionOntology, tempDir);
            var container = Files.readString(tempDir.resolve("com/example/domain/Container.java"));
            var dataResource = Files.readString(tempDir.resolve("com/example/domain/DataResource.java"));

            assertThat(container)
                    .contains("public non-sealed interface Container")
                    .contains("extends CollectionItemsValue, CollectionPrimaryValue")
                    .doesNotContain("@Id");
            assertThat(dataResource)
                    .contains("public non-sealed interface DataResource")
                    .contains("extends CollectionItemsValue, CollectionPrimaryValue")
                    .doesNotContain("@Id");
        }

        @Test
        void syntheticUnionEmittedAsSealedWithPermits(@TempDir Path tempDir) throws IOException {
            generator.generate(unionOntology, tempDir);
            var itemsUnion = Files.readString(tempDir.resolve("com/example/domain/CollectionItemsValue.java"));

            assertThat(itemsUnion).isEqualTo("""
                    package com.example.domain;

                    import java.net.URI;
                    import org.hypersona.sdk.rdf.annotation.Id;
                    import org.hypersona.sdk.rdf.annotation.Rdf;

                    @Rdf
                    public sealed interface CollectionItemsValue permits Container, DataResource {
                        @Id
                        URI getId();
                    }
                    """);
        }

        @Test
        void settersOnUnionPropertiesUseSyntheticUnionType(@TempDir Path tempDir) throws IOException {
            new JavaInterfaceGenerator(PACKAGE, true).generate(unionOntology, tempDir);
            var content = Files.readString(tempDir.resolve("com/example/domain/Collection.java"));

            assertThat(content)
                    .contains("void setItems(List<CollectionItemsValue> items)")
                    .contains("void setPrimary(CollectionPrimaryValue primary)");
        }

        @Test
        void generatedFileListIncludesSyntheticUnions(@TempDir Path tempDir) throws IOException {
            var files = generator.generate(unionOntology, tempDir);

            assertThat(files)
                    .map(Path::getFileName)
                    .map(Path::toString)
                    .contains(
                            "Collection.java",
                            "Container.java",
                            "DataResource.java",
                            "CollectionItemsValue.java",
                            "CollectionPrimaryValue.java");
        }

        @Test
        void generatedSourcesFormAValidSealedHierarchy(@TempDir Path tempDir) throws IOException {
            generator.generate(unionOntology, tempDir);

            var compiler = ToolProvider.getSystemJavaCompiler();
            assertThat(compiler).as("JDK compiler must be available").isNotNull();

            var classesDir = tempDir.resolve("classes");
            Files.createDirectories(classesDir);

            try (var walk = Files.walk(tempDir.resolve("com/example/domain"))) {
                var sources = walk.filter(p -> p.toString().endsWith(".java"))
                        .map(Path::toString)
                        .toArray(String[]::new);

                var args = Stream.concat(
                        Stream.of("-d", classesDir.toString(), "--release", "21"),
                        Stream.of(sources)
                ).toArray(String[]::new);

                int exitCode = compiler.run(null, null, System.err, args);
                assertThat(exitCode).as("generated sources must compile cleanly").isZero();
            }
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
