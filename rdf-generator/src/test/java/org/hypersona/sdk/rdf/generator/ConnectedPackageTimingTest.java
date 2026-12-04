package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.JsonSchemaGenerator.Bundling;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * A package whose shapes all reach each other through {@code hsd:nodeShape} is the worst case for
 * runtime artefacts, because every context embeds every reachable shape.
 */
class ConnectedPackageTimingTest {

    private static final Duration BUDGET = Duration.ofSeconds(2);

    @Test
    void contextsForARingOf25ShapesFitTheBudget() throws IOException {
        withinBudget(ring(25), ontology -> new JsonLdContextGenerator().contexts(ontology));
    }

    @Test
    void schemasAndValidatorForARingOf25ShapesFitTheBudget() throws IOException {
        withinBudget(ring(25), ontology -> {
            new JsonSchemaGenerator().schemas(ontology, Bundling.SELF_CONTAINED);
            ShapeValidator.of(ontology);
        });
    }

    static ParsedOntology ring(int size) throws IOException {
        var turtle = new StringBuilder("""
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
                @prefix ex:   <https://example.org/ring#> .
                """);
        for (int shape = 0; shape < size; shape++) {
            turtle.append("ex:S%dShape a hsd:Shape ; rdfs:label \"S%d\" ; hsd:targetClass ex:S%d ; hsd:property ex:S%d_next"
                    .formatted(shape, shape, shape, shape));
            for (int property = 0; property < 9; property++) {
                turtle.append(", ex:S%d_p%d".formatted(shape, property));
            }
            turtle.append(" .\n");
            for (int property = 0; property < 9; property++) {
                turtle.append("ex:S%d_p%d a hsd:Property ; rdfs:label \"p%d\" ; hsd:path ex:p%d_%d ; hsd:datatype xsd:string ; hsd:maxCount 1 .%n"
                        .formatted(shape, property, property, shape, property));
            }
            turtle.append("ex:S%d_next a hsd:Property ; rdfs:label \"next\" ; hsd:path ex:next ; hsd:nodeShape ex:S%dShape ; hsd:maxCount 1 .%n"
                    .formatted(shape, (shape + 1) % size));
        }
        return new OntologyParser().parse(new ByteArrayInputStream(turtle.toString().getBytes(StandardCharsets.UTF_8)),
                RDFFormat.TURTLE, "https://example.org/ring");
    }

    private static void withinBudget(ParsedOntology ontology, Consumer<ParsedOntology> work) throws IOException {
        work.accept(ring(3));
        assertTimeoutPreemptively(BUDGET, () -> work.accept(ontology));
    }
}
