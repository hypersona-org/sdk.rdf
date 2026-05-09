package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_FILE_SUFFIX;

/**
 * Orchestrates JSON Schema (Draft 2020-12) generation from a {@link ParsedOntology}.
 *
 * <p>Each shape, enumeration, and synthetic union becomes one {@code <Name>.schema.json}
 * document under {@code outputDir}. Schemas use the JSON-LD framing keywords
 * ({@code @context}, {@code @id}, {@code @type}) and reference shape names by their
 * short alias — pair them with the matching {@code <Name>.context.jsonld} from
 * {@link JsonLdContextGenerator} for full RDF round-trip.
 *
 * <p>Schemas are open-world: {@code additionalProperties} is left at JSON Schema's
 * default {@code true} so documents may carry predicates beyond those the shape
 * captures, in keeping with linked-data semantics.
 *
 * <p>Construction is delegated to {@link ShapeSchemaWriter}, {@link EnumSchemaWriter},
 * and {@link UnionSchemaWriter}; this class iterates the ontology and writes files.
 */
public class JsonSchemaGenerator {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private final ShapeSchemaWriter shapeWriter = new ShapeSchemaWriter();
    private final EnumSchemaWriter enumWriter = new EnumSchemaWriter();
    private final UnionSchemaWriter unionWriter = new UnionSchemaWriter();

    /**
     * Bundle of indexes built once per {@link #generate} call so per-shape and
     * per-property methods don't carry several positional parameters.
     */
    record GenerationContext(ParsedOntology ontology,
                             Map<String, HsdShape> shapeIndex,
                             Map<String, HsdEnumeration> enumerationIndex,
                             UnionPlan unionPlan) {

        static GenerationContext of(ParsedOntology ontology) {
            var shapeIndex = ontology.shapesByIri();
            return new GenerationContext(
                    ontology,
                    shapeIndex,
                    ontology.enumerationsByIri(),
                    UnionPlan.build(ontology, shapeIndex));
        }
    }

    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var ctx = GenerationContext.of(ontology);
        Files.createDirectories(outputDir);
        var generated = new ArrayList<Path>();

        for (var shape : ontology.shapes()) {
            generated.add(write(outputDir, shape.name(), shapeWriter.build(shape, ctx)));
        }
        for (var enumeration : ontology.enumerations()) {
            generated.add(write(outputDir, enumeration.name(), enumWriter.build(enumeration)));
        }
        for (var union : ctx.unionPlan().unions()) {
            generated.add(write(outputDir, union.name(), unionWriter.build(union)));
        }

        return generated;
    }

    private Path write(Path dir, String stem, JsonSchema document) throws IOException {
        var path = dir.resolve(stem + SCHEMA_FILE_SUFFIX);
        var json = MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(document);
        Files.writeString(path, json);
        return path;
    }
}
