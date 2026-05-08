package org.hypersona.sdk.rdf.generator;

import com.github.erosb.jsonsKema.JsonParser;
import com.github.erosb.jsonsKema.SchemaLoader;
import com.github.erosb.jsonsKema.ValidationFailure;
import com.github.erosb.jsonsKema.Validator;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end correctness check: hand-authored JSON-LD instances are validated against
 * the JSON Schemas produced from the matching ontology fixture.
 *
 * <p>This goes beyond {@link JsonSchemaGoldenTest} (which pins byte-exact wire format):
 * here we prove the generated schemas <em>actually accept</em> documents that respect
 * the shape's constraints, and reject those that don't.
 *
 * <h3>How a case is described</h3>
 * Each {@link Fixture} couples an ontology resource with a directory of example files.
 * Each example file becomes one {@link Example} via {@link Example#fromFile}, which
 * parses the {@code <Shape>.<tag?>.{valid|invalid}.jsonld} naming convention into
 * structured fields. The convention lives in one named method — touch only that to
 * change it.
 */
class JsonSchemaValidationTest {

    /**
     * A test fixture: an ontology resource and the directory containing JSON-LD
     * instances to validate against the schemas generated from it.
     */
    enum Fixture {
        SAMPLE("/sample-ontology.ttl"),
        UNION("/union-ontology.ttl"),
        EXTENDED("/extended-ontology.ttl");

        private static final String EXAMPLES_BASE = "/expected/jsonld/";

        private final String ontologyResource;

        Fixture(String ontologyResource) {
            this.ontologyResource = ontologyResource;
        }

        String dirName() {
            return name().toLowerCase(Locale.ROOT);
        }

        Path examplesDir() {
            return resourcePath(EXAMPLES_BASE + dirName());
        }

        ParsedOntology parse() throws IOException {
            try (var in = JsonSchemaValidationTest.class.getResourceAsStream(ontologyResource)) {
                assertThat(in).as("missing fixture ontology %s", ontologyResource).isNotNull();
                return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
            }
        }
    }

    /**
     * One validation case: a JSON-LD instance file paired with the generated schema
     * (identified by {@link #shapeName}) and the outcome the test should assert.
     */
    record Example(Fixture fixture, String shapeName, Path file, boolean expectedValid) {

        /**
         * Derives an {@code Example} from a path under a fixture's examples dir.
         * Filename convention: {@code <Shape>[.<tag>].{valid|invalid}.jsonld}.
         */
        static Example fromFile(Fixture fixture, Path file) {
            var name = file.getFileName().toString();
            var shapeName = name.substring(0, name.indexOf('.'));
            var expectedValid = name.endsWith(".valid.jsonld");
            return new Example(fixture, shapeName, file, expectedValid);
        }

        String displayName() {
            return fixture.dirName() + "/" + file.getFileName();
        }
    }

    static Stream<Named<Example>> examples() throws IOException {
        var collected = new ArrayList<Example>();
        for (var fixture : Fixture.values()) {
            collected.addAll(jsonLdExamplesIn(fixture));
        }
        return collected.stream().map(ex -> Named.of(ex.displayName(), ex));
    }

    private static List<Example> jsonLdExamplesIn(Fixture fixture) throws IOException {
        try (var paths = Files.list(fixture.examplesDir())) {
            return paths
                    .filter(p -> p.getFileName().toString().endsWith(".jsonld"))
                    .sorted()
                    .map(p -> Example.fromFile(fixture, p))
                    .toList();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("examples")
    void instanceValidatesAgainstGeneratedSchema(Example example, @TempDir Path schemasDir)
            throws IOException {
        new JsonSchemaGenerator().generate(example.fixture().parse(), schemasDir);

        var schemaPath = schemasDir.resolve(example.shapeName() + ".schema.json");
        assertThat(schemaPath)
                .as("expected generated schema for shape %s in fixture %s",
                        example.shapeName(), example.fixture())
                .exists();

        ValidationFailure failure = validate(schemaPath, example.file());

        if (example.expectedValid()) {
            assertThat(failure)
                    .withFailMessage("Expected %s to validate, but got: %s",
                            example.displayName(), failure)
                    .isNull();
        } else {
            assertThat(failure)
                    .withFailMessage("Expected %s to fail validation, but it passed",
                            example.displayName())
                    .isNotNull();
        }
    }

    private static ValidationFailure validate(Path schemaPath, Path instancePath) throws IOException {
        var schema = new SchemaLoader(Files.readString(schemaPath), schemaPath.toUri()).load();
        var instance = new JsonParser(Files.readString(instancePath)).parse();
        return Validator.forSchema(schema).validate(instance);
    }

    private static Path resourcePath(String resource) {
        try {
            var url = JsonSchemaValidationTest.class.getResource(resource);
            assertThat(url).as("missing test resource %s", resource).isNotNull();
            return Path.of(url.toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
