package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonObject;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.util.Values;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdNamed;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.BUILDERS;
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
 * <p>{@link #schemas} returns the schemas in memory, either file-referencing or
 * self-contained; {@link #generate} writes the file-referencing ones. Construction is
 * delegated to {@link ShapeSchemaWriter}, {@link EnumSchemaWriter}, and
 * {@link UnionSchemaWriter}.
 */
public class JsonSchemaGenerator {

    private final ShapeSchemaWriter shapeWriter = new ShapeSchemaWriter();
    private final EnumSchemaWriter enumWriter = new EnumSchemaWriter();
    private final UnionSchemaWriter unionWriter = new UnionSchemaWriter();

    /**
     * Bundle of indexes built once per {@link #schemas} call so per-shape and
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

    /**
     * How a schema refers to the schemas of the shapes, enumerations and unions it uses.
     */
    public enum Bundling {
        /**
         * {@code "$ref": "<Name>.schema.json"}, as in the files {@link #generate} writes.
         */
        FILE_REFS,
        /**
         * Every referenced schema is copied under the schema's own {@code $defs}, so one schema
         * stands alone. An enumeration accepts its members' short names, which the generated
         * context maps to the member IRIs, as well as the member IRIs.
         */
        SELF_CONTAINED
    }

    /**
     * Returns one schema per shape and per enumeration, keyed by the shape or enumeration IRI.
     * Synthetic union schemas have no IRI: with {@link Bundling#SELF_CONTAINED} they are inlined.
     */
    public Map<IRI, JsonObject> schemas(ParsedOntology ontology, Bundling bundling) {
        var ctx = GenerationContext.of(ontology);
        if (bundling == Bundling.FILE_REFS) {
            return fileRefSchemas(ctx);
        }

        var schemas = new LinkedHashMap<IRI, JsonObject>();
        var bundler = new SchemaBundler(selfContainedDefinitions(ctx));
        for (var shape : ontology.shapes()) {
            schemas.put(iri(shape), bundler.bundle(shape.name()));
        }
        for (var enumeration : ontology.enumerations()) {
            schemas.put(iri(enumeration), bundler.bundle(enumeration.name()));
        }
        return schemas;
    }

    /**
     * Writes {@link #schemas} with {@link Bundling#FILE_REFS}, plus one file per synthetic union,
     * to {@code <Name>.schema.json} files under {@code outputDir}.
     */
    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        Files.createDirectories(outputDir);
        var ctx = GenerationContext.of(ontology);
        var names = new LinkedHashMap<String, String>();
        ontology.shapes().forEach(shape -> names.put(shape.getId().toString(), shape.name()));
        ontology.enumerations().forEach(enumeration -> names.put(enumeration.getId().toString(), enumeration.name()));

        var generated = new ArrayList<Path>();
        for (var schema : fileRefSchemas(ctx).entrySet()) {
            generated.add(write(outputDir, names.get(schema.getKey().stringValue()), schema.getValue()));
        }
        for (var union : ctx.unionPlan().unions()) {
            generated.add(write(outputDir, union.name(), unionWriter.build(union).toJson()));
        }
        return generated;
    }

    private Map<IRI, JsonObject> fileRefSchemas(GenerationContext ctx) {
        var schemas = new LinkedHashMap<IRI, JsonObject>();
        for (var shape : ctx.ontology().shapes()) {
            schemas.put(iri(shape), shapeWriter.build(shape, ctx).toJson());
        }
        for (var enumeration : ctx.ontology().enumerations()) {
            schemas.put(iri(enumeration), enumWriter.build(enumeration).toJson());
        }
        return schemas;
    }

    private Map<String, JsonObject> selfContainedDefinitions(GenerationContext ctx) {
        var definitions = new LinkedHashMap<String, JsonObject>();
        for (var shape : ctx.ontology().shapes()) {
            definitions.put(shape.name(), withoutDocumentKeys(shapeWriter.build(shape, ctx).toJson()));
        }
        for (var enumeration : ctx.ontology().enumerations()) {
            definitions.put(enumeration.name(), enumWriter.buildWithMemberTerms(enumeration).toJson());
        }
        for (var union : ctx.unionPlan().unions()) {
            definitions.put(union.name(), withoutDocumentKeys(unionWriter.build(union).toJson()));
        }
        return definitions;
    }

    private static JsonObject withoutDocumentKeys(JsonObject schema) {
        return BUILDERS.createObjectBuilder(schema).remove("$schema").remove("$id").build();
    }

    private static IRI iri(HsdNamed resource) {
        return Values.iri(resource.getId().toString());
    }

    private Path write(Path dir, String stem, JsonObject document) throws IOException {
        return PrettyJson.write(dir.resolve(stem + SCHEMA_FILE_SUFFIX), document);
    }
}
