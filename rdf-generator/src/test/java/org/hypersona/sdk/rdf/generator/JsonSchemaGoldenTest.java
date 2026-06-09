package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Snapshot tests pinning the byte-exact JSON Schema output per fixture.
 *
 * <p>Goldens live under {@code src/test/resources/expected/jsonschema/<fixture>/}.
 * To refresh after an intentional format change, regenerate by running
 * {@link JsonSchemaGenerator#generate(ParsedOntology, Path)} against each fixture and
 * overwriting the goldens, then re-run this test.
 */
class JsonSchemaGoldenTest {

    static Stream<Arguments> fixtures() {
        return Stream.of(
                Arguments.of("sample-ontology.ttl", "sample"),
                Arguments.of("union-ontology.ttl", "union"),
                Arguments.of("extended-ontology.ttl", "extended"),
                Arguments.of("coverage-ontology.ttl", "coverage"),
                Arguments.of("unresolvable-enum-ontology.ttl", "unresolvable-enum"),
                Arguments.of("package-ontology.ttl", "package"));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("fixtures")
    void generatedJsonSchemaMatchesGolden(String fixture, String stem, @TempDir Path tempDir)
            throws IOException, URISyntaxException {
        var ontology = parse(fixture);
        new JsonSchemaGenerator().generate(ontology, tempDir);

        var goldenDir = goldenDir(stem);
        var actualFiles = relativeFiles(tempDir);
        var expectedFiles = relativeFiles(goldenDir);

        assertThat(actualFiles)
                .as("file set differs from goldens (%s)", stem)
                .containsExactlyInAnyOrderElementsOf(expectedFiles);

        for (var rel : actualFiles) {
            var actual = Files.readString(tempDir.resolve(rel));
            var golden = Files.readString(goldenDir.resolve(rel));
            assertThat(actual)
                    .as("snapshot mismatch %s/%s — refresh goldens if intentional", stem, rel)
                    .isEqualTo(golden);
        }
    }

    private static List<String> relativeFiles(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .map(p -> root.relativize(p).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
        }
    }

    private Path goldenDir(String stem) throws URISyntaxException {
        var url = getClass().getResource("/expected/jsonschema/" + stem);
        assertThat(url).as("missing goldens for %s", stem).isNotNull();
        return Path.of(url.toURI());
    }

    private ParsedOntology parse(String fixture) throws IOException {
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/" + fixture)) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
