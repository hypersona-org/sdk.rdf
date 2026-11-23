package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code hsd:icon} on a shape and a package: read by the parse model, never projected by the generators. */
class ShapeIconTest {

    private static final String PACKAGE = """
            @prefix hsd: <https://hypersona.org/sdk/domain#> .
            @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
            <urn:test:pkg> a hsd:Package ; hsd:slug "tasks" ; hsd:packageVersion "1.0.0" ; %s
                hsd:contains <urn:test:Task>, <urn:test:Tag> .
            <urn:test:Task> a hsd:Shape ; hsd:name "Task" ; hsd:targetClass <urn:test:TaskClass> ; %s
                hsd:property [ a hsd:Property ; hsd:path <urn:test:title> ; hsd:name "title" ; hsd:datatype xsd:string ;
                               hsd:minCount 1 ; hsd:maxCount 1 ] .
            <urn:test:Tag> a hsd:Shape ; hsd:name "Tag" ; hsd:targetClass <urn:test:TagClass> .
            """;

    private static ParsedOntology parse(String packageIcon, String shapeIcon) throws IOException {
        var turtle = PACKAGE.formatted(packageIcon, shapeIcon);
        return new OntologyParser().parse(new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                RDFFormat.TURTLE, "urn:test:");
    }

    private static HsdShape shape(ParsedOntology ontology, String name) {
        return ontology.shapes().stream().filter(shape -> shape.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void shapeAndPackageIconsAreRead() throws IOException {
        // given
        var ontology = parse("hsd:icon \"tasks\" ;", "hsd:icon \"lists\" ;");

        // when / then
        assertThat(ontology.diagnostics()).isEmpty();
        assertThat(ontology.packages().getFirst().icon()).isEqualTo(Optional.of("tasks"));
        assertThat(shape(ontology, "Task").icon()).isEqualTo(Optional.of("lists"));
        assertThat(shape(ontology, "Tag").icon()).isEmpty();
    }

    @Test
    void noIconReadsEmpty() throws IOException {
        // given
        var ontology = parse("", "");

        // when / then
        assertThat(ontology.packages().getFirst().icon()).isEmpty();
        assertThat(shape(ontology, "Task").icon()).isEmpty();
    }

    @Test
    void generatorsEmitTheSameArtefactsWithOrWithoutIcons(@TempDir Path tempDir) throws IOException {
        // given
        var withIcons = parse("hsd:icon \"tasks\" ;", "hsd:icon \"lists\" ;");
        var without = parse("", "");

        // when / then
        assertThat(new JsonLdContextGenerator().contexts(withIcons))
                .isEqualTo(new JsonLdContextGenerator().contexts(without));
        assertThat(new JsonSchemaGenerator().schemas(withIcons, JsonSchemaGenerator.Bundling.SELF_CONTAINED))
                .isEqualTo(new JsonSchemaGenerator().schemas(without, JsonSchemaGenerator.Bundling.SELF_CONTAINED));
        var a = tempDir.resolve("a");
        var b = tempDir.resolve("b");
        new JavaInterfaceGenerator("com.example", false).generate(withIcons, a);
        new JavaInterfaceGenerator("com.example", false).generate(without, b);
        var path = Path.of("com/example/Task.java");
        assertThat(Files.readString(a.resolve(path))).isEqualTo(Files.readString(b.resolve(path)));
    }
}
