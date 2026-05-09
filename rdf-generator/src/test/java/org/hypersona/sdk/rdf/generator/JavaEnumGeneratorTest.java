package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdMember;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class JavaEnumGeneratorTest {

    private static final String PACKAGE = "com.example.domain";

    private JavaEnumGenerator generator;
    private ParsedOntology ontology;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JavaEnumGenerator(PACKAGE);
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/enum-ontology.ttl")) {
            ontology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void generatesOneFilePerEnumeration(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(ontology, tempDir);
        assertThat(files).hasSize(2);
    }

    @Test
    void generatesColorEnumFile(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        assertThat(tempDir.resolve("com/example/domain/Color.java")).exists();
    }

    @Test
    void generatesStatusEnumFile(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        assertThat(tempDir.resolve("com/example/domain/Status.java")).exists();
    }

    @Test
    void generatesColorEnumMatchesGoldenFile(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Color.java"), StandardCharsets.UTF_8);
        assertThat(actual).isEqualTo(expectedResource("Color.java"));
    }

    @Test
    void generatesStatusEnumMatchesGoldenFile(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Status.java"), StandardCharsets.UTF_8);
        assertThat(actual).isEqualTo(expectedResource("Status.java"));
    }

    private String expectedResource(String fileName) throws IOException {
        try (var in = getClass().getResourceAsStream("/expected/" + fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Nested
    class RegularEnumTests {

        private String colorContent;

        @BeforeEach
        void readColorFile(@TempDir Path tempDir) throws IOException {
            generator.generate(ontology, tempDir);
            colorContent = Files.readString(tempDir.resolve("com/example/domain/Color.java"), StandardCharsets.UTF_8);
        }

        @Test
        void colorEnumHasRdfEnumAnnotation() {
            assertThat(colorContent).contains("@RdfEnum(\"https://example.org/ontology#\")");
        }

        @Test
        void colorEnumHasAllConstants() {
            assertThat(colorContent).contains("RED");
            assertThat(colorContent).contains("GREEN");
            assertThat(colorContent).contains("BLUE");
        }

        @Test
        void regularConstantsHaveNoRdfValueAnnotation() {
            // Member IRIs match baseIri + constantName, so no @RdfValue needed
            assertThat(colorContent).doesNotContain("@RdfValue");
        }
    }

    @Nested
    class IrregularEnumTests {

        private String statusContent;

        @BeforeEach
        void readStatusFile(@TempDir Path tempDir) throws IOException {
            generator.generate(ontology, tempDir);
            statusContent = Files.readString(tempDir.resolve("com/example/domain/Status.java"), StandardCharsets.UTF_8);
        }

        @Test
        void statusEnumHasRdfEnumAnnotation() {
            assertThat(statusContent).contains("@RdfEnum(\"https://example.org/ontology#\")");
        }

        @Test
        void statusEnumHasAllConstants() {
            assertThat(statusContent).contains("ACTIVE");
            assertThat(statusContent).contains("INACTIVE");
        }

        @Test
        void irregularConstantsHaveRdfValueAnnotation() {
            // Member IRIs don't match baseIri + constantName, so @RdfValue is required
            assertThat(statusContent).contains("@RdfValue(\"https://example.org/ontology#Active\")");
            assertThat(statusContent).contains("@RdfValue(\"https://example.org/ontology#Inactive\")");
        }
    }

    @Nested
    class ComputeBaseIriTests {

        @Test
        void computesHashNamespace() throws IOException {
            var parser = new OntologyParser();
            try (var in = getClass().getResourceAsStream("/sample-ontology.ttl")) {
                var parsed = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
                var status = parsed.enumerations().stream()
                        .filter(e -> e.name().equals("Status"))
                        .findFirst().orElseThrow();
                assertThat(JavaEnumGenerator.computeBaseIri(status.members()))
                        .isEqualTo("https://example.org/ontology#");
            }
        }

        @Test
        void returnsEmptyStringForEmptyMemberList() {
            assertThat(JavaEnumGenerator.computeBaseIri(List.of())).isEmpty();
        }

        @Test
        void computesSlashNamespace() {
            assertThat(JavaEnumGenerator.computeBaseIri(List.of(
                    memberWithId("https://example.org/ontology/RED"),
                    memberWithId("https://example.org/ontology/GREEN")
            ))).isEqualTo("https://example.org/ontology/");
        }

        @Test
        void returnsEmptyStringForMixedNamespaces() {
            assertThat(JavaEnumGenerator.computeBaseIri(List.of(
                    memberWithId("https://example.org/ontology#RED"),
                    memberWithId("https://other.org/ontology#RED")
            ))).isEmpty();
        }

        @Test
        void returnsNamespaceForSingleMemberList() {
            assertThat(JavaEnumGenerator.computeBaseIri(List.of(
                    memberWithId("https://example.org/ontology#RED")
            ))).isEqualTo("https://example.org/ontology#");
        }

        @Test
        void returnsEmptyStringForIriWithNoDelimiter() {
            assertThat(JavaEnumGenerator.computeBaseIri(List.of(
                    memberWithId("urn:opaque")
            ))).isEmpty();
        }

        private HsdMember memberWithId(String iri) {
            return new HsdMember() {
                @Override public URI getId() { return URI.create(iri); }
                @Override public Optional<String> hsdName() { return Optional.empty(); }
                @Override public Optional<String> label() { return Optional.empty(); }
            };
        }
    }

    @Nested
    class ToJavaConstantNameTests {

        @ParameterizedTest
        @CsvSource({
            "active,        ACTIVE",
            "inactive,      INACTIVE",
            "on-hold,       ON_HOLD",
            "myValue,       MY_VALUE",
            "HIGH_PRIORITY, HIGH_PRIORITY",
            "pending value, PENDING_VALUE"
        })
        void convertsToUpperSnakeCase(String input, String expected) {
            assertThat(JavaEnumGenerator.toJavaConstantName(input.strip())).isEqualTo(expected.strip());
        }

        @Test
        void handlesNullWithFallback() {
            assertThat(JavaEnumGenerator.toJavaConstantName(null)).isEqualTo("_UNKNOWN");
        }

        @Test
        void handlesEmptyWithFallback() {
            assertThat(JavaEnumGenerator.toJavaConstantName("")).isEqualTo("_UNKNOWN");
        }

        @Test
        void prefixesDigitLeadingNames() {
            assertThat(JavaEnumGenerator.toJavaConstantName("1st")).isEqualTo("_1ST");
        }

        @Test
        void symbolsOnlyInputFallsBackToUnknown() {
            // After regex processing "---" becomes "" (all non-alphanumeric → "_", then stripped)
            assertThat(JavaEnumGenerator.toJavaConstantName("---")).isEqualTo("_UNKNOWN");
        }
    }
}
